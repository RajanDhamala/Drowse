package local.drowse

import java.util.Locale

internal const val MINUTE = 60_000L
internal const val MAX_DURATION_MINUTES = 24 * 60
internal const val MAX_DURATION = MAX_DURATION_MINUTES * MINUTE

internal data class Countdown(
    val totalMillis: Long,
    private val deadlineMillis: Long?,
    private val pausedMillis: Long = 0,
) {
    val isPaused: Boolean get() = deadlineMillis == null

    fun remainingAt(now: Long): Long =
        deadlineMillis?.let { (it - now).coerceAtLeast(0) } ?: pausedMillis

    fun snapshotAt(now: Long) = TimerSnapshot(remainingAt(now), totalMillis, isPaused, deadlineMillis)

    fun pause(now: Long): Countdown =
        if (isPaused) this else copy(deadlineMillis = null, pausedMillis = remainingAt(now))

    fun resume(now: Long): Countdown =
        if (!isPaused) this else copy(deadlineMillis = now + pausedMillis, pausedMillis = 0)

    fun extend(now: Long, millis: Long): Countdown {
        val remaining = remainingAt(now)
        if (remaining == 0L) return this
        val added = millis.coerceIn(0, MAX_DURATION - remaining)
        return if (isPaused) {
            copy(totalMillis = totalMillis + added, pausedMillis = remaining + added)
        } else {
            copy(totalMillis = totalMillis + added, deadlineMillis = now + remaining + added)
        }
    }

    companion object {
        fun start(now: Long, millis: Long) = Countdown(millis, now + millis)
    }
}

internal data class TimerSnapshot(
    val remainingMillis: Long,
    val totalMillis: Long,
    val isPaused: Boolean,
    val deadlineMillis: Long? = null,
)

internal fun clockText(millis: Long): String {
    val seconds = (millis + 999) / 1_000
    val hours = seconds / 3_600
    val minutes = (seconds % 3_600) / 60
    return if (hours == 0L) {
        String.format(Locale.US, "%02d:%02d", minutes, seconds % 60)
    } else {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds % 60)
    }
}
