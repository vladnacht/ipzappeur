package io.github.vladnacht.ipzappeur.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.material3.Text
import io.github.vladnacht.ipzappeur.AppGraph
import io.github.vladnacht.ipzappeur.ui.login.LoginScreen
import io.github.vladnacht.ipzappeur.ui.login.LoginViewModel
import io.github.vladnacht.ipzappeur.ui.theme.IpzColors

@Composable
fun AppNav(graph: AppGraph, app: AppViewModel) {
    val screen by app.screen.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(IpzColors.Background), contentAlignment = Alignment.Center) {
        when (screen) {
            Screen.Loading -> Unit
            Screen.Login -> LoginScreen(viewModel { LoginViewModel(graph) }, onDone = { app.go(Screen.Player) })
            Screen.Player -> Text("Lecture", color = IpzColors.Text)
            Screen.Settings -> Text("Paramètres", color = IpzColors.Text)
        }
    }
}
