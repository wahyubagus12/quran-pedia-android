package com.quranpedia.android

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

class PlayerService : Service() {
    companion object {
        const val CHANNEL = "qp_playback"
        const val NOTIF_ID = 1001
        const val ACTION_PLAY = "com.quranpedia.android.PLAY"
        const val ACTION_PAUSE = "com.quranpedia.android.PAUSE"
        const val ACTION_NEXT = "com.quranpedia.android.NEXT"
        const val ACTION_PREV = "com.quranpedia.android.PREV"
        const val ACTION_STOP = "com.quranpedia.android.STOP"
        const val ACTION_TOGGLE = "com.quranpedia.android.TOGGLE"

        var isRunning = false
        var isPlaying = false
        var currentSurah = 1
        var currentSurahName = ""
        var currentAyah = 1
        var qoriName = ""
        var currentUrl: String = ""

        private val listeners = ArrayList<() -> Unit>()
        private var activeInstance: PlayerService? = null
        var listener: (() -> Unit)? = null

        fun active(): PlayerService? = activeInstance
        fun startWithQueue(c: Context, items: List<Triple<Int, Int, String>>, start: Int, surahName: String) {
            try {
                val intent = Intent(c, PlayerService::class.java)
                c.startService(intent)
                val svc = activeInstance
                if (svc != null) svc.setQueueItems(items, start, surahName)
                else pendingQueue = Triple(items, start, surahName)
            } catch (e: Exception) { }
        }
        private var pendingQueue: Triple<List<Triple<Int, Int, String>>, Int, String>? = null
        fun addListener(l: () -> Unit) { listeners.add(l) }
        fun removeListener(l: () -> Unit) { listeners.remove(l) }
        fun notifyChanged() { ArrayList(listeners).forEach { try { it() } catch (e: Exception) { } } }
    }

    inner class LocalBinder : Binder() { fun service(): PlayerService = this@PlayerService }

    private val binder = LocalBinder()
    private var player: MediaPlayer? = null
    private val queue = ArrayList<Triple<Int, Int, String>>()
    private var queueIndex = 0
    private var repeatMode = "0"
    private var speed = 1.0f
    private var sleepEndAt = 0L
    private var useFallback = false
    private var fallbackUrl: String? = null

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        activeInstance = this
        createChannel()
        val p = Prefs(this)
        repeatMode = p.repeatMode
        speed = p.speed
        pendingQueue?.let {
            pendingQueue = null
            setQueueItems(it.first, it.second, it.third)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val a = intent?.action
        try {
            when (a) {
                ACTION_PLAY -> { if (player != null) { player?.start(); isPlaying = true; updateNotif() } else if (currentUrl.isNotEmpty()) { playUrl(currentUrl) } }
                ACTION_PAUSE -> pause()
                ACTION_TOGGLE -> if (isPlaying) pause() else { player?.start(); isPlaying = true; updateNotif() }
                ACTION_NEXT -> next()
                ACTION_PREV -> prev()
                ACTION_STOP -> stopPlayback()
                else -> {}
            }
        } catch (e: Exception) { safeStop() }
        return START_STICKY
    }

    fun setQueueItems(items: List<Triple<Int, Int, String>>, startIndex: Int, surahName: String) {
        queue.clear(); queue.addAll(items)
        queueIndex = startIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0))
        currentSurahName = surahName
        currentSurah = queue.getOrNull(queueIndex)?.first ?: 1
        currentAyah = queue.getOrNull(queueIndex)?.second ?: 1
        queue.getOrNull(queueIndex)?.let { playUrl(it.third) }
    }

    fun playUrl(url: String) {
        try {
            currentUrl = url
            useFallback = false
            fallbackUrl = buildFallback()
            releasePlayer()
            val mp = MediaPlayer()
            mp.setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            mp.setDataSource(url)
            mp.prepareAsync()
            mp.setOnPreparedListener {
                it.setPlaybackParams(it.playbackParams.setSpeed(speed))
                it.start()
                isPlaying = true
                startForeground(NOTIF_ID, buildNotification())
                updateNotif()
                notifyChanged()
            }
            mp.setOnCompletionListener {
                isPlaying = false
                when (repeatMode) {
                    "1" -> playUrl(currentUrl)
                    "3" -> playUrl(currentUrl)
                    else -> next()
                }
                notifyChanged()
            }
            mp.setOnErrorListener { _, _, _ ->
                if (!useFallback && fallbackUrl != null) {
                    useFallback = true
                    try { playUrlInternal(fallbackUrl!!) } catch (e: Exception) { safeStop() }
                } else safeStop()
                true
            }
            player = mp
        } catch (e: Exception) { safeStop() }
    }

    private fun playUrlInternal(url: String) {
        val mp = MediaPlayer()
        mp.setAudioAttributes(AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        mp.setDataSource(url)
        mp.prepareAsync()
        mp.setOnPreparedListener { it.start(); isPlaying = true; updateNotif(); notifyChanged() }
        mp.setOnErrorListener { _, _, _ -> safeStop(); true }
        mp.setOnCompletionListener { isPlaying = false; next(); notifyChanged() }
        player = mp
    }

    private fun buildFallback(): String? {
        return try {
            val q = Prefs(this).qoriId.padStart(2, '0')
            val a = String.format("%03d%03d", currentSurah, currentAyah)
            "https://everyayah.com/data/quran_$q/$a.mp3"
        } catch (e: Exception) { null }
    }

    fun pause() {
        try { player?.pause(); isPlaying = false; updateNotif(); notifyChanged() } catch (e: Exception) { }
    }

    fun resume() {
        try { player?.start(); isPlaying = true; updateNotif(); notifyChanged() } catch (e: Exception) { }
    }

    fun next() {
        try {
            if (queue.isEmpty() || queueIndex >= queue.size - 1) { safeStop(); return }
            queueIndex++
            val (s, a, u) = queue[queueIndex]
            currentSurah = s; currentAyah = a
            playUrl(u)
        } catch (e: Exception) { safeStop() }
    }

    fun prev() {
        try {
            if (queue.isEmpty()) { safeStop(); return }
            if (queueIndex > 0) queueIndex--
            val (s, a, u) = queue[queueIndex]
            currentSurah = s; currentAyah = a
            playUrl(u)
        } catch (e: Exception) { safeStop() }
    }

    fun setRepeat(mode: String) { repeatMode = mode }
    fun setSpeed(s: Float) {
        speed = s.coerceIn(0.75f, 1.5f)
        try { player?.let { it.setPlaybackParams(it.playbackParams.setSpeed(speed)) } } catch (e: Exception) { }
    }
    fun setSleepTimer(minutes: Int) {
        sleepEndAt = if (minutes > 0) System.currentTimeMillis() + minutes * 60000L else 0L
    }
    fun isActive(): Boolean = player != null
    fun sleepRemaining(): Long = if (sleepEndAt > 0) (sleepEndAt - System.currentTimeMillis()).coerceAtLeast(0) else 0

    fun position(): Int = try { player?.currentPosition ?: 0 } catch (e: Exception) { 0 }
    fun duration(): Int = try { player?.duration ?: 0 } catch (e: Exception) { 0 }
    fun seekTo(ms: Int) { try { player?.seekTo(ms) } catch (e: Exception) { } }

    private fun safeStop() {
        isPlaying = false
        try { releasePlayer() } catch (e: Exception) { }
        updateNotif()
        notifyChanged()
    }

    fun stopPlayback() {
        safeStop()
        stopForeground(true)
        notifyChanged()
    }

    private fun releasePlayer() {
        try { player?.stop() } catch (e: Exception) { }
        try { player?.release() } catch (e: Exception) { }
        player = null
    }

    override fun onDestroy() {
        isRunning = false
        isPlaying = false
        if (activeInstance === this) activeInstance = null
        releasePlayer()
        super.onDestroy()
        notifyChanged()
    }

    private fun createChannel() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val ch = NotificationChannel(CHANNEL, getString(R.string.now_playing), NotificationManager.IMPORTANCE_LOW)
                ch.setShowBadge(false)
                val nm = getSystemService(NotificationManager::class.java)
                nm?.createNotificationChannel(ch)
            }
        } catch (e: Exception) { }
    }

    private fun buildNotification(): Notification {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), flags)
        val pauseIntent = PendingIntent.getService(this, 1, Intent(this, PlayerService::class.java).setAction(ACTION_TOGGLE), flags)
        val nextIntent = PendingIntent.getService(this, 2, Intent(this, PlayerService::class.java).setAction(ACTION_NEXT), flags)
        val prevIntent = PendingIntent.getService(this, 3, Intent(this, PlayerService::class.java).setAction(ACTION_PREV), flags)
        val stopIntent = PendingIntent.getService(this, 4, Intent(this, PlayerService::class.java).setAction(ACTION_STOP), flags)
        val title = "${currentSurahName} • ${getString(R.string.ayah)} $currentAyah"
        return NotificationCompat.Builder(this, CHANNEL)
            .setContentTitle(title)
            .setContentText(qoriName)
            .setSmallIcon(R.drawable.ic_play_white)
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .setOngoing(isPlaying)
            .addAction(R.drawable.ic_prev, getString(R.string.back), prevIntent)
            .addAction(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play, getString(R.string.now_playing), pauseIntent)
            .addAction(R.drawable.ic_next, getString(R.string.next), nextIntent)
            .addAction(R.drawable.ic_stop, getString(R.string.stop_playback), stopIntent)
            .build()
    }

    private fun updateNotif() {
        try {
            if (isRunning && (player != null || isPlaying)) {
                val nm = getSystemService(NotificationManager::class.java)
                nm?.notify(NOTIF_ID, buildNotification())
            }
        } catch (e: Exception) { }
    }
}
