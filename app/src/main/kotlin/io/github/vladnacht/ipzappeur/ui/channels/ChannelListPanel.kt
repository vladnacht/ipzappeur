package io.github.vladnacht.ipzappeur.ui.channels

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.vladnacht.ipzappeur.data.model.CAT_ALL
import io.github.vladnacht.ipzappeur.ui.common.IpzButton
import io.github.vladnacht.ipzappeur.ui.player.PlayerViewModel
import io.github.vladnacht.ipzappeur.ui.player.Scrim

// Placeholder until Task 10: one button that plays the first channel.
@Composable
fun ChannelListPanel(vm: PlayerViewModel, onSettings: () -> Unit) {
    BackHandler(onBack = vm::closeOverlay)
    Box(Modifier.fillMaxSize().background(Scrim), contentAlignment = Alignment.Center) {
        IpzButton("Lire la première chaîne", onClick = vm::playFirstForNow)
    }
}
