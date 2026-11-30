package io.github.vladnacht.ipzappeur.ui.player

import android.util.Log
import android.view.KeyEvent
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.vladnacht.ipzappeur.AppGraph
import io.github.vladnacht.ipzappeur.R
import io.github.vladnacht.ipzappeur.data.UiCategory
import io.github.vladnacht.ipzappeur.data.epg.EpgCache
import io.github.vladnacht.ipzappeur.data.model.Account
import io.github.vladnacht.ipzappeur.data.model.CAT_ALL
import io.github.vladnacht.ipzappeur.data.model.Channel
import io.github.vladnacht.ipzappeur.data.model.NowNext
import io.github.vladnacht.ipzappeur.data.model.StreamFormat
import io.github.vladnacht.ipzappeur.player.NumberEntry
import io.github.vladnacht.ipzappeur.player.PlaybackState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Overlay { None, ChannelList, ExitConfirm }

data class ToastMessage(@StringRes val text: Int, val number: Int? = null)

data class PlayerUi(
    val loading: Boolean = true,
    val channel: Channel? = null,
    val playback: PlaybackState = PlaybackState.Idle,
    val overlay: Overlay = Overlay.None,
    val infoBar: Boolean = false,
    val pendingDigits: String? = null,
    val nowNext: NowNext? = null,
    val isFavorite: Boolean = false,
    val zapCategoryId: String = CAT_ALL,
    val zapCategoryName: String = "",
    val zapCount: Int = 0,
    val toast: ToastMessage? = null,
) {
    /** The interruption card is on screen and owns the remote. */
    val broken: Boolean get() = playback is PlaybackState.Reconnecting || playback is PlaybackState.Failed
}

/** State of the channel list panel. [channels] is a category of the catalog, or the search results. */
data class ListUi(
    val categories: List<UiCategory> = emptyList(),
    val selectedCategory: String = CAT_ALL,
    val channels: List<Channel> = emptyList(),
    val query: String = "",
    val focused: Channel? = null,
    val focusedNowNext: NowNext? = null,
)

class PlayerViewModel(private val graph: AppGraph) : ViewModel() {
    private val prefs = graph.prefs
    private val repo = graph.repo
    private val controller = graph.player

    private val _ui = MutableStateFlow(PlayerUi())
    val ui: StateFlow<PlayerUi> = _ui

    val favorites: StateFlow<Set<String>> = prefs.favorites.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    private val format = prefs.streamFormat.stateIn(viewModelScope, SharingStarted.Eagerly, StreamFormat.AUTO)

    private var account: Account? = null
    private var epg: EpgCache? = null
    private var zapList: List<Channel> = emptyList()
    private var zapIndex = -1
    private val numberEntry = NumberEntry()
    // The stream may only run while the app is on screen and on the player: see startStream().
    private var appStopped = false
    private var inSettings = false

    private val _list = MutableStateFlow(ListUi())
    val list: StateFlow<ListUi> = _list

    private var searchJob: Job? = null
    private var focusEpgJob: Job? = null
    private var infoJob: Job? = null
    private var digitsJob: Job? = null
    private var toastJob: Job? = null
    private var tuneJob: Job? = null
    private var epgJob: Job? = null

    init {
        // The account drives everything: logging out stops playback, logging in starts it.
        viewModelScope.launch { prefs.account.collectLatest { onAccount(it) } }
        viewModelScope.launch { controller.state.collect { s -> _ui.update { it.copy(playback = s) } } }
        viewModelScope.launch { controller.restored.collect { toast(ToastMessage(R.string.restored)) } }
        viewModelScope.launch { prefs.autoReconnect.collect { controller.autoReconnect = it } }
        viewModelScope.launch {
            favorites.collect { favs -> _ui.update { it.copy(isFavorite = it.channel?.id?.let(favs::contains) == true) } }
        }
        // A favorite toggled or a list refreshed while the panel is open shows at once.
        viewModelScope.launch { favorites.collect { refreshList() } }
        viewModelScope.launch { repo.catalog.collect { refreshList() } }
        // One line per channel change, read by the performance check before each release.
        viewModelScope.launch { controller.firstFrameMs.collect { Log.i("IpzPerf", "firstFrame=${it}ms") } }
    }

    private suspend fun onAccount(newAccount: Account?) {
        cancelTimers()
        inSettings = false
        account = newAccount
        if (newAccount == null) {
            controller.stop()
            epg = null
            zapList = emptyList()
            _ui.value = PlayerUi()
            return
        }
        epg = (newAccount as? Account.Xtream)?.let { graph.epgCache(graph.xtreamClient(it)) }
        if (repo.catalog.value.channels.isEmpty()) withContext(Dispatchers.IO) { repo.loadFromCache() }
        val last = if (prefs.resumeLast.first()) prefs.lastChannelId.first()?.let(repo::byId) else null
        _ui.update { it.copy(loading = false) }
        if (last != null) tune(last, CAT_ALL, "", repo.channelsIn(CAT_ALL, emptySet())) else openList()
        if (repo.isStale()) {
            // A provider that is down at launch must not block the list already on disk.
            viewModelScope.launch { repo.refresh(graph.channelSource(newAccount)) }
        }
    }

    /** Plays [channel]; up and down then move through [fromList]. */
    fun tune(channel: Channel, categoryId: String, categoryName: String, fromList: List<Channel>) {
        val account = account ?: return
        tuneJob?.cancel()
        zapList = fromList
        zapIndex = fromList.indexOfFirst { it.id == channel.id }
        show(channel, categoryId, categoryName)
        startStream(account, channel)
    }

    /**
     * The only place a stream is opened. Never in the background or behind the settings: a timer
     * that fires after Home was pressed must not start audio over the launcher or hold the
     * provider's single connection.
     */
    private fun startStream(account: Account, channel: Channel) {
        if (appStopped || inSettings) return
        controller.play(account, channel, format.value)
        // Saved here, once the user has settled, not for every channel passed while holding the key.
        viewModelScope.launch { prefs.setLastChannelId(channel.id) }
    }

    private fun show(channel: Channel, categoryId: String, categoryName: String) {
        clearDigits()
        _ui.update {
            it.copy(
                channel = channel, overlay = Overlay.None, nowNext = null,
                isFavorite = channel.id in favorites.value,
                zapCategoryId = categoryId, zapCategoryName = categoryName, zapCount = zapList.size,
            )
        }
        showInfoBar()
    }

    /** Asked each time the bar shows (the cache answers within ten minutes), so it never displays a programme long over. */
    private fun loadNowNext(channel: Channel) {
        epgJob?.cancel()
        epgJob = viewModelScope.launch {
            val nowNext = epg?.get(channel.id) ?: return@launch
            _ui.update { if (it.channel?.id == channel.id) it.copy(nowNext = nowNext) else it }
        }
    }

    fun zap(delta: Int) {
        val account = account ?: return
        if (zapList.isEmpty()) return
        zapIndex = Math.floorMod((if (zapIndex < 0) 0 else zapIndex) + delta, zapList.size)
        val channel = zapList[zapIndex]
        val current = _ui.value
        show(channel, current.zapCategoryId, current.zapCategoryName)
        // Holding the key scrolls through names; the stream opens once the user settles, so the
        // provider does not see a connection per channel passed.
        tuneJob?.cancel()
        tuneJob = viewModelScope.launch {
            delay(ZAP_SETTLE_MS)
            startStream(account, channel)
        }
    }

    fun pressDigit(digit: Int) {
        val digits = numberEntry.press(digit)
        _ui.update { it.copy(pendingDigits = digits) }
        digitsJob?.cancel()
        digitsJob = viewModelScope.launch {
            delay(DIGITS_COMMIT_MS)
            commitDigits()
        }
    }

    private fun commitDigits() {
        val number = numberEntry.value()
        clearDigits()
        if (number == null) return
        val channel = repo.byNumber(number)
        if (channel == null) {
            toast(ToastMessage(R.string.no_channel_number, number))
        } else {
            tune(channel, CAT_ALL, "", repo.channelsIn(CAT_ALL, emptySet()))
        }
    }

    private fun clearDigits() {
        digitsJob?.cancel()
        numberEntry.clear()
        _ui.update { it.copy(pendingDigits = null) }
    }

    fun toggleFavorite(channel: Channel? = _ui.value.channel) {
        channel ?: return
        val wasFavorite = channel.id in favorites.value
        viewModelScope.launch {
            prefs.toggleFavorite(channel.id)
            toast(ToastMessage(if (wasFavorite) R.string.fav_removed else R.string.fav_added))
        }
    }

    fun showInfoBar() {
        _ui.update { it.copy(infoBar = true) }
        _ui.value.channel?.let(::loadNowNext)
        infoJob?.cancel()
        infoJob = viewModelScope.launch {
            delay(INFO_BAR_MS)
            _ui.update { it.copy(infoBar = false) }
        }
    }

    fun hideInfoBar() {
        infoJob?.cancel()
        _ui.update { it.copy(infoBar = false) }
    }

    fun openList() {
        hideInfoBar()
        clearDigits()
        val current = _ui.value
        val categories = repo.categoriesForUi(favorites.value)
        // Open on the list the current channel was picked from, when it still has channels.
        val selected = categories.firstOrNull { it.id == current.zapCategoryId && it.count > 0 }?.id ?: CAT_ALL
        val channels = repo.channelsIn(selected, favorites.value)
        _list.value = ListUi(
            categories = categories,
            selectedCategory = selected,
            channels = channels,
            // Right after a login nothing plays yet: the focus then starts on the first channel.
            focused = current.channel?.takeIf { playing -> channels.any { it.id == playing.id } } ?: channels.firstOrNull(),
        )
        _ui.update { it.copy(overlay = Overlay.ChannelList) }
    }

    private fun refreshList() {
        if (_ui.value.overlay != Overlay.ChannelList) return
        val favs = favorites.value
        _list.update {
            it.copy(
                categories = repo.categoriesForUi(favs),
                channels = if (it.query.isBlank()) repo.channelsIn(it.selectedCategory, favs) else it.channels,
            )
        }
    }

    fun selectCategory(id: String) {
        val current = _list.value
        if (current.selectedCategory == id && current.query.isEmpty()) return
        searchJob?.cancel()
        _list.update { it.copy(selectedCategory = id, query = "", channels = repo.channelsIn(id, favorites.value)) }
    }

    fun setQuery(query: String) {
        _list.update { it.copy(query = query) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(SEARCH_SETTLE_MS)
            val channels = if (query.isBlank()) {
                repo.channelsIn(_list.value.selectedCategory, favorites.value)
            } else {
                withContext(Dispatchers.Default) { repo.search(query) }
            }
            _list.update { it.copy(channels = channels) }
        }
    }

    /** The programme of the focused channel is asked once the focus rests, not for every row passed. */
    fun setFocused(channel: Channel) {
        if (_list.value.focused?.id == channel.id) return
        _list.update { it.copy(focused = channel, focusedNowNext = null) }
        focusEpgJob?.cancel()
        focusEpgJob = viewModelScope.launch {
            delay(FOCUS_EPG_MS)
            val nowNext = epg?.get(channel.id) ?: return@launch
            _list.update { if (it.focused?.id == channel.id) it.copy(focusedNowNext = nowNext) else it }
        }
    }

    /** Plays a channel picked in the panel; up and down then stay inside the list it came from. */
    fun tuneFromList(channel: Channel, categoryName: String) {
        val list = _list.value
        if (list.query.isBlank()) {
            tune(channel, list.selectedCategory, categoryName, list.channels)
        } else {
            tune(channel, CAT_ALL, "", repo.channelsIn(CAT_ALL, emptySet()))
        }
    }

    /** Leaving a panel returns to the video; with nothing playing yet there is only the way out. */
    fun closeOverlay() {
        _ui.update { it.copy(overlay = if (it.channel == null && it.overlay == Overlay.ChannelList) Overlay.ExitConfirm else Overlay.None) }
    }

    fun askExit() {
        hideInfoBar()
        _ui.update { it.copy(overlay = Overlay.ExitConfirm) }
    }

    fun stay() {
        _ui.update { it.copy(overlay = if (it.channel == null) Overlay.ChannelList else Overlay.None) }
    }

    fun retryNow() = controller.retryNow()

    /**
     * Going to the settings closes the list and the stream: with no video surface the player
     * would stall and retry in a loop, and the provider's single connection is better freed.
     */
    fun enterSettings() {
        inSettings = true
        _ui.update { if (it.channel != null) it.copy(overlay = Overlay.None) else it }
        pauseStream()
    }

    fun leaveSettings() {
        inSettings = false
        resumeStream()
    }

    /** In the background the stream is closed: no bandwidth used, and the provider's single connection is freed. */
    fun onAppStop() {
        appStopped = true
        pauseStream()
    }

    fun onAppStart() {
        appStopped = false
        resumeStream()
    }

    private fun pauseStream() {
        tuneJob?.cancel()
        clearDigits()
        controller.stop()
    }

    private fun resumeStream() {
        val account = account ?: return
        val channel = _ui.value.channel ?: return
        if (appStopped || inSettings || controller.state.value !is PlaybackState.Idle) return
        startStream(account, channel)
        showInfoBar()
    }

    /** True while the remote drives the video directly, with no panel or card in the way. */
    fun wantsRawKeys(): Boolean = _ui.value.let { !it.loading && it.overlay == Overlay.None && !it.broken }

    /** A tap on the bare video shows the info bar, or hides it when it is up. Taps that fall through a panel are ignored. */
    fun onVideoTap() {
        if (!wantsRawKeys()) return
        if (_ui.value.infoBar) hideInfoBar() else showInfoBar()
    }

    /** A finished vertical swipe: +1 next channel, -1 previous. Works on the bare video and on the interruption card. */
    fun onVideoSwipe(delta: Int) {
        val ui = _ui.value
        if (delta == 0 || ui.loading || ui.overlay != Overlay.None) return
        zap(delta)
    }

    /**
     * On the interruption card the buttons keep OK, Left and Right, but up, down, CH+/CH- and the
     * digits still change channel: landing on a dead channel must not trap the user.
     */
    fun handleKeyOnCard(keyCode: Int, repeat: Boolean = false): Boolean {
        val ui = _ui.value
        if (ui.loading || ui.overlay != Overlay.None || !ui.broken) return false
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_CHANNEL_DOWN,
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9,
            in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> handleKey(keyCode, longPress = false, repeat = repeat)
            else -> false
        }
    }

    /**
     * Remote keys on the bare video (Back aside, see [onBack]). Everything works with the arrows and OK; digits,
     * CH+/CH-, Info and the yellow key are shortcuts for remotes that have them.
     */
    fun handleKey(keyCode: Int, longPress: Boolean, repeat: Boolean = false): Boolean {
        val ui = _ui.value
        // Only zapping repeats while a key is held; a held yellow, Info or digit key acts once.
        if (repeat && keyCode !in ZAP_KEYS) return keyCode in ONE_SHOT_KEYS
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_DOWN -> zap(-1)
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_UP -> zap(+1)
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MENU -> openList()
            KeyEvent.KEYCODE_DPAD_CENTER -> when {
                longPress -> toggleFavorite()
                ui.pendingDigits != null -> commitDigits()
                ui.infoBar -> openList()
                else -> showInfoBar()
            }
            KeyEvent.KEYCODE_PROG_YELLOW -> toggleFavorite()
            KeyEvent.KEYCODE_INFO -> if (ui.infoBar) hideInfoBar() else showInfoBar()
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> pressDigit(keyCode - KeyEvent.KEYCODE_0)
            in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> pressDigit(keyCode - KeyEvent.KEYCODE_NUMPAD_0)
            // Live TV cannot be paused: swallow the keys so nothing odd happens.
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> Unit
            else -> return false
        }
        return true
    }

    /**
     * Back on the bare video. It comes through the back dispatcher, not as a key: since
     * Android 13 the system no longer delivers KEYCODE_BACK to the activity.
     */
    fun onBack() {
        val ui = _ui.value
        when {
            ui.pendingDigits != null -> clearDigits()
            ui.infoBar -> hideInfoBar()
            else -> askExit()
        }
    }

    private fun toast(message: ToastMessage) {
        _ui.update { it.copy(toast = message) }
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            delay(TOAST_MS)
            _ui.update { it.copy(toast = null) }
        }
    }

    private fun cancelTimers() {
        listOf(infoJob, digitsJob, toastJob, tuneJob, epgJob, searchJob, focusEpgJob).forEach { it?.cancel() }
    }

    private companion object {
        const val INFO_BAR_MS = 5_000L
        const val DIGITS_COMMIT_MS = 2_000L
        const val TOAST_MS = 2_000L
        const val ZAP_SETTLE_MS = 300L

        val ZAP_KEYS = setOf(
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_CHANNEL_DOWN,
        )
        val ONE_SHOT_KEYS: Set<Int> = setOf(
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MENU,
            KeyEvent.KEYCODE_PROG_YELLOW, KeyEvent.KEYCODE_INFO,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE,
        ) + (KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9) + (KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9)
        const val SEARCH_SETTLE_MS = 200L
        const val FOCUS_EPG_MS = 300L
    }
}
