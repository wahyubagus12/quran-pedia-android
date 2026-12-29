package com.quranpedia.android

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity(), SensorEventListener {
    private lateinit var prefs: Prefs
    private lateinit var db: Db
    private lateinit var contentHost: FrameLayout
    private lateinit var navBar: LinearLayout
    private lateinit var miniPlayer: LinearLayout
    private var currentTab = 0
    private var currentSub = 0
    private val handler = Handler(Looper.getMainLooper())
    private var compassDeg = 0f
    private var sensorReady = false
    private var kiblatView: LinearLayout? = null
    private var ticker: Runnable? = null

    private val tabs = intArrayOf(R.string.tab_dzikir, R.string.tab_quran, R.string.tab_shalat, R.string.tab_settings)
    private val tabIcons = intArrayOf(R.drawable.ic_dzikir, R.drawable.ic_quran, R.drawable.ic_shalat, R.drawable.ic_settings)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this); db = Db(this)
        applyTheme(prefs)
        prefs.setLang(this, prefs.language)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(bgColor())

        contentHost = FrameLayout(this)
        contentHost.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        root.addView(contentHost)

        navBar = LinearLayout(this)
        navBar.orientation = LinearLayout.HORIZONTAL
        navBar.gravity = Gravity.CENTER_VERTICAL
        navBar.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            leftMargin = Ui.dp(this@MainActivity, 12); rightMargin = Ui.dp(this@MainActivity, 12); bottomMargin = Ui.dp(this@MainActivity, 12)
        }

        miniPlayer = buildMiniPlayer()
        miniPlayer.visibility = View.GONE
        root.addView(miniPlayer)

        root.addView(navBar)

        setContentView(root)
        root.setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(0, insets.systemWindowInsetTop, 0, insets.systemWindowInsetBottom)
            insets
        }
        window.decorView.setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(0, insets.systemWindowInsetTop, 0, insets.systemWindowInsetBottom)
            insets
        }

        val startTab = intent.getIntExtra("tab", 0)
        selectTab(startTab.coerceIn(0, 3))
        if (!prefs.onboardingDone) {
            try { startActivity(Intent(this, OnboardingActivity::class.java)) } catch (e: Exception) { }
        }
        startTicker()
    }

    private fun applyTheme(p: Prefs) {
        when (p.theme) {
            "dark" -> setTheme(R.style.Theme_QuranPedia_Dark)
            "sepia" -> setTheme(R.style.Theme_QuranPedia_Sepia)
            else -> setTheme(R.style.Theme_QuranPedia)
        }
    }

    private fun bgColor(): Int = when (prefs.theme) {
        "dark" -> Ui.color(this, R.color.theme_dark_bg)
        "sepia" -> Ui.color(this, R.color.theme_sepia_bg)
        else -> Ui.color(this, R.color.bg_light)
    }
    private fun cardColor(): Int = when (prefs.theme) {
        "dark" -> Ui.color(this, R.color.theme_dark_card)
        "sepia" -> Ui.color(this, R.color.theme_sepia_card)
        else -> Ui.color(this, R.color.card_solid)
    }
    private fun textColor(): Int = when (prefs.theme) {
        "dark" -> Ui.color(this, R.color.theme_dark_text)
        "sepia" -> Ui.color(this, R.color.theme_sepia_text)
        else -> Ui.color(this, R.color.text_primary)
    }
    private fun mutedColor(): Int = when (prefs.theme) {
        "dark" -> Ui.color(this, R.color.theme_dark_muted)
        "sepia" -> Ui.color(this, R.color.theme_sepia_muted)
        else -> Ui.color(this, R.color.text_muted)
    }

    private fun selectTab(idx: Int) {
        currentTab = idx
        currentSub = 0
        contentHost.removeAllViews()
        val scroll = ScrollView(this)
        scroll.isFillViewport = true
        scroll.clipToPadding = false
        scroll.layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        val body = LinearLayout(this)
        body.orientation = LinearLayout.VERTICAL
        body.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 140))
        scroll.addView(body)
        contentHost.addView(scroll)
        when (idx) {
            0 -> buildDzikirTab(body)
            1 -> buildQuranTab(body)
            2 -> buildShalatTab(body)
            else -> buildSettingsTab(body)
        }
        refreshNav()
        if (idx != 2) {
            try { (getSystemService(SENSOR_SERVICE) as? SensorManager)?.unregisterListener(this) } catch (e: Exception) { }
        }
    }

    private fun refreshNav() {
        navBar.removeAllViews()
        val pill = navBar
        pill.background = Ui.rounded(this, Color.WHITE, 1, Ui.color(this, R.color.card_border), 32)
        pill.elevation = Ui.dp(this, 6).toFloat()
        pill.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4))
        for (i in 0 until 4) {
            val item = LinearLayout(this)
            item.orientation = LinearLayout.VERTICAL
            item.gravity = Gravity.CENTER
            item.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            val selected = i == currentTab
            val col = if (selected) Ui.color(this, R.color.primary) else Ui.color(this, R.color.text_muted)
            val iv = Ui.icon(this, tabIcons[i], 22, col)
            iv.layoutParams = LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22))
            item.addView(iv)
            val tv = Ui.tv(this, getString(tabs[i]), 10.5f, col, selected)
            tv.gravity = Gravity.CENTER
            tv.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            tv.maxLines = 1
            item.addView(tv)
            if (selected) item.setBackground(Ui.rounded(this, Ui.color(this, R.color.highlight_green), 0, 0, 26))
            Ui.clickable(item, 56) { selectTab(i) }
            pill.addView(item)
        }
    }

    private fun buildMiniPlayer(): LinearLayout {
        val lp = LinearLayout(this)
        lp.orientation = LinearLayout.VERTICAL
        lp.setBackgroundResource(R.drawable.bg_mini_player)
        lp.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8))
        lp.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            leftMargin = Ui.dp(this@MainActivity, 12); rightMargin = Ui.dp(this@MainActivity, 12); bottomMargin = Ui.dp(this@MainActivity, 8)
        }
        val top = Ui.row(this)
        val title = Ui.tv(this, "", 13f, Color.WHITE, true)
        title.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        title.ellipsize = TextUtils.TruncateAt.MARQUEE
        title.marqueeRepeatLimit = -1
        title.isSingleLine = true
        title.isSelected = true
        title.tag = "mini_title"
        top.addView(title)
        top.addView(Ui.hSpace(this, 6))
        val prev = miniIcon(R.drawable.ic_prev) { PlayerService.active()?.prev() }
        val play = miniIcon(R.drawable.ic_pause) { toggleMiniPlay() }
        play.tag = "mini_play"
        val next = miniIcon(R.drawable.ic_next) { PlayerService.active()?.next() }
        val stop = miniIcon(R.drawable.ic_stop) { stopMini() }
        top.addView(prev); top.addView(play); top.addView(next); top.addView(stop)
        lp.addView(top)
        val sb = SeekBar(this)
        sb.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 24))
        sb.setPadding(0, 0, 0, 0)
        sb.tag = "mini_seek"
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) { }
            override fun onStartTrackingTouch(seekBar: SeekBar?) { }
            override fun onStopTrackingTouch(seekBar: SeekBar?) { try { PlayerService.active()?.seekTo(seekBar?.progress ?: 0) } catch (e: Exception) { } }
        })
        lp.addView(sb)
        lp.setOnClickListener {
            try {
                val i = Intent(this, ReaderActivity::class.java)
                i.putExtra("surah", PlayerService.currentSurah)
                i.putExtra("ayah", PlayerService.currentAyah)
                startActivity(i)
            } catch (e: Exception) { }
        }
        return lp
    }

    private fun miniIcon(res: Int, onClick: () -> Unit): android.widget.ImageView {
        val iv = Ui.icon(this, res, 20, Color.WHITE)
        iv.layoutParams = LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40))
        iv.setPadding(Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9))
        Ui.clickable(iv, 48) { onClick() }
        return iv
    }

    private fun toggleMiniPlay() {
        try {
            val svc = PlayerService.active() ?: return
            if (PlayerService.isPlaying) svc.pause() else svc.resume()
        } catch (e: Exception) { }
    }

    private fun stopMini() {
        try { PlayerService.active()?.stopPlayback() } catch (e: Exception) { }
        miniPlayer.visibility = View.GONE
    }

    private fun startTicker() {
        ticker = object : Runnable {
            override fun run() {
                try {
                    if (PlayerService.isPlaying) {
                        miniPlayer.visibility = View.VISIBLE
                        val t = miniPlayer.findViewWithTag<android.widget.TextView>("mini_title")
                        t?.text = "${PlayerService.currentSurahName} • ${getString(R.string.ayah)} ${PlayerService.currentAyah} • ${PlayerService.qoriName}"
                    } else if (PlayerService.isRunning && PlayerService.currentSurahName.isNotEmpty() && !PlayerService.isPlaying) {
                        miniPlayer.visibility = View.VISIBLE
                    }
                    if (miniPlayer.visibility == View.VISIBLE) {
                        val svc = PlayerService.active()
                        val sb = miniPlayer.findViewWithTag<SeekBar>("mini_seek")
                        val play = miniPlayer.findViewWithTag<android.widget.ImageView>("mini_play")
                        if (svc != null) {
                            val d = svc.duration(); val p = svc.position()
                            if (d > 0) { sb?.max = d; sb?.progress = p }
                            play?.setImageResource(if (PlayerService.isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
                        }
                    }
                } catch (e: Exception) { }
                handler.postDelayed(this, 500)
            }
        }
        handler.post(ticker!!)
    }

    // ---------------- TAB 1: DZIKIR ----------------
    private fun buildDzikirTab(body: LinearLayout) {
        body.addView(headerRow(getString(R.string.tab_dzikir), true))
        val segRow = Ui.row(this)
        segRow.setBackgroundResource(R.drawable.bg_segment_track)
        segRow.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4))
        val segDzikir = Ui.tv(this, getString(R.string.dzikir_tab), 13f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; setBackground(Ui.rounded(this@MainActivity, Ui.color(this@MainActivity, R.color.primary), 0, 0, 22))
            layoutParams = LinearLayout.LayoutParams(0, Ui.dp(this@MainActivity, 40), 1f)
        }
        val segDzikirku = Ui.tv(this, getString(R.string.dzikirku_tab), 13f, mutedColor(), true).apply {
            gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(0, Ui.dp(this@MainActivity, 40), 1f)
        }
        Ui.clickable(segDzikir, 44) { currentSub = 0; selectTab(0) }
        Ui.clickable(segDzikirku, 44) { currentSub = 1; selectTab(0) }
        segRow.addView(segDzikir); segRow.addView(segDzikirku)
        body.addView(segRow)
        body.addView(Ui.vSpace(this, 12))

        if (currentSub == 1) { buildDzikirku(body); return }

        // Hero Ayat Hari Ini
        val cal = Calendar.getInstance()
        val seed = cal.get(Calendar.DAY_OF_YEAR).toLong() * 31 + cal.get(Calendar.YEAR)
        val vod = QuranRepo.verseOfDay(this, seed)
        val hero = LinearLayout(this)
        hero.orientation = LinearLayout.VERTICAL
        hero.setBackgroundResource(R.drawable.bg_hero_card)
        hero.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16))
        hero.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = Ui.dp(this@MainActivity, 14) }
        hero.addView(Ui.tv(this, getString(R.string.verse_of_day), 12f, Color.parseColor("#BFE3DA"), true))
        hero.addView(Ui.vSpace(this, 8))
        if (vod != null) {
            val (sNo, ay) = vod
            val ar = Ui.tv(this, ay.teksArab, 22f, Color.WHITE)
            ar.gravity = Gravity.RIGHT
            try { ar.setTypeface(resources.getFont(R.font.amiri_regular)) } catch (e: Exception) { }
            ar.setLineSpacing(Ui.dp(this, 5).toFloat(), 1f)
            hero.addView(ar)
            hero.addView(Ui.vSpace(this, 8))
            hero.addView(Ui.tv(this, ay.teksLatin, 13f, Color.parseColor("#D6EFE8")))
            hero.addView(Ui.vSpace(this, 4))
            hero.addView(Ui.tv(this, ay.teksIndonesia, 13f, Color.parseColor("#D6EFE8")))
            hero.addView(Ui.vSpace(this, 8))
            val sName = QuranRepo.surah(this, sNo)?.namaLatin ?: "Surah $sNo"
            val open = Ui.tv(this, "$sName · ${getString(R.string.ayah)} ${ay.nomorAyat}  >", 12f, Color.WHITE, true)
            open.minHeight = Ui.dp(this, 44)
            hero.addView(open)
            Ui.clickable(hero, 48) {
                try {
                    val i = Intent(this, ReaderActivity::class.java)
                    i.putExtra("surah", sNo); i.putExtra("ayah", ay.nomorAyat)
                    startActivity(i)
                } catch (e: Exception) { }
            }
        }
        body.addView(hero)

        // Lanjut Membaca
        val contCard = Ui.card(this)
        contCard.setBackgroundColor(Color.parseColor("#FFFFFF"))
        contCard.orientation = LinearLayout.HORIZONTAL
        contCard.gravity = Gravity.CENTER_VERTICAL
        val contCol = LinearLayout(this); contCol.orientation = LinearLayout.VERTICAL
        contCol.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        contCol.addView(Ui.tv(this, getString(R.string.continue_reading), 12f, Ui.color(this, R.color.primary), true))
        val ls = prefs.lastSurah; val la = prefs.lastAyah
        contCol.addView(Ui.tv(this, "${QuranRepo.surah(this, ls)?.namaLatin ?: "Surah"} · ${getString(R.string.ayah)} $la", 14f, Ui.color(this, R.color.text_primary), true))
        contCard.addView(contCol)
        val playC = Ui.icon(this, R.drawable.ic_play, 22, Color.WHITE)
        playC.setBackground(Ui.pill(this, Ui.color(this, R.color.primary), 22))
        playC.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10))
        Ui.clickable(playC, 48) { playSurah(ls, 0) }
        contCard.addView(playC)
        Ui.clickable(contCard, 48) {
            try {
                val i = Intent(this, ReaderActivity::class.java)
                i.putExtra("surah", ls); i.putExtra("ayah", la)
                startActivity(i)
            } catch (e: Exception) { }
        }
        body.addView(contCard)

        // Hijriyah + kalender
        val dateCard = Ui.card(this)
        dateCard.setBackgroundColor(Color.parseColor("#FFFFFF"))
        val dateRow = Ui.row(this)
        val dc = LinearLayout(this); dc.orientation = LinearLayout.VERTICAL
        dc.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        dc.addView(Ui.tv(this, SimpleDateFormat("EEEE, d MMMM yyyy", Locale("in", "ID")).format(Date()), 14f, Ui.color(this, R.color.text_primary), true))
        dc.addView(Ui.tv(this, "Hijriyah: ${hijriLabel()}", 12f, Ui.color(this, R.color.text_muted)))
        dateRow.addView(dc)
        dateRow.addView(Ui.icon(this, R.drawable.ic_home_clock, 22, Ui.color(this, R.color.primary)))
        dateCard.addView(dateRow)
        body.addView(dateCard)

        // Quick access grid
        body.addView(Ui.section(this, getString(R.string.quick_access)))
        val qa = LinearLayout(this); qa.orientation = LinearLayout.HORIZONTAL
        val qa1 = listOf(
            Triple(R.drawable.ic_support, R.string.doa_qurani, "doa"),
            Triple(R.drawable.ic_target, R.string.khatam_target, "khatam"),
            Triple(R.drawable.ic_chart, R.string.worship_tracker, "tracker")
        )
        val qa2 = listOf(
            Triple(R.drawable.ic_tasbih, R.string.digital_tasbih, "tasbih"),
            Triple(R.drawable.ic_history, R.string.history, "history")
        )
        for (grp in listOf(qa1, qa2)) {
            val r = LinearLayout(this); r.orientation = LinearLayout.HORIZONTAL
            r.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = Ui.dp(this@MainActivity, 10) }
            for (item in grp) {
                val cell = LinearLayout(this); cell.orientation = LinearLayout.VERTICAL; cell.gravity = Gravity.CENTER
                cell.setBackgroundResource(R.drawable.bg_card_white)
                cell.setPadding(Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12))
                cell.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    rightMargin = Ui.dp(this@MainActivity, 8)
                }
                val ic = Ui.icon(this, item.first, 24, Ui.color(this, R.color.primary))
                ic.setBackgroundResource(R.drawable.bg_round_icon)
                ic.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12))
                ic.layoutParams = LinearLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48))
                cell.addView(ic)
                cell.addView(Ui.vSpace(this, 6))
                val lbl = Ui.tv(this, getString(item.second), 12f, Ui.color(this, R.color.text_primary), true)
                lbl.gravity = Gravity.CENTER; lbl.maxLines = 2
                cell.addView(lbl)
                Ui.clickable(cell, 48) { openTool(item.third) }
                r.addView(cell)
            }
            body.addView(r)
        }

        // Categories
        body.addView(Ui.section(this, getString(R.string.categories)))
        val cats = listOf(
            Triple("morning", R.string.cat_morning, R.string.cat_morning_desc) to R.color.badge_orange,
            Triple("evening", R.string.cat_evening, R.string.cat_evening_desc) to R.color.badge_blue,
            Triple("sleep", R.string.cat_sleep, R.string.cat_sleep_desc) to R.color.badge_coral,
            Triple("wakeup", R.string.cat_wakeup, R.string.cat_wakeup_desc) to R.color.badge_purple,
            Triple("after_prayer", R.string.cat_after_prayer, R.string.cat_after_prayer_desc) to R.color.badge_emerald,
            Triple("daily", R.string.cat_daily, R.string.cat_daily_desc) to R.color.badge_emerald
        )
        for ((data, colorRes) in cats) {
            val card = Ui.geoCard(this)
            val badge = View(this)
            badge.setBackground(Ui.rounded(this, Ui.color(this, colorRes), 0, 0, 6))
            badge.layoutParams = LinearLayout.LayoutParams(Ui.dp(this, 6), Ui.dp(this, 52))
            card.addView(badge)
            card.addView(Ui.hSpace(this, 12))
            val col = LinearLayout(this); col.orientation = LinearLayout.VERTICAL
            col.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            col.addView(Ui.tv(this, getString(data.second), 15f, Color.WHITE, true))
            col.addView(Ui.tv(this, getString(data.third), 12f, Color.parseColor("#BFE3DA")))
            card.addView(col)
            card.addView(Ui.icon(this, R.drawable.ic_expand_more, 22, Color.WHITE))
            Ui.clickable(card, 56) {
                try {
                    val i = Intent(this, ToolsActivity::class.java)
                    i.putExtra("kind", "category"); i.putExtra("cat", data.first)
                    startActivity(i)
                } catch (e: Exception) { }
            }
            body.addView(card)
        }
    }


    private fun hijriFromGregorian(millis: Long): String {
        return try {
            val cal = Calendar.getInstance()
            cal.timeInMillis = millis
            val jd = kotlin.math.floor((millis / 86400000.0) + 2440587.5)
            val l0 = (jd - 1948440 + 10632).toLong()
            val n = (l0 - 1) / 10631
            val l = l0 - 10631 * n + 354
            val j = (kotlin.math.floor((10985 - l) / 5316.0) * kotlin.math.floor((50 * l) / 17719.0) + kotlin.math.floor(l / 5670.0) * kotlin.math.floor((43 * l) / 15238.0)).toLong()
            val l2 = l - (kotlin.math.floor((30 - j) / 15.0) * kotlin.math.floor((17719 * j) / 50.0) + kotlin.math.floor(j / 16.0) * kotlin.math.floor((15238 * j) / 43.0)).toLong() + 29
            val month = ((24 * l2) / 709).toInt()
            val day = (l2 - kotlin.math.floor((709 * month) / 24.0)).toInt()
            val year = (30 * n + j - 30).toInt()
            val names = arrayOf("Muharram","Safar","Rabiul Awal","Rabiul Akhir","Jumadil Awal","Jumadil Akhir","Rajab","Syaban","Ramadhan","Syawal","Dzulqadah","Dzulhijjah")
            "$day ${names[(month - 1).coerceIn(0, 11)]} $year H"
        } catch (e: Exception) {
            SimpleDateFormat("d MMMM yyyy", Locale("id", "ID")).format(Date(millis))
        }
    }

    private fun hijriLabel(): String {
        return try {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, prefs.hijriAdjust)
            hijriFromGregorian(cal.time.time)
        } catch (e: Exception) {
            SimpleDateFormat("d MMMM yyyy", Locale("id", "ID")).format(Date())
        }
    }

    private fun buildDzikirku(body: LinearLayout) {
        val addBtn = Ui.btn(this, getString(R.string.add_dzikir), R.color.primary)
        Ui.clickable(addBtn, 48) { openDzikirEditor(null) }
        body.addView(addBtn)
        body.addView(Ui.vSpace(this, 10))
        val list = db.dzikirs()
        if (list.isEmpty()) {
            body.addView(Ui.tv(this, getString(R.string.no_dzikir_yet), 14f, mutedColor()))
            return
        }
        for (d in list) {
            val card = Ui.card(this); card.setBackgroundColor(Color.WHITE)
            card.addView(Ui.tv(this, d.title, 16f, Ui.color(this, R.color.text_primary), true))
            if (d.arab.isNotBlank()) {
                val ar = Ui.tv(this, d.arab, 20f, Ui.color(this, R.color.text_primary))
                ar.gravity = Gravity.RIGHT
                try { ar.setTypeface(resources.getFont(R.font.amiri_regular)) } catch (e: Exception) { }
                card.addView(ar)
            }
            if (d.latin.isNotBlank()) card.addView(Ui.tv(this, d.latin, 13f, Ui.color(this, R.color.text_muted)))
            if (d.meaning.isNotBlank()) card.addView(Ui.tv(this, d.meaning, 14f, Ui.color(this, R.color.text_primary)))
            val cntRow = Ui.row(this)
            val cntTv = Ui.tv(this, "${d.count} / ${d.target}", 15f, Ui.color(this, R.color.primary), true)
            cntTv.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            cntRow.addView(cntTv)
            val plus = Ui.btn(this, "+", R.color.primary, Color.WHITE, 22, 16f)
            plus.layoutParams = LinearLayout.LayoutParams(Ui.dp(this, 60), Ui.dp(this, 48))
            Ui.clickable(plus, 48) {
                var c = d.count + 1
                if (c >= d.target) c = 0
                db.updateDzikirCount(d.id, c)
                cntTv.text = "$c / ${d.target}"
                try {
                    val vib = getSystemService(VIBRATOR_SERVICE) as? android.os.Vibrator
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) vib?.vibrate(android.os.VibrationEffect.createOneShot(20, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                    else @Suppress("DEPRECATION") vib?.vibrate(20)
                } catch (e: Exception) { }
            }
            cntRow.addView(plus)
            cntRow.addView(Ui.hSpace(this, 6))
            val edit = Ui.icon(this, R.drawable.ic_edit, 20, Ui.color(this, R.color.text_muted))
            Ui.clickable(edit, 48) { openDzikirEditor(d) }
            cntRow.addView(edit)
            val del = Ui.icon(this, R.drawable.ic_delete, 20, Ui.color(this, R.color.text_muted))
            Ui.clickable(del, 48) { db.deleteDzikir(d.id); selectTab(0) }
            cntRow.addView(del)
            card.addView(cntRow)
            body.addView(card)
        }
    }

    private fun openDzikirEditor(existing: DzikirItem?) {
        val box = LinearLayout(this); box.orientation = LinearLayout.VERTICAL
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8))
        val title = Ui.edit(this, getString(R.string.title_label))
        val arab = Ui.edit(this, getString(R.string.arabic_label), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE)
        val latin = Ui.edit(this, getString(R.string.latin_label))
        val meaning = Ui.edit(this, getString(R.string.meaning_label))
        val target = Ui.edit(this, getString(R.string.count_label), InputType.TYPE_CLASS_NUMBER)
        if (existing != null) {
            title.setText(existing.title); arab.setText(existing.arab); latin.setText(existing.latin)
            meaning.setText(existing.meaning); target.setText(existing.target.toString())
        } else target.setText("33")
        box.addView(title); box.addView(arab); box.addView(latin); box.addView(meaning); box.addView(target)
        AlertDialog.Builder(this)
            .setTitle(if (existing == null) R.string.add_dzikir else R.string.edit_dzikir)
            .setView(box)
            .setPositiveButton(R.string.save) { _, _ ->
                if (title.text.isNotBlank()) {
                    db.saveDzikir(existing?.id ?: 0L, title.text.toString(), arab.text.toString(), latin.text.toString(),
                        meaning.text.toString(), target.text.toString().toIntOrNull()?.coerceIn(1, 10000) ?: 33)
                    selectTab(0)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    // ---------------- TAB 2: AL-QUR'AN ----------------
    private fun buildQuranTab(body: LinearLayout) {
        body.addView(headerRow(getString(R.string.tab_quran), false))
        val seg = Ui.row(this)
        seg.setBackgroundResource(R.drawable.bg_segment_track)
        seg.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4))
        val labels = listOf(R.string.surah_tab, R.string.juz_tab, R.string.saved_tab)
        for (i in 0 until 3) {
            val t = Ui.tv(this, getString(labels[i]), 13f, if (i == currentSub) Color.WHITE else mutedColor(), true).apply {
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, Ui.dp(this@MainActivity, 40), 1f)
                if (i == currentSub) setBackground(Ui.rounded(this@MainActivity, Ui.color(this@MainActivity, R.color.primary), 0, 0, 22))
            }
            Ui.clickable(t, 44) { currentSub = i; selectTab(1) }
            seg.addView(t)
        }
        body.addView(seg)
        body.addView(Ui.vSpace(this, 10))

        if (currentSub == 1) { buildJuzList(body); return }
        if (currentSub == 2) { buildSavedTab(body); return }

        // search bar
        val searchRow = Ui.row(this)
        val searchBox = Ui.tv(this, getString(R.string.search_hint), 13f, mutedColor())
        searchBox.setBackgroundResource(R.drawable.bg_input)
        searchBox.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12))
        searchBox.layoutParams = LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1f)
        Ui.clickable(searchBox, 48) { try { startActivity(Intent(this@MainActivity, SearchActivity::class.java)) } catch (e: Exception) { } }
        searchRow.addView(searchBox)
        searchRow.addView(Ui.hSpace(this, 8))
        val searchBtn = Ui.icon(this, R.drawable.ic_search, 22, Ui.color(this, R.color.primary))
        searchBtn.setBackgroundResource(R.drawable.bg_round_icon)
        searchBtn.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12))
        Ui.clickable(searchBtn, 48) { try { startActivity(Intent(this@MainActivity, SearchActivity::class.java)) } catch (e: Exception) { } }
        searchRow.addView(searchBtn)
        body.addView(searchRow)
        body.addView(Ui.vSpace(this, 10))

        // Last read strip
        val recent = LinearLayout(this); recent.orientation = LinearLayout.VERTICAL
        recent.setBackgroundResource(R.drawable.bg_card_white)
        recent.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12))
        recent.addView(Ui.tv(this, getString(R.string.recent_reading), 12f, Ui.color(this, R.color.primary), true))
        val strip = LinearLayout(this); strip.orientation = LinearLayout.HORIZONTAL
        strip.setPadding(0, Ui.dp(this, 8), 0, 0)
        val hh = db.history(5)
        if (hh.isEmpty()) {
            strip.addView(Ui.tv(this, getString(R.string.no_history), 12f, Ui.color(this, R.color.text_muted)))
        } else {
            for (h in hh) {
                val sn = QuranRepo.surah(this, h.surah)
                val chip = Ui.tv(this, "${sn?.namaLatin ?: h.surah} · ${h.ayah}", 12f, Ui.color(this, R.color.text_primary), true)
                chip.setBackground(Ui.rounded(this, Ui.color(this, R.color.bg_light), 1, Ui.color(this, R.color.card_border), 14))
                chip.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8))
                chip.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this@MainActivity, 44)).apply { rightMargin = Ui.dp(this@MainActivity, 6) }
                Ui.clickable(chip, 44) { openReader(h.surah, h.ayah) }
                strip.addView(chip)
            }
        }
        recent.addView(strip)
        body.addView(recent)
        body.addView(Ui.vSpace(this, 10))

        // Continue reading + filters
        val filters = LinearLayout(this); filters.orientation = LinearLayout.HORIZONTAL
        var filter = 0
        val filterLabels = listOf(R.string.all_filter, R.string.makkiyah, R.string.madaniyah)
        val listHost = LinearLayout(this); listHost.orientation = LinearLayout.VERTICAL
        val funRender = { f: Int ->
            listHost.removeAllViews()
            for (s in QuranRepo.surahs(this)) {
                if (f == 1 && s.tempatTurun != "Makkiyah") continue
                if (f == 2 && s.tempatTurun != "Madaniyah") continue
                listHost.addView(surahRow(s))
            }
        }
        for (i in 0 until 3) {
            val chip = Ui.tv(this, getString(filterLabels[i]), 12f,
                if (i == 0) Color.WHITE else Ui.color(this, R.color.text_primary), true)
            chip.gravity = Gravity.CENTER
            chip.setBackground(Ui.rounded(this, if (i == 0) Ui.color(this, R.color.primary) else Ui.color(this, R.color.bg_light), 1, Ui.color(this, R.color.card_border), 16))
            chip.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this@MainActivity, 44)).apply { rightMargin = Ui.dp(this@MainActivity, 6) }
            Ui.clickable(chip, 44) {
                filter = i
                for (j in 0 until filters.childCount) {
                    val c = filters.getChildAt(j) as android.widget.TextView
                    c.setBackground(Ui.rounded(this, if (j == i) Ui.color(this, R.color.primary) else Ui.color(this, R.color.bg_light), 1, Ui.color(this, R.color.card_border), 16))
                    c.setTextColor(if (j == i) Color.WHITE else Ui.color(this, R.color.text_primary))
                }
                funRender(i)
            }
            filters.addView(chip)
        }
        body.addView(filters)
        body.addView(Ui.vSpace(this, 6))
        body.addView(listHost)
        funRender(0)
    }

    private fun surahRow(s: Surah): LinearLayout {
        val card = Ui.card(this)
        card.setBackgroundColor(Color.WHITE)
        card.orientation = LinearLayout.HORIZONTAL
        card.gravity = Gravity.CENTER_VERTICAL
        val num = Ui.tv(this, s.nomor.toString(), 13f, Ui.color(this, R.color.primary), true)
        num.gravity = Gravity.CENTER
        num.setBackground(Ui.rounded(this, Ui.color(this, R.color.highlight_green), 0, 0, 14))
        num.layoutParams = LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40))
        card.addView(num)
        card.addView(Ui.hSpace(this, 12))
        val col = LinearLayout(this); col.orientation = LinearLayout.VERTICAL
        col.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        col.addView(Ui.tv(this, s.namaLatin, 15f, Ui.color(this, R.color.text_primary), true))
        col.addView(Ui.tv(this, "${s.arti} · ${s.jumlahAyat} ${getString(R.string.ayah)} · ${s.tempatTurun}", 11.5f, Ui.color(this, R.color.text_muted)))
        card.addView(col)
        val arab = Ui.tv(this, s.nama, 19f, Ui.color(this, R.color.primary))
        try { arab.setTypeface(resources.getFont(R.font.amiri_regular)) } catch (e: Exception) { }
        arab.gravity = Gravity.RIGHT
        arab.maxLines = 1
        card.addView(arab)
        card.addView(Ui.hSpace(this, 6))
        card.addView(Ui.icon(this, R.drawable.ic_download, 18, Ui.color(this, R.color.text_muted)))
        Ui.clickable(card, 56) { openReader(s.nomor, 1) }
        return card
    }

    private fun buildJuzList(body: LinearLayout) {
        val filters = LinearLayout(this); filters.orientation = LinearLayout.HORIZONTAL
        val ranges = listOf("1-10" to 1..10, "11-20" to 11..20, "21-30" to 21..30, getString(R.string.juz_amma) to 30..30)
        val host = LinearLayout(this); host.orientation = LinearLayout.VERTICAL
        val render = { r: IntRange ->
            host.removeAllViews()
            for (j in QuranRepo.juz(this)) {
                if (j.juz !in r) continue
                val card = Ui.card(this); card.setBackgroundColor(Color.WHITE)
                card.addView(Ui.tv(this, "${getString(R.string.juz)} ${j.juz}", 15f, Ui.color(this, R.color.text_primary), true))
                val s1 = QuranRepo.surah(this, j.startSurah)?.namaLatin ?: ""
                val s2 = QuranRepo.surah(this, j.endSurah)?.namaLatin ?: ""
                card.addView(Ui.tv(this, "$s1 ${j.startAyat} - $s2 ${j.endAyat}", 12f, Ui.color(this, R.color.text_muted)))
                card.addView(Ui.tv(this, "${j.ayahCount} ${getString(R.string.ayah)}", 12f, Ui.color(this, R.color.text_muted)))
                val pr = android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
                pr.max = 100; pr.progress = (j.ayahCount % 100)
                pr.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this@MainActivity, 10)).apply { topMargin = Ui.dp(this@MainActivity, 8) }
                card.addView(pr)
                val play = Ui.btn(this, getString(R.string.play_juz), R.color.primary, Color.WHITE, 20, 13f)
                play.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this@MainActivity, 44)).apply { topMargin = Ui.dp(this@MainActivity, 8) }
                Ui.clickable(play, 44) { playJuz(j.juz) }
                card.addView(play)
                Ui.clickable(card, 56) {
                    try {
                        val i = Intent(this@MainActivity, ReaderActivity::class.java)
                        i.putExtra("juzMode", true); i.putExtra("juz", j.juz); i.putExtra("surah", j.startSurah)
                        startActivity(i)
                    } catch (e: Exception) { }
                }
                host.addView(card)
            }
        }
        for ((idx, pair) in ranges.withIndex()) {
            val chip = Ui.tv(this, pair.first, 12f, if (idx == 0) Color.WHITE else Ui.color(this, R.color.text_primary), true)
            chip.gravity = Gravity.CENTER
            chip.setBackground(Ui.rounded(this, if (idx == 0) Ui.color(this, R.color.primary) else Ui.color(this, R.color.bg_light), 1, Ui.color(this, R.color.card_border), 16))
            chip.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this@MainActivity, 44)).apply { rightMargin = Ui.dp(this@MainActivity, 6) }
            Ui.clickable(chip, 44) {
                for (k in 0 until filters.childCount) {
                    val c = filters.getChildAt(k) as android.widget.TextView
                    c.setBackground(Ui.rounded(this, if (k == idx) Ui.color(this, R.color.primary) else Ui.color(this, R.color.bg_light), 1, Ui.color(this, R.color.card_border), 16))
                    c.setTextColor(if (k == idx) Color.WHITE else Ui.color(this, R.color.text_primary))
                }
                render(pair.second)
            }
            filters.addView(chip)
        }
        body.addView(filters); body.addView(Ui.vSpace(this, 8)); body.addView(host)
        render(ranges[0].second)
    }

    private fun buildSavedTab(body: LinearLayout) {
        // sub segmented: history | bookmarks | last read
        val sub = currentSubSaved
        val seg = Ui.row(this)
        seg.setBackgroundResource(R.drawable.bg_segment_track)
        seg.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4))
        val labs = listOf(R.string.history, R.string.bookmarks, R.string.last_read)
        for (i in 0 until 3) {
            val t = Ui.tv(this, getString(labs[i]), 12f, if (i == sub) Color.WHITE else mutedColor(), true).apply {
                gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(0, Ui.dp(this@MainActivity, 38), 1f)
                if (i == sub) setBackground(Ui.rounded(this@MainActivity, Ui.color(this@MainActivity, R.color.primary), 0, 0, 20))
            }
            Ui.clickable(t, 44) { currentSubSaved = i; selectTab(1) }
            seg.addView(t)
        }
        body.addView(seg); body.addView(Ui.vSpace(this, 10))
        when (sub) {
            0 -> {
                val toggle = Switch(this)
                toggle.text = getString(R.string.record_history)
                toggle.isChecked = prefs.recordHistory
                toggle.setTextColor(textColor())
                toggle.setOnCheckedChangeListener { _, v -> prefs.recordHistory = v }
                body.addView(toggle)
                val list = db.history(50)
                if (list.isEmpty()) body.addView(Ui.tv(this, getString(R.string.no_history), 14f, mutedColor()))
                var lastDay = ""
                for (h in list) {
                    val day = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(h.ts))
                    val today = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                    val yest = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(System.currentTimeMillis() - 86400000L))
                    val label = when (day) {
                        today -> getString(R.string.history_today)
                        yest -> getString(R.string.history_yesterday)
                        else -> getString(R.string.history_earlier)
                    }
                    if (label != lastDay) { lastDay = label; body.addView(Ui.section(this, label)) }
                    val card = Ui.card(this); card.setBackgroundColor(Color.WHITE)
                    card.orientation = LinearLayout.HORIZONTAL; card.gravity = Gravity.CENTER_VERTICAL
                    val sName = QuranRepo.surah(this, h.surah)?.namaLatin ?: "Surah"
                    val col = LinearLayout(this); col.orientation = LinearLayout.VERTICAL
                    col.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    col.addView(Ui.tv(this, "$sName · ${h.surah}:${h.ayah}", 14f, Ui.color(this, R.color.text_primary), true))
                    col.addView(Ui.tv(this, SimpleDateFormat("HH:mm", Locale.US).format(Date(h.ts)), 11f, Ui.color(this, R.color.text_muted)))
                    card.addView(col)
                    val del = Ui.icon(this, R.drawable.ic_delete, 20, Ui.color(this, R.color.text_muted))
                    Ui.clickable(del, 44) {
                        db.deleteHistory(h.id)
                        Toast.makeText(this, getString(R.string.history_deleted), Toast.LENGTH_SHORT).show()
                        selectTab(1)
                    }
                    card.addView(del)
                    Ui.clickable(card, 48) { openReader(h.surah, h.ayah) }
                    body.addView(card)
                }
            }
            1 -> {
                val list = db.bookmarks()
                if (list.isEmpty()) body.addView(Ui.tv(this, getString(R.string.no_bookmark), 14f, mutedColor()))
                for (b in list) {
                    val card = Ui.card(this); card.setBackgroundColor(Color.WHITE)
                    card.orientation = LinearLayout.HORIZONTAL; card.gravity = Gravity.CENTER_VERTICAL
                    val sName = QuranRepo.surah(this, b.surah)?.namaLatin ?: "Surah"
                    val col = LinearLayout(this); col.orientation = LinearLayout.VERTICAL
                    col.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    col.addView(Ui.tv(this, "$sName · ${b.surah}:${b.ayah}", 14f, Ui.color(this, R.color.text_primary), true))
                    if (b.note.isNotBlank()) col.addView(Ui.tv(this, b.note, 12f, Ui.color(this, R.color.text_muted)))
                    if (b.tag.isNotBlank()) col.addView(Ui.tv(this, "#${b.tag}", 11f, Ui.color(this, R.color.primary)))
                    card.addView(col)
                    val del = Ui.icon(this, R.drawable.ic_delete, 20, Ui.color(this, R.color.text_muted))
                    Ui.clickable(del, 44) {
                        db.deleteBookmark(b.id)
                        Toast.makeText(this, getString(R.string.bookmark_removed), Toast.LENGTH_SHORT).show()
                        selectTab(1)
                    }
                    card.addView(del)
                    Ui.clickable(card, 48) { openReader(b.surah, b.ayah) }
                    body.addView(card)
                }
            }
            else -> {
                val ls = prefs.lastSurah; val la = prefs.lastAyah
                val card = Ui.card(this); card.setBackgroundColor(Color.WHITE)
                val sName = QuranRepo.surah(this, ls)?.namaLatin ?: "Surah"
                card.addView(Ui.tv(this, "$sName · ${getString(R.string.ayah)} $la", 16f, Ui.color(this, R.color.text_primary), true))
                card.addView(Ui.tv(this, getString(R.string.start_reading), 13f, Ui.color(this, R.color.text_muted)))
                Ui.clickable(card, 56) { openReader(ls, la) }
                body.addView(card)
            }
        }
    }
    private var currentSubSaved = 0

    // ---------------- TAB 3: SHALAT ----------------
    private fun buildShalatTab(body: LinearLayout) {
        body.addView(headerRow(getString(R.string.tab_shalat), true))
        val seg = Ui.row(this)
        seg.setBackgroundResource(R.drawable.bg_segment_track)
        seg.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4))
        val labs = listOf(R.string.waktu_tab, R.string.kiblat_tab)
        for (i in 0 until 2) {
            val t = Ui.tv(this, getString(labs[i]), 13f, if (i == currentSub) Color.WHITE else mutedColor(), true).apply {
                gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(0, Ui.dp(this@MainActivity, 40), 1f)
                if (i == currentSub) setBackground(Ui.rounded(this@MainActivity, Ui.color(this@MainActivity, R.color.primary), 0, 0, 22))
            }
            Ui.clickable(t, 44) { currentSub = i; selectTab(2) }
            seg.addView(t)
        }
        body.addView(seg); body.addView(Ui.vSpace(this, 12))
        if (currentSub == 1) { buildKiblat(body); return }

        val tzH = Prayers.tzOffsetHours(this, prefs)
        val slots = Prayers.slots(this, prefs, 0)
        val now = System.currentTimeMillis()
        val next = Prayers.nextSlot(slots, now)

        // location card
        val loc = Ui.card(this); loc.setBackgroundColor(Color.parseColor("#FFFFFF"))
        val lr = Ui.row(this)
        val lc = LinearLayout(this); lc.orientation = LinearLayout.VERTICAL
        lc.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        lc.addView(Ui.tv(this, prefs.cityName, 16f, Ui.color(this, R.color.text_primary), true))
        lc.addView(Ui.tv(this, "${Prayers.tzLabel(tzH)} · ${String.format(Locale.US, "%.4f, %.4f", Prayers.coords(prefs).first, Prayers.coords(prefs).second)}", 12f, Ui.color(this, R.color.text_muted)))
        lr.addView(lc)
        val gps = Ui.icon(this, R.drawable.ic_location, 22, Ui.color(this, R.color.primary))
        gps.setBackgroundResource(R.drawable.bg_round_icon)
        gps.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12))
        Ui.clickable(gps, 48) { requestGps() }
        lr.addView(gps)
        loc.addView(lr)
        body.addView(loc)

        // countdown card
        val cdCard = LinearLayout(this)
        cdCard.orientation = LinearLayout.VERTICAL
        cdCard.setBackgroundResource(R.drawable.bg_hero_card)
        cdCard.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16))
        cdCard.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = Ui.dp(this@MainActivity, 14) }
        cdCard.addView(Ui.tv(this, getString(R.string.next_prayer), 12f, Color.parseColor("#BFE3DA"), true))
        val nextName = next?.let { AlarmScheduler.prayerLabel(this, it.key) } ?: "-"
        cdCard.addView(Ui.tv(this, nextName, 26f, Color.WHITE, true))
        val countdownTv = Ui.tv(this, "00:00:00", 30f, Color.WHITE, true)
        countdownTv.tag = "countdown"
        cdCard.addView(countdownTv)
        cdCard.addView(Ui.tv(this, "${SimpleDateFormat("EEEE, d MMMM yyyy", Locale("in", "ID")).format(Date())} · ${hijriLabel()}", 12f, Color.parseColor("#D6EFE8")))
        Ui.clickable(cdCard, 48) {
            try {
                val i = Intent(this, ToolsActivity::class.java); i.putExtra("kind", "category"); i.putExtra("cat", "after_prayer")
                startActivity(i)
            } catch (e: Exception) { }
        }
        body.addView(cdCard)

        // slots list
        for (s in slots) {
            val active = next?.key == s.key
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL; row.gravity = Gravity.CENTER_VERTICAL
            row.setBackground(Ui.rounded(this, if (active) Ui.color(this, R.color.highlight_green) else Color.WHITE, 1,
                if (active) Ui.color(this, R.color.primary) else Ui.color(this, R.color.card_border), 16))
            row.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10))
            row.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = Ui.dp(this@MainActivity, 8) }
            val ic = Ui.icon(this, iconFor(s.key), 22, Ui.color(this, R.color.primary))
            ic.setBackgroundResource(R.drawable.bg_round_icon)
            ic.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10))
            ic.layoutParams = LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44))
            row.addView(ic); row.addView(Ui.hSpace(this, 12))
            val name = Ui.tv(this, AlarmScheduler.prayerLabel(this, s.key), 15f, Ui.color(this, R.color.text_primary), true)
            name.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            row.addView(name)
            val time = Ui.tv(this, Prayers.formatTime(s.timeMillis, tzH), 17f, Ui.color(this, R.color.primary), true)
            time.setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            row.addView(time)
            body.addView(row)
        }

        // 3 pill buttons
        val r1 = Ui.row(this); r1.setPadding(0, Ui.dp(this, 4), 0, 0)
        val setBtn = Ui.btn(this, getString(R.string.prayer_schedule), R.color.primary, Color.WHITE, 24, 13f)
        Ui.clickable(setBtn, 48) { openPrayerSettings() }
        r1.addView(setBtn)
        body.addView(r1); body.addView(Ui.vSpace(this, 8))
        val r2 = Ui.row(this)
        val alarmBtn = Ui.btn(this, getString(R.string.fajr_alarm), R.color.cta, Color.WHITE, 24, 13f)
        Ui.clickable(alarmBtn, 48) { openFajrAlarm() }
        r2.addView(alarmBtn); r2.addView(Ui.hSpace(this, 8))
        val sleepBtn = Ui.btn(this, getString(R.string.reminder_dzikir), R.color.primary, Color.WHITE, 24, 13f)
        Ui.clickable(sleepBtn, 48) {
            try { startActivity(Intent(this@MainActivity, OnboardingActivity::class.java)) } catch (e: Exception) { }
        }
        r2.addView(sleepBtn)
        body.addView(r2)
    }

    private fun iconFor(key: String): Int = when (key) {
        "imsak" -> R.drawable.ic_moon
        "fajr" -> R.drawable.ic_dawn
        "sunrise" -> R.drawable.ic_sun
        "dhuha" -> R.drawable.ic_sun
        "dhuhr" -> R.drawable.ic_sun
        "asr" -> R.drawable.ic_sun
        "maghrib" -> R.drawable.ic_moon
        else -> R.drawable.ic_moon
    }

    private fun requestGps() {
        try {
            if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 301)
                return
            }
            prefs.useGps = true
            val lm = getSystemService(LOCATION_SERVICE) as? LocationManager
            val last = lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if (last != null) {
                prefs.gpsLat = last.latitude.toFloat()
                prefs.gpsLon = last.longitude.toFloat()
                Toast.makeText(this, getString(R.string.location_denied).replace("tidak tersedia", "").ifBlank { getString(R.string.ok) }, Toast.LENGTH_SHORT).show()
                AlarmScheduler.schedulePrayerReminders(this)
                selectTab(2)
            } else {
                Toast.makeText(this, getString(R.string.location_denied), Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) { Toast.makeText(this, getString(R.string.location_denied), Toast.LENGTH_SHORT).show() }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 301 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) requestGps()
    }

    private fun buildKiblat(body: LinearLayout) {
        val angle = Prayers.qiblaDegrees(prefs)
        val color = Ui.color(this, R.color.primary)
        val card = Ui.card(this); card.setBackgroundColor(Color.WHITE); card.gravity = Gravity.CENTER
        card.addView(Ui.tv(this, getString(R.string.qibla_direction), 13f, Ui.color(this, R.color.text_muted), true))
        val compass = CompassView(this)
        compass.layoutParams = LinearLayout.LayoutParams(Ui.dp(this, 260), Ui.dp(this, 260))
        compass.qibla = angle.toFloat()
        compass.headingProvider = { compassDeg }
        card.addView(compass)
        card.addView(Ui.tv(this, String.format(Locale.US, "%.1f° %s", angle, getString(R.string.from_north)), 16f, Ui.color(this, R.color.primary), true))
        card.addView(Ui.tv(this, getString(R.string.kiblat_note), 12f, Ui.color(this, R.color.text_muted)))
        card.addView(Ui.vSpace(this, 6))
        card.addView(Ui.tv(this, "${getString(R.string.distance_to_kaaba)}: ${String.format(Locale.US, "%,.0f", Prayers.distanceKm(prefs))} ${getString(R.string.km)}", 14f, Ui.color(this, R.color.text_primary), true))
        body.addView(card)
        val sensorNote = Ui.tv(this, if (sensorReady) getString(R.string.qibla_sensor_hint) else getString(R.string.compass_unavailable), 13f, mutedColor())
        body.addView(sensorNote)
        kiblatView = body
        startCompass()
    }

    private fun startCompass() {
        try {
            val sm = getSystemService(SENSOR_SERVICE) as? SensorManager
            val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val mag = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
            if (sm != null && accel != null && mag != null) {
                sensorReady = true
                sm.registerListener(this, accel, SensorManager.SENSOR_DELAY_UI)
                sm.registerListener(this, mag, SensorManager.SENSOR_DELAY_UI)
            } else {
                sensorReady = false
            }
        } catch (e: Exception) { sensorReady = false }
    }

    private var gravityVals: FloatArray? = null
    private var geoVals: FloatArray? = null
    override fun onSensorChanged(event: SensorEvent?) {
        try {
            if (event == null) return
            if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) gravityVals = event.values.clone()
            if (event.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) geoVals = event.values.clone()
            val g = gravityVals; val m = geoVals
            if (g != null && m != null) {
                val r = FloatArray(9); val i = FloatArray(9)
                if (SensorManager.getRotationMatrix(r, i, g, m)) {
                    val o = FloatArray(3)
                    SensorManager.getOrientation(r, o)
                    compassDeg = (Math.toDegrees(o[0].toDouble()).toFloat() + 360f) % 360f
                    kiblatView?.findViewWithTag<View>("compass")?.invalidate()
                }
            }
        } catch (e: Exception) { }
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) { }

    private fun openPrayerSettings() {
        val box = LinearLayout(this); box.orientation = LinearLayout.VERTICAL
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8))
        val calc = Prayers.tzOffsetHours(this, prefs)
        val cityTv = Ui.tv(this, "${getString(R.string.city)}: ${prefs.cityName} (${Prayers.tzLabel(calc)})", 14f, textColor())
        box.addView(cityTv)
        val cityBtn = Ui.btn(this, getString(R.string.city), R.color.primary, Color.WHITE, 20, 13f)
        Ui.clickable(cityBtn, 44) { chooseCity { selectTab(2); box.removeAllViews() } }
        box.addView(cityBtn)
        box.addView(Ui.vSpace(this, 8))
        val corr = Ui.edit(this, getString(R.string.correction), InputType.TYPE_CLASS_NUMBER)
        corr.setText(prefs.correction.toString())
        box.addView(corr)
        val hij = Ui.edit(this, getString(R.string.hijri_adjust), InputType.TYPE_CLASS_NUMBER)
        hij.setText(prefs.hijriAdjust.toString())
        box.addView(hij)
        val tzEdit = Ui.edit(this, getString(R.string.timezone) + " (UTC+7)", InputType.TYPE_CLASS_NUMBER)
        tzEdit.setText(if (prefs.tzOverride == 99) "" else prefs.tzOverride.toString())
        box.addView(tzEdit)
        AlertDialog.Builder(this)
            .setTitle(R.string.prayer_schedule)
            .setView(box)
            .setPositiveButton(R.string.save) { _, _ ->
                prefs.correction = corr.text.toString().toIntOrNull() ?: 0
                prefs.hijriAdjust = hij.text.toString().toIntOrNull() ?: 0
                val ov = tzEdit.text.toString().toIntOrNull()
                prefs.tzOverride = ov ?: 99
                AlarmScheduler.schedulePrayerReminders(this)
                selectTab(2)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun chooseCity(onDone: () -> Unit) {
        val cities = Prayers.cities(this)
        if (cities.isEmpty()) { Toast.makeText(this, getString(R.string.no_city), Toast.LENGTH_SHORT).show(); return }
        val names = cities.map { "${it.name} (${Prayers.tzLabel(it.tz)})" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.city)
            .setItems(names) { _, which ->
                val c = cities[which]
                prefs.cityName = c.name; prefs.cityLat = c.lat.toFloat(); prefs.cityLon = c.lon.toFloat(); prefs.useGps = false
                AlarmScheduler.schedulePrayerReminders(this)
                onDone()
            }
            .show()
    }

    private fun openFajrAlarm() {
        val sw = Switch(this)
        sw.text = getString(R.string.fajr_alarm)
        sw.isChecked = prefs.fajrAlarmEnabled
        sw.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16))
        AlertDialog.Builder(this)
            .setTitle(R.string.fajr_alarm)
            .setView(sw)
            .setPositiveButton(R.string.save) { _, _ ->
                prefs.fajrAlarmEnabled = sw.isChecked
                AlarmScheduler.schedulePrayerReminders(this)
                Toast.makeText(this, getString(R.string.alarm_set), Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    // ---------------- TAB 4: PENGATURAN ----------------
    private fun buildSettingsTab(body: LinearLayout) {
        body.addView(headerRow(getString(R.string.tab_settings), false))

        // 1 Audio & Qori
        val c1 = settingCard(getString(R.string.audio_qori))
        c1.addView(selectRow(getString(R.string.qori), currentQoriName()) { chooseQori() })
        c1.addView(selectRow(getString(R.string.repeat), repeatName()) { chooseRepeat() })
        c1.addView(sliderRow(getString(R.string.speed), 75, 150, (prefs.speed * 100).toInt()) { v ->
            prefs.speed = v / 100f
            try { PlayerService.active()?.setSpeed(prefs.speed) } catch (e: Exception) { }
        })
        c1.addView(selectRow(getString(R.string.sleep_timer), sleepName()) { chooseSleep() })
        c1.addView(selectRow(getString(R.string.manage_downloads), "") { manageDownloads() })
        body.addView(c1)

        // 2 Capsule
        val c2 = settingCard(getString(R.string.floating_capsule))
        c2.addView(switchRow(getString(R.string.floating_capsule), prefs.capsuleEnabled) { v -> prefs.capsuleEnabled = v; toggleCapsule(v) })
        c2.addView(sliderRow(getString(R.string.capsule_size), 55, 100, prefs.capsulePercent) { v ->
            prefs.capsulePercent = v
            capsulePreview(v)
        })
        c2.addView(selectRow(getString(R.string.capsule_permission), "") { requestOverlay() })
        c2.addView(Ui.tv(this, getString(R.string.capsule_note), 12f, mutedColor()))
        body.addView(c2)

        // 3 Display & Language
        val c3 = settingCard(getString(R.string.select_language))
        c3.addView(selectRow(getString(R.string.select_language), langName()) { chooseLanguage() })
        c3.addView(selectRow(getString(R.string.theme), themeName()) { chooseTheme() })
        c3.addView(selectRow(getString(R.string.arabic_font), fontName()) { chooseFont() })
        c3.addView(sliderRow(getString(R.string.arabic_size), 18, 46, prefs.arabicSize) { prefs.arabicSize = it })
        c3.addView(sliderRow(getString(R.string.latin_size), 11, 24, prefs.latinSize) { prefs.latinSize = it })
        c3.addView(sliderRow(getString(R.string.translation_size), 12, 26, prefs.translationSize) { prefs.translationSize = it })
        c3.addView(switchRow(getString(R.string.show_latin), prefs.showLatin) { prefs.showLatin = it })
        c3.addView(switchRow(getString(R.string.show_translation), prefs.showTranslation) { prefs.showTranslation = it })
        c3.addView(switchRow(getString(R.string.keep_screen_on), prefs.keepScreenOn) { prefs.keepScreenOn = it })
        body.addView(c3)

        // 4 Prayer & reminders
        val c4 = settingCard(getString(R.string.prayer_schedule))
        c4.addView(selectRow(getString(R.string.city), prefs.cityName) { chooseCity { selectTab(3) } })
        c4.addView(selectRow(getString(R.string.timezone), Prayers.tzLabel(Prayers.tzOffsetHours(this, prefs))) { openPrayerSettings() })
        c4.addView(selectRow(getString(R.string.open_onboarding_setup), "") {
            try { startActivity(Intent(this@MainActivity, OnboardingActivity::class.java)) } catch (e: Exception) { }
        })
        c4.addView(selectRow(getString(R.string.fajr_alarm), if (prefs.fajrAlarmEnabled) getString(R.string.ok) else getString(R.string.repeat_off)) { openFajrAlarm() })
        c4.addView(selectRow(getString(R.string.test_reminder), "") {
            try {
                Notif.show(this, 5000, getString(R.string.app_name), getString(R.string.alarm_test_sent), Notif.CH_PRAYER)
                Toast.makeText(this, getString(R.string.alarm_test_sent), Toast.LENGTH_SHORT).show()
            } catch (e: Exception) { }
        })
        body.addView(c4)

        // 5 History & storage
        val c5 = settingCard(getString(R.string.history_storage))
        c5.addView(selectRow(getString(R.string.offline_integrity), if (QuranRepo.integrityOk(this)) getString(R.string.integrity_ok) else getString(R.string.integrity_bad)) {
            Toast.makeText(this, if (QuranRepo.integrityOk(this)) getString(R.string.integrity_ok) else getString(R.string.integrity_bad), Toast.LENGTH_SHORT).show()
        })
        c5.addView(switchRow(getString(R.string.record_history), prefs.recordHistory) { prefs.recordHistory = it })
        c5.addView(selectRow(getString(R.string.clear_cache), "") { clearAudioCache() })
        c5.addView(selectRow(getString(R.string.clear_history), "") { db.clearHistory(); Toast.makeText(this, getString(R.string.history_deleted), Toast.LENGTH_SHORT).show() })
        c5.addView(selectRow(getString(R.string.export_data), "") { exportJson() })
        c5.addView(selectRow(getString(R.string.import_data), "") { importJson() })
        body.addView(c5)

        // 6 About & support
        val c6 = settingCard(getString(R.string.about_support))
        c6.addView(selectRow(getString(R.string.support_dev), "") { openSupport() })
        c6.addView(selectRow(getString(R.string.about_app), "") {
            try { startActivity(Intent(this@MainActivity, AboutActivity::class.java)) } catch (e: Exception) { }
        })
        body.addView(c6)
    }

    private fun settingCard(title: String): LinearLayout {
        val c = Ui.card(this)
        c.setBackgroundColor(cardColor())
        c.addView(Ui.tv(this, title, 16f, textColor(), true))
        c.addView(Ui.vSpace(this, 6))
        return c
    }

    private fun selectRow(label: String, value: String, onClick: () -> Unit): LinearLayout {
        val r = Ui.row(this)
        val l = Ui.tv(this, label, 14f, textColor())
        l.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        r.addView(l)
        if (value.isNotBlank()) r.addView(Ui.tv(this, value, 13f, Ui.color(this, R.color.primary), true))
        r.addView(Ui.hSpace(this, 4))
        r.addView(Ui.icon(this, R.drawable.ic_expand_more, 18, mutedColor()))
        Ui.clickable(r, 48) { onClick() }
        return r
    }

    private fun switchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit): LinearLayout {
        val r = Ui.row(this)
        val l = Ui.tv(this, label, 14f, textColor())
        l.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        r.addView(l)
        val sw = Switch(this)
        sw.isChecked = checked
        sw.setOnCheckedChangeListener { _, v -> onChange(v) }
        r.addView(sw)
        return r
    }

    private fun sliderRow(label: String, min: Int, max: Int, value: Int, onChange: (Int) -> Unit): LinearLayout {
        val col = LinearLayout(this); col.orientation = LinearLayout.VERTICAL
        col.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4))
        val top = Ui.row(this)
        val l = Ui.tv(this, label, 14f, textColor())
        l.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        top.addView(l)
        val valTv = Ui.tv(this, value.toString(), 13f, Ui.color(this, R.color.primary), true)
        top.addView(valTv)
        col.addView(top)
        val sb = SeekBar(this)
        sb.max = max - min
        sb.progress = (value - min).coerceIn(0, max - min)
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                valTv.text = (min + progress).toString()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) { }
            override fun onStopTrackingTouch(seekBar: SeekBar?) { onChange(min + (seekBar?.progress ?: 0)) }
        })
        col.addView(sb)
        return col
    }

    private fun currentQoriName(): String = QuranRepo.qoriList(this).firstOrNull { it.first == prefs.qoriId }?.second ?: prefs.qoriId
    private fun repeatName(): String = when (prefs.repeatMode) {
        "1" -> getString(R.string.repeat_1); "3" -> getString(R.string.repeat_3); "inf" -> getString(R.string.repeat_inf); else -> getString(R.string.repeat_off)
    }
    private fun sleepName(): String = when (prefs.sleepTimerMinutes) {
        15 -> getString(R.string.minutes_15); 30 -> getString(R.string.minutes_30); 45 -> getString(R.string.minutes_45); 60 -> getString(R.string.minutes_60); else -> getString(R.string.repeat_off)
    }
    private fun langName(): String = when (prefs.language) {
        "id" -> getString(R.string.indonesian); "en" -> getString(R.string.english); "ar" -> getString(R.string.arabic); else -> getString(R.string.follow_system)
    }
    private fun themeName(): String = when (prefs.theme) {
        "dark" -> getString(R.string.theme_dark); "sepia" -> getString(R.string.theme_sepia); else -> getString(R.string.theme_light)
    }
    private fun fontName(): String = when (prefs.arabicFont) {
        "scheherazade" -> getString(R.string.font_scheherazade); "system" -> getString(R.string.font_system); else -> getString(R.string.font_amiri)
    }

    private fun chooseQori() {
        val q = QuranRepo.qoriList(this)
        val names = q.map { it.second }.toTypedArray()
        AlertDialog.Builder(this).setTitle(R.string.qori).setItems(names) { _, w ->
            prefs.qoriId = q[w].first
            selectTab(3)
        }.show()
    }
    private fun chooseRepeat() {
        val vals = listOf("0" to R.string.repeat_off, "1" to R.string.repeat_1, "3" to R.string.repeat_3, "inf" to R.string.repeat_inf)
        val labels = vals.map { getString(it.second) }.toTypedArray()
        AlertDialog.Builder(this).setTitle(R.string.repeat).setItems(labels) { _, w ->
            prefs.repeatMode = vals[w].first
            try { PlayerService.active()?.setRepeat(prefs.repeatMode) } catch (e: Exception) { }
            selectTab(3)
        }.show()
    }
    private fun chooseSleep() {
        val vals = listOf(0 to R.string.repeat_off, 15 to R.string.minutes_15, 30 to R.string.minutes_30, 45 to R.string.minutes_45, 60 to R.string.minutes_60)
        val labels = vals.map { getString(it.second) }.toTypedArray()
        AlertDialog.Builder(this).setTitle(R.string.sleep_timer).setItems(labels) { _, w ->
            prefs.sleepTimerMinutes = vals[w].first
            try { PlayerService.active()?.setSleepTimer(prefs.sleepTimerMinutes) } catch (e: Exception) { }
            selectTab(3)
        }.show()
    }
    private fun manageDownloads() {
        val dir = java.io.File(filesDir, "audio")
        val size = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val files = dir.walkTopDown().count { it.isFile }
        AlertDialog.Builder(this)
            .setTitle(R.string.manage_downloads)
            .setMessage("$files file · ${"%.1f".format(size / 1048576f)} MB")
            .setPositiveButton(R.string.delete) { _, _ ->
                try { dir.deleteRecursively() } catch (e: Exception) { }
                Toast.makeText(this, getString(R.string.cache_deleted), Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun toggleCapsule(on: Boolean) {
        try {
            if (on) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !android.provider.Settings.canDrawOverlays(this)) {
                    Toast.makeText(this, getString(R.string.overlay_permission_denied), Toast.LENGTH_SHORT).show()
                    requestOverlay()
                    prefs.capsuleEnabled = false
                    return
                }
                startService(Intent(this, CapsuleOverlayService::class.java))
            } else stopService(Intent(this, CapsuleOverlayService::class.java))
        } catch (e: Exception) { }
    }
    private fun capsulePreview(pct: Int) {
        Toast.makeText(this, "${getString(R.string.capsule_size)}: $pct%", Toast.LENGTH_SHORT).show()
    }
    private fun requestOverlay() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                startActivity(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
        } catch (e: Exception) { }
    }

    private fun chooseLanguage() {
        val vals = listOf("system" to R.string.follow_system, "id" to R.string.indonesian, "en" to R.string.english, "ar" to R.string.arabic)
        val labels = vals.map { getString(it.second) }.toTypedArray()
        AlertDialog.Builder(this).setTitle(R.string.select_language).setItems(labels) { _, w ->
            prefs.setLang(this, vals[w].first)
            try { androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
                when (vals[w].first) {
                    "id" -> androidx.core.os.LocaleListCompat.forLanguageTags("in-ID")
                    "en" -> androidx.core.os.LocaleListCompat.forLanguageTags("en")
                    "ar" -> androidx.core.os.LocaleListCompat.forLanguageTags("ar")
                    else -> androidx.core.os.LocaleListCompat.getEmptyLocaleList()
                }) } catch (e: Exception) { }
            recreate()
        }.show()
    }
    private fun chooseTheme() {
        val vals = listOf("light" to R.string.theme_light, "dark" to R.string.theme_dark, "sepia" to R.string.theme_sepia)
        val labels = vals.map { getString(it.second) }.toTypedArray()
        AlertDialog.Builder(this).setTitle(R.string.theme).setItems(labels) { _, w ->
            prefs.theme = vals[w].first
            recreate()
        }.show()
    }
    private fun chooseFont() {
        val vals = listOf("amiri" to R.string.font_amiri, "scheherazade" to R.string.font_scheherazade, "system" to R.string.font_system)
        val labels = vals.map { getString(it.second) }.toTypedArray()
        AlertDialog.Builder(this).setTitle(R.string.arabic_font).setItems(labels) { _, w ->
            prefs.arabicFont = vals[w].first
            selectTab(3)
        }.show()
    }

    private fun clearAudioCache() {
        try {
            java.io.File(filesDir, "audio").deleteRecursively()
            Toast.makeText(this, getString(R.string.cache_deleted), Toast.LENGTH_SHORT).show()
        } catch (e: Exception) { }
    }

    private fun exportJson() {
        try {
            val obj = org.json.JSONObject()
            obj.put("lastSurah", prefs.lastSurah)
            obj.put("lastAyah", prefs.lastAyah)
            val hist = org.json.JSONArray()
            for (h in db.history(200)) {
                hist.put(org.json.JSONObject().put("surah", h.surah).put("ayah", h.ayah).put("ts", h.ts))
            }
            obj.put("history", hist)
            val bm = org.json.JSONArray()
            for (b in db.bookmarks()) {
                bm.put(org.json.JSONObject().put("surah", b.surah).put("ayah", b.ayah).put("note", b.note).put("tag", b.tag).put("ts", b.ts))
            }
            obj.put("bookmarks", bm)
            val dz = org.json.JSONArray()
            for (d in db.dzikirs()) {
                dz.put(org.json.JSONObject().put("title", d.title).put("arab", d.arab).put("latin", d.latin).put("meaning", d.meaning).put("target", d.target).put("count", d.count))
            }
            obj.put("dzikir", dz)
            val f = java.io.File(filesDir, "quranpedia_backup.json")
            f.writeText(obj.toString())
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, Uri.fromFile(f))
            }
            try { startActivity(Intent.createChooser(i, getString(R.string.export_data))) } catch (e: Exception) { }
            Toast.makeText(this, getString(R.string.data_exported), Toast.LENGTH_SHORT).show()
        } catch (e: Exception) { Toast.makeText(this, getString(R.string.error_network), Toast.LENGTH_SHORT).show() }
    }

    private fun importJson() {
        try {
            val f = java.io.File(filesDir, "quranpedia_backup.json")
            if (!f.exists()) { Toast.makeText(this, getString(R.string.no_data), Toast.LENGTH_SHORT).show(); return }
            val obj = org.json.JSONObject(f.readText())
            prefs.lastSurah = obj.optInt("lastSurah", prefs.lastSurah)
            prefs.lastAyah = obj.optInt("lastAyah", prefs.lastAyah)
            val hist = obj.optJSONArray("history")
            if (hist != null) {
                db.clearHistory()
                for (i in 0 until hist.length()) {
                    val o = hist.getJSONObject(i)
                    db.addHistory(o.optInt("surah", 1), o.optInt("ayah", 1))
                }
            }
            val bm = obj.optJSONArray("bookmarks")
            if (bm != null) {
                for (i in 0 until bm.length()) {
                    val o = bm.getJSONObject(i)
                    db.addBookmark(o.optInt("surah", 1), o.optInt("ayah", 1), o.optString("note"), o.optString("tag"))
                }
            }
            val dz = obj.optJSONArray("dzikir")
            if (dz != null) {
                for (i in 0 until dz.length()) {
                    val o = dz.getJSONObject(i)
                    db.saveDzikir(0, o.optString("title"), o.optString("arab"), o.optString("latin"), o.optString("meaning"), o.optInt("target", 33))
                }
            }
            Toast.makeText(this, getString(R.string.data_imported), Toast.LENGTH_SHORT).show()
            selectTab(3)
        } catch (e: Exception) { Toast.makeText(this, getString(R.string.doa_load_failed), Toast.LENGTH_SHORT).show() }
    }

    private fun openSupport() {
        try {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://sociabuzz.com/kiankiuntahu/tribe")).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
            }
            startActivity(i)
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.no_browser), Toast.LENGTH_SHORT).show()
        }
    }

    // ---------------- helpers ----------------
    private fun headerRow(title: String, geo: Boolean): LinearLayout {
        val r = Ui.row(this)
        r.setPadding(0, 0, 0, Ui.dp(this, 10))
        val t = Ui.tv(this, title, 22f, textColor(), true)
        t.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        r.addView(t)
        val more = Ui.icon(this, R.drawable.ic_more, 24, textColor())
        Ui.clickable(more, 48) { openMoreMenu() }
        r.addView(more)
        return r
    }

    private fun openMoreMenu() {
        val items = listOf(
            getString(R.string.about_app), getString(R.string.support_dev), getString(R.string.read_history), getString(R.string.share_app)
        ).toTypedArray()
        AlertDialog.Builder(this).setItems(items) { _, w ->
            when (w) {
                0 -> try { startActivity(Intent(this, AboutActivity::class.java)) } catch (e: Exception) { }
                1 -> openSupport()
                2 -> openTool("history")
                3 -> shareAppLink()
            }
        }.show()
    }

    private fun shareAppLink() {
        try {
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, getString(R.string.app_name) + " — " + getString(R.string.about_app))
            }
            startActivity(Intent.createChooser(i, getString(R.string.share_app)))
        } catch (e: Exception) { }
    }

    private fun openTool(kind: String) {
        try {
            val i = Intent(this, ToolsActivity::class.java)
            i.putExtra("kind", kind)
            startActivity(i)
        } catch (e: Exception) { }
    }

    private fun openReader(surah: Int, ayah: Int) {
        try {
            val i = Intent(this, ReaderActivity::class.java)
            i.putExtra("surah", surah); i.putExtra("ayah", ayah)
            startActivity(i)
        } catch (e: Exception) { }
    }

    private fun playSurah(surahNo: Int, startIndex: Int) {
        try {
            val qori = prefs.qoriId
            val queue = ArrayList<Triple<Int, Int, String>>()
            for (a in QuranRepo.ayat(this, surahNo)) {
                val u = QuranRepo.audioUrl(a, qori) ?: continue
                queue.add(Triple(surahNo, a.nomorAyat, u))
            }
            if (queue.isEmpty()) { Toast.makeText(this, getString(R.string.audio_unavailable), Toast.LENGTH_SHORT).show(); return }
            val name = QuranRepo.surah(this, surahNo)?.namaLatin ?: "Surah $surahNo"
            PlayerService.qoriName = QuranRepo.qoriList(this).firstOrNull { it.first == qori }?.second ?: ""
            PlayerService.currentSurahName = name
            PlayerService.startWithQueue(this, queue, startIndex, name)
            miniPlayer.visibility = View.VISIBLE
        } catch (e: Exception) { Toast.makeText(this, getString(R.string.audio_error), Toast.LENGTH_SHORT).show() }
    }

    private fun playJuz(juzNo: Int) {
        try {
            val juz = QuranRepo.juz(this).firstOrNull { it.juz == juzNo } ?: return
            val qori = prefs.qoriId
            val queue = ArrayList<Triple<Int, Int, String>>()
            for (s in juz.startSurah..juz.endSurah) {
                val from = if (s == juz.startSurah) juz.startAyat else 1
                val to = if (s == juz.endSurah) juz.endAyat else 999
                for (a in QuranRepo.ayat(this, s)) {
                    if (a.nomorAyat in from..to) {
                        QuranRepo.audioUrl(a, qori)?.let { queue.add(Triple(s, a.nomorAyat, it)) }
                    }
                }
            }
            if (queue.isEmpty()) { Toast.makeText(this, getString(R.string.audio_unavailable), Toast.LENGTH_SHORT).show(); return }
            val name = "Juz $juzNo"
            PlayerService.qoriName = QuranRepo.qoriList(this).firstOrNull { it.first == qori }?.second ?: ""
            PlayerService.currentSurahName = name
            PlayerService.startWithQueue(this, queue, 0, name)
            miniPlayer.visibility = View.VISIBLE
        } catch (e: Exception) { Toast.makeText(this, getString(R.string.audio_error), Toast.LENGTH_SHORT).show() }
    }

    override fun onDestroy() {
        try { ticker?.let { handler.removeCallbacks(it) } } catch (e: Exception) { }
        try { (getSystemService(SENSOR_SERVICE) as? SensorManager)?.unregisterListener(this) } catch (e: Exception) { }
        super.onDestroy()
    }
}
