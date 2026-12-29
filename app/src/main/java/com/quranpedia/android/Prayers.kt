package com.quranpedia.android

import android.content.Context
import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.CalculationParameters
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.Qibla
import com.batoulapps.adhan.data.DateComponents
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class City(val name: String, val lat: Double, val lon: Double, val tz: Int)

data class PrayerSlot(val key: String, val timeMillis: Long)

object Prayers {
    const val KAABA_LAT = 21.4225
    const val KAABA_LON = 39.8262
    private var citiesCache: List<City>? = null

    fun cities(c: Context): List<City> {
        citiesCache?.let { return it }
        val out = ArrayList<City>()
        try {
            val txt = c.assets.open("cities_id.json").bufferedReader().use { it.readText() }
            val arr = JSONObject(txt).getJSONArray("cities")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(City(o.getString("name"), o.getDouble("lat"), o.getDouble("lon"), o.getInt("tz")))
            }
        } catch (e: Exception) { }
        citiesCache = out
        return out
    }

    fun tzOffsetHours(c: Context, prefs: Prefs): Int {
        if (prefs.tzOverride != 99) return prefs.tzOverride
        return try {
            val raw = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 3600000.0
            raw.toInt()
        } catch (e: Exception) { 7 }
    }

    fun tzLabel(hours: Int): String = when (hours) {
        7 -> "WIB"
        8 -> "WITA"
        9 -> "WIT"
        else -> {
            val sign = if (hours >= 0) "+" else "-"
            String.format(Locale.US, "UTC%s%d", sign, kotlin.math.abs(hours))
        }
    }

    fun params(c: Context, prefs: Prefs): CalculationParameters {
        val p = CalculationMethod.OTHER.parameters
        p.fajrAngle = 20.0
        p.ishaAngle = 18.0
        p.madhab = com.batoulapps.adhan.Madhab.SHAFI
        p.adjustments.fajr = 2
        p.adjustments.sunrise = 2
        p.adjustments.dhuhr = 2
        p.adjustments.asr = 2
        p.adjustments.maghrib = 2
        p.adjustments.isha = 2
        return p
    }

    fun coords(prefs: Prefs): Pair<Double, Double> {
        if (prefs.useGps && !prefs.gpsLat.isNaN() && !prefs.gpsLon.isNaN())
            return prefs.gpsLat.toDouble() to prefs.gpsLon.toDouble()
        return prefs.cityLat.toDouble() to prefs.cityLon.toDouble()
    }

    fun slots(c: Context, prefs: Prefs, dayOffset: Int = 0): List<PrayerSlot> {
        val out = ArrayList<PrayerSlot>()
        try {
            val (lat, lon) = coords(prefs)
            val (tzH, _) = run { val h = tzOffsetHours(c, prefs); h to 0 }
            val tz = SimpleTimeZoneCompat.fixed(tzH)
            val cal = Calendar.getInstance(tz)
            cal.add(Calendar.DAY_OF_YEAR, dayOffset)
            val dc = DateComponents(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
            val pt = PrayerTimes(Coordinates(lat, lon), dc, params(c, prefs))
            val corr = prefs.correction * 60000L
            val fajr = pt.fajr.time + corr
            val sunrise = pt.sunrise.time + corr
            val dhuhr = pt.dhuhr.time + corr
            val asr = pt.asr.time + corr
            val maghrib = pt.maghrib.time + corr
            val isha = pt.isha.time + corr
            out.add(PrayerSlot("imsak", fajr - 10 * 60000L))
            out.add(PrayerSlot("fajr", fajr))
            out.add(PrayerSlot("sunrise", sunrise))
            out.add(PrayerSlot("dhuha", sunrise + 15 * 60000L))
            out.add(PrayerSlot("dhuhr", dhuhr))
            out.add(PrayerSlot("asr", asr))
            out.add(PrayerSlot("maghrib", maghrib))
            out.add(PrayerSlot("isha", isha))
        } catch (e: Exception) { }
        return out
    }

    fun qiblaDegrees(prefs: Prefs): Double {
        return try {
            val (lat, lon) = coords(prefs)
            Qibla(Coordinates(lat, lon)).direction
        } catch (e: Exception) { 295.0 }
    }

    fun distanceKm(prefs: Prefs): Double {
        val (lat1, lon1) = coords(prefs)
        val lat2 = KAABA_LAT
        val lon2 = KAABA_LON
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
            Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
            Math.sin(dLon / 2) * Math.sin(dLon / 2)
        val cc = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        return r * cc
    }

    fun hijri(c: Context, prefs: Prefs): String {
        return try {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, prefs.hijriAdjust)
            val outFmt = SimpleDateFormat("d MMMM yyyy", Locale("in", "ID"))
            outFmt.format(cal.time)
        } catch (e: Exception) { "" }
    }

    fun formatTime(millis: Long, tzHours: Int): String {
        return try {
            val f = SimpleDateFormat("HH:mm", Locale.US)
            f.timeZone = SimpleTimeZoneCompat.fixed(tzHours)
            f.format(Date(millis))
        } catch (e: Exception) { "--:--" }
    }

    fun nextSlot(slots: List<PrayerSlot>, now: Long): PrayerSlot? =
        slots.firstOrNull { it.timeMillis > now }
}

object SimpleTimeZoneCompat {
    fun fixed(hours: Int): TimeZone = TimeZone.getTimeZone(String.format(Locale.US, "GMT%+03d:%02d", hours, 0))
}
