package com.quranpedia.android

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes

object Ui {
    fun dp(c: Context, v: Int): Int = (v * c.resources.displayMetrics.density).toInt()
    fun sp(c: Context, v: Float): Float = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, c.resources.displayMetrics)

    fun color(c: Context, res: Int): Int = c.getColor(res)

    fun rounded(c: Context, fill: Int, stroke: Int = 0, strokeColor: Int = 0, radius: Int = 20): GradientDrawable {
        val d = GradientDrawable()
        d.shape = GradientDrawable.RECTANGLE
        d.cornerRadius = dp(c, radius).toFloat()
        d.setColor(fill)
        if (stroke > 0) d.setStroke(dp(c, stroke), strokeColor)
        return d
    }

    fun pill(c: Context, fill: Int, radius: Int = 28): GradientDrawable = rounded(c, fill, 0, 0, radius)

    fun tv(c: Context, text: String, size: Float = 14f, color: Int = color(c, R.color.text_primary), bold: Boolean = false): TextView {
        val t = TextView(c)
        t.text = text
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        t.setTextColor(color)
        t.setLineSpacing(dp(c, 3).toFloat(), 1f)
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        t.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        return t
    }

    fun icon(c: Context, @DrawableRes res: Int, sizeDp: Int = 24, tint: Int? = null): ImageView {
        val iv = ImageView(c)
        iv.setImageResource(res)
        if (tint != null) iv.setColorFilter(tint)
        val sz = dp(c, sizeDp)
        iv.layoutParams = LinearLayout.LayoutParams(sz, sz)
        iv.scaleType = ImageView.ScaleType.CENTER_INSIDE
        iv.contentDescription = c.getString(R.string.app_name)
        return iv
    }

    fun card(c: Context): LinearLayout {
        val ll = LinearLayout(c)
        ll.orientation = LinearLayout.VERTICAL
        ll.setBackgroundResource(R.drawable.bg_card_white)
        val p = dp(c, 16)
        ll.setPadding(p, p, p, p)
        ll.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(c, 12)
        }
        return ll
    }

    fun geoCard(c: Context): LinearLayout {
        val ll = LinearLayout(c)
        ll.orientation = LinearLayout.HORIZONTAL
        ll.gravity = Gravity.CENTER_VERTICAL
        ll.setBackgroundResource(R.drawable.bg_card_geo)
        val p = dp(c, 14)
        ll.setPadding(p, p, p, p)
        ll.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(c, 10)
        }
        return ll
    }

    fun row(c: Context, gravity: Int = Gravity.CENTER_VERTICAL): LinearLayout {
        val ll = LinearLayout(c)
        ll.orientation = LinearLayout.HORIZONTAL
        ll.gravity = gravity
        ll.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        return ll
    }

    fun btn(c: Context, label: String, bg: Int = R.color.cta, textColor: Int = Color.WHITE,
            radius: Int = 28, size: Float = 15f): TextView {
        val t = TextView(c)
        t.text = label
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        t.setTextColor(textColor)
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        t.gravity = Gravity.CENTER
        t.background = pill(c, color(c, bg), radius)
        t.minHeight = dp(c, 48)
        t.setPadding(dp(c, 18), dp(c, 12), dp(c, 18), dp(c, 12))
        t.isClickable = true
        t.isFocusable = true
        return t
    }

    fun edit(c: Context, hint: String, input: Int = InputType.TYPE_CLASS_TEXT): EditText {
        val e = EditText(c)
        e.hint = hint
        e.inputType = input
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        e.setBackgroundResource(R.drawable.bg_input)
        e.setPadding(dp(c, 12), dp(c, 12), dp(c, 12), dp(c, 12))
        e.minHeight = dp(c, 48)
        e.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(c, 10)
        }
        return e
    }

    fun section(c: Context, title: String, action: String? = null, onAction: (() -> Unit)? = null): LinearLayout {
        val r = row(c)
        val t = tv(c, title, 16f, color(c, R.color.text_primary), true)
        t.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        r.addView(t)
        if (action != null) {
            val a = tv(c, action, 13f, color(c, R.color.primary), true)
            a.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            a.setPadding(dp(c, 8), dp(c, 8), 0, dp(c, 8))
            a.setOnClickListener { onAction?.invoke() }
            r.addView(a)
        }
        r.setPadding(0, dp(c, 4), 0, dp(c, 8))
        return r
    }

    fun divider(c: Context): View {
        val v = View(c)
        v.setBackgroundColor(color(c, R.color.divider))
        v.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 1)).apply {
            topMargin = dp(c, 8); bottomMargin = dp(c, 8)
        }
        return v
    }

    fun vSpace(c: Context, h: Int): View {
        val v = View(c)
        v.layoutParams = LinearLayout.LayoutParams(1, dp(c, h))
        return v
    }

    fun hSpace(c: Context, w: Int): View {
        val v = View(c)
        v.layoutParams = LinearLayout.LayoutParams(dp(c, w), 1)
        return v
    }

    fun clickable(v: View, minDp: Int = 48, block: () -> Unit) {
        v.isClickable = true
        v.isFocusable = true
        v.minimumHeight = dp(v.context, minDp)
        v.setOnClickListener { block() }
    }
}
