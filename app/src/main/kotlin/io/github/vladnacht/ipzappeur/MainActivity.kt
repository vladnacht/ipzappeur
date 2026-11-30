package io.github.vladnacht.ipzappeur

import android.content.pm.PackageManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.ViewConfiguration
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.vladnacht.ipzappeur.ui.AppNav
import io.github.vladnacht.ipzappeur.ui.AppViewModel
import io.github.vladnacht.ipzappeur.ui.Screen
import io.github.vladnacht.ipzappeur.ui.common.LocalTouchUi
import io.github.vladnacht.ipzappeur.ui.player.PlayerViewModel
import io.github.vladnacht.ipzappeur.ui.theme.IpzTheme

class MainActivity : ComponentActivity() {
    private val graph: AppGraph get() = (application as App).graph

    private val appVm: AppViewModel by viewModels { viewModelFactory { initializer { AppViewModel(graph) } } }
    private val playerVm: PlayerViewModel by viewModels { viewModelFactory { initializer { PlayerViewModel(graph) } } }

    // A key is only acted on when its press started on the bare video, so the release of a
    // key that just closed a panel never leaks into the player.
    private var centerDown = false
    private var centerLongHandled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideSystemBars()
        setContent {
            CompositionLocalProvider(LocalTouchUi provides touchUi) {
                IpzTheme {
                    AppNav(graph, appVm, player = { playerVm }, onExit = ::finish)
                }
            }
        }
    }

    // A phone or tablet: touchscreen, and not a TV.
    private val touchUi: Boolean by lazy {
        packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) &&
            !packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    }

    /** On a phone the app runs full screen, like any video player; a swipe from the edge brings the bars back. */
    private fun hideSystemBars() {
        if (!touchUi) return
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    // Leaving the app (Home, another input, the exit dialog) closes the stream; coming back reopens it.
    // The player itself is never released: it belongs to the process and is reused if the activity returns.
    override fun onStop() {
        super.onStop()
        playerVm.onAppStop()
    }

    override fun onStart() {
        super.onStart()
        playerVm.onAppStart()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val onBareVideo = appVm.screen.value == Screen.Player && playerVm.wantsRawKeys()
        if (!onBareVideo) {
            centerDown = false
            val zapFromCard = appVm.screen.value == Screen.Player &&
                event.action == KeyEvent.ACTION_DOWN && playerVm.handleKeyOnCard(event.keyCode, repeat = event.repeatCount > 0)
            return zapFromCard || super.dispatchKeyEvent(event)
        }
        val down = event.action == KeyEvent.ACTION_DOWN
        return when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                if (down) {
                    if (event.repeatCount == 0) {
                        centerDown = true
                        centerLongHandled = false
                    } else if (centerDown && !centerLongHandled && isLongPress(event)) {
                        centerLongHandled = true
                        playerVm.handleKey(KeyEvent.KEYCODE_DPAD_CENTER, longPress = true)
                    }
                } else {
                    // Some remotes send no repeats while a key is held: the hold is then measured at release.
                    if (centerDown && !centerLongHandled) playerVm.handleKey(KeyEvent.KEYCODE_DPAD_CENTER, longPress = isLongPress(event))
                    centerDown = false
                }
                true
            }
            else -> if (down) {
                playerVm.handleKey(event.keyCode, longPress = false, repeat = event.repeatCount > 0) || super.dispatchKeyEvent(event)
            } else {
                super.dispatchKeyEvent(event)
            }
        }
    }

    private fun isLongPress(event: KeyEvent): Boolean =
        event.isLongPress || event.eventTime - event.downTime >= ViewConfiguration.getLongPressTimeout()
}
