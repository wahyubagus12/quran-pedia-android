package com.quranpedia.android

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class AboutActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = Prefs(this)
        applyTheme(prefs)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Ui.color(this, R.color.bg_light))
        root.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16))

        val head = Ui.row(this)
        val back = Ui.icon(this, R.drawable.ic_back, 24, Ui.color(this, R.color.text_primary))
        back.setBackgroundResource(R.drawable.bg_round_icon)
        back.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10))
        back.contentDescription = getString(R.string.back)
        Ui.clickable(back, 48) { finish() }
        head.addView(back)
        head.addView(Ui.hSpace(this, 12))
        val title = Ui.tv(this, getString(R.string.about_app), 20f, Ui.color(this, R.color.text_primary), true)
        title.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        head.addView(title)
        root.addView(head)
        root.addView(Ui.vSpace(this, 12))

        val scroll = ScrollView(this)
        scroll.isFillViewport = true
        scroll.clipToPadding = false
        scroll.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        val content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL
        content.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 24))

        val card = Ui.card(this)
        val bodyKey = when (prefs.language) {
            "en" -> R.string.about_body_en
            "ar" -> R.string.about_body_ar
            "id" -> R.string.about_body_id
            else -> if (java.util.Locale.getDefault().language == "in" || java.util.Locale.getDefault().language == "id") R.string.about_body_id
                    else if (java.util.Locale.getDefault().language == "ar") R.string.about_body_ar else R.string.about_body_en
        }
        val body = Ui.tv(this, getString(bodyKey), 15f, Ui.color(this, R.color.text_primary))
        body.setLineSpacing(Ui.dp(this, 4).toFloat(), 1f)
        card.addView(body)
        card.addView(Ui.vSpace(this, 12))
        val credit = Ui.tv(this, getString(R.string.dev_credit), 14f, Ui.color(this, R.color.primary), true)
        credit.gravity = Gravity.START
        card.addView(credit)
        content.addView(card)

        val support = Ui.btn(this, getString(R.string.support_dev))
        Ui.clickable(support, 48) { openSupport() }
        content.addView(support)
        content.addView(Ui.vSpace(this, 10))

        val share = Ui.btn(this, getString(R.string.share_app), R.color.primary)
        Ui.clickable(share, 48) { shareApp() }
        content.addView(share)
        content.addView(Ui.vSpace(this, 10))

        val refs = Ui.btn(this, getString(R.string.reference_sources), R.color.card_solid, Ui.color(this, R.color.primary))
        refs.background = Ui.rounded(this, Ui.color(this, R.color.card_solid), 1, Ui.color(this, R.color.card_border), 28)
        Ui.clickable(refs, 48) { showRefs() }
        content.addView(refs)

        scroll.addView(content)
        root.addView(scroll)
        setContentView(root)
        window.decorView.setOnApplyWindowInsetsListener { v, insets ->
            val top = insets.systemWindowInsetTop
            val bottom = insets.systemWindowInsetBottom
            v.setPadding(Ui.dp(this, 16), top + Ui.dp(this, 16), Ui.dp(this, 16), bottom + Ui.dp(this, 8))
            insets
        }
    }

    private fun applyTheme(prefs: Prefs) {
        when (prefs.theme) {
            "dark" -> setTheme(R.style.Theme_QuranPedia_Dark)
            "sepia" -> setTheme(R.style.Theme_QuranPedia_Sepia)
            else -> setTheme(R.style.Theme_QuranPedia)
        }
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

    private fun shareApp() {
        try {
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, getString(R.string.app_name) + " - " + getString(R.string.about_body_id).take(120))
            }
            startActivity(Intent.createChooser(i, getString(R.string.share_app)))
        } catch (e: Exception) { }
    }

    private fun showRefs() {
        try {
            AlertDialog.Builder(this)
                .setTitle(R.string.reference_sources)
                .setMessage(R.string.ref_body)
                .setPositiveButton(R.string.ok, null)
                .show()
        } catch (e: Exception) { }
    }
}
