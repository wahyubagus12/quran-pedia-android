package com.quranpedia.android

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class SearchActivity : AppCompatActivity() {
    private lateinit var prefs: Prefs
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private lateinit var resultBox: LinearLayout
    private lateinit var empty: android.widget.TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        applyTheme(prefs)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Ui.color(this, R.color.bg_light))
        root.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 8))

        val head = Ui.row(this)
        val back = Ui.icon(this, R.drawable.ic_back, 24, Ui.color(this, R.color.text_primary))
        back.setBackgroundResource(R.drawable.bg_round_icon)
        back.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10))
        back.contentDescription = getString(R.string.back)
        Ui.clickable(back, 48) { finish() }
        head.addView(back)
        head.addView(Ui.hSpace(this, 10))
        val title = Ui.tv(this, getString(R.string.search), 20f, Ui.color(this, R.color.text_primary), true)
        title.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        head.addView(title)
        root.addView(head)
        root.addView(Ui.vSpace(this, 10))

        val input = Ui.edit(this, getString(R.string.search_hint)).apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
        }
        root.addView(input)
        input.requestFocus()

        empty = Ui.tv(this, getString(R.string.search_min_chars), 14f, Ui.color(this, R.color.text_muted))
        empty.gravity = Gravity.CENTER
        root.addView(empty)

        val scroll = ScrollView(this)
        scroll.isFillViewport = true
        scroll.clipToPadding = false
        scroll.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        resultBox = LinearLayout(this)
        resultBox.orientation = LinearLayout.VERTICAL
        resultBox.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 24))
        scroll.addView(resultBox)
        root.addView(scroll)

        setContentView(root)
        window.decorView.setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(Ui.dp(this, 16), insets.systemWindowInsetTop + Ui.dp(this, 12), Ui.dp(this, 16), insets.systemWindowInsetBottom + Ui.dp(this, 8))
            insets
        }

        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) { }
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { }
            override fun afterTextChanged(s: Editable?) {
                val q = s?.toString() ?: ""
                job?.cancel()
                job = scope.launch {
                    kotlinx.coroutines.delay(250)
                    runSearch(q)
                }
            }
        })
    }

    private fun runSearch(q: String) {
        resultBox.removeAllViews()
        if (q.trim().length < 2) {
            empty.text = getString(R.string.search_min_chars)
            empty.visibility = android.view.View.VISIBLE
            return
        }
        val surahHits = QuranRepo.searchSurahTerm(this, q)
        val ayahHits = QuranRepo.searchAyah(this, q, 60)
        if (surahHits.isEmpty() && ayahHits.isEmpty()) {
            empty.text = getString(R.string.search_no_result)
            empty.visibility = android.view.View.VISIBLE
            return
        }
        empty.visibility = android.view.View.GONE
        for (s in surahHits.take(8)) {
            val card = Ui.card(this)
            card.orientation = LinearLayout.HORIZONTAL
            card.gravity = Gravity.CENTER_VERTICAL
            val num = Ui.tv(this, s.nomor.toString(), 14f, Ui.color(this, R.color.white), true)
            num.gravity = Gravity.CENTER
            num.background = Ui.pill(this, Ui.color(this, R.color.primary), 18)
            num.layoutParams = LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36))
            card.addView(num)
            card.addView(Ui.hSpace(this, 12))
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            col.addView(Ui.tv(this, s.namaLatin, 15f, Ui.color(this, R.color.text_primary), true))
            col.addView(Ui.tv(this, "${s.jumlahAyat} ${getString(R.string.ayah)} · ${s.tempatTurun} · ${s.arti}", 12f, Ui.color(this, R.color.text_muted)))
            card.addView(col)
            Ui.clickable(card, 48) { openReader(s.nomor, 1) }
            resultBox.addView(card)
        }
        for ((surahNo, ay, snippet) in ayahHits) {
            val card = Ui.card(this)
            val s = QuranRepo.surah(this, surahNo)
            card.addView(Ui.tv(this, "${s?.namaLatin ?: "Surah"} · ${getString(R.string.ayah)} ${ay.nomorAyat}", 12f, Ui.color(this, R.color.primary), true))
            val ar = Ui.tv(this, ay.teksArab, 19f, Ui.color(this, R.color.text_primary))
            ar.gravity = Gravity.RIGHT
            ar.setLineSpacing(Ui.dp(this, 4).toFloat(), 1f)
            card.addView(ar)
            val snip = Ui.tv(this, snippet ?: "", 13f, Ui.color(this, R.color.text_muted))
            snip.maxLines = 2
            card.addView(snip)
            Ui.clickable(card, 48) { openReader(surahNo, ay.nomorAyat) }
            resultBox.addView(card)
        }
    }

    private fun openReader(surah: Int, ayah: Int) {
        try {
            val i = Intent(this, ReaderActivity::class.java)
            i.putExtra("surah", surah)
            i.putExtra("ayah", ayah)
            startActivity(i)
        } catch (e: Exception) { }
    }

    private fun applyTheme(prefs: Prefs) {
        when (prefs.theme) {
            "dark" -> setTheme(R.style.Theme_QuranPedia_Dark)
            "sepia" -> setTheme(R.style.Theme_QuranPedia_Sepia)
            else -> setTheme(R.style.Theme_QuranPedia)
        }
    }

    override fun onDestroy() {
        try { scope.cancel() } catch (e: Exception) { }
        super.onDestroy()
    }
}
