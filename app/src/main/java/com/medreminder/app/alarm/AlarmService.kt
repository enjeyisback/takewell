package com.medreminder.app.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.medreminder.app.App
import com.medreminder.app.R
import com.medreminder.app.data.DoseWithMed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground service that rings while any dose is 'ringing': looping alarm-stream sound, vibration,
 * and the full-screen notification that opens AlarmActivity over the lock screen.
 * Stops by itself when nothing is ringing. Unanswered for RING_MINUTES -> re-ring later / missed.
 */
class AlarmService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var player: MediaPlayer? = null
    private var timeout: Job? = null
    private var started = false
    private var focus: android.media.AudioFocusRequest? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Must call startForeground promptly, before any database read.
        ServiceCompat.startForeground(
            this, NOTIF_ID, buildNotification(this, emptyList()),
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
        )
        if (!started) {
            started = true
            val container = (application as App).container
            val repo = container.repo
            scope.launch {
                val settings = container.settings.current()
                val audio = getSystemService(android.media.AudioManager::class.java)
                if (audio.mode == android.media.AudioManager.MODE_IN_CALL || audio.mode == android.media.AudioManager.MODE_IN_COMMUNICATION) {
                    // On a call: don't ring over it. Try again in 5 minutes.
                    Log.i(AlarmScheduler.TAG, "in a call: snoozing 5 min")
                    repo.snooze(repo.ringingIds(), 5)
                    return@launch
                }
                startSound(settings.ringtoneUri, settings.vibrate, settings.soundOn, loop = settings.reminderStyle == "full")
                launch {
                    repo.observeRinging().collectLatest { ringing ->
                        if (ringing.isEmpty()) stopEverything()
                        else getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(this@AlarmService, ringing, settings.hideNames, settings.reminderStyle == "full"))
                    }
                }
                timeout = launch {
                    delay(settings.ringMinutes * 60_000L)
                    Log.i(AlarmScheduler.TAG, "unanswered after ${settings.ringMinutes} min")
                    repo.unanswered(reRingMinutes = RE_RING_MINUTES, maxRounds = settings.maxRounds)
                }
            }
        }
        return START_NOT_STICKY
    }

    /**
     * Phone's alarm tone first; if it cannot be played (MIUI's default tone fails with
     * MediaPlayer error -19 on the K20), fall back to the app's own bundled chime.
     */
    private fun startSound(chosen: String?, vibrate: Boolean, soundOn: Boolean = true, loop: Boolean = true) {
        looping = loop
        requestFocus()
        if (!soundOn) { if (vibrate) vibrator().vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 700), if (loop) 0 else -1)); return }
        val system = chosen?.let(android.net.Uri::parse)
            ?: RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val bundled = android.net.Uri.parse("android.resource://$packageName/${R.raw.alarm_tone}")
        if (system == null || !play(system, fallback = bundled)) play(bundled, fallback = null)
        if (vibrate) vibrator().vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 700), if (loop) 0 else -1))
    }

    private var looping = true

    /**
     * Transient audio focus: when a call (or anything that takes focus) starts, pause the tone and vibration;
     * resume when focus comes back. The alarm stays 'ringing' and the unanswered timer keeps running.
     */
    private fun requestFocus() {
        val audio = getSystemService(android.media.AudioManager::class.java)
        val req = android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setOnAudioFocusChangeListener { change ->
                when (change) {
                    android.media.AudioManager.AUDIOFOCUS_LOSS, android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                        Log.i(AlarmScheduler.TAG, "focus lost (call?): pausing")
                        runCatching { player?.pause() }; vibrator().cancel()
                    }
                    android.media.AudioManager.AUDIOFOCUS_GAIN -> {
                        Log.i(AlarmScheduler.TAG, "focus back: resuming")
                        runCatching { player?.start() }
                    }
                }
            }.build()
        focus = req
        audio.requestAudioFocus(req)
    }

    private fun play(uri: android.net.Uri, fallback: android.net.Uri?): Boolean {
        player?.release()
        player = null
        return runCatching {
            player = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                setDataSource(this@AlarmService, uri)
                isLooping = looping
                setWakeMode(this@AlarmService, PowerManager.PARTIAL_WAKE_LOCK)
                setOnErrorListener { _, what, extra ->
                    Log.w(AlarmScheduler.TAG, "sound error $what/$extra on $uri" + if (fallback != null) ", using bundled tone" else "")
                    if (fallback != null) play(fallback, null)
                    true
                }
                prepare()
                start()
            }
            Log.i(AlarmScheduler.TAG, "sound: playing $uri")
        }.onFailure { Log.e(AlarmScheduler.TAG, "sound failed on $uri", it) }.isSuccess
    }

    private fun vibrator(): Vibrator =
        if (Build.VERSION.SDK_INT >= 31) getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") getSystemService(Vibrator::class.java)

    private fun stopEverything() {
        timeout?.cancel()
        focus?.let { getSystemService(android.media.AudioManager::class.java).abandonAudioFocusRequest(it) }
        player?.run { runCatching { stop() }; release() }
        player = null
        vibrator().cancel()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        player?.release()
        vibrator().cancel()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ALARMS = "alarms"
        private const val NOTIF_ID = 42
        const val RING_MINUTES = 2   // default; Settings → Ring for
        const val RE_RING_MINUTES = 5

        fun start(context: Context) = ContextCompat.startForegroundService(context, Intent(context, AlarmService::class.java))

        fun createChannel(context: Context) {
            val ch = NotificationChannel(CHANNEL_ALARMS, context.getString(R.string.channel_alarms), NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.channel_alarms_desc)
                setSound(null, null)          // the service plays the sound on the alarm stream
                enableVibration(false)        // and vibrates itself
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }

        fun buildNotification(context: Context, ringing: List<DoseWithMed>, hideNames: Boolean = false, fullScreen: Boolean = true): Notification {
            val full = PendingIntent.getActivity(
                context, 10, Intent(context, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            fun action(a: String, req: Int) = PendingIntent.getBroadcast(
                context, req, Intent(context, NotificationActionReceiver::class.java).setAction(a),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val title = context.resources.getQuantityString(R.plurals.alarm_title, maxOf(ringing.size, 1), maxOf(ringing.size, 1))
            val text = if (hideNames || ringing.isEmpty()) context.getString(R.string.alarm_generic)
                else ringing.joinToString(", ") { (if (it.profileIsSelf) "" else "${it.profileName}: ") + it.medName }
            val public = NotificationCompat.Builder(context, CHANNEL_ALARMS)
                .setSmallIcon(R.drawable.ic_stat_reminder)
                .setContentTitle(context.getString(R.string.alarm_generic))
                .build()
            return NotificationCompat.Builder(context, CHANNEL_ALARMS)
                .setSmallIcon(R.drawable.ic_stat_reminder)
                .setContentTitle(title)
                .setContentText(text)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(public)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .apply { if (fullScreen) setFullScreenIntent(full, true) }
                .setContentIntent(full)
                .addAction(0, context.getString(R.string.action_took_it), action(NotificationActionReceiver.ACTION_TAKE, 11))
                .addAction(0, context.getString(R.string.action_snooze_5), action(NotificationActionReceiver.ACTION_SNOOZE, 12))
                .build()
        }
    }
}
