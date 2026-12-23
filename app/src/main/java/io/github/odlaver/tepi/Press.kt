package io.github.odlaver.tepi

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.StateListDrawable
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button

// Button for touch, keyboard, and TalkBack
fun View.press(radiusDp: Float, ring: Int, act: () -> Unit) {
    val d = resources.displayMetrics.density
    val thick = (2 * d).toInt()
    val line = GradientDrawable().apply { setColor(Color.TRANSPARENT); setStroke(thick, ring); cornerRadius = maxOf(4f, radiusDp - 2f) * d }
    isFocusable = true
    foreground = StateListDrawable().apply { addState(intArrayOf(android.R.attr.state_focused), InsetDrawable(line, thick)) }
    accessibilityDelegate = AsButton
    setOnClickListener { act() }
}

private object AsButton : View.AccessibilityDelegate() {
    override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(host, info)
        info.className = Button::class.java.name
    }
}
