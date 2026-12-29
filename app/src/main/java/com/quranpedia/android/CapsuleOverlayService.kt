package com.quranpedia.android

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

class CapsuleOverlayService : Service() {
    private var view: View? = null
    private var wm: WindowManager? = null
    private var params: WindowManager.LayoutParams? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        try {
            val prefs = Prefs(this)
            wm = getSystemService(WINDOW_SERVICE) as? WindowManager
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = Ui.dp(this@CapsuleOverlayService, 24)
            }
            val widthPct = prefs.capsulePercent.coerceIn(55, 100)
            val screenW = resources.displayMetrics.widthPixels
            val content = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_mini_player)
                setPadding(Ui.dp(this@CapsuleOverlayService, 12), Ui.dp(this@CapsuleOverlayService, 8), Ui.dp(this@CapsuleOverlayService, 12), Ui.dp(this@CapsuleOverlayService, 8))
            }
            val title = TextView(this).apply {
                text = if (PlayerService.currentSurahName.isNotEmpty()) PlayerService.currentSurahName else getString(R.string.now_playing)
                setTextColor(0xFFFFFFFF.toInt())
                textSize = 13f
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            content.addView(title, LinearLayout.LayoutParams((screenW * widthPct / 100).coerceAtLeast(Ui.dp(this, 120)), LinearLayout.LayoutParams.WRAP_CONTENT))
            params = lp
            view = content
            wm?.addView(content, lp)
            var downX = 0f
            var downY = 0f
            content.setOnTouchListener { _, ev ->
                when (ev.action) {
                    MotionEvent.ACTION_DOWN -> { downX = ev.rawX; downY = ev.rawY; true }
                    MotionEvent.ACTION_MOVE -> {
                        lp.x = (ev.rawX - downX).toInt()
                        lp.y = (ev.rawY - downY).toInt().coerceAtLeast(0)
                        try { wm?.updateViewLayout(content, lp) } catch (e: Exception) { }
                        true
                    }
                    else -> false
                }
            }
        } catch (e: Exception) { stopSelf() }
    }

    override fun onDestroy() {
        try { view?.let { wm?.removeView(it) } } catch (e: Exception) { }
        view = null
        super.onDestroy()
    }
}
