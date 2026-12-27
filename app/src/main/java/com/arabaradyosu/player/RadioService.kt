package com.arabaradyosu.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.arabaradyosu.MainActivity
import com.arabaradyosu.R
import com.arabaradyosu.alarm.RadioAlarm
import com.arabaradyosu.data.Prefs
import com.arabaradyosu.data.Station
import com.arabaradyosu.data.StationRepository
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * Arka planda radyo çalan servis. Bildirim, kilit ekranı, kulaklık ve Bluetooth
 * kontrollerini Media3 MediaSession sağlar.
 */
class RadioService : MediaSessionService() {

    private var session: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val handler = Handler(Looper.getMainLooper())
    private var retryCount = 0
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val retryRunnable = Runnable {
        if (player.currentMediaItem != null && player.playWhenReady && !stoppedForCall &&
            player.playbackState == Player.STATE_IDLE
        ) {
            player.prepare()
        }
    }

    // ---- Telefon görüşmesi ----
    // Görüşme sırasında (CarPlay/T-Box üzerinden veya telefonda) radyo sesi tamamen
    // bırakır: çalmayı durdurur ve ses çıkışını serbest bırakır. Görüşme bitince
    // canlı yayına kaldığı yerden değil, şu anki yayına yeniden bağlanır.
    private lateinit var audioManager: AudioManager
    private var stoppedForCall = false
    private var lastMode = AudioManager.MODE_NORMAL
    private var modeListener: Any? = null // AudioManager.OnModeChangedListener (Android 12+)
    private val modePoll = object : Runnable {
        override fun run() {
            onAudioMode(audioManager.mode)
            handler.postDelayed(this, 700)
        }
    }
    private val resumeAfterCall = Runnable {
        if (!isCallMode(audioManager.mode) && stoppedForCall) {
            stoppedForCall = false
            if (player.currentMediaItem != null) {
                player.prepare()
                player.play()
            }
        }
    }

    private val sleepRunnable = Runnable {
        player.stop()
        Prefs.setSleepEnd(this, 0L)
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(AudioManager::class.java)
        player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                // Canlı yayınlarda kopmalar olur (tünel, çekmeyen yer, araç yeni açıldı):
                // artan aralıklarla yeniden dene; internet gelince de hemen dene.
                if (player.currentMediaItem != null && retryCount < 8) {
                    val wait = (2_000L shl retryCount).coerceAtMost(30_000L)
                    retryCount++
                    handler.removeCallbacks(retryRunnable)
                    handler.postDelayed(retryRunnable, wait)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) retryCount = 0
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                // Kullanıcı görüşme sırasında elle çal derse otomatik devam etme.
                if (playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) {
                    stoppedForCall = false
                }
            }
        })

        audioSession.value = player.audioSessionId
        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioSessionIdChanged(eventTime: AnalyticsListener.EventTime, audioSessionId: Int) {
                audioSession.value = audioSessionId
            }
        })

        // İnternet geri geldiğinde kopan yayına yeniden bağlan.
        runCatching {
            val cm = getSystemService(ConnectivityManager::class.java)
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    handler.post {
                        retryCount = 0
                        handler.removeCallbacks(retryRunnable)
                        handler.postDelayed(retryRunnable, 1_000)
                    }
                }
            }
            cm.registerDefaultNetworkCallback(cb)
            networkCallback = cb
        }

        if (Build.VERSION.SDK_INT >= 31) {
            val l = AudioManager.OnModeChangedListener { onAudioMode(it) }
            modeListener = l
            audioManager.addOnModeChangedListener(mainExecutor, l)
        } else {
            handler.post(modePoll)
        }

        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        session = MediaSession.Builder(this, StationSwitchingPlayer(player))
            .setSessionActivity(openApp)
            .setCallback(object : MediaSession.Callback {
                override fun onAddMediaItems(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    mediaItems: MutableList<MediaItem>,
                ): ListenableFuture<MutableList<MediaItem>> {
                    // Uygulamadan gelen öğelerin yayın adresini geri koy.
                    val resolved = mediaItems.map { item ->
                        val uri = item.requestMetadata.mediaUri
                        if (uri != null) item.buildUpon().setUri(uri).build() else item
                    }.toMutableList()
                    return Futures.immediateFuture(resolved)
                }
            })
            .build()
    }

    private fun isCallMode(mode: Int): Boolean =
        // RINGTONE, IN_CALL, IN_COMMUNICATION, CALL_SCREENING ve yönlendirme modları
        mode != AudioManager.MODE_NORMAL && mode > 0

    private fun onAudioMode(mode: Int) {
        if (mode == lastMode) return
        lastMode = mode
        if (isCallMode(mode)) {
            handler.removeCallbacks(resumeAfterCall)
            if (player.playWhenReady || player.isPlaying) {
                stoppedForCall = true
                player.stop()
            }
        } else if (stoppedForCall) {
            // Kısa bir bekleme: araç ses kanalının görüşmeden geri dönmesi için.
            handler.removeCallbacks(resumeAfterCall)
            handler.postDelayed(resumeAfterCall, 2_000)
        }
    }

    /**
     * Direksiyon, kulaklık, Bluetooth ve bildirim üzerindeki ileri/geri tuşları
     * canlı yayında ileri sarma yapamaz; bunun yerine favoriler arasında gezinir.
     */
    private inner class StationSwitchingPlayer(p: Player) : ForwardingPlayer(p) {
        override fun getAvailableCommands(): Player.Commands =
            super.getAvailableCommands().buildUpon()
                .addAll(
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    Player.COMMAND_SEEK_FORWARD,
                    Player.COMMAND_SEEK_BACK,
                )
                .build()

        override fun isCommandAvailable(command: Int): Boolean = availableCommands.contains(command)
        override fun hasNextMediaItem(): Boolean = true
        override fun hasPreviousMediaItem(): Boolean = true
        override fun seekToNext() = switchStation(1)
        override fun seekToPrevious() = switchStation(-1)
        override fun seekToNextMediaItem() = switchStation(1)
        override fun seekToPreviousMediaItem() = switchStation(-1)
        override fun seekForward() = switchStation(1)
        override fun seekBack() = switchStation(-1)
    }

    private fun switchStation(delta: Int) {
        val repo = StationRepository(this)
        val list = repo.favorites().ifEmpty { repo.cachedStations() }
        if (list.isEmpty()) return
        val currentId = player.currentMediaItem?.mediaId
        val idx = list.indexOfFirst { it.id == currentId }
        val next = if (idx < 0) list.first() else list[((idx + delta) % list.size + list.size) % list.size]
        repo.saveLast(next)
        stoppedForCall = false
        player.setMediaItem(mediaItemFor(next))
        player.prepare()
        player.play()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SLEEP -> setSleepTimer(intent.getIntExtra(EXTRA_MINUTES, 0))
            ACTION_ALARM -> startAlarm()
            ACTION_PLAY_LAST -> startLast()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun setSleepTimer(minutes: Int) {
        handler.removeCallbacks(sleepRunnable)
        if (minutes > 0) {
            val ms = minutes * 60_000L
            handler.postDelayed(sleepRunnable, ms)
            Prefs.setSleepEnd(this, System.currentTimeMillis() + ms)
        } else {
            Prefs.setSleepEnd(this, 0L)
        }
    }

    private fun startAlarm() {
        val station = RadioAlarm.settings(this).station ?: run {
            stopSelf()
            return
        }
        startForegroundAndPlay(station)
    }

    /** Araç / T-Box açıldığında son çalınan istasyonu başlatır. */
    private fun startLast() {
        if (player.isPlaying) return
        val repo = StationRepository(this)
        val station = repo.lastStation() ?: repo.favorites().firstOrNull() ?: run {
            stopSelf()
            return
        }
        startForegroundAndPlay(station)
    }

    private fun startForegroundAndPlay(station: Station) {
        // Arka plandan başlatıldığımızda hemen ön plana geçmeliyiz; Media3 bildirimi
        // aynı kimlikle (1001) bunun yerini alır.
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(ALARM_CHANNEL, getString(R.string.alarm_channel), NotificationManager.IMPORTANCE_LOW)
            )
        }
        val notification = NotificationCompat.Builder(this, ALARM_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(station.name)
            .build()
        ServiceCompat.startForeground(
            this, MEDIA_NOTIFICATION_ID, notification,
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0,
        )
        player.setMediaItem(mediaItemFor(station))
        player.prepare()
        player.play()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        networkCallback?.let { cb ->
            runCatching { getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(cb) }
        }
        audioSession.value = 0
        if (Build.VERSION.SDK_INT >= 31) {
            (modeListener as? AudioManager.OnModeChangedListener)?.let {
                runCatching { audioManager.removeOnModeChangedListener(it) }
            }
        }
        handler.removeCallbacksAndMessages(null)
        Prefs.setSleepEnd(this, 0L)
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_SLEEP = "com.arabaradyosu.SLEEP"
        const val ACTION_ALARM = "com.arabaradyosu.ALARM"
        const val ACTION_PLAY_LAST = "com.arabaradyosu.PLAY_LAST"

        /** Ses dalgası ekranı için oynatıcının ses oturumu. */
        private val audioSession = MutableStateFlow(0)
        val audioSessionId: StateFlow<Int> = audioSession.asStateFlow()
        const val EXTRA_MINUTES = "minutes"
        private const val ALARM_CHANNEL = "alarm"
        private const val MEDIA_NOTIFICATION_ID = 1001

        fun mediaItemFor(station: Station): MediaItem {
            val uri = Uri.parse(station.url)
            val meta = MediaMetadata.Builder()
                .setTitle(station.name)
                .setStation(station.name)
                .setIsPlayable(true)
                .setIsBrowsable(false)
                .apply { if (station.favicon.isNotBlank()) setArtworkUri(Uri.parse(station.favicon)) }
                .build()
            return MediaItem.Builder()
                .setMediaId(station.id)
                .setUri(uri)
                .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
                .setMediaMetadata(meta)
                .build()
        }
    }
}
