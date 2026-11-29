package io.github.vladnacht.ipzappeur.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.vladnacht.ipzappeur.AppGraph
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Loading : Screen
    data object Login : Screen
    data object Player : Screen
    data object Settings : Screen
}

class AppViewModel(graph: AppGraph) : ViewModel() {
    private val _screen = MutableStateFlow<Screen>(Screen.Loading)
    val screen: StateFlow<Screen> = _screen

    init {
        viewModelScope.launch {
            _screen.value = if (graph.prefs.account.first() == null) Screen.Login else Screen.Player
        }
    }

    fun go(screen: Screen) {
        _screen.value = screen
    }
}
