package local.drowse

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.StateFlow

private val SettingShape = RoundedCornerShape(10.dp)

private enum class Page(val title: String) {
    Timer("Drowse"), Settings("Settings"), Permissions("Permissions"), Appearance("Appearance"),
}

@Composable
internal fun DrowseApp(
    timer: StateFlow<TimerSnapshot?>,
    settings: DrowseSettings,
    permissions: TimerPermissions,
    onStart: (Int) -> Unit,
    onDuration: (Int) -> Unit,
    onToggle: () -> Unit,
    onCancel: () -> Unit,
    onExtend: (Int) -> Unit,
    onOverlayChange: (Boolean) -> Unit,
    onOverlayControlsChange: (Boolean) -> Unit,
    onWarningChange: (Boolean) -> Unit,
    onWarningTime: (Int) -> Unit,
    onEndAction: (TimerEndAction) -> Unit,
    onOverlaySize: (Boolean) -> Unit,
    onOpacity: (Int) -> Unit,
    onTheme: (DrowseTheme) -> Unit,
    onForceLockPermission: () -> Unit,
    onScreenOffPermission: () -> Unit,
    onOverlayPermission: () -> Unit,
    onNotificationPermission: () -> Unit,
) {
    var page by rememberSaveable { mutableStateOf(Page.Timer) }
    var showCustom by rememberSaveable { mutableStateOf(false) }
    var showEndAction by rememberSaveable { mutableStateOf(false) }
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
                    if (page == Page.Timer) {
                        TimerScreen(
                            minutes = settings.durationMinutes,
                            snapshot = snapshot,
                            permissions = permissions,
                            endAction = settings.endAction,
                            overlayEnabled = settings.overlayEnabled && permissions.overlay,
                            overlayControlsEnabled = settings.overlayControlsEnabled,
                            onSelect = onDuration,
                            onCustom = { showCustom = true },
                            onStart = { onStart(settings.durationMinutes) },
                            onToggle = onToggle,
                            onCancel = onCancel,
                            onExtend = onExtend,
                            onOverlayChange = onOverlayChange,
                            onNotificationPermission = onNotificationPermission,
                        )
                    } else {
                        key(page) {
                            Column(
                                Modifier.weight(1f).fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp),
                            ) {
                                when (page) {
                                    Page.Timer -> Unit
                                    Page.Settings -> {
                                        SettingsSection("Timer") {
                                            SettingSelector("When timer ends", settings.endAction.label) {
                                                showEndAction = true
                                            }
                                            SwitchRow("Timer warning", settings.warningEnabled, onWarningChange)
                                            SettingSelector(
                                                "Warning time", warningLabel(settings.warningSeconds),
                                                enabled = settings.warningEnabled,
                                            ) {
                                                showWarningTime = true
                                            }
                                        }
                                        SettingsSection("Display") {
                                            SwitchRow(
                                                "Floating timer",
                                                settings.overlayEnabled && permissions.overlay, onOverlayChange,
                                            )
                                            SwitchRow(
                                                "Tap to open controls",
                                                settings.overlayControlsEnabled, onOverlayControlsChange,
                                                detail = "Turn off during games to let touches pass through",
                                            )
                                            LinkRow("Appearance") {
                                                page = Page.Appearance
                                            }
                                            HorizontalDivider(
                                                Modifier.padding(top = 8.dp),
                                                color = MaterialTheme.colorScheme.outlineVariant,
                                            )
                                        }
                                        SettingsSection("App") {
                                            LinkRow("Permissions") {
                                                page = Page.Permissions
                                            }
                                            LinkRow("About Drowse") { showAbout = true }
                                        }
                                    }
                                    Page.Permissions -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (TimerEndAction.ScreenOff.isSupported) {
                                            LinkRow(
                                                "Turn screen off",
                                                if (permissions.screenOff) "Accessibility enabled" else "Enable Drowse in Accessibility",
                                                onClick = onScreenOffPermission,
                                            )
                                        }
                                        LinkRow(
                                            "Force lock",
                                            if (permissions.forceLock) "Device administrator enabled" else "Requires device administrator access",
                                            onClick = onForceLockPermission,
                                        )
                                        LinkRow("Display over other apps", if (permissions.overlay) "Allowed" else "Optional for the floating timer", onClick = onOverlayPermission)
                                        LinkRow("Notifications", if (permissions.notifications) "Allowed" else "Optional for controls in the notification shade", onClick = onNotificationPermission)
                                    }
                                    Page.Appearance -> {
                                        ThemeSelector(settings.theme, onTheme)
                                        SettingsSection("Floating timer") {
                                            SwitchRow("Larger timer text", settings.largerOverlay, onOverlaySize)
                                            Column(Modifier.padding(vertical = 8.dp)) {
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                    Text("Overlay opacity", style = MaterialTheme.typography.titleMedium)
                                                    Text("${settings.overlayOpacity}%", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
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
            }
        }

        if (showCustom) {
            DurationDialog(settings.durationMinutes, onDismiss = { showCustom = false }) {
                onDuration(it)
                showCustom = false
            }
        }
        if (showEndAction) {
            EndActionDialog(settings.endAction, onDismiss = { showEndAction = false }) { action ->
                onEndAction(action)
                showEndAction = false
            }
        }
        if (showWarningTime) {
            AlertDialog(
                onDismissRequest = { showWarningTime = false },
                title = { Text("Warning time") },
                text = {
                    Column(Modifier.selectableGroup()) {
                        for (seconds in listOf(30, 60, 120)) {
                            val selected = settings.warningSeconds == seconds
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .selectable(selected, role = Role.RadioButton) {
                                        onWarningTime(seconds)
                                        showWarningTime = false
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                RadioButton(selected, onClick = null)
                                Text(warningLabel(seconds))
                            }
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
                    Text("Choose what happens to the screen when the sleep timer ends. Apps with background audio may continue playing.")
                },
                confirmButton = { TextButton(onClick = { showAbout = false }) { Text("Close") } },
            )
        }
    }
}

@Composable
private fun EndActionDialog(
    current: TimerEndAction,
    onDismiss: () -> Unit,
    onSelect: (TimerEndAction) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("When timer ends") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                for (action in TimerEndAction.entries.filter { it.isSupported }) {
                    val selected = current == action
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 64.dp)
                            .selectable(selected, role = Role.RadioButton) { onSelect(action) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected, onClick = null)
                        RowCopy(action.label, action.description, Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun Header(page: Page, onBack: () -> Unit, onSettings: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = if (page == Page.Timer) 24.dp else 8.dp, end = 14.dp)
            .heightIn(min = 64.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (page == Page.Timer) {
            Glyph(R.drawable.ic_drowse, tint = MaterialTheme.colorScheme.primary, size = 25)
            Spacer(Modifier.width(10.dp))
        } else {
            IconButton(onClick = onBack) { Glyph(R.drawable.ic_back, "Back") }
            Spacer(Modifier.width(4.dp))
        }
        Text(page.title, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        if (page == Page.Timer) {
            IconButton(onClick = onSettings) { Glyph(R.drawable.ic_settings, "Settings") }
        }
    }
}

@Composable
private fun DurationDialog(initial: Int, onDismiss: () -> Unit, onApply: (Int) -> Unit) {
    var input by rememberSaveable { mutableStateOf(initial.toString()) }
    val value = input.toIntOrNull()
    val valid = value != null && value in 1..MAX_DURATION_MINUTES
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom duration") },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.filter(Char::isDigit).take(4) },
                label = { Text("Minutes") },
                supportingText = { Text("Enter 1 to 1,440 minutes") },
                isError = input.isNotEmpty() && !valid,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (valid) onApply(value) }),
                singleLine = true,
            )
        },
        confirmButton = { TextButton(enabled = valid, onClick = { value?.let(onApply) }) { Text("Set duration") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            title,
            Modifier.padding(bottom = 4.dp),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        content()
    }
}

@Composable
private fun SettingSelector(title: String, value: String, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val disabledColor = colors.onSurface.copy(alpha = 0.38f)
    val valueColor = if (enabled) colors.onSurfaceVariant else disabledColor
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = SettingShape,
        colors = ButtonDefaults.textButtonColors(
            containerColor = colors.surface,
            disabledContainerColor = colors.surface,
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                title, Modifier.weight(1f),
                color = if (enabled) colors.onSurface else disabledColor,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                value, Modifier.weight(1f),
                color = valueColor,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.End,
            )
            Glyph(R.drawable.ic_expand_less, tint = valueColor, size = 18, modifier = Modifier.rotate(180f))
        }
    }
}

@Composable
private fun ThemeSelector(theme: DrowseTheme, onTheme: (DrowseTheme) -> Unit) {
    SettingsSection("Theme") {
        Row(
            Modifier.fillMaxWidth().selectableGroup(),
        ) {
            for (option in DrowseTheme.entries) {
                val selected = option == theme
                Row(
                    Modifier.weight(1f).heightIn(min = 56.dp)
                        .selectable(selected, role = Role.RadioButton) { onTheme(option) },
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
internal fun SwitchRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    detail: String? = null,
    icon: Int? = null,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 52.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) Glyph(icon, tint = colors.primary, size = 22)
        RowCopy(title, detail, Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = null,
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
internal fun LinkRow(title: String, detail: String? = null, icon: Int? = null, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = SettingShape,
        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val colors = MaterialTheme.colorScheme
            if (icon != null) Glyph(icon, tint = colors.primary, size = 22)
            RowCopy(title, detail, Modifier.weight(1f))
            Glyph(R.drawable.ic_arrow, tint = colors.onSurfaceVariant, size = 18)
        }
    }
}

@Composable
private fun RowCopy(title: String, detail: String?, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, color = colors.onSurface, style = MaterialTheme.typography.titleMedium)
        if (detail != null) {
            Text(detail, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun Glyph(
    id: Int,
    description: String? = null,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    size: Int = 24,
    modifier: Modifier = Modifier,
) {
    Icon(painterResource(id), description, modifier.size(size.dp), tint)
}

private fun warningLabel(seconds: Int) = when (seconds) {
    30 -> "30 seconds"
    60 -> "1 minute"
    else -> "2 minutes"
}
