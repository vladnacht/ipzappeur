package io.github.vladnacht.ipzappeur.player

import io.github.vladnacht.ipzappeur.player.PlaybackSession.Step
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackSessionTest {
    private var auto = true
    private fun session(vararg exts: String) = PlaybackSession(exts.toList(), ReconnectPolicy()) { auto }

    @Test
    fun startsOnTheFirstFormat() = assertEquals("ts", session("ts", "m3u8").ext)

    @Test
    fun aFormatThatNeverPlayedFallsBackWithoutCountingAnAttempt() {
        val s = session("ts", "m3u8")
        assertEquals(Step.SwitchFormat, s.onInterrupted())
        assertEquals("m3u8", s.ext)
        assertEquals(0, s.attempt)
    }

    @Test
    fun whenNoFormatEverPlayedRetriesAlternateFormatsThenGiveUp() {
        val s = session("ts", "m3u8")
        s.onInterrupted() // falls back to m3u8
        assertEquals(Step.RetryAfter(1, 1_000), s.onInterrupted())
        assertEquals("ts", s.ext)
        assertEquals(Step.RetryAfter(2, 2_000), s.onInterrupted())
        assertEquals("m3u8", s.ext)
        assertEquals(Step.RetryAfter(3, 4_000), s.onInterrupted())
        assertEquals(Step.RetryAfter(4, 8_000), s.onInterrupted())
        assertEquals(Step.RetryAfter(5, 16_000), s.onInterrupted())
        assertEquals(Step.GiveUp, s.onInterrupted())
    }

    @Test
    fun aFormatThatPlayedIsKeptAndItsAttemptsResetOnEachRecovery() {
        val s = session("ts", "m3u8")
        s.onPlaying()
        assertEquals(Step.RetryAfter(1, 1_000), s.onInterrupted())
        assertEquals("ts", s.ext)
        assertEquals(Step.RetryAfter(2, 2_000), s.onInterrupted())
        s.onPlaying()
        assertEquals(0, s.attempt)
        assertEquals(Step.RetryAfter(1, 1_000), s.onInterrupted())
        assertEquals("ts", s.ext)
    }

    @Test
    fun withoutAutoReconnectGivesUpAtOnceButStillTriesTheOtherFormatFirst() {
        auto = false
        val s = session("ts", "m3u8")
        assertEquals(Step.SwitchFormat, s.onInterrupted())
        assertEquals(Step.GiveUp, s.onInterrupted())
        val single = session("ts")
        assertEquals(Step.GiveUp, single.onInterrupted())
    }

    @Test
    fun manualRetryStartsANewRoundOfAttempts() {
        val s = session("ts")
        repeat(5) { s.onInterrupted() }
        assertEquals(Step.GiveUp, s.onInterrupted())
        s.retryNow()
        assertEquals(0, s.attempt)
        assertEquals(Step.RetryAfter(1, 1_000), s.onInterrupted())
    }
}
