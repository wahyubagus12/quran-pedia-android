package com.quranpedia.android

import android.content.Context
import android.content.SharedPreferences

class Prefs(c: Context) {
    private val sp: SharedPreferences = c.applicationContext.getSharedPreferences("qp_prefs", Context.MODE_PRIVATE)

    var language: String
        get() = sp.getString("language", "system") ?: "system"
        set(v) = sp.edit().putString("language", v).apply()
    var theme: String
        get() = sp.getString("theme", "light") ?: "light"
        set(v) = sp.edit().putString("theme", v).apply()
    var arabicFont: String
        get() = sp.getString("arabic_font", "amiri") ?: "amiri"
        set(v) = sp.edit().putString("arabic_font", v).apply()
    var arabicSize: Int
        get() = sp.getInt("arabic_size", 26)
        set(v) = sp.edit().putInt("arabic_size", v.coerceIn(18, 46)).apply()
    var latinSize: Int
        get() = sp.getInt("latin_size", 14)
        set(v) = sp.edit().putInt("latin_size", v.coerceIn(11, 24)).apply()
    var translationSize: Int
        get() = sp.getInt("translation_size", 15)
        set(v) = sp.edit().putInt("translation_size", v.coerceIn(12, 26)).apply()
    var showLatin: Boolean
        get() = sp.getBoolean("show_latin", true)
        set(v) = sp.edit().putBoolean("show_latin", v).apply()
    var showTranslation: Boolean
        get() = sp.getBoolean("show_translation", true)
        set(v) = sp.edit().putBoolean("show_translation", v).apply()
    var keepScreenOn: Boolean
        get() = sp.getBoolean("keep_screen_on", false)
        set(v) = sp.edit().putBoolean("keep_screen_on", v).apply()
    var focusMode: Boolean
        get() = sp.getBoolean("focus_mode", false)
        set(v) = sp.edit().putBoolean("focus_mode", v).apply()
    var mushafMode: Boolean
        get() = sp.getBoolean("mushaf_mode", false)
        set(v) = sp.edit().putBoolean("mushaf_mode", v).apply()

    var qoriId: String
        get() = sp.getString("qori_id", "01") ?: "01"
        set(v) = sp.edit().putString("qori_id", v).apply()
    var repeatMode: String
        get() = sp.getString("repeat_mode", "0") ?: "0"
        set(v) = sp.edit().putString("repeat_mode", v).apply()
    var speed: Float
        get() = sp.getFloat("speed", 1.0f)
        set(v) = sp.edit().putFloat("speed", v.coerceIn(0.75f, 1.5f)).apply()
    var sleepTimerMinutes: Int
        get() = sp.getInt("sleep_timer", 0)
        set(v) = sp.edit().putInt("sleep_timer", v).apply()

    var capsuleEnabled: Boolean
        get() = sp.getBoolean("capsule_enabled", false)
        set(v) = sp.edit().putBoolean("capsule_enabled", v).apply()
    var capsulePercent: Int
        get() = sp.getInt("capsule_percent", 75)
        set(v) = sp.edit().putInt("capsule_percent", v.coerceIn(55, 100)).apply()

    var cityName: String
        get() = sp.getString("city_name", "Jakarta") ?: "Jakarta"
        set(v) = sp.edit().putString("city_name", v).apply()
    var cityLat: Float
        get() = sp.getFloat("city_lat", -6.2088f)
        set(v) = sp.edit().putFloat("city_lat", v).apply()
    var cityLon: Float
        get() = sp.getFloat("city_lon", 106.8456f)
        set(v) = sp.edit().putFloat("city_lon", v).apply()
    var useGps: Boolean
        get() = sp.getBoolean("use_gps", false)
        set(v) = sp.edit().putBoolean("use_gps", v).apply()
    var gpsLat: Float
        get() = sp.getFloat("gps_lat", Float.NaN)
        set(v) = sp.edit().putFloat("gps_lat", v).apply()
    var gpsLon: Float
        get() = sp.getFloat("gps_lon", Float.NaN)
        set(v) = sp.edit().putFloat("gps_lon", v).apply()
    var tzOverride: Int
        get() = sp.getInt("tz_override", 99)
        set(v) = sp.edit().putInt("tz_override", v).apply()
    var correction: Int
        get() = sp.getInt("correction", 0)
        set(v) = sp.edit().putInt("correction", v.coerceIn(-10, 10)).apply()
    var hijriAdjust: Int
        get() = sp.getInt("hijri_adjust", 0)
        set(v) = sp.edit().putInt("hijri_adjust", v.coerceIn(-2, 2)).apply()
    var preReminderMinutes: Int
        get() = sp.getInt("pre_reminder", 0)
        set(v) = sp.edit().putInt("pre_reminder", v).apply()
    var fajrAlarmEnabled: Boolean
        get() = sp.getBoolean("fajr_alarm", false)
        set(v) = sp.edit().putBoolean("fajr_alarm", v).apply()
    var sleepModeEnabled: Boolean
        get() = sp.getBoolean("sleep_mode", false)
        set(v) = sp.edit().putBoolean("sleep_mode", v).apply()
    var recordHistory: Boolean
        get() = sp.getBoolean("record_history", true)
        set(v) = sp.edit().putBoolean("record_history", v).apply()

    var prayerNotify: Boolean
        get() = sp.getBoolean("prayer_notify", true)
        set(v) = sp.edit().putBoolean("prayer_notify", v).apply()
    var prayerMuteFlags: String
        get() = sp.getString("prayer_mute_flags", "") ?: ""
        set(v) = sp.edit().putString("prayer_mute_flags", v).apply()

    var dzikirShalawat: Boolean
        get() = sp.getBoolean("dzk_shalawat", true)
        set(v) = sp.edit().putBoolean("dzk_shalawat", v).apply()
    var dzikirSubhanallah: Boolean
        get() = sp.getBoolean("dzk_subhanallah", false)
        set(v) = sp.edit().putBoolean("dzk_subhanallah", v).apply()
    var dzikirIstighfar: Boolean
        get() = sp.getBoolean("dzk_istighfar", false)
        set(v) = sp.edit().putBoolean("dzk_istighfar", v).apply()
    var onboardingDone: Boolean
        get() = sp.getBoolean("onboarding_done", false)
        set(v) = sp.edit().putBoolean("onboarding_done", v).apply()

    var lastSurah: Int
        get() = sp.getInt("last_surah", 1)
        set(v) = sp.edit().putInt("last_surah", v).apply()
    var lastAyah: Int
        get() = sp.getInt("last_ayah", 1)
        set(v) = sp.edit().putInt("last_ayah", v).apply()
    var tasbihTarget: Int
        get() = sp.getInt("tasbih_target", 33)
        set(v) = sp.edit().putInt("tasbih_target", v).apply()
    var tasbihLabel: String
        get() = sp.getString("tasbih_label", "Subhanallah") ?: "Subhanallah"
        set(v) = sp.edit().putString("tasbih_label", v).apply()

    fun setLang(context: Context, lang: String) {
        language = lang
        val loc = when (lang) {
            "id" -> java.util.Locale("in", "ID")
            "en" -> java.util.Locale.ENGLISH
            "ar" -> java.util.Locale("ar")
            else -> java.util.Locale.getDefault()
        }
        java.util.Locale.setDefault(loc)
        val cfg = context.resources.configuration
        cfg.setLocale(loc)
        context.resources.updateConfiguration(cfg, context.resources.displayMetrics)
    }
}
