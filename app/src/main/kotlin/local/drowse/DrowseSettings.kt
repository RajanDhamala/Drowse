package local.drowse

import android.app.NotificationManager
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings

class DrowseAdminReceiver : DeviceAdminReceiver()

internal data class DrowseSettings(
    val overlayEnabled: Boolean = false,
    val warningEnabled: Boolean = true,
    val warningSeconds: Int = 60,
    val largerOverlay: Boolean = false,
    val overlayOpacity: Int = 96,
    val theme: DrowseTheme = DrowseTheme.Dark,
)

internal class SettingsStore(context: Context) {
    val preferences: SharedPreferences =
        context.getSharedPreferences("drowse_settings", Context.MODE_PRIVATE)

    fun read(): DrowseSettings {
        val defaults = DrowseSettings()
        val themeName = preferences.getString("theme", null)
        return DrowseSettings(
            overlayEnabled = preferences.getBoolean("overlay_enabled", defaults.overlayEnabled),
            warningEnabled = preferences.getBoolean("warning_enabled", defaults.warningEnabled),
            warningSeconds = preferences.getInt("warning_seconds", defaults.warningSeconds),
            largerOverlay = preferences.getBoolean("larger_overlay", defaults.largerOverlay),
            overlayOpacity = preferences.getInt("overlay_opacity", defaults.overlayOpacity),
            theme = DrowseTheme.entries.firstOrNull { it.name == themeName } ?: defaults.theme,
        )
    }

    fun setOverlay(enabled: Boolean) = preferences.edit().putBoolean("overlay_enabled", enabled).apply()
    fun setWarning(enabled: Boolean) = preferences.edit().putBoolean("warning_enabled", enabled).apply()
    fun setWarningSeconds(seconds: Int) = preferences.edit().putInt("warning_seconds", seconds).apply()
    fun setLargerOverlay(larger: Boolean) = preferences.edit().putBoolean("larger_overlay", larger).apply()
    fun setOverlayOpacity(opacity: Int) = preferences.edit().putInt("overlay_opacity", opacity).apply()
    fun setTheme(theme: DrowseTheme) = preferences.edit().putString("theme", theme.name).apply()
}

internal fun Context.adminComponent() = ComponentName(this, DrowseAdminReceiver::class.java)

internal fun Context.canLockScreen(): Boolean =
    getSystemService(DevicePolicyManager::class.java).isAdminActive(adminComponent())

internal fun Context.canDrawTimer(): Boolean = Settings.canDrawOverlays(this)

internal fun Context.canShowNotifications(): Boolean =
    getSystemService(NotificationManager::class.java).areNotificationsEnabled()
