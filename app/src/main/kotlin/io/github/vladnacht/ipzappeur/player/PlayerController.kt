package io.github.vladnacht.ipzappeur.player

import android.content.Context
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import io.github.vladnacht.ipzappeur.data.model.Account
import io.github.vladnacht.ipzappeur.data.model.Channel
import io.github.vladnacht.ipzappeur.data.model.StreamFormat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface PlaybackState {
    data object Idle : PlaybackState
    data class Playing(val channel: Channel) : PlaybackState

    /** [nextInSec] is 0 while an attempt is running or while waiting for the network to come back. */
    data class Reconnecting(
        val channel: Channel,
        val attempt: Int,
        val maxAttempts: Int,
        val nextInSec: Int,
        val waitingForNetwork: Boolean = false,
    ) : PlaybackState

    data class Failed(val channel: Channel) : PlaybackState
}

/**
 * The one ExoPlayer of the app. It is created once and reused for every channel: providers
 * usually allow a single connection, so the previous stream is always stopped before the next opens.
 * Must be used from the main thread.
 */
@OptIn(UnstableApi::class)
class PlayerController(
    context: Context,
    private val policy: ReconnectPolicy,
    private val connectivity: ConnectivityWatcher,
    private val scope: CoroutineScope,
) {
    val player: ExoPlayer = ExoPlayer.Builder(context)
        .setLoadControl(
            // Small buffers: the app must stay light on a 1 GB box, and live TV has nothing to rewind to.
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(MIN_BUFFER_MS, MAX_BUFFER_MS, 1_500, 3_000)
                // A 20 Mbps channel would otherwise hold 75 MB for its 30 seconds: cap by size, size wins.
                .setTargetBufferBytes(MAX_BUFFER_BYTES)
                .setPrioritizeTimeOverSizeThresholds(false)
                .setBackBuffer(0, false)
                .build(),
        )
        .setMediaSourceFactory(
            DefaultMediaSourceFactory(
                DefaultDataSource.Factory(
                    context,
                    // Providers redirect streams to other hosts, sometimes across http and https.
                    DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true),
                ),
            ),
        )
        .build()
        .apply { setAudioAttributes(AudioAttributes.DEFAULT, true) }

    private val _state = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
    val state: StateFlow<PlaybackState> = _state

    private val _restored = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val restored: SharedFlow<Unit> = _restored

    private val _firstFrameMs = MutableSharedFlow<Long>(extraBufferCapacity = 16)
    val firstFrameMs: SharedFlow<Long> = _firstFrameMs

    @Volatile
    var autoReconnect: Boolean = true

    private var account: Account? = null
    private var channel: Channel? = null
    private var session: PlaybackSession? = null
    private var reconnectJob: Job? = null
    private var stallJob: Job? = null
    private var startedAt = 0L
    private var awaitingFirstFrame = false

    init {
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_READY -> onReady()
                    Player.STATE_BUFFERING -> watchForStall()
                    // A live stream never ends: the provider closed the connection.
                    Player.STATE_ENDED -> onInterrupted()
                    else -> Unit
                }
            }

            override fun onPlayerError(error: PlaybackException) = onInterrupted()

            override fun onRenderedFirstFrame() {
                if (awaitingFirstFrame) {
                    awaitingFirstFrame = false
                    _firstFrameMs.tryEmit(SystemClock.elapsedRealtime() - startedAt)
                }
            }
        })
    }

    fun play(account: Account, channel: Channel, format: StreamFormat) {
        cancelJobs()
        this.account = account
        this.channel = channel
        session = PlaybackSession(StreamUrlResolver.extsToTry(account, format), policy) { autoReconnect }
        _state.value = PlaybackState.Playing(channel)
        open()
    }

    fun retryNow() {
        val channel = channel ?: return
        val session = session ?: return
        cancelJobs()
        session.retryNow()
        _state.value = PlaybackState.Reconnecting(channel, 1, session.maxAttempts, 0)
        open()
    }

    fun stop() {
        cancelJobs()
        channel = null
        session = null
        player.stop()
        player.clearMediaItems()
        _state.value = PlaybackState.Idle
    }

    private fun open() {
        val account = account ?: return
        val channel = channel ?: return
        val session = session ?: return
        val url = StreamUrlResolver.url(account, channel, session.ext)
        val item = MediaItem.Builder().setUri(url)
            .apply { if (".m3u8" in url) setMimeType(MimeTypes.APPLICATION_M3U8) }
            .build()
        player.stop()
        startedAt = SystemClock.elapsedRealtime()
        awaitingFirstFrame = true
        player.setMediaItem(item)
        player.prepare()
        player.playWhenReady = true
    }

    private fun onReady() {
        stallJob?.cancel()
        val channel = channel ?: return
        session?.onPlaying()
        val wasBroken = _state.value !is PlaybackState.Playing
        _state.value = PlaybackState.Playing(channel)
        if (wasBroken) _restored.tryEmit(Unit)
    }

    /** No picture for [STALL_MS] counts as an interruption even when the player reports no error. */
    private fun watchForStall() {
        stallJob?.cancel()
        stallJob = scope.launch {
            delay(STALL_MS)
            onInterrupted()
        }
    }

    private fun onInterrupted() {
        val channel = channel ?: return
        val session = session ?: return
        if (reconnectJob?.isActive == true) return
        stallJob?.cancel()

        if (autoReconnect && !connectivity.online.value) {
            // No network at all: wait for it, then retry at once without using up an attempt.
            player.stop()
            _state.value = PlaybackState.Reconnecting(
                channel, session.attempt.coerceAtLeast(1), session.maxAttempts, 0, waitingForNetwork = true,
            )
            reconnectJob = scope.launch {
                connectivity.awaitOnline()
                reconnectJob = null
                _state.value = PlaybackState.Reconnecting(channel, session.attempt.coerceAtLeast(1), session.maxAttempts, 0)
                open()
            }
            return
        }

        when (val step = session.onInterrupted()) {
            PlaybackSession.Step.SwitchFormat -> open()
            PlaybackSession.Step.GiveUp -> {
                player.stop()
                _state.value = PlaybackState.Failed(channel)
            }
            is PlaybackSession.Step.RetryAfter -> {
                player.stop()
                reconnectJob = scope.launch {
                    for (seconds in ((step.delayMs + 999) / 1000).toInt() downTo 1) {
                        _state.value = PlaybackState.Reconnecting(channel, step.attempt, session.maxAttempts, seconds)
                        delay(1_000)
                    }
                    reconnectJob = null
                    _state.value = PlaybackState.Reconnecting(channel, step.attempt, session.maxAttempts, 0)
                    open()
                }
            }
        }
    }

    private fun cancelJobs() {
        reconnectJob?.cancel()
        reconnectJob = null
        stallJob?.cancel()
        stallJob = null
    }

    private companion object {
        const val MIN_BUFFER_MS = 5_000
        const val MAX_BUFFER_MS = 30_000
        const val MAX_BUFFER_BYTES = 32 * 1024 * 1024
        const val STALL_MS = 10_000L
    }
}
