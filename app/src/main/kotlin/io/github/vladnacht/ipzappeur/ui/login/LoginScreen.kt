package io.github.vladnacht.ipzappeur.ui.login

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import io.github.vladnacht.ipzappeur.R
import io.github.vladnacht.ipzappeur.ui.common.IpzButton
import io.github.vladnacht.ipzappeur.ui.common.IpzTextField
import io.github.vladnacht.ipzappeur.ui.common.KeyHints
import io.github.vladnacht.ipzappeur.ui.common.LocalTouchUi
import io.github.vladnacht.ipzappeur.ui.common.SegmentButton
import io.github.vladnacht.ipzappeur.ui.common.clockText
import io.github.vladnacht.ipzappeur.ui.common.safeArea
import io.github.vladnacht.ipzappeur.ui.login.LoginViewModel.Tab
import io.github.vladnacht.ipzappeur.ui.theme.IpzColors

@Composable
/** [onCancel] is set when an existing account is being edited from the settings: Back and Annuler return there. */
fun LoginScreen(vm: LoginViewModel, onDone: () -> Unit, onCancel: (() -> Unit)? = null) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val firstField = remember { FocusRequester() }
    // With a remote the first field is ready to type in. On a phone that would pop the keyboard
    // over the form before the user has read it: there, a field is focused when touched.
    val touch = LocalTouchUi.current
    LaunchedEffect(ui.tab) { if (!touch) runCatching { firstField.requestFocus() } }
    BackHandler(enabled = onCancel != null) { onCancel?.invoke() }

    Column(
        Modifier.fillMaxSize().background(IpzColors.Background).safeArea().padding(horizontal = 48.dp, vertical = 24.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.app_name), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = IpzColors.Text)
            Text(clockText(), fontSize = 13.sp, color = IpzColors.TextMuted)
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            // Scrolls when the screen is lower than the form (a phone in landscape); centred when it fits.
            Column(
                Modifier.width(480.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
            ) {
                Text(stringResource(R.string.login_title), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = IpzColors.Text)
                Text(stringResource(R.string.login_subtitle), fontSize = 13.sp, color = IpzColors.TextMuted)
                Row(
                    Modifier.background(IpzColors.Surface, RoundedCornerShape(10.dp)).padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SegmentButton(stringResource(R.string.tab_xtream), ui.tab == Tab.XTREAM, { vm.update { it.copy(tab = Tab.XTREAM, error = null) } })
                    SegmentButton(stringResource(R.string.tab_m3u), ui.tab == Tab.M3U, { vm.update { it.copy(tab = Tab.M3U, error = null) } })
                }
                if (ui.tab == Tab.XTREAM) {
                    IpzTextField(
                        value = ui.server,
                        onValueChange = { v -> vm.update { it.copy(server = v) } },
                        label = stringResource(R.string.field_server),
                        fieldModifier = Modifier.focusRequester(firstField),
                        placeholder = stringResource(R.string.field_server_hint),
                        keyboardType = KeyboardType.Uri,
                    )
                    IpzTextField(
                        value = ui.user,
                        onValueChange = { v -> vm.update { it.copy(user = v) } },
                        label = stringResource(R.string.field_user),
                        placeholder = stringResource(R.string.field_user_hint),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                        IpzTextField(
                            value = ui.pass,
                            onValueChange = { v -> vm.update { it.copy(pass = v) } },
                            label = stringResource(R.string.field_pass),
                            modifier = Modifier.weight(1f),
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                            password = !ui.showPass,
                            onDone = { vm.connect(onDone) },
                        )
                        IpzButton(
                            stringResource(if (ui.showPass) R.string.hide else R.string.show),
                            onClick = { vm.update { it.copy(showPass = !it.showPass) } },
                        )
                    }
                } else {
                    IpzTextField(
                        value = ui.m3uUrl,
                        onValueChange = { v -> vm.update { it.copy(m3uUrl = v) } },
                        label = stringResource(R.string.field_m3u),
                        fieldModifier = Modifier.focusRequester(firstField),
                        placeholder = stringResource(R.string.field_m3u_hint),
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done,
                        onDone = { vm.connect(onDone) },
                    )
                }
                ui.error?.let { error ->
                    val message = if (error.code != null) stringResource(error.text, error.code) else stringResource(error.text)
                    Text(message, fontSize = 14.sp, color = IpzColors.Alert)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onCancel != null) IpzButton(stringResource(R.string.cancel), onCancel, Modifier.weight(1f))
                    IpzButton(
                        stringResource(if (ui.busy) R.string.connecting else R.string.connect),
                        onClick = { vm.connect(onDone) },
                        modifier = Modifier.weight(1f),
                        primary = true,
                    )
                }
            }
        }
        KeyHints(
            stringResource(R.string.key_updown) to stringResource(R.string.hint_move),
            stringResource(R.string.key_ok) to stringResource(R.string.hint_ok),
            stringResource(R.string.key_back) to stringResource(if (onCancel != null) R.string.cancel else R.string.hint_back),
        )
    }
}
