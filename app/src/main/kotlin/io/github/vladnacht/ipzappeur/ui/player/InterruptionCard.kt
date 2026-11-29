package io.github.vladnacht.ipzappeur.ui.player

import androidx.compose.runtime.Composable
import androidx.tv.material3.Text
import io.github.vladnacht.ipzappeur.player.PlaybackState
import io.github.vladnacht.ipzappeur.ui.theme.IpzColors

// Placeholder until Task 11.
@Composable
fun InterruptionCard(state: PlaybackState, onRetry: () -> Unit, onChangeChannel: () -> Unit) {
    Text("Flux interrompu", color = IpzColors.Text)
}
