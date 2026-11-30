package io.github.vladnacht.ipzappeur.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import io.github.vladnacht.ipzappeur.R
import io.github.vladnacht.ipzappeur.ui.common.IpzButton
import io.github.vladnacht.ipzappeur.ui.theme.IpzColors

val Scrim = Color(0xD90B0F14)

/** A yes/no question over the screen. Back always gives the safe answer; [focusAct] puts the focus on the other one. */
@Composable
fun ConfirmDialog(
    title: String,
    safeLabel: String,
    actLabel: String,
    onSafe: () -> Unit,
    onAct: () -> Unit,
    focusAct: Boolean = false,
) {
    val safe = remember { FocusRequester() }
    val act = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { (if (focusAct) act else safe).requestFocus() } }
    BackHandler(onBack = onSafe)
    // The scrim takes every touch that misses the card, so nothing underneath can be pressed through it.
    Box(Modifier.fillMaxSize().background(Scrim).pointerInput(Unit) {}, contentAlignment = Alignment.Center) {
        Column(
            Modifier.width(420.dp).background(IpzColors.Surface, RoundedCornerShape(14.dp)).padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(title, color = IpzColors.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IpzButton(safeLabel, onSafe, Modifier.weight(1f).focusRequester(safe), primary = !focusAct)
                IpzButton(actLabel, onAct, Modifier.weight(1f).focusRequester(act), primary = focusAct)
            }
        }
    }
}

/** Back on the bare video asks before leaving, so one stray press never closes the app. */
@Composable
fun ExitConfirm(onExit: () -> Unit, onStay: () -> Unit) {
    ConfirmDialog(
        title = stringResource(R.string.exit_title),
        safeLabel = stringResource(R.string.exit_no),
        actLabel = stringResource(R.string.exit_yes),
        onSafe = onStay,
        onAct = onExit,
        // Back then OK leaves, as designed: two deliberate presses. Back again stays.
        focusAct = true,
    )
}

/** Digits typed on the remote, top right, until the channel changes. */
@Composable
fun NumberOverlay(digits: String, modifier: Modifier = Modifier) {
    Text(
        digits,
        modifier = modifier.padding(28.dp).background(Color(0xF00B0F14), RoundedCornerShape(10.dp)).padding(horizontal = 18.dp, vertical = 6.dp),
        color = IpzColors.Accent, fontSize = 40.sp, fontWeight = FontWeight.Bold,
    )
}

@Composable
fun ToastPill(message: ToastMessage, modifier: Modifier = Modifier) {
    val text = if (message.number != null) stringResource(message.text, message.number) else stringResource(message.text)
    Text(
        text,
        modifier = modifier.padding(bottom = 36.dp).background(IpzColors.SurfaceHigh, RoundedCornerShape(20.dp)).padding(horizontal = 18.dp, vertical = 8.dp),
        color = IpzColors.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
    )
}
