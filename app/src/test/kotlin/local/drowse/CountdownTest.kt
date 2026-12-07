package local.drowse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CountdownTest {
    @Test
    fun delayedTickUsesElapsedDeadline() {
        val timer = Countdown.start(1_000, MINUTE)
        assertEquals(30_000L, timer.remainingAt(31_000))
        assertEquals(0L, timer.remainingAt(65_000))
    }

    @Test
    fun pauseAndResumePreserveTimeLeft() {
        val paused = Countdown.start(0, MINUTE).pause(20_000)
        assertTrue(paused.isPaused)
        assertEquals(40_000L, paused.remainingAt(600_000))

        val resumed = paused.resume(600_000)
        assertFalse(resumed.isPaused)
        assertEquals(39_000L, resumed.remainingAt(601_000))
        assertEquals(0L, resumed.remainingAt(640_000))
    }

    @Test
    fun extensionWorksWhileRunningOrPaused() {
        val running = Countdown.start(0, MINUTE).extend(5_000, 5 * MINUTE)
        assertEquals(355_000L, running.remainingAt(5_000))
        assertEquals(360_000L, running.totalMillis)

        val paused = running.pause(6_000).extend(1_000_000, 10 * MINUTE)
        assertTrue(paused.isPaused)
        assertEquals(954_000L, paused.remainingAt(2_000_000))
    }

    @Test
    fun extensionCannotExceedLimitOrRestartExpiredTimer() {
        val running = Countdown.start(0, MAX_DURATION).extend(MINUTE, 5 * MINUTE)
        assertEquals(MAX_DURATION, running.remainingAt(MINUTE))

        val expired = Countdown.start(0, MINUTE).extend(MINUTE, 5 * MINUTE)
        assertEquals(0L, expired.remainingAt(MINUTE))
    }

    @Test
    fun displayRoundsUpUntilExpiry() {
        assertEquals("00:01", clockText(1))
        assertEquals("00:00", clockText(0))
        assertEquals("1:00:00", clockText(3_600_000))
        assertEquals("24:00:00", clockText(MAX_DURATION))
    }
}
