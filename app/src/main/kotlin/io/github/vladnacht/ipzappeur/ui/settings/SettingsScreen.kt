package io.github.vladnacht.ipzappeur.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import io.github.vladnacht.ipzappeur.R
import io.github.vladnacht.ipzappeur.data.model.Account
import io.github.vladnacht.ipzappeur.data.model.StreamFormat
import io.github.vladnacht.ipzappeur.data.xtream.maskPlaylistUrl
import io.github.vladnacht.ipzappeur.ui.common.FocusSurface
import io.github.vladnacht.ipzappeur.ui.common.IpzButton
import io.github.vladnacht.ipzappeur.ui.common.SegmentButton
import io.github.vladnacht.ipzappeur.ui.common.safeArea
import io.github.vladnacht.ipzappeur.ui.player.ConfirmDialog
import io.github.vladnacht.ipzappeur.ui.theme.IpzColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(vm: SettingsViewModel, onBack: () -> Unit, onEditAccount: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var confirmLogout by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val firstMenu = remember { FocusRequester() }
    val accountFirst = remember { FocusRequester() }
    val playbackFirst = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { firstMenu.requestFocus() } }
    BackHandler(enabled = !confirmLogout, onBack = onBack)

    Box(Modifier.fillMaxSize().background(IpzColors.Background)) {
        Row(Modifier.fillMaxSize().safeArea().padding(horizontal = 48.dp, vertical = 28.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            Column(Modifier.width(210.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.settings), color = IpzColors.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                MenuItem(stringResource(R.string.sec_account), Modifier.focusRequester(firstMenu)) { runCatching { accountFirst.requestFocus() } }
                MenuItem(stringResource(R.string.sec_playback)) { runCatching { playbackFirst.requestFocus() } }
                MenuItem(stringResource(R.string.sec_about)) { scope.launch { scroll.animateScrollTo(scroll.maxValue) } }
                Spacer(Modifier.weight(1f))
                MenuItem(stringResource(R.string.back_to_tv), onClick = onBack)
            }
            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AccountCard(ui, accountFirst, onRefresh = vm::refresh, onEdit = onEditAccount, onLogout = { confirmLogout = true })
                PlaybackCard(ui, playbackFirst, vm)
                AboutCard()
            }
        }
        if (confirmLogout) {
            ConfirmDialog(
                title = stringResource(R.string.logout_confirm),
                safeLabel = stringResource(R.string.cancel),
                actLabel = stringResource(R.string.logout),
                onSafe = { confirmLogout = false },
                onAct = {
                    confirmLogout = false
                    vm.logout()
                },
            )
        }
    }
}

@Composable
private fun MenuItem(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FocusSurface(onClick = onClick, modifier = modifier.fillMaxWidth().height(40.dp)) {
        Text(
            label,
            modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 14.dp),
            fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1,
        )
    }
}

@Composable
private fun Card(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(IpzColors.Surface, RoundedCornerShape(12.dp)).padding(horizontal = 20.dp, vertical = 14.dp)) {
        Text(title, color = IpzColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        content()
    }
}

/** One line of a card: what it is on the left, its value or its control on the right. */
@Composable
private fun SettingRow(label: String, help: String? = null, divider: Boolean = true, trailing: @Composable () -> Unit) {
    if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(IpzColors.Divider))
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, color = IpzColors.Text, fontSize = 14.sp)
            if (help != null) Text(help, color = IpzColors.TextMuted, fontSize = 12.sp)
        }
        trailing()
    }
}

@Composable
private fun Value(text: String) {
    Text(text, color = IpzColors.TextMuted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun AccountCard(ui: SettingsViewModel.Ui, first: FocusRequester, onRefresh: () -> Unit, onEdit: () -> Unit, onLogout: () -> Unit) {
    Card(stringResource(R.string.sec_account)) {
        when (val account = ui.account) {
            is Account.Xtream -> {
                SettingRow(stringResource(R.string.row_server), divider = false) { Value(account.server.substringAfter("://")) }
                SettingRow(stringResource(R.string.row_user)) { Value(account.username) }
                SettingRow(stringResource(R.string.row_sub)) { Value(subscriptionText(account)) }
            }
            is Account.M3u -> SettingRow(stringResource(R.string.row_m3u), divider = false) {
                // Host only: the rest of a playlist link carries the user name and the password.
                Value(maskPlaylistUrl(account.url).orEmpty())
            }
            null -> Unit
        }
        val count = pluralStringResource(R.plurals.channels_count, ui.channelCount, ui.channelCount)
        val updated = when {
            ui.refreshFailed -> stringResource(R.string.refresh_failed)
            ui.savedAt == null -> stringResource(R.string.channels_never, count)
            else -> stringResource(R.string.channels_updated, count, agoText(ui.savedAt))
        }
        SettingRow(stringResource(R.string.row_channels), help = updated) {
            IpzButton(
                stringResource(if (ui.refreshing) R.string.refreshing else R.string.refresh), onRefresh,
                Modifier.focusRequester(first), height = 36.dp,
            )
        }
        SettingRow(stringResource(R.string.row_edit_account), help = stringResource(R.string.edit_account_help)) {
            IpzButton(stringResource(R.string.edit), onEdit, height = 36.dp)
        }
        SettingRow(stringResource(R.string.row_provider)) {
            IpzButton(stringResource(R.string.logout), onLogout, outline = IpzColors.Alert, textColor = IpzColors.Alert, height = 36.dp)
        }
    }
}

@Composable
private fun PlaybackCard(ui: SettingsViewModel.Ui, first: FocusRequester, vm: SettingsViewModel) {
    Card(stringResource(R.string.sec_playback)) {
        var divider = false
        // An M3U playlist gives one fixed address per channel: there is no format to choose.
        if (ui.account is Account.Xtream) {
            SettingRow(stringResource(R.string.row_format), help = stringResource(R.string.format_help), divider = false) {
                Row(
                    Modifier.background(IpzColors.Background, RoundedCornerShape(10.dp)).padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    SegmentButton(stringResource(R.string.format_auto), ui.format == StreamFormat.AUTO, { vm.setFormat(StreamFormat.AUTO) }, Modifier.focusRequester(first))
                    SegmentButton(stringResource(R.string.format_hls), ui.format == StreamFormat.HLS, { vm.setFormat(StreamFormat.HLS) })
                    SegmentButton(stringResource(R.string.format_ts), ui.format == StreamFormat.TS, { vm.setFormat(StreamFormat.TS) })
                }
            }
            divider = true
        }
        SettingRow(stringResource(R.string.row_reconnect), help = stringResource(R.string.reconnect_help), divider = divider) {
            Toggle(ui.autoReconnect, { vm.setAutoReconnect(!ui.autoReconnect) }, if (divider) Modifier else Modifier.focusRequester(first))
        }
        SettingRow(stringResource(R.string.row_resume)) {
            Toggle(ui.resumeLast, { vm.setResumeLast(!ui.resumeLast) })
        }
    }
}

@Composable
private fun AboutCard() {
    val context = LocalContext.current
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }
    Card(stringResource(R.string.sec_about)) {
        SettingRow(stringResource(R.string.row_version), divider = false) { Value(version) }
        SettingRow(stringResource(R.string.row_download)) { Value(stringResource(R.string.download_url)) }
    }
}

/** An on/off switch that says its state in words too, so it does not rely on colour alone. */
@Composable
private fun Toggle(checked: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    FocusSurface(onClick = onToggle, modifier = modifier.height(36.dp), shape = RoundedCornerShape(18.dp)) {
        Row(
            Modifier.align(Alignment.Center).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(if (checked) R.string.on else R.string.off), color = IpzColors.TextSoft, fontSize = 13.sp)
            Box(
                Modifier.width(38.dp).height(21.dp).background(if (checked) IpzColors.Accent else IpzColors.Outline, RoundedCornerShape(11.dp)).padding(3.dp),
                contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Box(Modifier.size(15.dp).background(if (checked) IpzColors.Background else IpzColors.TextSoft, CircleShape))
            }
        }
    }
}

@Composable
private fun subscriptionText(account: Account.Xtream): String = when {
    !account.status.equals("Active", ignoreCase = true) -> stringResource(R.string.sub_inactive)
    account.expiresAt == null -> stringResource(R.string.sub_no_expiry)
    else -> stringResource(
        R.string.sub_active_until,
        SimpleDateFormat("d MMMM yyyy", Locale.FRENCH).format(Date(account.expiresAt * 1000)),
    )
}

@Composable
private fun agoText(savedAt: Long): String {
    val minutes = ((System.currentTimeMillis() - savedAt) / 60_000).coerceAtLeast(0).toInt()
    return when {
        minutes < 60 -> stringResource(R.string.ago_min, minutes)
        minutes < 24 * 60 -> stringResource(R.string.ago_hours, minutes / 60)
        else -> stringResource(R.string.ago_days, minutes / (24 * 60))
    }
}
