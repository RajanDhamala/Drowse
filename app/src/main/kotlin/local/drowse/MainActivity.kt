package local.drowse

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb

internal data class TimerPermissions(
    val forceLock: Boolean = false,
    val overlay: Boolean = false,
    val notifications: Boolean = false,
    val screenOff: Boolean = false,
)

class MainActivity : ComponentActivity() {
    private lateinit var store: SettingsStore
    private var settings by mutableStateOf(DrowseSettings())
    private var permissions by mutableStateOf(TimerPermissions())
    private var pendingStart: Int? = null
    private var enableOverlayOnReturn = false

    private val onPreferenceChanged = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        val updated = store.read()
        if (updated.theme != settings.theme) updateSystemBars(updated.theme)
        settings = updated
    }

    private val adminRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val minutes = pendingStart
        pendingStart = null
        refreshPermissions()
        if (minutes != null && permissions.forceLock && settings.endAction == TimerEndAction.ForceLock) {
            window.decorView.post { startTimer(minutes) }
        }
    }

    private val overlayRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refreshPermissions()
        if (enableOverlayOnReturn && permissions.overlay) store.setOverlay(true)
        enableOverlayOnReturn = false
    }

    private val notificationRequest = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        refreshPermissions()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = SettingsStore(this)
        settings = store.read()
        updateSystemBars(settings.theme)
        store.preferences.registerOnSharedPreferenceChangeListener(onPreferenceChanged)
        pendingStart = savedInstanceState?.getInt("pendingStart", 0)?.takeIf { it > 0 }
        enableOverlayOnReturn = savedInstanceState?.getBoolean("enableOverlay") ?: false
        setContent {
            val screenLockService by ScreenLockService.connection.collectAsState()
            DrowseApp(
                timer = TimerService.state,
                settings = settings,
                permissions = permissions.copy(screenOff = screenLockService != null),
                onStart = ::startTimer,
                onDuration = store::setDuration,
                onToggle = { send(TimerCommand.TOGGLE) },
                onCancel = { send(TimerCommand.CANCEL) },
                onExtend = { send(TimerCommand.EXTEND, it) },
                onOverlayChange = ::setOverlay,
                onOverlayControlsChange = store::setOverlayControls,
                onWarningChange = store::setWarning,
                onWarningTime = store::setWarningSeconds,
                onEndAction = store::setEndAction,
                onOverlaySize = store::setLargerOverlay,
                onOpacity = store::setOverlayOpacity,
                onTheme = store::setTheme,
                onForceLockPermission = { requestForceLock() },
                onScreenOffPermission = ::openAccessibilitySettings,
                onOverlayPermission = { requestOverlay() },
                onNotificationPermission = ::requestNotifications,
            )
        }
    }

    override fun onStart() {
        super.onStart()
        TimerService.onActivityStarted()
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
    }

    override fun onStop() {
        TimerService.onActivityStopped()
        super.onStop()
    }

    override fun onDestroy() {
        store.preferences.unregisterOnSharedPreferenceChangeListener(onPreferenceChanged)
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("pendingStart", pendingStart ?: 0)
        outState.putBoolean("enableOverlay", enableOverlayOnReturn)
        super.onSaveInstanceState(outState)
    }

    private fun refreshPermissions() {
        permissions = TimerPermissions(canForceLock(), canDrawTimer(), canShowNotifications())
    }

    private fun updateSystemBars(theme: DrowseTheme) {
        val style = when (theme) {
            DrowseTheme.Dark -> SystemBarStyle.dark(Color.TRANSPARENT)
            DrowseTheme.Light -> SystemBarStyle.light(Color.TRANSPARENT, DrowseTheme.Dark.colors.background.toArgb())
        }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    private fun startTimer(minutes: Int) {
        val action = settings.endAction
        if (canUseEndAction(action)) {
            send(TimerCommand.START, minutes)
        } else if (action == TimerEndAction.ForceLock) {
            requestForceLock(minutes)
        } else {
            openAccessibilitySettings()
        }
    }

    private fun send(command: TimerCommand, minutes: Int = 0) {
        val intent = command.intent(this, minutes)
        try {
            if (command == TimerCommand.START) startForegroundService(intent) else startService(intent)
        } catch (_: IllegalStateException) {
            toast("Open Drowse to control the timer.")
        } catch (_: SecurityException) {
            toast("Android blocked the timer command.")
        }
    }

    private fun requestForceLock(minutes: Int? = null) {
        if (canForceLock()) {
            openSettings(Intent(Settings.ACTION_SECURITY_SETTINGS))
            return
        }
        pendingStart = minutes
        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent())
            .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, getString(R.string.admin_explanation))
        try {
            adminRequest.launch(intent)
        } catch (_: ActivityNotFoundException) {
            pendingStart = null
            toast("Screen locking is unavailable on this device.")
        }
    }

    private fun openAccessibilitySettings() {
        openSettings(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun setOverlay(enabled: Boolean) {
        if (enabled && !canDrawTimer()) requestOverlay(enable = true) else store.setOverlay(enabled)
    }

    private fun requestOverlay(enable: Boolean = false) {
        enableOverlayOnReturn = enable
        try {
            overlayRequest.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        } catch (_: ActivityNotFoundException) {
            enableOverlayOnReturn = false
            toast("Overlay settings are unavailable on this device.")
        }
    }

    private fun requestNotifications() {
        val requested = store.preferences.getBoolean("notifications_requested", false)
        if (Build.VERSION.SDK_INT >= 33 && !canShowNotifications() &&
            (!requested || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))
        ) {
            store.preferences.edit().putBoolean("notifications_requested", true).apply()
            notificationRequest.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openSettings(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
        }
    }

    private fun openSettings(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            toast("This Android settings page is unavailable.")
        }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}
