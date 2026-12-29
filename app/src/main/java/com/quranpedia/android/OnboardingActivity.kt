package com.quranpedia.android

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import androidx.appcompat.app.AppCompatActivity

class OnboardingActivity : AppCompatActivity() {
    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        applyTheme(prefs)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Ui.color(this, R.color.geo_deep_start))
        root.setPadding(Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 16))

        val scroll = ScrollView(this)
        scroll.isFillViewport = true
        scroll.clipToPadding = false
        scroll.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        val content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL
        content.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 24))

        val bell = Ui.icon(this, R.drawable.ic_bell_white, 40, Color.WHITE)
        bell.layoutParams = LinearLayout.LayoutParams(Ui.dp(this@OnboardingActivity, 72), Ui.dp(this@OnboardingActivity, 72)).apply {
            gravity = 1
        }
        bell.setBackgroundResource(R.drawable.bg_round_icon)
        bell.setColorFilter(Color.parseColor("#0E5A53"))
        bell.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16))
        content.addView(bell)
        content.addView(Ui.vSpace(this, 12))

        val h = Ui.tv(this, getString(R.string.onboarding_title), 24f, Color.WHITE, true)
        h.gravity = 1
        content.addView(h)
        val sub = Ui.tv(this, getString(R.string.onboarding_subtitle), 14f, Color.parseColor("#BFE3DA"))
        sub.gravity = 1
        content.addView(sub)
        content.addView(Ui.vSpace(this, 18))

        val card1 = Ui.card(this)
        card1.setBackgroundColor(Color.parseColor("#FFFFFF"))
        card1.addView(Ui.tv(this, getString(R.string.reminder_dzikir), 16f, Ui.color(this, R.color.text_primary), true))
        card1.addView(Ui.vSpace(this, 8))
        card1.addView(switchRow(getString(R.string.reminder_shalawat), getString(R.string.reminder_shalawat_desc), prefs.dzikirShalawat) { prefs.dzikirShalawat = it })
        card1.addView(Ui.divider(this))
        card1.addView(switchRow(getString(R.string.reminder_subhanallah), getString(R.string.reminder_subhanallah_desc_placeholder), prefs.dzikirSubhanallah) { prefs.dzikirSubhanallah = it })
        card1.addView(Ui.divider(this))
        card1.addView(switchRow(getString(R.string.reminder_istighfar), getString(R.string.reminder_shalawat_desc), prefs.dzikirIstighfar) { prefs.dzikirIstighfar = it })
        content.addView(card1)

        val card2 = Ui.card(this)
        card2.setBackgroundColor(Color.parseColor("#FFFFFF"))
        card2.addView(Ui.tv(this, getString(R.string.reminder_prayer), 16f, Ui.color(this, R.color.text_primary), true))
        card2.addView(Ui.vSpace(this, 6))
        card2.addView(Ui.tv(this, getString(R.string.reminder_prayer_desc), 14f, Ui.color(this, R.color.text_muted)))
        val prayerSwitch = Switch(this)
        prayerSwitch.text = getString(R.string.prayer_notify)
        prayerSwitch.isChecked = prefs.prayerNotify
        prayerSwitch.setOnCheckedChangeListener { _, v -> prefs.prayerNotify = v }
        prayerSwitch.setTextColor(Ui.color(this, R.color.text_primary))
        prayerSwitch.minHeight = Ui.dp(this, 48)
        card2.addView(prayerSwitch)
        content.addView(card2)

        scroll.addView(content)
        root.addView(scroll)

        val cont = Ui.btn(this, getString(R.string.continue_btn))
        Ui.clickable(cont, 48) {
            prefs.onboardingDone = true
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 202)
                }
            } catch (e: Exception) { }
            try { AlarmScheduler.schedulePrayerReminders(this) } catch (e: Exception) { }
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }
        root.addView(cont)
        setContentView(root)
        window.decorView.setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(Ui.dp(this, 16), insets.systemWindowInsetTop + Ui.dp(this, 16), Ui.dp(this, 16), insets.systemWindowInsetBottom + Ui.dp(this, 8))
            insets
        }
    }

    private fun switchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit): LinearLayout {
        val r = Ui.row(this)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        col.addView(Ui.tv(this, title, 15f, Ui.color(this, R.color.text_primary), true))
        col.addView(Ui.tv(this, subtitle, 12f, Ui.color(this, R.color.text_muted)))
        r.addView(col)
        val sw = Switch(this)
        sw.isChecked = checked
        sw.minHeight = Ui.dp(this, 48)
        sw.setOnCheckedChangeListener { _, v -> onChange(v) }
        r.addView(sw)
        return r
    }

    private fun applyTheme(prefs: Prefs) {
        when (prefs.theme) {
            "dark" -> setTheme(R.style.Theme_QuranPedia_Dark)
            "sepia" -> setTheme(R.style.Theme_QuranPedia_Sepia)
            else -> setTheme(R.style.Theme_QuranPedia)
        }
    }
}
