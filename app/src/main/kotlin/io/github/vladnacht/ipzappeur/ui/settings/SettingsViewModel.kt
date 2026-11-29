package io.github.vladnacht.ipzappeur.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.vladnacht.ipzappeur.AppGraph
import io.github.vladnacht.ipzappeur.data.model.Account
import io.github.vladnacht.ipzappeur.data.model.StreamFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val graph: AppGraph) : ViewModel() {
    data class Ui(
        val account: Account? = null,
        val channelCount: Int = 0,
        val savedAt: Long? = null,
        val refreshing: Boolean = false,
        val refreshFailed: Boolean = false,
        val format: StreamFormat = StreamFormat.AUTO,
        val autoReconnect: Boolean = true,
        val resumeLast: Boolean = true,
    )

    private data class Refresh(val running: Boolean = false, val failed: Boolean = false)

    private val prefs = graph.prefs
    private val refresh = MutableStateFlow(Refresh())

    private val settings = combine(prefs.streamFormat, prefs.autoReconnect, prefs.resumeLast) { f, a, r -> Triple(f, a, r) }

    val ui: StateFlow<Ui> = combine(prefs.account, graph.repo.catalog, settings, refresh) { account, catalog, s, r ->
        Ui(account, catalog.channels.size, catalog.savedAt, r.running, r.failed, s.first, s.second, s.third)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, Ui())

    fun refresh() {
        if (refresh.value.running) return
        refresh.value = Refresh(running = true)
        viewModelScope.launch {
            val account = prefs.account.first()
            val ok = account != null && graph.repo.refresh(graph.channelSource(account)).isSuccess
            refresh.value = Refresh(failed = !ok)
        }
    }

    fun setFormat(format: StreamFormat) {
        viewModelScope.launch { prefs.setStreamFormat(format) }
    }

    fun setAutoReconnect(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoReconnect(enabled) }
    }

    fun setResumeLast(enabled: Boolean) {
        viewModelScope.launch { prefs.setResumeLast(enabled) }
    }

    /** Wipes credentials, favorites, settings and the cached list. The account going away sends the app back to login. */
    fun logout() {
        viewModelScope.launch {
            graph.player.stop()
            graph.repo.clear()
            prefs.clearAll()
        }
    }
}
