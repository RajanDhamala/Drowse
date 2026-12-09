package local.drowse

import android.animation.ValueAnimator
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val FINAL_SECONDS_MILLIS = 10_000L
private const val MINUTES_PER_TURN = 60
private val RingInset = 14.dp

@Composable
internal fun TimerDial(minutes: Int, snapshot: TimerSnapshot?, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val amber = if (dark) Color(0xFFF2B975) else Color(0xFF93520D)
    val longDuration = if (dark) Color(0xFFD1B4F4) else Color(0xFF715395)
    val currentMinutes by rememberUpdatedState(minutes)
    val selectMinutes by rememberUpdatedState(onSelect)
    var dragMinutes by remember { mutableIntStateOf(0) }
    val displayMinutes = if (snapshot == null && dragMinutes > 0) dragMinutes else minutes
    val time = clockText(snapshot?.remainingMillis ?: displayMinutes * MINUTE)
    val durationFraction = ((displayMinutes - 1) % MINUTES_PER_TURN + 1) / MINUTES_PER_TURN.toFloat()
    val durationAccent = lerp(colors.primary, longDuration, (displayMinutes / MINUTES_PER_TURN.toFloat()).coerceAtMost(1f))
    val isPaused = snapshot?.isPaused == true
    val isEnding = snapshot != null && !isPaused && snapshot.remainingMillis <= FINAL_SECONDS_MILLIS

    val deadline = snapshot?.deadlineMillis
    val frameElapsed = remember(deadline) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(deadline, lifecycle) {
        if (deadline == null) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            frameElapsed.longValue = SystemClock.elapsedRealtime()
            while (frameElapsed.longValue < deadline && ValueAnimator.areAnimatorsEnabled()) {
                withFrameNanos { frameElapsed.longValue = SystemClock.elapsedRealtime() }
            }
        }
    }

    val durationControl = if (snapshot == null) {
        Modifier
            .semantics {
                contentDescription = "Timer duration in minutes"
                progressBarRangeInfo = ProgressBarRangeInfo(
                    displayMinutes.toFloat(), 1f..MAX_DURATION_MINUTES.toFloat(), MAX_DURATION_MINUTES - 2,
                )
                setProgress { value ->
                    val next = value.roundToInt().coerceIn(1, MAX_DURATION_MINUTES)
                    if (next == currentMinutes) false else {
                        selectMinutes(next)
                        true
                    }
                }
            }
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                val change = when (event.key) {
                    Key.DirectionLeft, Key.DirectionDown -> -1
                    Key.DirectionRight, Key.DirectionUp -> 1
                    else -> return@onKeyEvent false
                }
                val next = (currentMinutes + change).coerceIn(1, MAX_DURATION_MINUTES)
                if (next == currentMinutes) return@onKeyEvent false
                selectMinutes(next)
                true
            }
            .focusable()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val ring = minOf(size.width, size.height) / 2f - RingInset.toPx()
                    if (abs((down.position - center).getDistance() - ring) > 22.dp.toPx()) return@awaitEachGesture
                    val start = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        ?: return@awaitEachGesture
                    var selection = currentMinutes.toDouble()
                    var lastAngle: Double? = (down.position - center).let { atan2(it.y.toDouble(), it.x.toDouble()) }

                    fun rotate(position: Offset) {
                        val offset = position - center
                        if (offset.getDistance() < ring / 2f) {
                            lastAngle = null
                            return
                        }
                        val angle = atan2(offset.y.toDouble(), offset.x.toDouble())
                        lastAngle?.let { previous ->
                            selection = (selection + dialMinuteDelta(previous, angle)).coerceIn(1.0, MAX_DURATION_MINUTES.toDouble())
                        }
                        lastAngle = angle
                        dragMinutes = selection.roundToInt()
                    }

                    try {
                        rotate(start.position)
                        val completed = drag(start.id) { change ->
                            if (change.id == start.id) rotate(change.position)
                            change.consume()
                        }
                        if (completed && dragMinutes in 1..MAX_DURATION_MINUTES && dragMinutes != currentMinutes) {
                            selectMinutes(dragMinutes)
                        }
                    } finally {
                        dragMinutes = 0
                    }
                }
            }
    } else {
        Modifier
    }

    Box(
        Modifier.widthIn(max = 300.dp).fillMaxWidth().aspectRatio(1f)
            .then(durationControl)
            .drawWithCache {
                val dialCenter = Offset(size.width / 2f, size.height / 2f)
                val ring = (size.minDimension / 2f - RingInset.toPx()).coerceAtLeast(1f)
                val sweepRadius = (ring - 29.dp.toPx()).coerceAtLeast(1f)
                val track = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                val hand = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                val ringOrigin = dialCenter - Offset(ring, ring)
                val ringSize = Size(ring * 2f, ring * 2f)
                val sweepOrigin = dialCenter - Offset(sweepRadius, sweepRadius)
                val sweepSize = Size(sweepRadius * 2f, sweepRadius * 2f)
                val faceCenter = lerp(colors.surface, colors.primary, 0.12f)
                val face = Brush.radialGradient(listOf(faceCenter, colors.background), dialCenter, ring)
                val trackColor = lerp(colors.outlineVariant, colors.primary, 0.16f)
                val majorTickColor = lerp(colors.outline, colors.primary, 0.38f)
                val ticks = List(60) { tick ->
                    val angle = PI * tick / 30.0
                    val direction = Offset(sin(angle).toFloat(), -cos(angle).toFloat())
                    val major = tick % 5 == 0
                    val inner = ring - if (major) 16.dp.toPx() else 11.dp.toPx()
                    Triple(
                        dialCenter + direction * inner,
                        dialCenter + direction * (ring - 7.dp.toPx()),
                        if (major) majorTickColor else colors.outlineVariant,
                    )
                }

                onDrawBehind {
                    drawCircle(face, radius = ring)
                    drawCircle(trackColor, radius = ring, style = track)
                    for ((from, to, tint) in ticks) drawLine(tint, from, to, strokeWidth = 1.dp.toPx())

                    val remaining = snapshot?.let {
                        deadline?.let { end -> (end - frameElapsed.longValue).coerceIn(0L, it.remainingMillis) }
                            ?: it.remainingMillis
                    }
                    val fraction = if (snapshot != null && remaining != null) {
                        (remaining.toFloat() / snapshot.totalMillis).coerceIn(0f, 1f)
                    } else {
                        durationFraction
                    }
                    val accent = when {
                        snapshot == null -> durationAccent
                        isPaused -> lerp(colors.primary, colors.onSurfaceVariant, 0.3f)
                        isEnding -> amber
                        else -> colors.primary
                    }
                    if (fraction > 0f) {
                        drawArc(accent, -90f, fraction * 360f, false, ringOrigin, ringSize, style = track)
                    }
                    if (snapshot == null) {
                        val angle = 2 * PI * fraction
                        val direction = Offset(sin(angle).toFloat(), -cos(angle).toFloat())
                        drawCircle(accent, radius = 5.dp.toPx(), center = dialCenter + direction * ring)
                    } else if (remaining != null && remaining > 0) {
                        val elapsed = (snapshot.totalMillis - remaining) % MINUTE
                        val angle = 2 * PI * elapsed / MINUTE
                        val degrees = elapsed * 360f / MINUTE
                        val opacity = if (isPaused) 0.45f else 1f
                        val direction = Offset(sin(angle).toFloat(), -cos(angle).toFloat())
                        drawArc(
                            accent.copy(alpha = 0.42f * opacity), degrees - 126f, 36f, false,
                            sweepOrigin, sweepSize, style = hand,
                        )
                        drawCircle(accent.copy(alpha = opacity), 3.5.dp.toPx(), dialCenter + direction * sweepRadius)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxWidth(0.73f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (snapshot == null) {
                Text("Sleep timer", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
            } else {
                val stateColor = if (isEnding) amber else colors.onPrimaryContainer
                Row(
                    Modifier.background(
                        if (isEnding) lerp(colors.surface, amber, 0.13f) else colors.primaryContainer,
                        RoundedCornerShape(14.dp),
                    ).padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!isEnding) {
                        Glyph(if (isPaused) R.drawable.ic_pause else R.drawable.ic_play, tint = stateColor, size = 12)
                    }
                    Text(
                        when {
                            isPaused -> "Paused"
                            isEnding -> "Final 10 seconds"
                            else -> "Running"
                        },
                        color = stateColor,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            Text(
                time,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-2).sp,
                    fontFeatureSettings = "tnum",
                ),
                autoSize = TextAutoSize.StepBased(minFontSize = 22.sp, maxFontSize = 68.sp),
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
            Text(
                if (snapshot == null) "Drag the ring to set time" else "${clockText(snapshot.totalMillis)} total",
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }
    }
}

internal fun dialMinuteDelta(previous: Double, current: Double): Double {
    val turn = 2 * PI
    val delta = (current - previous + 3 * PI) % turn - PI
    return delta / turn * MINUTES_PER_TURN
}
