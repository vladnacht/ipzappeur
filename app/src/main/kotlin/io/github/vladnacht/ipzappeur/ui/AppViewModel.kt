package io.github.vladnacht.ipzappeur.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.vladnacht.ipzappeur.AppGraph
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Loading : Screen
    data object Login : Screen
    data object Player : Screen
    data object Settings : Screen
    data object EditAccount : Screen
}

class AppViewModel(graph: AppGraph) : ViewModel() {
    private val _screen = MutableStateFlow<Screen>(Screen.Loading)
    val screen: StateFlow<Screen> = _screen

    init {
        // The account decides: none means the login screen, and logging out comes straight back to it.
        viewModelScope.launch {
            graph.prefs.account.collect { account ->
                _screen.value = when {
                    account == null -> Screen.Login
                    _screen.value == Screen.Loading || _screen.value == Screen.Login -> Screen.Player
                    else -> _screen.value
                }
            }
        }
    }

    fun go(screen: Screen) {
        _screen.value = screen
    }
}
