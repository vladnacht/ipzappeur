package io.github.vladnacht.ipzappeur.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import io.github.vladnacht.ipzappeur.R
import io.github.vladnacht.ipzappeur.data.model.Channel
import io.github.vladnacht.ipzappeur.player.PlaybackState
import io.github.vladnacht.ipzappeur.ui.common.IpzButton
import io.github.vladnacht.ipzappeur.ui.theme.IpzColors

/**
 * Shown over the frozen last picture when the stream breaks. The channel is never left:
 * the app retries by itself, then offers to retry or to pick another channel.
 */
@Composable
fun InterruptionCard(state: PlaybackState, onRetry: () -> Unit, onChangeChannel: () -> Unit, onSettings: () -> Unit) {
    val reconnecting = state as? PlaybackState.Reconnecting
    val channel: Channel = when (state) {
        is PlaybackState.Reconnecting -> state.channel
        is PlaybackState.Failed -> state.channel
        else -> return
    }
    val retry = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { retry.requestFocus() } }

    Box(Modifier.fillMaxSize().background(Scrim), contentAlignment = Alignment.Center) {
        Column(
            Modifier.width(720.dp).background(IpzColors.Surface, RoundedCornerShape(14.dp)).padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(channel.number.toString(), color = IpzColors.Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(channel.name, color = IpzColors.TextMuted, fontSize = 13.sp, maxLines = 1)
            }
            Text(stringResource(R.string.cut_title), color = IpzColors.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            val body = when {
                reconnecting == null -> R.string.cut_body_failed
                reconnecting.waitingForNetwork -> R.string.cut_body_offline
                else -> R.string.cut_body_auto
            }
            Text(stringResource(body), color = IpzColors.TextSoft, fontSize = 14.sp)
            if (reconnecting != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        repeat(reconnecting.maxAttempts) { i ->
                            Box(Modifier.size(9.dp).background(if (i < reconnecting.attempt) IpzColors.Accent else IpzColors.Divider, CircleShape))
                        }
                    }
                    val progress = when {
                        reconnecting.waitingForNetwork -> stringResource(R.string.cut_waiting_network)
                        reconnecting.nextInSec > 0 -> stringResource(R.string.cut_attempt, reconnecting.attempt, reconnecting.maxAttempts, reconnecting.nextInSec)
                        else -> stringResource(R.string.cut_attempt_now, reconnecting.attempt, reconnecting.maxAttempts)
                    }
                    Text(progress, color = IpzColors.TextMuted, fontSize = 13.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IpzButton(stringResource(R.string.cut_retry), onRetry, Modifier.weight(1f).focusRequester(retry), primary = true)
                IpzButton(stringResource(R.string.cut_change), onChangeChannel, Modifier.weight(1f))
                // An expired subscription or a moved server breaks every channel: the fix is in the settings.
                IpzButton(stringResource(R.string.settings), onSettings, Modifier.weight(1f))
            }
            Text(stringResource(R.string.cut_footnote), color = IpzColors.TextMuted, fontSize = 12.sp)
        }
    }
}
