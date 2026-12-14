package io.github.vladnacht.ipzappeur.ui.player

import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.tv.material3.Text
import io.github.vladnacht.ipzappeur.R
import io.github.vladnacht.ipzappeur.player.PlaybackState
import io.github.vladnacht.ipzappeur.player.PlayerController
import io.github.vladnacht.ipzappeur.player.swipeToZap
import io.github.vladnacht.ipzappeur.ui.channels.ChannelListPanel
import io.github.vladnacht.ipzappeur.ui.theme.IpzColors

// Swipes starting this close to the top or bottom edge are left to the system (they reveal its bars).
private val SYSTEM_EDGE = 48.dp

/** The video fills the screen; at most one panel sits on top of it. */
@Composable
fun PlayerScreen(vm: PlayerViewModel, controller: PlayerController, onSettings: () -> Unit, onExit: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var video by remember { mutableStateOf(controller.player.videoSize) }
    // The channel whose picture is on the surface. Until the new channel renders its first frame
    // the surface is covered, so a radio channel never shows the previous channel's frozen image.
    val channelId by rememberUpdatedState(ui.channel?.id)
    var pictureOf by remember { mutableStateOf<String?>(null) }
    val hasPicture = pictureOf != null && pictureOf == ui.channel?.id
    DisposableEffect(controller) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                video = videoSize
            }

            override fun onRenderedFirstFrame() {
                pictureOf = channelId
            }
        }
        controller.player.addListener(listener)
        onDispose { controller.player.removeListener(listener) }
    }

    // The TV must not go to sleep while a channel plays or reconnects; anywhere else it may.
    val view = LocalView.current
    val watching = ui.playback is PlaybackState.Playing || ui.playback is PlaybackState.Reconnecting
    DisposableEffect(watching) {
        view.keepScreenOn = watching
        onDispose { view.keepScreenOn = false }
    }

    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        // A plain SurfaceView: the cheapest way to show video, and the last frame stays on it when the stream breaks.
        val ratio = if (video.width > 0 && video.height > 0) video.width * video.pixelWidthHeightRatio / video.height else 16f / 9f
        AndroidView(
            factory = { context ->
                SurfaceView(context).apply {
                    isFocusable = false
                    controller.player.setVideoSurfaceView(this)
                }
            },
            modifier = Modifier.aspectRatio(ratio),
            onRelease = { controller.player.clearVideoSurfaceView(it) },
        )

        if (!hasPicture) Box(Modifier.fillMaxSize().background(Color.Black))

        // Touch on the video itself, under every panel: a tap for the info bar, a long vertical
        // swipe to change channel. Buttons drawn above take their own taps first.
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures(onTap = { vm.onVideoTap() }) }
                .pointerInput(Unit) {
                    var total = 0f
                    var startY = 0f
                    val edge = SYSTEM_EDGE.toPx()
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            total = 0f
                            startY = offset.y
                        },
                        onDragCancel = { total = 0f },
                        onDragEnd = { vm.onVideoSwipe(swipeToZap(total, size.height, startY, edge)) },
                    ) { _, dragAmount -> total += dragAmount }
                },
        )

        if (ui.loading) Text(stringResource(R.string.loading_channels), color = IpzColors.TextMuted, fontSize = 15.sp)

        BackHandler(enabled = !ui.loading && ui.overlay == Overlay.None && !ui.broken, onBack = vm::onBack)

        if (ui.overlay == Overlay.None && !ui.broken) {
            if (ui.infoBar) {
                InfoBar(
                    ui, if (hasPicture) video.height else 0, Modifier.align(Alignment.BottomCenter),
                    onChannels = vm::openList,
                    onFavorite = {
                        vm.toggleFavorite()
                        vm.showInfoBar()
                    },
                    onSettings = onSettings,
                )
            }
            ui.pendingDigits?.let { NumberOverlay(it, Modifier.align(Alignment.TopEnd)) }
        }

        when (ui.overlay) {
            Overlay.ChannelList -> ChannelListPanel(vm, onSettings)
            Overlay.ExitConfirm -> ExitConfirm(onExit = onExit, onStay = vm::stay)
            Overlay.None -> if (ui.broken) {
                BackHandler(onBack = vm::askExit)
                InterruptionCard(ui.playback, onRetry = vm::retryNow, onChangeChannel = vm::openList, onSettings = onSettings)
            }
        }

        ui.toast?.let { ToastPill(it, Modifier.align(Alignment.BottomCenter)) }
    }
}
