package local.drowse

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

internal class TimerNotifications(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    init {
        manager.createNotificationChannel(
            NotificationChannel(COUNTDOWN_CHANNEL, "Sleep timer", NotificationManager.IMPORTANCE_LOW),
        )
        manager.createNotificationChannel(
            NotificationChannel(WARNING_CHANNEL, "Timer warning", NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null)
            },
        )
    }

    fun countdown(state: TimerSnapshot, endAction: TimerEndAction): Notification {
        val builder = base(COUNTDOWN_CHANNEL)
            .setContentTitle(if (state.isPaused) "Sleep timer paused" else "Sleep timer running")
            .setContentText(
                if (state.isPaused) "${clockText(state.remainingMillis)} remaining"
                else when (endAction) {
                    TimerEndAction.ScreenOff -> "The screen will turn off when the timer ends."
                    TimerEndAction.ForceLock -> "You’ll need your PIN, pattern, or password after the timer ends."
                    TimerEndAction.FinishOnly -> "The screen will stay as it is."
                },
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(action(if (state.isPaused) "Resume" else "Pause", TimerCommand.TOGGLE, 1))
            .addAction(action("+5 min", TimerCommand.EXTEND, 2, 5))
            .addAction(action("Cancel", TimerCommand.CANCEL, 3))

        if (!state.isPaused) {
            builder
                .setWhen(System.currentTimeMillis() + state.remainingMillis)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        } else {
            builder.setShowWhen(false)
        }
        if (Build.VERSION.SDK_INT >= 31) {
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }
        return builder.build()
    }

    fun update(state: TimerSnapshot, endAction: TimerEndAction) = manager.notify(COUNTDOWN_ID, countdown(state, endAction))

    fun warn(remainingMillis: Long) {
        if (!context.canShowNotifications()) return
        manager.notify(
            WARNING_ID,
            base(WARNING_CHANNEL)
                .setContentTitle("Sleep timer ending soon")
                .setContentText("${clockText(remainingMillis)} remaining")
                .setAutoCancel(true)
                .setShowWhen(false)
                .setTimeoutAfter(remainingMillis)
                .build(),
        )
    }

    fun clearWarning() = manager.cancel(WARNING_ID)

    private fun base(channel: String) = Notification.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_timer_notification)
        .setContentIntent(
            PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        )

    private fun action(title: String, command: TimerCommand, id: Int, minutes: Int = 0): Notification.Action {
        val pending = PendingIntent.getService(
            context, id, command.intent(context, minutes),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Action.Builder(null, title, pending).build()
    }

    companion object {
        const val COUNTDOWN_ID = 1
        private const val WARNING_ID = 2
        private const val COUNTDOWN_CHANNEL = "sleep_timer"
        private const val WARNING_CHANNEL = "pre_lock_warning"
    }
}
