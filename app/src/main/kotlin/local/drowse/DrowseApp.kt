package local.drowse

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.StateFlow

private val PanelShape = RoundedCornerShape(22.dp)

private enum class Page(val title: String) {
    Timer("Drowse"), Settings("Settings"), Permissions("Permissions"), Appearance("Appearance"),
}

@Composable
internal fun DrowseApp(
    timer: StateFlow<TimerSnapshot?>,
    settings: DrowseSettings,
    permissions: TimerPermissions,
    onStart: (Int) -> Unit,
    onToggle: () -> Unit,
    onCancel: () -> Unit,
    onExtend: (Int) -> Unit,
    onOverlayChange: (Boolean) -> Unit,
    onWarningChange: (Boolean) -> Unit,
    onWarningTime: (Int) -> Unit,
    onOverlaySize: (Boolean) -> Unit,
    onOpacity: (Int) -> Unit,
    onTheme: (DrowseTheme) -> Unit,
    onLockPermission: () -> Unit,
    onOverlayPermission: () -> Unit,
    onNotificationPermission: () -> Unit,
) {
    var page by rememberSaveable { mutableStateOf(Page.Timer) }
    var minutes by rememberSaveable { mutableIntStateOf(30) }
    var showCustom by rememberSaveable { mutableStateOf(false) }
    var showWarningTime by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    val snapshot by timer.collectAsState()
    val back: () -> Unit = {
        page = when (page) {
            Page.Timer, Page.Settings -> Page.Timer
            Page.Permissions, Page.Appearance -> Page.Settings
        }
    }
    BackHandler(page != Page.Timer, back)

    MaterialTheme(colorScheme = settings.theme.colors) {
        Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
            Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().fillMaxSize()) {
                    Header(page, back) { page = Page.Settings }
                    Column(
                        Modifier.weight(1f).fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 22.dp, end = 22.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        when (page) {
                            Page.Timer -> TimerHome(
                                minutes = minutes,
                                snapshot = snapshot,
                                settings = settings,
                                permissions = permissions,
                                onSelect = { minutes = it },
                                onCustom = { showCustom = true },
                                onStart = { onStart(minutes) },
                                onToggle = onToggle,
                                onCancel = onCancel,
                                onExtend = onExtend,
                                onOverlayChange = onOverlayChange,
                                onNotificationPermission = onNotificationPermission,
                            )
                            Page.Settings -> {
                                PanelGroup {
                                    SwitchRow(
                                        R.drawable.ic_bell, "Pre-lock warning",
                                        "Vibrate and notify before locking",
                                        settings.warningEnabled, onWarningChange,
                                    )
                                    Divider()
                                    LinkRow(R.drawable.ic_clock, "Warning time", warningLabel(settings.warningSeconds)) {
                                        showWarningTime = true
                                    }
                                }
                                PanelGroup {
                                    SwitchRow(
                                        R.drawable.ic_layers, "Floating timer",
                                        "Show the countdown over other apps",
                                        settings.overlayEnabled && permissions.overlay, onOverlayChange,
                                    )
                                    Divider()
                                    LinkRow(R.drawable.ic_drowse, "Appearance", "${settings.theme.label} theme · Overlay size and opacity") {
                                        page = Page.Appearance
                                    }
                                }
                                PanelGroup {
                                    LinkRow(R.drawable.ic_lock, "Permissions", "Screen lock, overlay and notifications") {
                                        page = Page.Permissions
                                    }
                                    Divider()
                                    LinkRow(R.drawable.ic_info, "About Drowse", "Floating sleep timer") { showAbout = true }
                                }
                            }
                            Page.Permissions -> PanelGroup {
                                LinkRow(R.drawable.ic_lock, "Screen locking", if (permissions.lock) "Allowed" else "Required to lock the phone", onLockPermission)
                                Divider()
                                LinkRow(R.drawable.ic_layers, "Display over other apps", if (permissions.overlay) "Allowed" else "Optional for the floating timer", onOverlayPermission)
                                Divider()
                                LinkRow(R.drawable.ic_bell, "Notifications", if (permissions.notifications) "Allowed" else "Optional for controls in the notification shade", onNotificationPermission)
                            }
                            Page.Appearance -> {
                                ThemeSelector(settings.theme, onTheme)
                                PanelGroup {
                                    SwitchRow(R.drawable.ic_layers, "Larger timer", "Increase the compact timer text", settings.largerOverlay, onOverlaySize)
                                    Divider()
                                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                        Text("Overlay background opacity · ${settings.overlayOpacity}%", style = MaterialTheme.typography.titleSmall)
                                        Slider(
                                            value = settings.overlayOpacity.toFloat(),
                                            onValueChange = { onOpacity(it.toInt()) },
                                            valueRange = 70f..100f,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showCustom) {
            DurationDialog(minutes, onDismiss = { showCustom = false }) {
                minutes = it
                showCustom = false
            }
        }
        if (showWarningTime) {
            AlertDialog(
                onDismissRequest = { showWarningTime = false },
                title = { Text("Warning time") },
                text = {
                    Column {
                        for (seconds in listOf(30, 60, 120)) {
                            TextButton(onClick = {
                                onWarningTime(seconds)
                                showWarningTime = false
                            }) { Text(warningLabel(seconds)) }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showWarningTime = false }) { Text("Close") } },
            )
        }
        if (showAbout) {
            AlertDialog(
                onDismissRequest = { showAbout = false },
                icon = { Glyph(R.drawable.ic_drowse, tint = MaterialTheme.colorScheme.primary, size = 36) },
                title = { Text("Drowse") },
                text = {
                    Text("Drift off. We’ll turn it off.\n\nDrowse locks your phone when the sleep timer ends. Apps with background audio may continue playing.")
                },
                confirmButton = { TextButton(onClick = { showAbout = false }) { Text("Close") } },
            )
        }
    }
}

@Composable
private fun Header(page: Page, onBack: () -> Unit, onSettings: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 14.dp).height(64.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (page == Page.Timer) {
            Glyph(R.drawable.ic_drowse, tint = MaterialTheme.colorScheme.primary, size = 32)
            Spacer(Modifier.width(8.dp))
        } else {
            IconButton(onClick = onBack) { Glyph(R.drawable.ic_back, "Back") }
        }
        Text(page.title, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        if (page == Page.Timer) {
            IconButton(onClick = onSettings) { Glyph(R.drawable.ic_settings, "Settings") }
        }
    }
}

@Composable
private fun TimerHome(
    minutes: Int,
    snapshot: TimerSnapshot?,
    settings: DrowseSettings,
    permissions: TimerPermissions,
    onSelect: (Int) -> Unit,
    onCustom: () -> Unit,
    onStart: () -> Unit,
    onToggle: () -> Unit,
    onCancel: () -> Unit,
    onExtend: (Int) -> Unit,
    onOverlayChange: (Boolean) -> Unit,
    onNotificationPermission: () -> Unit,
) {
    val millis = snapshot?.remainingMillis ?: minutes * MINUTE
    val progress = snapshot?.let { it.remainingMillis.toFloat() / it.totalMillis } ?: 1f
    val caption = when {
        snapshot == null -> "Sleep timer"
        snapshot.isPaused -> "Timer paused"
        else -> "Until screen lock"
    }
    Box(
        Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        TimerDial(clockText(millis), caption, progress, snapshot != null)
    }
    if (snapshot == null) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (preset in listOf(15, 30, 60)) {
                Tile("${preset}m", minutes == preset, Modifier.weight(1f)) { onSelect(preset) }
            }
            Tile("Custom", minutes !in listOf(15, 30, 60), Modifier.weight(1.3f), onCustom)
        }
        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
            shape = RoundedCornerShape(19.dp),
        ) {
            Glyph(R.drawable.ic_play, tint = MaterialTheme.colorScheme.onPrimary, size = 20)
            Spacer(Modifier.width(10.dp))
            Text("Start timer", fontWeight = FontWeight.SemiBold)
        }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TimerControl(
                if (snapshot.isPaused) "Resume" else "Pause",
                if (snapshot.isPaused) R.drawable.ic_play else R.drawable.ic_pause,
                Modifier.weight(1f), onToggle,
            )
            TimerControl("Cancel", R.drawable.ic_stop, Modifier.weight(1f), onCancel)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (extra in listOf(5, 10, 15)) {
                Tile("+${extra}m", false, Modifier.weight(1f)) { onExtend(extra) }
            }
        }
    }

    PanelGroup {
        SwitchRow(
            R.drawable.ic_layers, "Floating timer", "Show the countdown over other apps",
            settings.overlayEnabled && permissions.overlay, onOverlayChange,
        )
    }
    if (snapshot == null) {
        Text(
            "Drift off. We’ll turn it off.",
            Modifier.fillMaxWidth().padding(top = 6.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
    } else if (!permissions.notifications) {
        PanelGroup {
            LinkRow(R.drawable.ic_bell, "Enable notification controls", "Control the timer from the notification shade", onNotificationPermission)
        }
    }
}

@Composable
private fun TimerDial(time: String, caption: String, progress: Float, running: Boolean) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.widthIn(max = 270.dp).fillMaxWidth().aspectRatio(1f),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().padding(10.dp)) {
            val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
            drawArc(colors.outlineVariant, -90f, 360f, false, style = stroke)
            drawArc(colors.primary, -90f, if (running) 360f * progress.coerceIn(0f, 1f) else 116f, false, style = stroke)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Glyph(if (running) R.drawable.ic_lock else R.drawable.ic_drowse, tint = colors.primary, size = 30)
            Text(time, fontSize = if (time.length > 5) 43.sp else 54.sp, lineHeight = 62.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            Text(caption, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Tile(title: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 49.dp),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) colors.primary else colors.surface,
            contentColor = if (selected) colors.onPrimary else colors.onSurface,
        ),
    ) { Text(title, maxLines = 1) }
}

@Composable
private fun TimerControl(title: String, icon: Int, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 70.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = colors.surface, contentColor = colors.onSurface),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Glyph(icon, size = 19)
            Text(title)
        }
    }
}

@Composable
private fun DurationDialog(initial: Int, onDismiss: () -> Unit, onApply: (Int) -> Unit) {
    var input by rememberSaveable { mutableStateOf(initial.toString()) }
    val value = input.toIntOrNull()
    val valid = value != null && value in 1..1_440
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom duration") },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.filter(Char::isDigit).take(4) },
                label = { Text("Minutes") },
                supportingText = { Text("1 to 1,440 minutes") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
            )
        },
        confirmButton = { TextButton(enabled = valid, onClick = { value?.let(onApply) }) { Text("Set duration") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun PanelGroup(content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().background(colors.surface, PanelShape)
            .border(1.dp, colors.outlineVariant, PanelShape),
    ) {
        content()
    }
}

@Composable
private fun Divider() = HorizontalDivider(
    Modifier.padding(horizontal = 15.dp), color = MaterialTheme.colorScheme.outlineVariant,
)

@Composable
private fun ThemeSelector(theme: DrowseTheme, onTheme: (DrowseTheme) -> Unit) {
    PanelGroup {
        Text("Theme", Modifier.padding(start = 16.dp, top = 13.dp), style = MaterialTheme.typography.titleSmall)
        Row(
            Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 8.dp),
        ) {
            for (option in DrowseTheme.entries) {
                val selected = option == theme
                Row(
                    Modifier.weight(1f).heightIn(min = 56.dp)
                        .selectable(selected, role = Role.RadioButton) { onTheme(option) }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RadioButton(selected, onClick = null)
                    Text(option.label)
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(icon: Int, title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 14.dp, vertical = 7.dp).heightIn(min = 58.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Glyph(icon, tint = colors.primary, size = 22)
        RowCopy(title, detail, Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = null,
            thumbContent = if (checked) {
                { Glyph(R.drawable.ic_check, tint = colors.primary, size = 14) }
            } else {
                null
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onPrimary,
                checkedTrackColor = colors.primary,
                uncheckedThumbColor = colors.onSurfaceVariant,
                uncheckedTrackColor = colors.surfaceVariant,
                uncheckedBorderColor = colors.outline,
            ),
        )
    }
}

@Composable
private fun LinkRow(icon: Int, title: String, detail: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 70.dp),
        shape = PanelShape,
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Glyph(icon, tint = MaterialTheme.colorScheme.primary, size = 22)
            RowCopy(title, detail, Modifier.weight(1f))
            Glyph(R.drawable.ic_arrow, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 18)
        }
    }
}

@Composable
private fun RowCopy(title: String, detail: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall)
        Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Glyph(id: Int, description: String? = null, tint: Color = MaterialTheme.colorScheme.onSurface, size: Int = 24) {
    Icon(painterResource(id), description, Modifier.size(size.dp), tint)
}

private fun warningLabel(seconds: Int) = when (seconds) {
    30 -> "30 seconds before lock"
    60 -> "1 minute before lock"
    else -> "2 minutes before lock"
}
