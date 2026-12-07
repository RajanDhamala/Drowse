package local.drowse

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.Button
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
    private var toggle: Button? = null
    private var settings: DrowseSettings? = null
    private var expanded = false
    private var paused = false
    private val colors get() = (settings?.theme ?: DrowseTheme.Dark).colors

    val isShowing: Boolean get() = root != null

    fun show(state: TimerSnapshot, nextSettings: DrowseSettings) {
        val rebuild = settings?.largerOverlay != nextSettings.largerOverlay ||
            settings?.overlayOpacity != nextSettings.overlayOpacity ||
            settings?.theme != nextSettings.theme
        settings = nextSettings
        if (root == null) {
            if (!attach()) return
        } else if (rebuild) {
            render()
        }
        updateReadout(state)
    }

    private fun attach(): Boolean {
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        return try {
            windows.addView(layout, position)
            root = layout
            render()
            true
        } catch (_: WindowManager.BadTokenException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    fun hide() {
        val layout = root ?: return
        root = null
        clock = null
        toggle = null
        expanded = false
        try {
            windows.removeViewImmediate(layout)
        } catch (_: IllegalArgumentException) {
            // Android may already have removed the overlay after permission was revoked.
        }
    }

    private fun updateReadout(state: TimerSnapshot) {
        paused = state.isPaused
        clock?.text = clockText(state.remainingMillis)
        clock?.stateDescriptionCompat(if (paused) "Paused" else "Running")
        toggle?.text = if (paused) "Resume" else "Pause"
    }

    private fun render() {
        val layout = root ?: return
        val style = settings ?: return
        layout.removeAllViews()
        val radius = if (expanded) 24 else 28
        val opacity = (style.overlayOpacity / 100f).coerceIn(0f, 1f)
        val surface = colors.surface.copy(alpha = opacity).toArgb()
        layout.background = rounded(surface, radius, colors.outline.toArgb())
        val padding = dp(if (expanded) 12 else 6)
        layout.setPadding(padding, dp(5), padding, dp(5))

        val body = row()
        val header = row()
        header.addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_drowse)
            setColorFilter(colors.primary.toArgb())
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(dp(28), dp(28)))

        val readout = text(if (expanded || style.largerOverlay) 22f else 15f)
        if (expanded) {
            header.addView(text(15f).apply { setText(R.string.app_name) })
        } else {
            header.addView(readout)
        }
        val description = if (expanded) "Collapse timer" else "Expand timer"
        header.contentDescription = description
        header.setOnClickListener {
            expanded = !expanded
            val previousText = clock?.text
            render()
            clock?.text = previousText
        }
        attachDragging(header)
        body.addView(header)

        if (expanded) {
            body.addView(button("Hide", "Hide floating timer", onHide))
            layout.addView(body)
            layout.addView(readout.apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(5), 0, dp(5))
            })
            val controls = row()
            toggle = button(if (paused) "Resume" else "Pause", action = onToggle).also(controls::addView)
            controls.addView(button("Cancel", action = onCancel))
            layout.addView(controls)
            val extensions = row()
            for (minutes in listOf(5, 10, 15)) {
                extensions.addView(button("+${minutes}m", "Add $minutes minutes") { onExtend(minutes) })
            }
            layout.addView(extensions)
        } else {
            toggle = button(if (paused) "Resume" else "Pause", action = onToggle).also(body::addView)
            body.addView(button("×", "Hide floating timer", onHide))
            layout.addView(body)
        }
        clock = readout
        layout.post { if (root === layout) moveTo(position.x, position.y) }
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

    private fun text(size: Float) = TextView(context).apply {
        setTextColor(colors.onSurface.toArgb())
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setPadding(dp(5), 0, dp(5), 0)
        setSingleLine()
    }

    private fun button(title: String, description: String? = null, action: () -> Unit) =
        Button(context).apply {
            text = title
            contentDescription = description
            isAllCaps = false
            setTextColor(colors.onSecondaryContainer.toArgb())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            minHeight = dp(44)
            minimumHeight = dp(44)
            minWidth = dp(44)
            minimumWidth = dp(44)
            setPadding(dp(8), 0, dp(8), 0)
            background = rounded(colors.secondaryContainer.toArgb(), 18)
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { setMargins(dp(3), dp(2), 0, dp(2)) }
            setOnClickListener { action() }
        }

    private fun rounded(color: Int, radius: Int, border: Int? = null) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        if (border != null) setStroke(dp(1), border)
    }

    private fun TextView.stateDescriptionCompat(description: String) {
        if (Build.VERSION.SDK_INT >= 30) stateDescription = description
    }

    private fun dp(value: Int) = (value * context.resources.displayMetrics.density).roundToInt()
}
