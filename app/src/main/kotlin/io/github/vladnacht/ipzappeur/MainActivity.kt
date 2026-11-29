package io.github.vladnacht.ipzappeur

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.vladnacht.ipzappeur.ui.AppNav
import io.github.vladnacht.ipzappeur.ui.AppViewModel
import io.github.vladnacht.ipzappeur.ui.theme.IpzTheme

class MainActivity : ComponentActivity() {
    private val graph: AppGraph get() = (application as App).graph

    private val appVm: AppViewModel by viewModels { viewModelFactory { initializer { AppViewModel(graph) } } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            IpzTheme {
                AppNav(graph, appVm)
            }
        }
    }
}
