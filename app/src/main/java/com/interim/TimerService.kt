package com.interim

import android.app.*
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.*
import androidx.core.app.NotificationCompat

class TimerService : Service() {

    companion object {
        const val ACTION_START = "com.interim.START"
        const val ACTION_STOP = "com.interim.STOP"
        const val ACTION_TICK = "com.interim.TICK"
        const val ACTION_PHASE_CHANGE = "com.interim.PHASE_CHANGE"
        const val ACTION_STOPPED = "com.interim.STOPPED"

        const val EXTRA_STUDY_MINS = "study_mins"
        const val EXTRA_BREAK_MINS = "break_mins"
        const val EXTRA_MILLIS = "millis"
        const val EXTRA_PHASE = "phase"

        const val CHANNEL_ID = "interim_timer_channel"
        const val NOTIF_ID = 1

        var isRunning = false
        var currentPhase = "STUDY"
    }

    private var countDownTimer: CountDownTimer? = null
    private var studyMillis = 45 * 60 * 1000L
    private var breakMillis = 5 * 60 * 1000L
    private var mediaPlayer: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val studyMins = intent.getIntExtra(EXTRA_STUDY_MINS, 45)
                val breakMins = intent.getIntExtra(EXTRA_BREAK_MINS, 5)
                studyMillis = studyMins * 60 * 1000L
                breakMillis = breakMins * 60 * 1000L
                startForeground(NOTIF_ID, buildNotification("Study Time", "Session in progress"))
                isRunning = true
                currentPhase = "STUDY"
                startStudyTimer()
            }
            ACTION_STOP -> {
                stopEverything()
            }
        }
        return START_STICKY
    }

    private fun startStudyTimer() {
        currentPhase = "STUDY"
        broadcastPhaseChange("STUDY")
        updateNotification("Study Time", "Focus session running")
        countDownTimer?.cancel()
        countDownTimer = object : CountDownTimer(studyMillis, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                broadcastTick(millisUntilFinished, "STUDY")
                updateNotification("Study Time", formatTime(millisUntilFinished) + " remaining")
            }
            override fun onFinish() {
                playAlarm()
                handler.postDelayed({
                    startBreakTimer()
                }, 2000)
            }
        }.start()
    }

    private fun startBreakTimer() {
        currentPhase = "BREAK"
        broadcastPhaseChange("BREAK")
        updateNotification("Break Time", "Take a rest!")
        countDownTimer?.cancel()
        countDownTimer = object : CountDownTimer(breakMillis, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                broadcastTick(millisUntilFinished, "BREAK")
                updateNotification("Break Time", formatTime(millisUntilFinished) + " remaining")
            }
            override fun onFinish() {
                playAlarm()
                handler.postDelayed({
                    startStudyTimer()
                }, 2000)
            }
        }.start()
    }

    private fun playAlarm() {
        try {
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer().apply {
                val afd = assets.openFd("alarm.mp3")
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                setAudioAttributes(audioAttributes)
                prepare()
                start()
                setOnCompletionListener { release() }
            }
        } catch (e: Exception) {
            // Fallback to ringtone if asset not found
            try {
                val uri = android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI
                mediaPlayer = MediaPlayer().apply {
                    setDataSource(applicationContext, uri)
                    val audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    setAudioAttributes(audioAttributes)
                    prepare()
                    start()
                    // Stop after 3 seconds
                    handler.postDelayed({ stop(); release() }, 3000)
                }
            } catch (_: Exception) {}
        }
    }

    private fun stopEverything() {
        countDownTimer?.cancel()
        mediaPlayer?.release()
        mediaPlayer = null
        isRunning = false
        broadcastStopped()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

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
        sendBroadcast(Intent(ACTION_STOPPED).apply {
            setPackage(packageName)
        })
    }

    private fun formatTime(millis: Long): String {
        val secs = millis / 1000
        return String.format("%02d:%02d", secs / 60, secs % 60)
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Interim Timer",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows current timer status"
            setSound(null, null)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(title: String, text: String): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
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
            .setContentIntent(pendingIntent)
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
        mediaPlayer?.release()
        isRunning = false
        super.onDestroy()
    }
}
