package com.quranpedia.android

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

class ReaderActivity : AppCompatActivity() {
    private lateinit var prefs: Prefs
    private lateinit var db: Db
    private var surahNo = 1
    private var juzMode = false
    private var highlightAyah = 1
    private var surahName = ""
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main)
    private lateinit var contentBox: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var headerTitle: android.widget.TextView
    private var focusMode = false
    private var mushafMode = false
    private var fontScale = 1.0f
    private var openedAt = System.currentTimeMillis()
    private var lastSavedAyah = 1
    private val handler = Handler(Looper.getMainLooper())
    private var seekbar: SeekBar? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        db = Db(this)
        applyTheme(prefs)
        surahNo = intent.getIntExtra("surah", prefs.lastSurah).coerceIn(1, 114)
        highlightAyah = intent.getIntExtra("ayah", 1).coerceAtLeast(1)
        juzMode = intent.getBooleanExtra("juzMode", false)
        focusMode = prefs.focusMode
        mushafMode = prefs.mushafMode
        fontScale = prefs.arabicSize / 26f

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(resolveBg())

        // Solid header
        val header = LinearLayout(this)
        header.orientation = LinearLayout.VERTICAL
        header.setBackgroundColor(resolveBg())
        header.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8))

        val row1 = Ui.row(this)
        val back = Ui.icon(this, R.drawable.ic_back, 24, textColor())
        back.setBackgroundResource(R.drawable.bg_round_icon)
        back.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10))
        back.contentDescription = getString(R.string.back)
        Ui.clickable(back, 48) { finish() }
        row1.addView(back)
        row1.addView(Ui.hSpace(this, 10))
        headerTitle = Ui.tv(this, "", 17f, textColor(), true)
        headerTitle.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        headerTitle.maxLines = 1
        row1.addView(headerTitle)
        val playBtn = Ui.icon(this, R.drawable.ic_play, 22, Ui.color(this, R.color.white))
        playBtn.setBackgroundResource(R.drawable.bg_round_icon)
        playBtn.setBackground(Ui.pill(this, Ui.color(this, R.color.primary), 24))
        playBtn.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12))
        playBtn.contentDescription = getString(R.string.play_surah)
        Ui.clickable(playBtn, 48) { playCurrent() }
        row1.addView(playBtn)
        row1.addView(Ui.hSpace(this, 8))
        val jumpBtn = Ui.icon(this, R.drawable.ic_search, 22, textColor())
        jumpBtn.setBackgroundResource(R.drawable.bg_round_icon)
        jumpBtn.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10))
        jumpBtn.contentDescription = getString(R.string.jump_ayah)
        Ui.clickable(jumpBtn, 48) { jumpDialog() }
        row1.addView(jumpBtn)
        header.addView(row1)
        header.addView(Ui.vSpace(this, 4))

        val row2 = Ui.row(this)
        row2.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0)
        row2.addView(toolButton(getString(R.string.font_size_a_minus)) { adjustFont(-2) })
        row2.addView(Ui.hSpace(this, 6))
        row2.addView(toolButton(getString(R.string.font_size_a_plus)) { adjustFont(2) })
        row2.addView(Ui.hSpace(this, 6))
        row2.addView(toolButton(getString(R.string.focus_mode)) {
            focusMode = !focusMode; prefs.focusMode = focusMode; setContentView(root)
        })
        row2.addView(Ui.hSpace(this, 6))
        row2.addView(toolButton(getString(R.string.mushaf_mode)) {
            mushafMode = !mushafMode; prefs.mushafMode = mushafMode; rebuildContent(); setContentView(root)
        })
        row2.addView(Ui.hSpace(this, 6))
        row2.addView(toolButton(getString(R.string.download_audio)) { downloadAudio() })
        header.addView(row2)
        root.addView(header)

        scroll = ScrollView(this)
        scroll.isFillViewport = true
        scroll.clipToPadding = false
        scroll.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        contentBox = LinearLayout(this)
        contentBox.orientation = LinearLayout.VERTICAL
        contentBox.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 120))
        scroll.addView(contentBox)
        root.addView(scroll)

        if (prefs.keepScreenOn) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(root)
        window.decorView.setOnApplyWindowInsetsListener { v, insets ->
            val pad = v.paddingLeft
            v.setPadding(pad, insets.systemWindowInsetTop, pad, insets.systemWindowInsetBottom)
            insets
        }
        rebuildContent()
        scroll.post {
            try {
                contentBox.findViewWithTag<LinearLayout>("ayah_$highlightAyah")?.let { scroll.smoothScrollTo(0, it.top) }
            } catch (e: Exception) { }
        }
    }

    private fun toolButton(label: String, onClick: () -> Unit): android.widget.TextView {
        val t = Ui.tv(this, label, 12f, textColor(), true)
        t.gravity = Gravity.CENTER
        t.setBackground(Ui.rounded(this, Ui.color(this, R.color.card_solid), 1, Ui.color(this, R.color.card_border), 14))
        t.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10))
        t.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 44))
        t.minimumHeight = Ui.dp(this, 48)
        t.isClickable = true
        t.setOnClickListener { onClick() }
        return t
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

    private fun cardColor(): Int = when (prefs.theme) {
        "dark" -> Ui.color(this, R.color.theme_dark_card)
        "sepia" -> Ui.color(this, R.color.theme_sepia_card)
        else -> Ui.color(this, R.color.card_solid)
    }

    private fun resolveBg(): Int = when (prefs.theme) {
        "dark" -> Ui.color(this, R.color.theme_dark_bg)
        "sepia" -> Ui.color(this, R.color.theme_sepia_bg)
        else -> Ui.color(this, R.color.bg_light)
    }

    private fun adjustFont(delta: Int) {
        prefs.arabicSize = prefs.arabicSize + delta
        fontScale = prefs.arabicSize / 26f
        rebuildContent()
    }

    private fun arabicTypeface(): Typeface {
        return try {
            when (prefs.arabicFont) {
                "scheherazade" -> resources.getFont(R.font.scheherazade_new)
                "system" -> Typeface.DEFAULT
                else -> resources.getFont(R.font.amiri_regular)
            }
        } catch (e: Exception) { Typeface.DEFAULT }
    }

    private fun rebuildContent() {
        contentBox.removeAllViews()
        val ayahs: List<Ayat>
        if (juzMode) {
            val juz = QuranRepo.juz(this).firstOrNull { it.juz == juzNumber } ?: QuranRepo.juz(this).firstOrNull()
            if (juz == null) { showError(); return }
            val list = ArrayList<Ayat>()
            for (s in juz.startSurah..juz.endSurah) {
                val sa = QuranRepo.ayat(this, s)
                val from = if (s == juz.startSurah) juz.startAyat else 1
                val to = if (s == juz.endSurah) juz.endAyat else sa.size
                for (a in sa) if (a.nomorAyat in from..to) list.add(a)
            }
            ayahs = list
            surahName = "Juz ${juz.juz}"
        } else {
            ayahs = QuranRepo.ayat(this, surahNo)
            val s = QuranRepo.surah(this, surahNo)
            surahName = s?.namaLatin ?: "Surah $surahNo"
        }
        headerTitle.text = if (juzMode) surahName else "$surahName • ${getString(R.string.ayah)} ${ayahs.size}"

        if (!juzMode) {
            val s = QuranRepo.surah(this, surahNo)
            val titleCard = Ui.card(this)
            titleCard.setBackgroundColor(cardColor())
            val nameAr = Ui.tv(this, s?.nama ?: "", 26f, textColor(), true)
            nameAr.gravity = Gravity.CENTER
            nameAr.setTypeface(arabicTypeface())
            titleCard.addView(nameAr)
            val nameLat = Ui.tv(this, s?.namaLatin ?: "", 18f, textColor(), true)
            nameLat.gravity = Gravity.CENTER
            titleCard.addView(nameLat)
            val meta = Ui.tv(this, "${s?.arti ?: ""} · ${s?.tempatTurun ?: ""} · ${s?.jumlahAyat ?: 0} ${getString(R.string.ayah)}", 12f, mutedColor())
            meta.gravity = Gravity.CENTER
            titleCard.addView(meta)
            contentBox.addView(titleCard)
            if (surahNo != 1 && surahNo != 9) {
                val basm = Ui.tv(this, "بِسْمِ اللّٰهِ الرَّحْمٰنِ الرَّحِيْمِ", prefs.arabicSize.toFloat(), textColor())
                basm.gravity = Gravity.CENTER
                basm.setTypeface(arabicTypeface())
                basm.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 14))
                basm.setLineSpacing(Ui.dp(this, 6).toFloat(), 1f)
                contentBox.addView(basm)
            }
        }

        for (ay in ayahs) {
            val card = LinearLayout(this)
            card.orientation = LinearLayout.VERTICAL
            card.tag = "ayah_${ay.nomorAyat}"
            card.setBackground(Ui.rounded(this, cardColor(), 1,
                if (ay.nomorAyat == highlightAyah) Ui.color(this, R.color.primary) else Ui.color(this, R.color.card_border), 18))
            val p = Ui.dp(this, 14)
            card.setPadding(p, p, p, p)
            card.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = Ui.dp(this@ReaderActivity, 12)
            }

            val top = Ui.row(this)
            val num = Ui.tv(this, "${ay.nomorAyat}", 12f, Ui.color(this, R.color.white), true)
            num.gravity = Gravity.CENTER
            num.background = Ui.pill(this, Ui.color(this, R.color.primary), 16)
            num.layoutParams = LinearLayout.LayoutParams(Ui.dp(this, 32), Ui.dp(this, 32))
            top.addView(num)
            top.addView(Ui.hSpace(this, 10))
            val spacer = android.view.View(this)
            spacer.layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
            top.addView(spacer)
            if (isSajdah(ay)) {
                val saj = Ui.tv(this, getString(R.string.said_sajdah), 11f, Ui.color(this, R.color.primary), true)
                saj.setBackground(Ui.rounded(this, Ui.color(this, R.color.highlight_green), 0, 0, 10))
                saj.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4))
                top.addView(saj)
            }
            card.addView(top)
            card.addView(Ui.vSpace(this, 8))

            val arab = Ui.tv(this, ay.teksArab, prefs.arabicSize * fontScale, textColor())
            arab.gravity = Gravity.RIGHT
            arab.setTypeface(arabicTypeface())
            arab.setLineSpacing(Ui.dp(this, 8).toFloat(), 1f)
            card.addView(arab)

            if (!mushafMode && prefs.showLatin) {
                card.addView(Ui.vSpace(this, 6))
                val lat = Ui.tv(this, ay.teksLatin, prefs.latinSize.toFloat(), Ui.color(this, R.color.primary))
                lat.setTypeface(Typeface.DEFAULT, Typeface.ITALIC)
                card.addView(lat)
            }
            if (!mushafMode && prefs.showTranslation) {
                card.addView(Ui.vSpace(this, 4))
                card.addView(Ui.tv(this, ay.teksIndonesia, prefs.translationSize.toFloat(), mutedColor()))
            }
            if (!focusMode) {
                card.addView(Ui.vSpace(this, 8))
                val actions = Ui.row(this)
                actions.addView(actionChip(R.drawable.ic_play, R.string.now_playing) { playAyah(ay) })
                actions.addView(actionChip(R.drawable.ic_bookmark_outline, R.string.bookmark) { toggleBookmark(ay) })
                actions.addView(actionChip(R.drawable.ic_share, R.string.copy_ayah) { copyAyah(ay) })
                actions.addView(actionChip(R.drawable.ic_share, R.string.share_card) { shareCard(ay) })
                card.addView(actions)
            }
            contentBox.addView(card)
        }
    }

    private fun ayahList(): List<Ayat> = if (juzMode) emptyList() else QuranRepo.ayat(this, surahNo)

    private fun isSajdah(ay: Ayat): Boolean {
        val sajdahRefs = listOf(7 to 206, 13 to 15, 16 to 49, 17 to 109, 22 to 18, 25 to 60, 27 to 25, 32 to 15, 38 to 24, 41 to 37, 53 to 62, 84 to 21, 96 to 19, 39 to 25)
        if (juzMode) {
            return false
        }
        return sajdahRefs.any { it.first == surahNo && it.second == ay.nomorAyat }
    }

    private fun actionChip(icon: Int, label: Int, onClick: () -> Unit): LinearLayout {
        val chip = LinearLayout(this)
        chip.orientation = LinearLayout.HORIZONTAL
        chip.gravity = Gravity.CENTER
        chip.setBackground(Ui.rounded(this, Ui.color(this, R.color.bg_light), 1, Ui.color(this, R.color.card_border), 16))
        chip.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8))
        chip.minimumHeight = Ui.dp(this, 44)
        val iv = Ui.icon(this, icon, 18, mutedColor())
        chip.addView(iv)
        chip.addView(Ui.hSpace(this, 4))
        chip.addView(Ui.tv(this, getString(label), 11f, mutedColor()).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        chip.layoutParams = LinearLayout.LayoutParams(0, Ui.dp(this@ReaderActivity, 44), 1f).apply { leftMargin = Ui.dp(this@ReaderActivity, 3); rightMargin = Ui.dp(this@ReaderActivity, 3) }
        chip.isClickable = true
        chip.setOnClickListener { onClick() }
        return chip
    }

    private val juzNumber: Int get() = intent.getIntExtra("juz", 1).coerceIn(1, 30)

    private fun showError() {
        contentBox.addView(Ui.tv(this, getString(R.string.doa_load_failed), 14f, mutedColor()))
    }

    private fun playCurrent() {
        try {
            val qori = prefs.qoriId
            val queue = ArrayList<Triple<Int, Int, String>>()
            val list = ayahList()
            for (a in list) {
                val u = QuranRepo.audioUrl(a, qori) ?: continue
                queue.add(Triple(surahNo, a.nomorAyat, u))
            }
            if (queue.isEmpty()) {
                Toast.makeText(this, getString(R.string.audio_unavailable), Toast.LENGTH_SHORT).show()
                return
            }
            PlayerService.currentSurahName = surahName
            PlayerService.qoriName = QuranRepo.qoriList(this).firstOrNull { it.first == qori }?.second ?: ""
            PlayerService.startWithQueue(this, queue, 0, surahName)
            showMiniPlayer()
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.audio_error), Toast.LENGTH_SHORT).show()
        }
    }

    private fun playAyah(ay: Ayat) {
        try {
            val u = QuranRepo.audioUrl(ay, prefs.qoriId) ?: return
            PlayerService.currentSurahName = surahName
            PlayerService.qoriName = QuranRepo.qoriList(this).firstOrNull { it.first == prefs.qoriId }?.second ?: ""
            PlayerService.startWithQueue(this, arrayListOf(Triple(surahNo, ay.nomorAyat, u)), 0, surahName)
            showMiniPlayer()
        } catch (e: Exception) { }
    }

    private fun showMiniPlayer() {
        // Mini player controls integrated via Android notification for this reader; no extra view needed
    }

    private fun toggleBookmark(ay: Ayat) {
        val existing = db.bookmark(surahNo, ay.nomorAyat)
        if (existing == null) {
            db.addBookmark(surahNo, ay.nomorAyat, "", "")
            Toast.makeText(this, getString(R.string.bookmark_saved), Toast.LENGTH_SHORT).show()
        } else {
            db.removeBookmark(surahNo, ay.nomorAyat)
            Toast.makeText(this, getString(R.string.bookmark_removed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun copyAyah(ay: Ayat) {
        try {
            val clip = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            val text = "${ay.teksArab}\n\n${ay.teksLatin}\n\n${ay.teksIndonesia}\n\n[$surahName: ${ay.nomorAyat}]"
            clip.setPrimaryClip(android.content.ClipData.newPlainText("ayah", text))
            Toast.makeText(this, getString(R.string.copy_success), Toast.LENGTH_SHORT).show()
        } catch (e: Exception) { }
    }

    private fun shareCard(ay: Ayat) {
        try {
            val w = 1080
            val h = 1350
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(Color.parseColor("#0E5A53"))
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.color = Color.parseColor("#0A3834")
            canvas.drawRoundRect(60f, 200f, w - 60f, h - 200f, 48f, 48f, paint)
            paint.color = Color.WHITE
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = 44f
            paint.typeface = Typeface.DEFAULT_BOLD
            canvas.drawText(surahName, w / 2f, 140f, paint)
            paint.textSize = 46f
            paint.typeface = Typeface.DEFAULT
            drawWrapped(canvas, ay.teksArab, w / 2f, 350f, w - 180f, paint, 72f)
            paint.textSize = 30f
            paint.color = Color.parseColor("#BFE3DA")
            drawWrapped(canvas, ay.teksIndonesia, w / 2f, 900f, w - 180f, paint, 48f)
            paint.color = Color.parseColor("#BFE3DA")
            paint.textSize = 28f
            canvas.drawText("${surahName} · ${getString(R.string.ayah)} ${ay.nomorAyat}", w / 2f, h - 260f, paint)
            canvas.drawText(getString(R.string.app_name), w / 2f, h - 140f, paint)

            val dir = File(cacheDir, "cards")
            dir.mkdirs()
            val file = File(dir, "ayah_${surahNo}_${ay.nomorAyat}.png")
            FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
            val uri = FileProvider.getUriForFile(this, packageName + ".fileprovider", file)
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(i, getString(R.string.share_card)))
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.no_image_app), Toast.LENGTH_SHORT).show()
        }
    }

    private fun drawWrapped(canvas: Canvas, text: String, cx: Float, startY: Float, maxW: Float, paint: Paint, lineH: Float) {
        val words = text.split(" ")
        var line = ""
        var y = startY
        for (word in words) {
            val test = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(test) > maxW && line.isNotEmpty()) {
                canvas.drawText(line, cx, y, paint)
                y += lineH
                line = word
            } else line = test
        }
        if (line.isNotEmpty()) canvas.drawText(line, cx, y, paint)
    }

    private fun jumpDialog() {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8))
        val sInput = Ui.edit(this, getString(R.string.select_surah), InputType.TYPE_CLASS_NUMBER)
        val aInput = Ui.edit(this, getString(R.string.select_ayah), InputType.TYPE_CLASS_NUMBER)
        if (!juzMode) {
            sInput.setText(surahNo.toString())
            aInput.setText(highlightAyah.toString())
        }
        box.addView(sInput)
        box.addView(aInput)
        AlertDialog.Builder(this)
            .setTitle(R.string.jump_ayah)
            .setView(box)
            .setPositiveButton(R.string.go) { _, _ ->
                try {
                    if (!juzMode) {
                        val s = sInput.text.toString().toIntOrNull()?.coerceIn(1, 114) ?: surahNo
                        val a = aInput.text.toString().toIntOrNull()?.coerceIn(1, 300) ?: 1
                        surahNo = s
                        highlightAyah = a
                        rebuildContent()
                    } else {
                        val j = sInput.text.toString().toIntOrNull()?.coerceIn(1, 30) ?: 1
                        intent.putExtra("juz", j)
                        rebuildContent()
                    }
                } catch (e: Exception) { }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun downloadAudio() {
        try {
            val list = ayahList()
            if (list.isEmpty()) return
            val dir = File(filesDir, "audio/${prefs.qoriId}")
            dir.mkdirs()
            Toast.makeText(this, getString(R.string.loading), Toast.LENGTH_SHORT).show()
            scope.launch {
                var ok = 0
                for (a in list) {
                    val url = QuranRepo.audioUrl(a, prefs.qoriId) ?: continue
                    val f = File(dir, String.format("%03d%03d.mp3", surahNo, a.nomorAyat))
                    if (f.exists()) { ok++; continue }
                    try {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            java.net.URL(url).openStream().use { input -> f.outputStream().use { input.copyTo(it) } }
                        }
                        ok++
                    } catch (e: Exception) { }
                }
                runOnUiThread { Toast.makeText(this@ReaderActivity, if (ok > 0) getString(R.string.cache_done) else getString(R.string.audio_error), Toast.LENGTH_SHORT).show() }
            }
        } catch (e: Exception) { }
    }

    private fun applyTheme(prefs: Prefs) {
        when (prefs.theme) {
            "dark" -> setTheme(R.style.Theme_QuranPedia_Dark)
            "sepia" -> setTheme(R.style.Theme_QuranPedia_Sepia)
            else -> setTheme(R.style.Theme_QuranPedia)
        }
    }

    override fun onPause() {
        super.onPause()
        try {
            if (!juzMode && prefs.recordHistory) {
                db.addHistory(surahNo, highlightAyah)
                prefs.lastSurah = surahNo
                prefs.lastAyah = highlightAyah
            }
        } catch (e: Exception) { }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
