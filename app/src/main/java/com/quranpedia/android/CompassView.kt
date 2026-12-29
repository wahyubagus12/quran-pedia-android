package com.quranpedia.android

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

class CompassView(context: Context) : View(context) {
    var qibla: Float = 295f
    var headingProvider: (() -> Float)? = null
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EAF4EE") }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0B6B46"); style = Paint.Style.STROKE; strokeWidth = 6f
    }
    private val needlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D95B4A") }
    private val northPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#11241C"); textSize = 34f; textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#556B61"); strokeWidth = 3f }
    private val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B6B46") }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        val cx = w / 2f; val cy = h / 2f
        val r = (minOf(w, h) / 2f) - 16f
        canvas.drawCircle(cx, cy, r, bgPaint)
        canvas.drawCircle(cx, cy, r, ringPaint)
        val heading = try { headingProvider?.invoke() ?: 0f } catch (e: Exception) { 0f }
        val degPerTick = 30f
        for (i in 0 until 12) {
            val ang = Math.toRadians((i * degPerTick - heading).toDouble())
            val sx = cx + (r - 10f) * cos(ang).toFloat()
            val sy = cy + (r - 10f) * sin(ang).toFloat()
            val ex = cx + (r - (if (i % 3 == 0) 26f else 16f)) * cos(ang).toFloat()
            val ey = cy + (r - (if (i % 3 == 0) 26f else 16f)) * sin(ang).toFloat()
            canvas.drawLine(sx, sy, ex, ey, tickPaint)
        }
        val northAng = Math.toRadians((-heading - 90f).toDouble())
        canvas.drawText("N", cx + (r - 46f) * cos(northAng).toFloat(), cy + (r - 46f) * sin(northAng).toFloat() + 12f, northPaint)
        val qAng = Math.toRadians((qibla - heading - 90f).toDouble())
        val tipX = cx + (r - 30f) * cos(qAng).toFloat()
        val tipY = cy + (r - 30f) * sin(qAng).toFloat()
        val backX = cx - 70f * cos(qAng).toFloat()
        val backY = cy - 70f * sin(qAng).toFloat()
        val perp = qAng + Math.PI / 2
        val px = 18f * cos(perp).toFloat()
        val py = 18f * sin(perp).toFloat()
        val path = android.graphics.Path()
        path.moveTo(tipX, tipY)
        path.lineTo(backX + px, backY + py)
        path.lineTo(backX - px, backY - py)
        path.close()
        canvas.drawPath(path, needlePaint)
        canvas.drawCircle(cx, cy, 18f, centerPaint)
        // qibla marker
        val mkX = cx + (r - 44f) * cos(qAng).toFloat()
        val mkY = cy + (r - 44f) * sin(qAng).toFloat()
        canvas.drawCircle(mkX, mkY, 10f, centerPaint)
    }
}
