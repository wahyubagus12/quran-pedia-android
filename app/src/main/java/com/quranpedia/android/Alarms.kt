package com.quranpedia.android

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import java.util.Calendar

object Notif {
    const val CH_PRAYER = "qp_prayer"
    const val CH_DZIKIR = "qp_dzikir"

    fun ensureChannels(c: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = c.getSystemService(NotificationManager::class.java) ?: return
                nm.createNotificationChannel(NotificationChannel(CH_PRAYER, c.getString(R.string.prayer_schedule), NotificationManager.IMPORTANCE_HIGH))
                nm.createNotificationChannel(NotificationChannel(CH_DZIKIR, c.getString(R.string.reminder_dzikir), NotificationManager.IMPORTANCE_DEFAULT))
            }
        } catch (e: Exception) { }
    }

    fun show(c: Context, id: Int, title: String, text: String, channel: String) {
        try {
            ensureChannels(c)
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
            val open = PendingIntent.getActivity(c, id, Intent(c, MainActivity::class.java), flags)
            val n = NotificationCompat.Builder(c, channel)
                .setSmallIcon(R.drawable.ic_bell_white)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .setContentIntent(open)
                .build()
            val nm = c.getSystemService(NotificationManager::class.java)
            nm?.notify(id, n)
        } catch (e: Exception) { }
    }
}

object AlarmScheduler {
    private const val REQ_BASE = 2000

    private fun alarmManager(c: Context): AlarmManager? =
        try { c.getSystemService(Context.ALARM_SERVICE) as? AlarmManager } catch (e: Exception) { null }

    fun canExact(c: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val am = alarmManager(c)
                am?.canScheduleExactAlarms() ?: false
            } else true
        } catch (e: Exception) { false }
    }

    fun scheduleAt(c: Context, requestCode: Int, triggerAt: Long, title: String, text: String, channel: String) {
        try {
            val am = alarmManager(c) ?: return
            val intent = Intent(c, PrayerAlarmReceiver::class.java).apply {
                action = "com.quranpedia.android.ALARM"
                putExtra("title", title)
                putExtra("text", text)
                putExtra("channel", channel)
                putExtra("req", requestCode)
            }
            val flags = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0) or PendingIntent.FLAG_UPDATE_CURRENT
            val pi = PendingIntent.getBroadcast(c, requestCode, intent, flags)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                if (canExact(c)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } catch (e: Exception) { }
    }

    fun cancelAll(c: Context) {
        try {
            val am = alarmManager(c) ?: return
            val flags = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0) or PendingIntent.FLAG_UPDATE_CURRENT
            for (i in 0 until 40) {
                val pi = PendingIntent.getBroadcast(c, REQ_BASE + i, Intent(c, PrayerAlarmReceiver::class.java).setAction("com.quranpedia.android.ALARM"), flags)
                am.cancel(pi)
            }
        } catch (e: Exception) { }
    }

    fun schedulePrayerReminders(c: Context) {
        try {
            val prefs = Prefs(c)
            cancelAll(c)
            if (!prefs.prayerNotify) return
            val slots = Prayers.slots(c, prefs, 0)
            val now = System.currentTimeMillis()
            val pre = prefs.preReminderMinutes
            var code = REQ_BASE
            val mute = prefs.prayerMuteFlags.split(",")
            for (s in slots) {
                if (s.key == "sunrise" || s.key == "dhuha" || s.key == "imsak") continue
                if (mute.contains(s.key)) continue
                val trig = s.timeMillis - pre * 60000L
                if (trig <= now) continue
                val label = prayerLabel(c, s.key)
                scheduleAt(c, code++, trig, c.getString(R.string.app_name), "$label • ${c.getString(R.string.prayer_schedule)}", Notif.CH_PRAYER)
                if (code > REQ_BASE + 30) break
            }
            if (prefs.fajrAlarmEnabled) {
                val fajr = slots.firstOrNull { it.key == "fajr" }
                if (fajr != null && fajr.timeMillis - 15 * 60000L > now) {
                    scheduleAt(c, 2999, fajr.timeMillis - 15 * 60000L, c.getString(R.string.fajr_alarm), c.getString(R.string.prayer_schedule), Notif.CH_PRAYER)
                }
            }
        } catch (e: Exception) { }
    }

    fun prayerLabel(c: Context, key: String): String = when (key) {
        "imsak" -> c.getString(R.string.imssak)
        "fajr" -> c.getString(R.string.fajr)
        "sunrise" -> c.getString(R.string.sunrise)
        "dhuha" -> c.getString(R.string.dhuha)
        "dhuhr" -> c.getString(R.string.dhuhr)
        "asr" -> c.getString(R.string.asr)
        "maghrib" -> c.getString(R.string.maghrib)
        "isha" -> c.getString(R.string.isha)
        else -> key
    }
}

class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        try {
            if (context == null || intent == null) return
            val title = intent.getStringExtra("title") ?: context.getString(R.string.app_name)
            val text = intent.getStringExtra("text") ?: context.getString(R.string.prayer_schedule)
            val channel = intent.getStringExtra("channel") ?: Notif.CH_PRAYER
            val req = intent.getIntExtra("req", 2000)
            Notif.show(context, req, title, text, channel)
            // reschedule tomorrow's reminders if needed
            if (req in 2000..2998 && Prefs(context).prayerNotify) {
                AlarmScheduler.schedulePrayerReminders(context)
            }
        } catch (e: Exception) { }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        try {
            if (context == null || intent == null) return
            val p = Prefs(context)
            if (p.prayerNotify) AlarmScheduler.schedulePrayerReminders(context)
        } catch (e: Exception) { }
    }
}
