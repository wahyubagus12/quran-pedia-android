package com.quranpedia.android

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class ToolsActivity : AppCompatActivity() {
    private lateinit var prefs: Prefs
    private lateinit var db: Db

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this); db = Db(this)
        applyTheme(prefs)
        val kind = intent.getStringExtra("kind") ?: "doa"
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(bg())
        root.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 8))

        val head = Ui.row(this)
        val back = Ui.icon(this, R.drawable.ic_back, 24, txt())
        back.setBackgroundResource(R.drawable.bg_round_icon)
        back.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10))
        Ui.clickable(back, 48) { finish() }
        head.addView(back); head.addView(Ui.hSpace(this, 10))
        val title = Ui.tv(this, titleFor(kind), 19f, txt(), true)
        title.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        head.addView(title)
        root.addView(head); root.addView(Ui.vSpace(this, 10))

        val scroll = ScrollView(this)
        scroll.isFillViewport = true
        scroll.clipToPadding = false
        scroll.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(0, 0, 0, Ui.dp(this, 32))
        scroll.addView(box)
        root.addView(scroll)
        setContentView(root)
        window.decorView.setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(Ui.dp(this, 16), insets.systemWindowInsetTop + Ui.dp(this, 12), Ui.dp(this, 16), insets.systemWindowInsetBottom + Ui.dp(this, 8))
            insets
        }
        when (kind) {
            "doa" -> buildDoa(box)
            "khatam" -> buildKhatam(box)
            "tracker" -> buildTracker(box)
            "tasbih" -> buildTasbih(box)
            "history" -> buildHistory(box)
            "category" -> buildCategory(box, intent.getStringExtra("cat") ?: "morning")
            "dzikir_list" -> buildDzikirList(box)
            else -> buildDoa(box)
        }
    }

    private fun titleFor(k: String): String = when (k) {
        "doa" -> getString(R.string.doa_title)
        "khatam" -> getString(R.string.khatam_target)
        "tracker" -> getString(R.string.tracker_title)
        "tasbih" -> getString(R.string.digital_tasbih)
        "history" -> getString(R.string.read_history)
        "category" -> getString(catTitle(intent.getStringExtra("cat") ?: "morning"))
        "dzikir_list" -> getString(R.string.my_dzikir)
        else -> getString(R.string.app_name)
    }

    private fun catTitle(cat: String): Int = when (cat) {
        "morning" -> R.string.cat_morning
        "evening" -> R.string.cat_evening
        "sleep" -> R.string.cat_sleep
        "wakeup" -> R.string.cat_wakeup
        "after_prayer" -> R.string.cat_after_prayer
        else -> R.string.cat_daily
    }

    private fun buildDoa(box: LinearLayout) {
        val list = QuranRepo.doaQurani(this)
        if (list.isEmpty()) { box.addView(Ui.tv(this, getString(R.string.no_data), 14f, muted())); return }
        for ((ref, ay) in list) {
            val card = Ui.card(this)
            card.setBackgroundColor(cardBg())
            val s = ref.substringBefore(":")
            val a = ref.substringAfter(":")
            card.addView(Ui.tv(this, "${getString(R.string.surah)} $s · ${getString(R.string.ayah)} $a", 12f, Ui.color(this, R.color.primary), true))
            val ar = Ui.tv(this, ay.teksArab, 22f, txt())
            ar.gravity = Gravity.RIGHT
            try { ar.setTypeface(resources.getFont(R.font.amiri_regular)) } catch (e: Exception) { }
            ar.setLineSpacing(Ui.dp(this, 6).toFloat(), 1f)
            card.addView(ar)
            card.addView(Ui.tv(this, ay.teksLatin, 13f, muted()))
            card.addView(Ui.tv(this, ay.teksIndonesia, 14f, txt()))
            Ui.clickable(card, 48) {
                val i = Intent(this, ReaderActivity::class.java)
                i.putExtra("surah", s.toIntOrNull() ?: 1)
                i.putExtra("ayah", a.toIntOrNull() ?: 1)
                try { startActivity(i) } catch (e: Exception) { }
            }
            box.addView(card)
        }
    }

    private fun buildKhatam(box: LinearLayout) {
        val (days, start) = db.khatam()
        val elapsed = ((System.currentTimeMillis() - start) / 86400000L).toInt().coerceAtLeast(0)
        val percent = if (days > 0) ((elapsed.coerceAtMost(days)) * 100 / days) else 0
        val card = Ui.card(this); card.setBackgroundColor(cardBg())
        card.addView(Ui.tv(this, "${getString(R.string.khatam_progress)}: $percent%", 18f, txt(), true))
        card.addView(Ui.tv(this, "${getString(R.string.khatam_days)}: $days · ${getString(R.string.khatam_start)}: ${SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(start))}", 13f, muted()))
        val bar = android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        bar.max = 100; bar.progress = percent
        bar.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this@ToolsActivity, 16)).apply { topMargin = Ui.dp(this@ToolsActivity, 10) }
        card.addView(bar)
        card.addView(Ui.tv(this, getString(R.string.khatam_desc), 13f, muted()).apply { setPadding(0, Ui.dp(this@ToolsActivity, 8), 0, 0) })
        box.addView(card)
        val edit = Ui.edit(this, getString(R.string.khatam_days), android.text.InputType.TYPE_CLASS_NUMBER)
        edit.setText(days.toString())
        box.addView(edit)
        val save = Ui.btn(this, getString(R.string.save))
        Ui.clickable(save, 48) {
            val d = edit.text.toString().toIntOrNull()?.coerceIn(1, 365) ?: 30
            db.setKhatam(d, System.currentTimeMillis())
            Toast.makeText(this, getString(R.string.settings_saved), Toast.LENGTH_SHORT).show()
            recreate()
        }
        box.addView(save)
    }

    private fun buildTracker(box: LinearLayout) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val items = listOf("fajr" to R.string.fajr_prayer, "dhuhr" to R.string.dhuhr_prayer, "asr" to R.string.asr_prayer,
            "maghrib" to R.string.maghrib_prayer, "isha" to R.string.isha_prayer, "dzikir_pagi" to R.string.dzikir_pagi,
            "dzikir_petang" to R.string.dzikir_petang, "read_quran" to R.string.read_quran)
        val card = Ui.card(this); card.setBackgroundColor(cardBg())
        card.addView(Ui.tv(this, getString(R.string.tracker_desc), 13f, muted()))
        for ((key, label) in items) {
            card.addView(Ui.divider(this))
            val row = Ui.row(this)
            val t = Ui.tv(this, getString(label), 14f, txt())
            t.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            row.addView(t)
            val done = db.tracker(today, key)
            val chk = Ui.icon(this, R.drawable.ic_check, 22,
                if (done) Ui.color(this, R.color.primary) else Ui.color(this, R.color.text_muted))
            chk.setBackground(Ui.rounded(this,
                if (done) Ui.color(this, R.color.highlight_green) else Ui.color(this, R.color.bg_light), 1,
                Ui.color(this, R.color.card_border), 12))
            chk.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8))
            Ui.clickable(chk, 48) {
                val now = !db.tracker(today, key)
                db.setTracker(today, key, now)
                Toast.makeText(this, getString(if (now) R.string.settings_saved else R.string.ok), Toast.LENGTH_SHORT).show()
                card.removeAllViews(); buildTracker(box)
            }
            row.addView(chk)
            card.addView(row)
        }
        box.addView(card)
    }

    private fun buildTasbih(box: LinearLayout) {
        var count = 0
        val target = prefs.tasbihTarget.coerceAtLeast(1)
        val card = Ui.card(this); card.setBackgroundColor(cardBg())
        card.gravity = Gravity.CENTER
        val label = Ui.tv(this, prefs.tasbihLabel, 18f, txt(), true)
        label.gravity = Gravity.CENTER
        card.addView(label)
        val num = Ui.tv(this, "0", 56f, Ui.color(this, R.color.primary), true)
        num.gravity = Gravity.CENTER
        card.addView(num)
        val targetView = Ui.tv(this, "/ $target", 16f, muted())
        targetView.gravity = Gravity.CENTER
        card.addView(targetView)
        card.minimumHeight = 0
        Ui.clickable(card, 48) {
            count++
            num.text = count.toString()
            try {
                val vib = getSystemService(VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) vib?.vibrate(VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE))
                else @Suppress("DEPRECATION") vib?.vibrate(20)
            } catch (e: Exception) { }
            if (count == target) Toast.makeText(this, getString(R.string.target_reached), Toast.LENGTH_SHORT).show()
        }
        box.addView(card)
        val reset = Ui.btn(this, getString(R.string.reset), R.color.primary)
        Ui.clickable(reset, 48) { count = 0; num.text = "0" }
        box.addView(reset); box.addView(Ui.vSpace(this, 8))
        val edit = Ui.edit(this, getString(R.string.title_label))
        edit.setText(prefs.tasbihLabel)
        box.addView(edit)
        val targetEdit = Ui.edit(this, getString(R.string.count_label), android.text.InputType.TYPE_CLASS_NUMBER)
        targetEdit.setText(prefs.tasbihTarget.toString())
        box.addView(targetEdit)
        val save = Ui.btn(this, getString(R.string.save))
        Ui.clickable(save, 48) {
            prefs.tasbihLabel = edit.text.toString().ifBlank { "Subhanallah" }
            prefs.tasbihTarget = targetEdit.text.toString().toIntOrNull()?.coerceIn(1, 10000) ?: 33
            recreate()
        }
        box.addView(save)
    }

    private fun buildHistory(box: LinearLayout) {
        val list = db.history(80)
        if (list.isEmpty()) {
            box.addView(Ui.tv(this, getString(R.string.no_history), 14f, muted()))
            return
        }
        for (h in list) {
            val s = QuranRepo.surah(this, h.surah)
            val card = Ui.card(this); card.setBackgroundColor(cardBg())
            card.orientation = LinearLayout.HORIZONTAL; card.gravity = Gravity.CENTER_VERTICAL
            val col = LinearLayout(this); col.orientation = LinearLayout.VERTICAL
            col.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            col.addView(Ui.tv(this, "${s?.namaLatin ?: "Surah"} · ${h.surah}:${h.ayah}", 15f, txt(), true))
            col.addView(Ui.tv(this, SimpleDateFormat("dd MMM yyyy HH:mm", Locale.US).format(Date(h.ts)), 12f, muted()))
            card.addView(col)
            val del = Ui.icon(this, R.drawable.ic_delete, 20, muted())
            Ui.clickable(del, 48) {
                db.deleteHistory(h.id)
                Toast.makeText(this, getString(R.string.history_deleted), Toast.LENGTH_SHORT).show()
                recreate()
            }
            card.addView(del)
            Ui.clickable(card, 48) {
                val i = Intent(this, ReaderActivity::class.java)
                i.putExtra("surah", h.surah); i.putExtra("ayah", h.ayah)
                try { startActivity(i) } catch (e: Exception) { }
            }
            box.addView(card)
        }
        val clear = Ui.btn(this, getString(R.string.clear_history), R.color.primary)
        Ui.clickable(clear, 48) { db.clearHistory(); recreate() }
        box.addView(clear)
    }

    private fun buildCategory(box: LinearLayout, cat: String) {
        val refs: List<Pair<Int, Int>> = when (cat) {
            "morning" -> listOf(2 to 255, 3 to 190, 23 to 115, 112 to 1, 113 to 1, 114 to 1)
            "evening" -> listOf(2 to 255, 59 to 22, 112 to 1, 113 to 1, 114 to 1)
            "sleep" -> listOf(2 to 255, 112 to 1, 113 to 1, 114 to 1)
            "wakeup" -> listOf(3 to 190, 25 to 74)
            "after_prayer" -> listOf(33 to 41, 33 to 56)
            else -> listOf(2 to 201, 2 to 286, 3 to 8, 25 to 74, 40 to 191)
        }
        box.addView(Ui.tv(this, getString(R.string.cat_daily_desc), 13f, muted()))
        box.addView(Ui.vSpace(this, 8))
        for ((s, a) in refs) {
            val ay = QuranRepo.ayat(this, s).firstOrNull { it.nomorAyat == a } ?: continue
            val card = Ui.card(this); card.setBackgroundColor(cardBg())
            val surah = QuranRepo.surah(this, s)
            card.addView(Ui.tv(this, "${surah?.namaLatin ?: "Surah"} · $s:$a", 12f, Ui.color(this, R.color.primary), true))
            val ar = Ui.tv(this, ay.teksArab, 21f, txt())
            ar.gravity = Gravity.RIGHT
            try { ar.setTypeface(resources.getFont(R.font.amiri_regular)) } catch (e: Exception) { }
            card.addView(ar)
            card.addView(Ui.tv(this, ay.teksLatin, 13f, muted()))
            card.addView(Ui.tv(this, ay.teksIndonesia, 14f, txt()))
            box.addView(card)
        }
    }

    private fun buildDzikirList(box: LinearLayout) {
        val list = db.dzikirs()
        if (list.isEmpty()) { box.addView(Ui.tv(this, getString(R.string.no_dzikir_yet), 14f, muted())); return }
        for (d in list) {
            val card = Ui.card(this); card.setBackgroundColor(cardBg())
            card.addView(Ui.tv(this, d.title, 16f, txt(), true))
            val ar = Ui.tv(this, d.arab, 20f, txt())
            ar.gravity = Gravity.RIGHT
            card.addView(ar)
            if (d.latin.isNotBlank()) card.addView(Ui.tv(this, d.latin, 13f, muted()))
            if (d.meaning.isNotBlank()) card.addView(Ui.tv(this, d.meaning, 14f, txt()))
            box.addView(card)
        }
    }

    private fun bg(): Int = when (prefs.theme) {
        "dark" -> Ui.color(this, R.color.theme_dark_bg)
        "sepia" -> Ui.color(this, R.color.theme_sepia_bg)
        else -> Ui.color(this, R.color.bg_light)
    }
    private fun cardBg(): Int = when (prefs.theme) {
        "dark" -> Ui.color(this, R.color.theme_dark_card)
        "sepia" -> Ui.color(this, R.color.theme_sepia_card)
        else -> Ui.color(this, R.color.card_solid)
    }
    private fun txt(): Int = when (prefs.theme) {
        "dark" -> Ui.color(this, R.color.theme_dark_text)
        "sepia" -> Ui.color(this, R.color.theme_sepia_text)
        else -> Ui.color(this, R.color.text_primary)
    }
    private fun muted(): Int = when (prefs.theme) {
        "dark" -> Ui.color(this, R.color.theme_dark_muted)
        "sepia" -> Ui.color(this, R.color.theme_sepia_muted)
        else -> Ui.color(this, R.color.text_muted)
    }
    private fun applyTheme(prefs: Prefs) {
        when (prefs.theme) {
            "dark" -> setTheme(R.style.Theme_QuranPedia_Dark)
            "sepia" -> setTheme(R.style.Theme_QuranPedia_Sepia)
            else -> setTheme(R.style.Theme_QuranPedia)
        }
    }
}
