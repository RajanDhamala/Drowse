package local.drowse

import kotlin.math.PI
import org.junit.Assert.assertEquals
import org.junit.Test

class TimerDialTest {
    @Test
    fun quarterTurnChangesDurationByFifteenMinutes() {
        assertEquals(15.0, dialMinuteDelta(0.0, PI / 2), 0.0001)
        assertEquals(-15.0, dialMinuteDelta(PI / 2, 0.0), 0.0001)
    }

    @Test
    fun crossingAngleSeamKeepsDirectionAndUsesShortDistance() {
        val beforeSeam = PI * 29 / 30
        val afterSeam = -beforeSeam
        assertEquals(2.0, dialMinuteDelta(beforeSeam, afterSeam), 0.0001)
        assertEquals(-2.0, dialMinuteDelta(afterSeam, beforeSeam), 0.0001)
    }

    @Test
    fun timerSnapshotCarriesADateFreeDeadlineOnlyWhileRunning() {
        val timer = Countdown.start(1_000, 60_000)
        assertEquals(61_000L, timer.snapshotAt(12_000).deadlineMillis)

        val paused = timer.pause(12_000)
        assertEquals(null, paused.snapshotAt(20_000).deadlineMillis)
        assertEquals(49_000L, paused.snapshotAt(45_000).remainingMillis)

        assertEquals(94_000L, paused.resume(45_000).snapshotAt(50_000).deadlineMillis)
    }
}
