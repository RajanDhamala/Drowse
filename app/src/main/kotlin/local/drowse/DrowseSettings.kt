package local.drowse

import android.app.NotificationManager
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.provider.Settings

class DrowseAdminReceiver : DeviceAdminReceiver()

internal enum class TimerEndAction(val label: String, val description: String) {
    ScreenOff("Turn screen off", "Uses Android’s usual unlock rules. Requires Accessibility."),
    ForceLock("Force lock", "Requires your PIN, pattern, or password to unlock."),
    FinishOnly("Finish timer only", "Leaves the screen as it is.");

    val isSupported: Boolean
        get() = this != ScreenOff || Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

    companion object {
        val default: TimerEndAction
            get() = if (ScreenOff.isSupported) ScreenOff else FinishOnly
    }
}

internal data class DrowseSettings(
    val overlayEnabled: Boolean = false,
    val overlayControlsEnabled: Boolean = true,
    val warningEnabled: Boolean = true,
    val warningSeconds: Int = 60,
    val largerOverlay: Boolean = false,
    val overlayOpacity: Int = 96,
    val theme: DrowseTheme = DrowseTheme.Dark,
    val durationMinutes: Int = 30,
    val endAction: TimerEndAction = TimerEndAction.default,
)

internal class SettingsStore(context: Context) {
    val preferences: SharedPreferences =
        context.getSharedPreferences("drowse_settings", Context.MODE_PRIVATE)

    fun read(): DrowseSettings {
        val defaults = DrowseSettings()
        val themeName = preferences.getString("theme", null)
        val endActionName = preferences.getString("end_action", null)
        return DrowseSettings(
            overlayEnabled = preferences.getBoolean("overlay_enabled", defaults.overlayEnabled),
            overlayControlsEnabled = preferences.getBoolean("overlay_controls_enabled", defaults.overlayControlsEnabled),
            warningEnabled = preferences.getBoolean("warning_enabled", defaults.warningEnabled),
            warningSeconds = preferences.getInt("warning_seconds", defaults.warningSeconds),
            largerOverlay = preferences.getBoolean("larger_overlay", defaults.largerOverlay),
            overlayOpacity = preferences.getInt("overlay_opacity", defaults.overlayOpacity),
            theme = DrowseTheme.entries.firstOrNull { it.name == themeName } ?: defaults.theme,
            durationMinutes = preferences.getInt("duration_minutes", defaults.durationMinutes)
                .coerceIn(1, MAX_DURATION_MINUTES),
            endAction = TimerEndAction.entries.firstOrNull { it.name == endActionName && it.isSupported }
                ?: defaults.endAction,
        )
    }

    fun setOverlay(enabled: Boolean) = preferences.edit().putBoolean("overlay_enabled", enabled).apply()
    fun setOverlayControls(enabled: Boolean) = preferences.edit().putBoolean("overlay_controls_enabled", enabled).apply()
    fun setWarning(enabled: Boolean) = preferences.edit().putBoolean("warning_enabled", enabled).apply()
    fun setWarningSeconds(seconds: Int) = preferences.edit().putInt("warning_seconds", seconds).apply()
    fun setLargerOverlay(larger: Boolean) = preferences.edit().putBoolean("larger_overlay", larger).apply()
    fun setOverlayOpacity(opacity: Int) = preferences.edit().putInt("overlay_opacity", opacity).apply()
    fun setTheme(theme: DrowseTheme) = preferences.edit().putString("theme", theme.name).apply()
    fun setDuration(minutes: Int) = preferences.edit().putInt("duration_minutes", minutes).apply()
    fun setEndAction(action: TimerEndAction) = preferences.edit().putString("end_action", action.name).apply()
}

internal fun Context.adminComponent() = ComponentName(this, DrowseAdminReceiver::class.java)

internal fun Context.canForceLock(): Boolean =
    getSystemService(DevicePolicyManager::class.java).isAdminActive(adminComponent())

internal fun Context.canUseEndAction(action: TimerEndAction): Boolean = when (action) {
    TimerEndAction.ScreenOff -> action.isSupported && ScreenLockService.connection.value != null
    TimerEndAction.ForceLock -> canForceLock()
    TimerEndAction.FinishOnly -> true
}

internal fun Context.canDrawTimer(): Boolean = Settings.canDrawOverlays(this)

internal fun Context.canShowNotifications(): Boolean =
    getSystemService(NotificationManager::class.java).areNotificationsEnabled()
