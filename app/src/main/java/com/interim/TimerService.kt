package com.interim

import android.app.*
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.*
import androidx.core.app.NotificationCompat

class TimerService : Service() {

    companion object {
        const val ACTION_START        = "com.interim.START"
        const val ACTION_STOP         = "com.interim.STOP"
        const val ACTION_TICK         = "com.interim.TICK"
        const val ACTION_PHASE_CHANGE = "com.interim.PHASE_CHANGE"
        const val ACTION_STOPPED      = "com.interim.STOPPED"

        const val EXTRA_STUDY_MINS   = "study_mins"
        const val EXTRA_BREAK_MINS   = "break_mins"
        const val EXTRA_MILLIS       = "millis"
        const val EXTRA_PHASE        = "phase"
        const val EXTRA_RINGTONE_URI = "ringtone_uri"
        const val EXTRA_VIBRATE      = "vibrate"

        const val CHANNEL_ID = "interim_timer_channel"
        const val NOTIF_ID   = 1

        var isRunning    = false
        var currentPhase = "STUDY"
    }

    private var countDownTimer: CountDownTimer? = null
    private var studyMillis  = 45 * 60 * 1000L
    private var breakMillis  = 5  * 60 * 1000L
    private var ringtoneUri  = ""
    private var vibrateOn    = true

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as Vibrator
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val studyMins = intent.getIntExtra(EXTRA_STUDY_MINS, 45)
                val breakMins = intent.getIntExtra(EXTRA_BREAK_MINS, 5)
                ringtoneUri   = intent.getStringExtra(EXTRA_RINGTONE_URI) ?: ""
                vibrateOn     = intent.getBooleanExtra(EXTRA_VIBRATE, true)
                studyMillis   = studyMins * 60 * 1000L
                breakMillis   = breakMins * 60 * 1000L

                startForeground(NOTIF_ID, buildNotification("Study Time", "Session in progress"))
                isRunning    = true
                currentPhase = "STUDY"
                startStudyTimer()
            }
            ACTION_STOP -> stopEverything()
        }
        return START_STICKY
    }

    // ── Timers ───────────────────────────────────────────────────────────────

    private fun startStudyTimer() {
        currentPhase = "STUDY"
        broadcastPhaseChange("STUDY")
        updateNotification("Study Time", "Focus session running")
        countDownTimer?.cancel()
        countDownTimer = object : CountDownTimer(studyMillis, 1000) {
            override fun onTick(ms: Long) {
                broadcastTick(ms, "STUDY")
                updateNotification("Study Time", formatTime(ms) + " remaining")
            }
            override fun onFinish() {
                triggerAlert()
                handler.postDelayed({ startBreakTimer() }, 3000)
            }
        }.start()
    }

    private fun startBreakTimer() {
        currentPhase = "BREAK"
        broadcastPhaseChange("BREAK")
        updateNotification("Break Time", "Take a rest!")
        countDownTimer?.cancel()
        countDownTimer = object : CountDownTimer(breakMillis, 1000) {
            override fun onTick(ms: Long) {
                broadcastTick(ms, "BREAK")
                updateNotification("Break Time", formatTime(ms) + " remaining")
            }
            override fun onFinish() {
                triggerAlert()
                handler.postDelayed({ startStudyTimer() }, 3000)
            }
        }.start()
    }

    // ── Alert: sound + vibration ─────────────────────────────────────────────

    private fun triggerAlert() {
        playAlarm()
        if (vibrateOn) vibrate()
    }

    private fun playAlarm() {
        try {
            mediaPlayer?.release()
            mediaPlayer = null

            val uri: Uri = when {
                ringtoneUri.isNotEmpty() -> Uri.parse(ringtoneUri)
                else -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            }

            mediaPlayer = MediaPlayer().apply {
                setDataSource(applicationContext, uri)
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                prepare()
                start()
                // Auto-stop after 4 s so it doesn't blare through the whole transition
                handler.postDelayed({
                    try { if (isPlaying) stop() } catch (_: Exception) {}
                    release()
                }, 4000)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun vibrate() {
        val pattern = longArrayOf(0, 400, 200, 400, 200, 600)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(
                VibrationEffect.createWaveform(pattern, -1)
            )
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(pattern, -1)
        }
    }

    // ── Stop ─────────────────────────────────────────────────────────────────

    private fun stopEverything() {
        countDownTimer?.cancel()
        vibrator?.cancel()
        try { mediaPlayer?.stop() } catch (_: Exception) {}
        mediaPlayer?.release()
        mediaPlayer = null
        isRunning = false
        broadcastStopped()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    // ── Broadcasts ───────────────────────────────────────────────────────────

    private fun broadcastTick(millis: Long, phase: String) {
        sendBroadcast(Intent(ACTION_TICK).apply {
            putExtra(EXTRA_MILLIS, millis)
            putExtra(EXTRA_PHASE, phase)
            setPackage(packageName)
        })
    }

    private fun broadcastPhaseChange(phase: String) {
        sendBroadcast(Intent(ACTION_PHASE_CHANGE).apply {
            putExtra(EXTRA_PHASE, phase)
            setPackage(packageName)
        })
    }

    private fun broadcastStopped() {
        sendBroadcast(Intent(ACTION_STOPPED).apply { setPackage(packageName) })
    }

    // ── Notification ─────────────────────────────────────────────────────────

    private fun formatTime(millis: Long): String {
        val s = millis / 1000
        return String.format("%02d:%02d", s / 60, s % 60)
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID, "Interim Timer", NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows current timer status"
            setSound(null, null)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(title: String, text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, TimerService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_media_pause, "End", stopIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun updateNotification(title: String, text: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIF_ID, buildNotification(title, text))
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        countDownTimer?.cancel()
        vibrator?.cancel()
        try { mediaPlayer?.release() } catch (_: Exception) {}
        isRunning = false
        super.onDestroy()
    }
}
