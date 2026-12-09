package local.drowse

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.hardware.display.DisplayManager
import android.hardware.input.InputManager
import android.os.Build
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.math.roundToInt

@SuppressLint("RtlHardcoded") // Drag offsets use physical screen coordinates.
internal class TimerOverlay(
    serviceContext: Context,
    private val onToggle: () -> Unit,
    private val onCancel: () -> Unit,
    private val onExtend: (Int) -> Unit,
    private val onHide: () -> Unit,
) {
    private val context by lazy {
        if (Build.VERSION.SDK_INT >= 30) {
            val display = serviceContext.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
                ?: return@lazy serviceContext
            serviceContext.createDisplayContext(display)
                .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        } else {
            serviceContext
        }
    }
    private val windows by lazy { context.getSystemService(WindowManager::class.java) }
    private val position by lazy {
        WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = dp(16)
            y = dp(70)
            title = "Drowse floating timer"
        }
    }

    private var root: LinearLayout? = null
    private var clock: TextView? = null
    private var toggle: ImageButton? = null
    private var settings: DrowseSettings? = null
    private var snapshot: TimerSnapshot? = null
    private var expanded = false
    private val colors get() = (settings?.theme ?: DrowseTheme.Dark).colors

    val isShowing: Boolean get() = root != null

    fun show(state: TimerSnapshot, nextSettings: DrowseSettings) {
        val rebuild = settings?.largerOverlay != nextSettings.largerOverlay ||
            settings?.overlayOpacity != nextSettings.overlayOpacity ||
            settings?.theme != nextSettings.theme ||
            settings?.overlayControlsEnabled != nextSettings.overlayControlsEnabled
        settings = nextSettings
        snapshot = state
        if (!nextSettings.overlayControlsEnabled) expanded = false
        if (rebuild) updateWindowStyle(nextSettings)
        if (root == null) {
            attach()
        } else if (rebuild) {
            render()
        } else {
            updateReadout(state)
        }
    }

    private fun updateWindowStyle(style: DrowseSettings) {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        var opacity = (style.overlayOpacity / 100f).coerceIn(0.70f, 1f)
        if (!style.overlayControlsEnabled) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Android blocks taps below an overlay that exceeds this window opacity limit.
                val input = context.getSystemService(InputManager::class.java)
                opacity = opacity.coerceAtMost(input.maximumObscuringOpacityForTouch)
            }
        }
        if (position.flags == flags && position.alpha == opacity) return
        position.flags = flags
        position.alpha = opacity
        root?.let { windows.updateViewLayout(it, position) }
    }

    private fun attach() {
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            gravity = Gravity.CENTER_HORIZONTAL
            addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                if (root === this) moveTo(position.x, position.y)
            }
        }
        try {
            windows.addView(layout, position)
        } catch (_: WindowManager.BadTokenException) {
            return
        } catch (_: SecurityException) {
            return
        }
        root = layout
        render()
    }

    fun hide() {
        val layout = root ?: return
        root = null
        clock = null
        toggle = null
        snapshot = null
        expanded = false
        try {
            windows.removeViewImmediate(layout)
        } catch (_: IllegalArgumentException) {
            // Android may already have removed the overlay after permission was revoked.
        }
    }

    private fun updateReadout(state: TimerSnapshot) {
        val paused = state.isPaused
        clock?.apply {
            val remaining = clockText(state.remainingMillis)
            if (text != remaining) text = remaining
            val textColor = (if (paused) colors.onSurfaceVariant else colors.onSurface).toArgb()
            if (currentTextColor != textColor) setTextColor(textColor)
            if (Build.VERSION.SDK_INT >= 30) {
                val status = if (paused) "Paused" else "Running"
                if (stateDescription != status) stateDescription = status
            }
        }
        toggle?.apply {
            val label = if (paused) "Resume" else "Pause"
            if (contentDescription != label) {
                setImageResource(if (paused) R.drawable.ic_play else R.drawable.ic_pause)
                contentDescription = label
                tooltipText = label
            }
        }
    }

    private fun render() {
        val layout = root ?: return
        val style = settings ?: return
        val state = snapshot ?: return
        layout.removeAllViews()
        val radius = if (expanded) 24 else 28
        layout.background = rounded(colors.surface.toArgb(), radius, colors.outlineVariant.toArgb())
        val padding = dp(if (expanded) 8 else 0)
        layout.setPadding(padding, padding, padding, padding)

        val size = if (expanded || style.largerOverlay) 22f else 16f
        clock = createReadout(size, style.overlayControlsEnabled).also(layout::addView)
        toggle = null

        if (expanded) {
            val controls = row()
            toggle = iconButton(
                if (state.isPaused) R.drawable.ic_play else R.drawable.ic_pause,
                if (state.isPaused) "Resume" else "Pause",
                onToggle,
            ).also(controls::addView)
            controls.addView(iconButton(R.drawable.ic_stop, "End timer", onCancel))
            controls.addView(iconButton(R.drawable.ic_visibility_off, "Hide overlay", onHide))
            controls.addView(iconButton(R.drawable.ic_expand_less, "Collapse controls", ::toggleControls))
            layout.addView(controls)

            val extensions = row()
            for (minutes in listOf(5, 10, 15)) {
                extensions.addView(addTimeButton(minutes))
            }
            layout.addView(extensions)
        }
        updateReadout(state)
    }

    private fun toggleControls() {
        if (settings?.overlayControlsEnabled != true) return
        expanded = !expanded
        render()
    }

    private fun createReadout(size: Float, controlsEnabled: Boolean) = TextView(context).apply {
        gravity = Gravity.CENTER
        minWidth = dp(48)
        minHeight = dp(48)
        setPadding(dp(14), 0, dp(14), 0)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        fontFeatureSettings = "'tnum'"
        setSingleLine()
        if (controlsEnabled) {
            setOnClickListener { toggleControls() }
            val actionLabel = if (expanded) "Collapse timer controls" else "Show timer controls"
            accessibilityDelegate = object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    info.className = Button::class.java.name
                    info.addAction(AccessibilityAction(AccessibilityAction.ACTION_CLICK.id, actionLabel))
                }
            }
            attachDragging(this)
        }
    }

    private fun attachDragging(header: View) {
        val slop = ViewConfiguration.get(context).scaledTouchSlop
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var dragging = false
        header.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    touchX = event.rawX
                    touchY = event.rawY
                    startX = position.x
                    startY = position.y
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchX
                    val dy = event.rawY - touchY
                    dragging = dragging || abs(dx) > slop || abs(dy) > slop
                    if (dragging) moveTo(startX + dx.roundToInt(), startY + dy.roundToInt())
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragging) view.performClick()
                    true
                }
                MotionEvent.ACTION_CANCEL -> true
                else -> false
            }
        }
    }

    private fun moveTo(x: Int, y: Int) {
        val layout = root ?: return
        if (!layout.isAttachedToWindow) return
        val metrics = context.resources.displayMetrics
        val width = if (Build.VERSION.SDK_INT >= 30) windows.currentWindowMetrics.bounds.width() else metrics.widthPixels
        val height = if (Build.VERSION.SDK_INT >= 30) windows.currentWindowMetrics.bounds.height() else metrics.heightPixels
        val nextX = x.coerceIn(0, (width - layout.width).coerceAtLeast(0))
        val nextY = y.coerceIn(0, (height - layout.height).coerceAtLeast(0))
        if (position.x == nextX && position.y == nextY) return
        position.x = nextX
        position.y = nextY
        windows.updateViewLayout(layout, position)
    }

    private fun row() = LinearLayout(context).apply {
        gravity = Gravity.CENTER
        orientation = LinearLayout.HORIZONTAL
    }

    private fun iconButton(icon: Int, description: String, action: () -> Unit) = ImageButton(context).apply {
        setImageResource(icon)
        imageTintList = ColorStateList.valueOf(colors.onSecondaryContainer.toArgb())
        scaleType = ImageView.ScaleType.FIT_CENTER
        setPadding(dp(13), dp(13), dp(13), dp(13))
        styleControl(dp(48), dp(48), description, action)
    }

    private fun addTimeButton(minutes: Int) = Button(context).apply {
        val tint = colors.onSecondaryContainer.toArgb()
        text = minutes.toString()
        setTextColor(tint)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        minWidth = dp(56)
        minimumWidth = dp(56)
        minHeight = dp(48)
        minimumHeight = dp(48)
        setPadding(dp(9), 0, dp(9), 0)
        val plus = context.getDrawable(R.drawable.ic_add)?.mutate()?.apply {
            setTint(tint)
            setBounds(0, 0, dp(16), dp(16))
        }
        compoundDrawablePadding = dp(2)
        setCompoundDrawablesRelative(plus, null, null, null)
        styleControl(-2, -2, "Add $minutes minutes") { onExtend(minutes) }
    }

    private fun View.styleControl(width: Int, height: Int, description: String, action: () -> Unit) {
        contentDescription = description
        tooltipText = description
        stateListAnimator = null
        backgroundTintList = null
        background = RippleDrawable(
            ColorStateList.valueOf(colors.onSecondaryContainer.copy(alpha = 0.14f).toArgb()),
            rounded(colors.secondaryContainer.toArgb(), 16),
            null,
        )
        layoutParams = LinearLayout.LayoutParams(width, height).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) }
        setOnClickListener { action() }
    }

    private fun rounded(color: Int, radius: Int, border: Int? = null) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        if (border != null) setStroke(dp(1), border)
    }

    private fun dp(value: Int) = (value * context.resources.displayMetrics.density).roundToInt()
}
