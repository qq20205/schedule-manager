package org.doubao.schedule

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.TextView

object Ui {
    const val BG = "#0E1014"
    const val CARD = "#171B24"
    const val CARD2 = "#1F2530"
    const val SURFACE = "#161A22"
    const val SURFACE2 = "#1F2530"
    const val LINE = "#232936"
    const val ACCENT = "#6C9BFF"
    const val TEXT = "#E9ECF1"
    const val MUTED = "#8B93A1"
    const val OK = "#3DDC84"
    const val BAD = "#FF6B6B"
    const val WARN = "#FFC65C"
    const val ROW_SEL = "#1B2637"

    fun dp(ctx: Context, v: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics).toInt()

    fun rounded(color: String, radiusDp: Float, ctx: Context): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(Color.parseColor(color))
        d.cornerRadius = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, radiusDp, ctx.resources.displayMetrics
        )
        return d
    }

    fun label(
        ctx: Context,
        text: String,
        sizeSp: Float = 13f,
        color: String = TEXT,
        bold: Boolean = false
    ): TextView {
        val t = TextView(ctx)
        t.text = text
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        t.setTextColor(Color.parseColor(color))
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD)
        return t
    }

    fun muted(ctx: Context, text: String, sizeSp: Float = 12f): TextView =
        label(ctx, text, sizeSp, MUTED, false)

    fun button(ctx: Context, text: String, primary: Boolean = false): TextView {
        val b = TextView(ctx)
        b.text = text
        b.gravity = Gravity.CENTER
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        b.setTextColor(Color.parseColor(if (primary) "#FFFFFF" else TEXT))
        b.background = rounded(if (primary) "#2F6FDC" else SURFACE2, 18f, ctx)
        b.setPadding(dp(ctx, 16f), dp(ctx, 9f), dp(ctx, 16f), dp(ctx, 9f))
        b.isClickable = true
        b.isFocusable = true
        return b
    }

    fun circle(
        ctx: Context,
        text: String,
        sizeDp: Float = 36f,
        bg: String = SURFACE2,
        fg: String = TEXT,
        sizeSp: Float = 15f
    ): TextView {
        val t = TextView(ctx)
        t.text = text
        t.gravity = Gravity.CENTER
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        t.setTextColor(Color.parseColor(fg))
        t.background = rounded(bg, sizeDp / 2f, ctx)
        t.layoutParams = LinearLayout.LayoutParams(dp(ctx, sizeDp), dp(ctx, sizeDp))
        t.isClickable = true
        return t
    }

    fun divider(ctx: Context): View {
        val v = View(ctx)
        v.setBackgroundColor(Color.parseColor(LINE))
        v.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 1f))
        return v
    }

    fun space(ctx: Context, h: Int): View {
        val v = View(ctx)
        v.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, h.toFloat()))
        return v
    }

    fun onSystemBarInsets(view: View, cb: (top: Int, bottom: Int) -> Unit) {
        view.setOnApplyWindowInsetsListener { _, insets ->
            val t: Int
            val b: Int
            if (Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars())
                t = bars.top
                b = bars.bottom
            } else {
                @Suppress("DEPRECATION")
                t = insets.systemWindowInsetTop
                @Suppress("DEPRECATION")
                b = insets.systemWindowInsetBottom
            }
            cb(t, b)
            insets
        }
        view.requestApplyInsets()
    }
}
