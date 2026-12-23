package io.github.odlaver.tepi

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.DecelerateInterpolator
import android.widget.Switch

// One switch look on every brand
@SuppressLint("ViewConstructor")
class Flip(context: Context, private val ink: Int, private val paper: Int, start: Boolean) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = resources.displayMetrics.density
    private var at = if (start) 1f else 0f
    private var run: ValueAnimator? = null

    var on = start
        private set

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    // The whole row acts as switch
    fun drive(row: View, set: (Boolean) -> Unit) {
        row.setOnClickListener {
            flip()
            row.performHapticFeedback(if (Build.VERSION.SDK_INT < 34) HapticFeedbackConstants.VIRTUAL_KEY
                else if (on) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF)
            tell(row)
            set(on)
        }
        row.accessibilityDelegate = object : AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.className = Switch::class.java.name
                info.isCheckable = true
                @Suppress("DEPRECATION")
                info.isChecked = on
            }
        }
        tell(row)
    }

    private fun tell(row: View) {
        if (Build.VERSION.SDK_INT >= 30) row.stateDescription = context.getString(if (on) R.string.on else R.string.off)
    }

    private fun flip() {
        on = !on
        run?.cancel()
        run = ValueAnimator.ofFloat(at, if (on) 1f else 0f).apply {
            duration = TIME
            interpolator = DecelerateInterpolator(1.8f)
            addUpdateListener { at = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        run?.end()
        super.onDetachedFromWindow()
    }

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension((44 * d).toInt(), (26 * d).toInt())

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val r = h / 2
        p.style = Paint.Style.FILL
        p.color = fade(ink, 0.12f + 0.88f * at)
        c.drawRoundRect(0f, 0f, w, h, r, r, p)
        if (at < 1f) {
            val half = 0.75f * d
            p.style = Paint.Style.STROKE
            p.strokeWidth = half * 2
            p.color = fade(ink, 0.55f * (1 - at))
            c.drawRoundRect(half, half, w - half, h - half, r - half, r - half, p)
            p.style = Paint.Style.FILL
        }
        // Knob grows as it turns on
        p.color = mix(fade(ink, 0.75f), paper, at)
        c.drawCircle(r + (w - h) * at, r, (7 + 3 * at) * d, p)
    }

    private fun fade(c: Int, a: Float) = (c and 0xFFFFFF) or ((a * 255).toInt() shl 24)

    private fun mix(a: Int, b: Int, k: Float) = Color.argb(
        (Color.alpha(a) * (1 - k) + Color.alpha(b) * k).toInt(),
        (Color.red(a) * (1 - k) + Color.red(b) * k).toInt(),
        (Color.green(a) * (1 - k) + Color.green(b) * k).toInt(),
        (Color.blue(a) * (1 - k) + Color.blue(b) * k).toInt(),
    )

    companion object {
        const val TIME = 200L
    }
}
