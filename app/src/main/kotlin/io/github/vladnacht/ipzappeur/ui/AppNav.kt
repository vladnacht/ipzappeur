package io.github.vladnacht.ipzappeur.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.vladnacht.ipzappeur.AppGraph
import io.github.vladnacht.ipzappeur.ui.login.LoginScreen
import io.github.vladnacht.ipzappeur.ui.login.LoginViewModel
import io.github.vladnacht.ipzappeur.ui.player.PlayerScreen
import io.github.vladnacht.ipzappeur.ui.player.PlayerViewModel
import io.github.vladnacht.ipzappeur.ui.settings.SettingsScreen
import io.github.vladnacht.ipzappeur.ui.settings.SettingsViewModel
import io.github.vladnacht.ipzappeur.ui.theme.IpzColors

@Composable
fun AppNav(graph: AppGraph, app: AppViewModel, player: () -> PlayerViewModel, onExit: () -> Unit) {
    val screen by app.screen.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(IpzColors.Background), contentAlignment = Alignment.Center) {
        when (screen) {
            Screen.Loading -> Unit
            Screen.Login -> LoginScreen(viewModel { LoginViewModel(graph) }, onDone = { app.go(Screen.Player) })
            Screen.Player -> PlayerScreen(
                player(), graph.player,
                onSettings = {
                    player().enterSettings()
                    app.go(Screen.Settings)
                },
                onExit = onExit,
            )
            Screen.Settings -> SettingsScreen(
                viewModel { SettingsViewModel(graph) },
                onBack = {
                    app.go(Screen.Player)
                    player().leaveSettings()
                },
                onEditAccount = { app.go(Screen.EditAccount) },
            )
            Screen.EditAccount -> {
                val vm = viewModel { LoginViewModel(graph) }
                LaunchedEffect(Unit) { vm.fillFromSavedAccount() }
                LoginScreen(
                    vm,
                    // A changed account restarts playback by itself; an unchanged one needs the stream reopened.
                    onDone = {
                        app.go(Screen.Player)
                        player().leaveSettings()
                    },
                    onCancel = {
                        vm.update { LoginViewModel.Ui() } // the password must not linger in the form
                        app.go(Screen.Settings)
                    },
                )
            }
        }
    }
}
