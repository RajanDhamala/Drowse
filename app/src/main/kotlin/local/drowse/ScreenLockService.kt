package local.drowse

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class ScreenLockService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        connectedService.value = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        connectedService.compareAndSet(this, null)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        connectedService.compareAndSet(this, null)
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    companion object {
        private val connectedService = MutableStateFlow<ScreenLockService?>(null)
        internal val connection = connectedService.asStateFlow()

        internal fun turnScreenOff(): Boolean =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                connection.value?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) == true
    }
}
