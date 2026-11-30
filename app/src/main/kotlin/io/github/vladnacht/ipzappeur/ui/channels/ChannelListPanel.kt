package io.github.vladnacht.ipzappeur.ui.channels

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import io.github.vladnacht.ipzappeur.R
import io.github.vladnacht.ipzappeur.data.UiCategory
import io.github.vladnacht.ipzappeur.data.model.CAT_FAVORITES
import io.github.vladnacht.ipzappeur.data.model.Channel
import io.github.vladnacht.ipzappeur.ui.common.FieldShape
import io.github.vladnacht.ipzappeur.ui.common.FocusSurface
import io.github.vladnacht.ipzappeur.ui.common.IpzButton
import io.github.vladnacht.ipzappeur.ui.common.KeyHints
import io.github.vladnacht.ipzappeur.ui.common.LocalTouchUi
import io.github.vladnacht.ipzappeur.ui.common.LogoTile
import io.github.vladnacht.ipzappeur.ui.common.safeArea
import io.github.vladnacht.ipzappeur.ui.player.ListUi
import io.github.vladnacht.ipzappeur.ui.player.PlayerViewModel
import io.github.vladnacht.ipzappeur.ui.player.ProgramProgress
import io.github.vladnacht.ipzappeur.ui.player.categoryLabel
import io.github.vladnacht.ipzappeur.ui.player.hourMinute
import io.github.vladnacht.ipzappeur.ui.theme.IpzColors

// Nearly opaque: the panel must read as black even over a bright, colourful channel.
private val PanelScrim = Color(0xF20B0F14)
private val RowShape = RoundedCornerShape(8.dp)

/**
 * The one panel over the video: categories, channels, details of the focused channel.
 * The video keeps playing behind it; nothing here opens a second stream.
 */
@Composable
fun ChannelListPanel(vm: PlayerViewModel, onSettings: () -> Unit) {
    val list by vm.list.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val categoryColumn = remember { FocusRequester() }
    val channelColumn = remember { FocusRequester() }
    val searchField = remember { FocusRequester() }
    val settingsEntry = remember { FocusRequester() }
    val selectedCategoryRow = remember { FocusRequester() }
    val lastChannelRow = remember { FocusRequester() }
    val selectedIndex = remember { list.categories.indexOfFirst { it.id == list.selectedCategory }.coerceAtLeast(0) }
    val categoryState = rememberLazyListState(initialFirstVisibleItemIndex = (selectedIndex - 3).coerceAtLeast(0))
    val startIndex = remember { list.channels.indexOfFirst { it.id == list.focused?.id }.coerceAtLeast(0) }
    val channelState = rememberLazyListState(initialFirstVisibleItemIndex = (startIndex - 3).coerceAtLeast(0))

    // Moving between columns always lands where the user left: the open category, the last channel.
    // The exact row is only a valid target while it is on screen; otherwise the column takes the focus.
    val toCategories = {
        when {
            // From search results, Left returns to the search field to refine it; a category would cancel the search.
            list.query.isNotBlank() -> searchField
            categoryState.layoutInfo.visibleItemsInfo.any { it.key == list.selectedCategory } -> selectedCategoryRow
            else -> categoryColumn
        }
    }
    val toChannels = {
        if (channelState.layoutInfo.visibleItemsInfo.any { it.key == list.focused?.id }) lastChannelRow else channelColumn
    }
    val searching = list.query.isNotBlank()

    // Back first clears a search, then closes the panel.
    BackHandler { if (list.query.isNotEmpty()) vm.setQuery("") else vm.closeOverlay() }

    Column(
        Modifier.fillMaxSize().background(PanelScrim).safeArea().padding(start = 32.dp, end = 32.dp, top = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(Modifier.width(190.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchField(
                    query = list.query,
                    onQueryChange = vm::setQuery,
                    onSearch = { focusManager.moveFocus(FocusDirection.Right) },
                    modifier = Modifier.focusRequester(searchField),
                )
                CategoryList(
                    list = list,
                    state = categoryState,
                    selectedRow = selectedCategoryRow,
                    // A provider can have a hundred categories: Left jumps straight to the settings entry below them.
                    leftTarget = settingsEntry,
                    rightTarget = toChannels,
                    onFocus = vm::selectCategory,
                    onOpen = { runCatching { toChannels().requestFocus() } },
                    modifier = Modifier.weight(1f).focusRequester(categoryColumn),
                )
                FocusSurface(
                    onClick = onSettings,
                    modifier = Modifier.fillMaxWidth().height(36.dp).focusRequester(settingsEntry)
                        .focusProperties { up = toCategories(); right = toChannels() },
                    shape = RowShape,
                ) {
                    Text(
                        stringResource(R.string.settings),
                        modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 12.dp),
                        color = IpzColors.TextSoft, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                    )
                }
            }
            Column(Modifier.width(380.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val selected = list.categories.firstOrNull { it.id == list.selectedCategory }
                val title = if (searching) stringResource(R.string.search_results) else categoryLabel(list.selectedCategory, selected?.name.orEmpty())
                Row(Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, color = IpzColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(pluralStringResource(R.plurals.channels_count, list.channels.size, list.channels.size), color = IpzColors.TextMuted, fontSize = 12.sp)
                }
                if (list.channels.isEmpty()) {
                    val empty = when {
                        searching -> R.string.search_empty
                        list.selectedCategory == CAT_FAVORITES -> R.string.favorites_empty
                        else -> R.string.list_empty
                    }
                    Text(stringResource(empty), modifier = Modifier.padding(10.dp), color = IpzColors.TextMuted, fontSize = 14.sp)
                } else {
                    ChannelList(
                        list = list,
                        state = channelState,
                        lastRow = lastChannelRow,
                        playingId = ui.channel?.id,
                        favorites = favorites,
                        leftTarget = toCategories,
                        onFocus = vm::setFocused,
                        onPlay = { vm.tuneFromList(it, selected?.name.orEmpty()) },
                        onToggleFavorite = vm::toggleFavorite,
                        modifier = Modifier.weight(1f).focusRequester(channelColumn),
                    )
                }
            }
            Details(
                list = list,
                isFavorite = list.focused?.id?.let(favorites::contains) == true,
                leftTarget = toChannels,
                onPlay = { list.focused?.let { vm.tuneFromList(it, list.categories.firstOrNull { c -> c.id == list.selectedCategory }?.name.orEmpty()) } },
                onToggleFavorite = { vm.toggleFavorite(list.focused) },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
        // Shown once a channel plays: before that, leaving the list means leaving the app, which is Back's job.
        if (LocalTouchUi.current && ui.channel != null) {
            // No Back key under the thumb: a visible way out, where the key hints sit on a TV.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IpzButton(stringResource(R.string.close), onClick = vm::closeOverlay, height = 36.dp)
            }
        }
        KeyHints(
            stringResource(R.string.key_ok) to stringResource(R.string.hint_watch),
            stringResource(R.string.key_leftright) to stringResource(R.string.hint_columns),
            stringResource(R.string.key_ok_long) to stringResource(R.string.hint_fav),
            stringResource(R.string.key_back) to stringResource(R.string.hint_close),
        )
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, onSearch: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
        singleLine = true,
        textStyle = TextStyle(color = IpzColors.Text, fontSize = 14.sp),
        cursorBrush = SolidColor(IpzColors.Accent),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        decorationBox = { inner ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .background(if (focused) IpzColors.SurfaceHigh else IpzColors.Surface, FieldShape)
                    .then(if (focused) Modifier.border(2.dp, IpzColors.Text, FieldShape) else Modifier)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) Text(stringResource(R.string.search_placeholder), color = IpzColors.TextMuted, fontSize = 13.sp, maxLines = 1)
                inner()
            }
        },
    )
}

@Composable
private fun CategoryList(
    list: ListUi,
    state: LazyListState,
    selectedRow: FocusRequester,
    leftTarget: FocusRequester,
    rightTarget: () -> FocusRequester,
    onFocus: (String) -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier.focusGroup(), state = state, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        itemsIndexed(list.categories, key = { _, c -> c.id }) { _, category ->
            CategoryRow(
                category = category,
                selected = category.id == list.selectedCategory && list.query.isBlank(),
                onFocus = { onFocus(category.id) },
                onOpen = onOpen,
                modifier = (if (category.id == list.selectedCategory) Modifier.focusRequester(selectedRow) else Modifier)
                    .focusProperties { left = leftTarget; right = rightTarget() },
            )
        }
    }
}

@Composable
private fun CategoryRow(category: UiCategory, selected: Boolean, onFocus: () -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    FocusSurface(
        // With a remote the focused category is already selected, so OK enters its list.
        // A tap has no focus to move first: it selects the category, and a second tap would enter it.
        onClick = { if (selected) onOpen() else onFocus() },
        modifier = modifier.fillMaxWidth().height(36.dp).onFocusChanged { if (it.isFocused) onFocus() },
        shape = RowShape,
        container = if (selected) IpzColors.SurfaceHigh else Color.Transparent,
        contentColor = if (selected) IpzColors.Accent else IpzColors.Text,
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (category.id == CAT_FAVORITES) Text("★", color = IpzColors.Accent, fontSize = 13.sp)
            Text(
                categoryLabel(category.id, category.name),
                modifier = Modifier.weight(1f),
                fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(category.count.toString(), color = IpzColors.TextMuted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ChannelList(
    list: ListUi,
    state: LazyListState,
    lastRow: FocusRequester,
    playingId: String?,
    favorites: Set<String>,
    leftTarget: () -> FocusRequester,
    onFocus: (Channel) -> Unit,
    onPlay: (Channel) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The panel opens with the focus on the channel being watched (the view model starts with it as "focused").
    LaunchedEffect(Unit) { runCatching { lastRow.requestFocus() } }
    // Another category or another search starts from the top; opening the panel does not.
    var shown by remember { mutableStateOf(list.selectedCategory to list.query) }
    LaunchedEffect(list.selectedCategory, list.query) {
        val now = list.selectedCategory to list.query
        if (now != shown) {
            shown = now
            state.scrollToItem(0)
        }
    }

    LazyColumn(modifier.focusGroup(), state = state, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        itemsIndexed(list.channels, key = { _, c -> c.id }) { _, channel ->
            ChannelRow(
                channel = channel,
                playing = channel.id == playingId,
                favorite = channel.id in favorites,
                onFocus = { onFocus(channel) },
                onPlay = { onPlay(channel) },
                onToggleFavorite = { onToggleFavorite(channel) },
                modifier = (if (channel.id == list.focused?.id) Modifier.focusRequester(lastRow) else Modifier)
                    .focusProperties { left = leftTarget() },
            )
        }
    }
}

@Composable
private fun ChannelRow(
    channel: Channel,
    playing: Boolean,
    favorite: Boolean,
    onFocus: () -> Unit,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FocusSurface(
        onClick = onPlay,
        onLongClick = onToggleFavorite,
        modifier = modifier.fillMaxWidth().height(44.dp).onFocusChanged { if (it.isFocused) onFocus() },
        shape = RowShape,
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                channel.number.toString(),
                modifier = Modifier.width(46.dp),
                color = if (playing) IpzColors.Accent else IpzColors.TextMuted,
                fontSize = 14.sp, fontWeight = if (playing) FontWeight.Bold else FontWeight.Normal,
                textAlign = TextAlign.End, maxLines = 1,
            )
            LogoTile(channel.logo, channel.name, 32.dp)
            Text(
                channel.name,
                modifier = Modifier.weight(1f),
                fontSize = 15.sp, fontWeight = if (playing) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (favorite) Text("★", color = IpzColors.Accent, fontSize = 14.sp)
        }
    }
}

@Composable
private fun Details(
    list: ListUi,
    isFavorite: Boolean,
    leftTarget: () -> FocusRequester,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val channel = list.focused
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (channel == null) return@Column
        // The logo in large, never a second video stream: most subscriptions allow one connection.
        Column(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color(0xFF0E1620), RoundedCornerShape(10.dp))
                .border(1.dp, IpzColors.Divider, RoundedCornerShape(10.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            LogoTile(channel.logo, channel.name, 72.dp)
            Text("${channel.number} · ${channel.name}", color = IpzColors.TextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        list.focusedNowNext?.now?.let { now ->
            Text(now.title, color = IpzColors.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            ProgramProgress(list.focusedNowNext)
        }
        list.focusedNowNext?.next?.let { next ->
            Text(
                stringResource(R.string.up_next, hourMinute(next.start), next.title),
                color = IpzColors.TextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.weight(1f))
        // Stacked, full width: "Retirer des favoris" does not fit beside another button in this column.
        IpzButton(
            stringResource(R.string.watch), onPlay,
            Modifier.fillMaxWidth().focusProperties { left = leftTarget() }, primary = true, height = 40.dp,
        )
        IpzButton(
            stringResource(if (isFavorite) R.string.fav_remove else R.string.fav_add), onToggleFavorite,
            Modifier.fillMaxWidth().focusProperties { left = leftTarget() }, height = 40.dp,
        )
    }
}
