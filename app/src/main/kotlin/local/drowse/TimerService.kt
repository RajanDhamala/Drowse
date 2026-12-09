package local.drowse

import android.app.Service
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal enum class TimerCommand {
    START, TOGGLE, EXTEND, CANCEL;

    fun intent(context: Context, minutes: Int = 0) =
        Intent(context, TimerService::class.java).setAction(name).putExtra("minutes", minutes)
}

class TimerService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val tick = Runnable { refresh() }

    private lateinit var store: SettingsStore
    private lateinit var settings: DrowseSettings
    private lateinit var notifications: TimerNotifications
    private lateinit var overlay: TimerOverlay
    private var countdown: Countdown? = null
    private var warningSent = false
    private val onPreferenceChanged = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        val next = store.read()
        if (!next.warningEnabled) notifications.clearWarning()
        val endActionChanged = settings.endAction != next.endAction
        settings = next
        refresh(updateNotification = endActionChanged)
    }

    override fun onCreate() {
        super.onCreate()
        store = SettingsStore(this)
        settings = store.read()
        notifications = TimerNotifications(this)
        overlay = TimerOverlay(
            serviceContext = this,
            onToggle = { control(TimerCommand.TOGGLE) },
            onCancel = { control(TimerCommand.CANCEL) },
            onExtend = { control(TimerCommand.EXTEND, it) },
            onHide = { store.setOverlay(false) },
        )
        store.preferences.registerOnSharedPreferenceChangeListener(onPreferenceChanged)
        scope.launch { startedActivities.collect { refresh() } }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val command = TimerCommand.entries.firstOrNull { it.name == intent?.action }
        val minutes = intent?.getIntExtra("minutes", 0) ?: 0
        when {
            command == TimerCommand.START -> start(minutes)
            countdown == null -> stopSelf(startId)
            command != null -> control(command, minutes)
        }
        return START_NOT_STICKY
    }

    private fun start(minutes: Int) {
        if (countdown != null) return
        val millis = minutes.coerceIn(1, MAX_DURATION_MINUTES) * MINUTE
        val notification = notifications.countdown(TimerSnapshot(millis, millis, false), settings.endAction)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(TimerNotifications.COUNTDOWN_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(TimerNotifications.COUNTDOWN_ID, notification)
        }
        if (minutes !in 1..MAX_DURATION_MINUTES || !canUseEndAction(settings.endAction)) {
            toast("Open Drowse to set up the timer’s end action.")
            finishTimer()
            return
        }
        countdown = Countdown.start(SystemClock.elapsedRealtime(), millis)
        warningSent = false
        refresh()
    }

    private fun control(command: TimerCommand, minutes: Int = 0) {
        val current = countdown ?: return
        if (command == TimerCommand.CANCEL) {
            finishTimer()
            return
        }

        val now = SystemClock.elapsedRealtime()
        if (current.remainingAt(now) == 0L) {
            expire()
            return
        }

        val updated = when (command) {
            TimerCommand.TOGGLE -> if (current.isPaused) current.resume(now) else current.pause(now)
            TimerCommand.EXTEND -> current.extend(now, minutes.coerceIn(0, MAX_DURATION_MINUTES) * MINUTE)
            else -> current
        }
        countdown = updated
        val warningMillis = settings.warningSeconds * 1_000L
        if (updated.remainingAt(now) > warningMillis) warningSent = false
        notifications.clearWarning()
        refresh(updateNotification = true)
    }

    private fun refresh(updateNotification: Boolean = false) {
        handler.removeCallbacks(tick)
        val current = countdown ?: return
        val snapshot = current.snapshotAt(SystemClock.elapsedRealtime())
        val remaining = snapshot.remainingMillis
        if (remaining == 0L) {
            expire()
            return
        }

        mutableState.value = snapshot
        if (updateNotification) notifications.update(snapshot, settings.endAction)
        val activityVisible = startedActivities.value > 0
        if (!activityVisible && settings.overlayEnabled && canDrawTimer()) {
            overlay.show(snapshot, settings)
        } else {
            overlay.hide()
        }
        if (current.isPaused) return

        val warningMillis = settings.warningSeconds * 1_000L
        if (settings.warningEnabled && !warningSent && remaining <= warningMillis) {
            warningSent = true
            notifications.warn(remaining)
            vibrateWarning()
        }
        var delay = remaining
        if (settings.warningEnabled && !warningSent) {
            delay = minOf(delay, remaining - warningMillis)
        }
        if (activityVisible || overlay.isShowing) {
            val untilNextSecond = (remaining - 1) % 1_000 + 1
            delay = minOf(delay, untilNextSecond)
        }
        handler.postDelayed(tick, delay)
    }

    private fun expire() {
        finishTimer()
        when (settings.endAction) {
            TimerEndAction.ScreenOff -> if (!ScreenLockService.turnScreenOff()) {
                toast("Timer ended. Drowse couldn’t turn off the screen.")
            }
            TimerEndAction.ForceLock -> try {
                getSystemService(DevicePolicyManager::class.java).lockNow()
            } catch (_: SecurityException) {
                toast("Timer ended. Force lock access is off.")
            }
            TimerEndAction.FinishOnly -> Unit
        }
    }

    private fun finishTimer() {
        countdown = null
        handler.removeCallbacks(tick)
        mutableState.value = null
        overlay.hide()
        notifications.clearWarning()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    @Suppress("DEPRECATION")
    private fun vibrateWarning() {
        val vibrator = if (Build.VERSION.SDK_INT >= 31) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            getSystemService(Vibrator::class.java)
        }
        if (vibrator.hasVibrator()) {
            vibrator.vibrate(VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    override fun onDestroy() {
        store.preferences.unregisterOnSharedPreferenceChangeListener(onPreferenceChanged)
        scope.cancel()
        handler.removeCallbacks(tick)
        overlay.hide()
        notifications.clearWarning()
        mutableState.value = null
        super.onDestroy()
    }

    companion object {
        private val mutableState = MutableStateFlow<TimerSnapshot?>(null)
        internal val state = mutableState.asStateFlow()
        private val startedActivities = MutableStateFlow(0)

        internal fun onActivityStarted() {
            startedActivities.value += 1
        }

        internal fun onActivityStopped() {
            startedActivities.value -= 1
        }
    }
}
