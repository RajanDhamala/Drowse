package local.drowse

import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.util.Date

private val presetMinutes = listOf(15, 30, 60)
private val extensionMinutes = listOf(5, 10, 15)
private val ControlShape = RoundedCornerShape(16.dp)

@Composable
internal fun TimerScreen(
    minutes: Int,
    snapshot: TimerSnapshot?,
    permissions: TimerPermissions,
    endAction: TimerEndAction,
    overlayEnabled: Boolean,
    overlayControlsEnabled: Boolean,
    onSelect: (Int) -> Unit,
    onCustom: () -> Unit,
    onStart: () -> Unit,
    onToggle: () -> Unit,
    onCancel: () -> Unit,
    onExtend: (Int) -> Unit,
    onOverlayChange: (Boolean) -> Unit,
    onNotificationPermission: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight).padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 12.dp),
        ) {
            Spacer(Modifier.weight(0.6f))
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TimerDial(minutes, snapshot, onSelect)
                TimerStatus(snapshot, endAction, permissions)
            }
            Spacer(Modifier.height(20.dp))
            Spacer(Modifier.weight(0.25f))

            if (snapshot == null) {
                DurationControls(minutes, onSelect, onCustom, onStart)
            } else {
                ActiveControls(snapshot, onToggle, onEnd = onCancel, onExtend = onExtend)
            }

            Spacer(Modifier.height(18.dp))
            Spacer(Modifier.weight(0.65f))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SwitchRow(
                "Floating timer",
                overlayEnabled, onOverlayChange,
                detail = if (overlayControlsEnabled) "Tap the floating countdown for controls" else "Show a read-only countdown over other apps",
                icon = R.drawable.ic_layers,
            )
            if (snapshot != null && !permissions.notifications) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LinkRow(
                    "Enable notification controls", "Pause or extend from the notification shade",
                    icon = R.drawable.ic_bell,
                    onClick = onNotificationPermission,
                )
            }
        }
    }
}

@Composable
private fun TimerStatus(snapshot: TimerSnapshot?, endAction: TimerEndAction, permissions: TimerPermissions) {
    val status = when {
        endAction == TimerEndAction.ScreenOff && !permissions.screenOff -> "Enable Drowse in Accessibility to turn off the screen"
        endAction == TimerEndAction.ForceLock && !permissions.forceLock -> "Force lock needs device administrator access"
        snapshot != null && !snapshot.isPaused -> {
            val context = LocalContext.current
            val configuration = LocalConfiguration.current
            val timeFormat = remember(context, configuration) { DateFormat.getTimeFormat(context) }
            val end = System.currentTimeMillis() + snapshot.remainingMillis
            val formatted = timeFormat.format(Date(end))
            val event = when (endAction) {
                TimerEndAction.ScreenOff -> "Screen turns off"
                TimerEndAction.ForceLock -> "Screen locks"
                TimerEndAction.FinishOnly -> "Timer ends"
            }
            if (DateUtils.isToday(end)) "$event at $formatted" else "$event tomorrow at $formatted"
        }
        else -> when (endAction) {
            TimerEndAction.ScreenOff -> "Turns off the screen when the timer ends"
            TimerEndAction.ForceLock -> "Locks at the end and requires your PIN, pattern, or password"
            TimerEndAction.FinishOnly -> "Leaves the screen as it is when the timer ends"
        }
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        val icon = if (endAction == TimerEndAction.FinishOnly) R.drawable.ic_clock else R.drawable.ic_lock
        Glyph(icon, tint = muted, size = 16)
        Text(status, style = MaterialTheme.typography.bodyMedium, color = muted)
    }
}

@Composable
private fun DurationControls(minutes: Int, onSelect: (Int) -> Unit, onCustom: () -> Unit, onStart: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Duration", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = onCustom, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(if (minutes in presetMinutes) "Custom" else "Custom · $minutes min")
        }
    }
    Row(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (preset in presetMinutes) {
            val selected = preset == minutes
            val colors = MaterialTheme.colorScheme
            Box(
                Modifier.weight(1f).heightIn(min = 52.dp).clip(ControlShape)
                    .background(if (selected) colors.primaryContainer else colors.surface)
                    .border(1.dp, if (selected) colors.primary else colors.outlineVariant, ControlShape)
                    .selectable(selected, role = Role.RadioButton) { onSelect(preset) }
                    .padding(horizontal = 6.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "$preset min",
                    color = if (selected) colors.onPrimaryContainer else colors.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    PrimaryTimerButton("Start timer", R.drawable.ic_play, Modifier.fillMaxWidth(), onStart)
}

@Composable
private fun ActiveControls(snapshot: TimerSnapshot, onToggle: () -> Unit, onEnd: () -> Unit, onExtend: (Int) -> Unit) {
    var confirmEnd by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PrimaryTimerButton(
            if (snapshot.isPaused) "Resume" else "Pause",
            if (snapshot.isPaused) R.drawable.ic_play else R.drawable.ic_pause,
            Modifier.weight(1f), onToggle,
        )
        OutlinedButton(
            onClick = { confirmEnd = true },
            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            shape = ControlShape,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        ) {
            Glyph(R.drawable.ic_stop, tint = MaterialTheme.colorScheme.primary, size = 16)
            Spacer(Modifier.width(6.dp))
            Text("End timer", textAlign = TextAlign.Center)
        }
    }
    Spacer(Modifier.height(14.dp))
    Text("Add time", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(ControlShape).background(colors.surface),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for ((index, extra) in extensionMinutes.withIndex()) {
            if (index > 0) {
                VerticalDivider(Modifier.height(20.dp), color = colors.outlineVariant)
            }
            TextButton(
                onClick = { onExtend(extra) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = ControlShape,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            ) {
                Text("+$extra min", textAlign = TextAlign.Center)
            }
        }
    }
    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text("End this timer?") },
            confirmButton = {
                TextButton(onClick = {
                    confirmEnd = false
                    onEnd()
                }) { Text("End timer", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Keep timer") } },
        )
    }
}

@Composable
private fun PrimaryTimerButton(title: String, icon: Int, modifier: Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp),
        shape = ControlShape,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Glyph(icon, tint = MaterialTheme.colorScheme.onPrimary, size = 18)
        Spacer(Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}
