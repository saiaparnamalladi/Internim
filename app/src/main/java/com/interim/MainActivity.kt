package com.interim

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var tvPhase: TextView
    private lateinit var tvTimer: TextView
    private lateinit var tvStatus: TextView
    private lateinit var btnStart: Button
    private lateinit var btnEnd: Button
    private lateinit var layoutSettings: LinearLayout
    private lateinit var npStudyMinutes: NumberPicker
    private lateinit var npBreakMinutes: NumberPicker
    private lateinit var switchVibration: Switch
    private lateinit var btnRingtone: Button
    private lateinit var tvRingtoneName: TextView

    private lateinit var prefs: SharedPreferences

    // Launches the system ringtone picker
    private val ringtonePicker = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = result.data
                ?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            val uriString = uri?.toString() ?: ""
            prefs.edit().putString(PREF_RINGTONE_URI, uriString).apply()
            updateRingtoneLabel(uriString)
        }
    }

    private val timerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                TimerService.ACTION_TICK -> {
                    val millis = intent.getLongExtra(TimerService.EXTRA_MILLIS, 0L)
                    val phase = intent.getStringExtra(TimerService.EXTRA_PHASE) ?: "STUDY"
                    updateTimerDisplay(millis, phase)
                }
                TimerService.ACTION_PHASE_CHANGE -> {
                    val phase = intent.getStringExtra(TimerService.EXTRA_PHASE) ?: "STUDY"
                    updatePhaseDisplay(phase)
                }
                TimerService.ACTION_STOPPED -> {
                    showIdle()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        tvPhase         = findViewById(R.id.tvPhase)
        tvTimer         = findViewById(R.id.tvTimer)
        tvStatus        = findViewById(R.id.tvStatus)
        btnStart        = findViewById(R.id.btnStart)
        btnEnd          = findViewById(R.id.btnEnd)
        layoutSettings  = findViewById(R.id.layoutSettings)
        npStudyMinutes  = findViewById(R.id.npStudyMinutes)
        npBreakMinutes  = findViewById(R.id.npBreakMinutes)
        switchVibration = findViewById(R.id.switchVibration)
        btnRingtone     = findViewById(R.id.btnRingtone)
        tvRingtoneName  = findViewById(R.id.tvRingtoneName)

        setupNumberPickers()
        loadPreferences()

        switchVibration.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(PREF_VIBRATION, isChecked).apply()
        }

        btnRingtone.setOnClickListener {
            openRingtonePicker()
        }

        btnStart.setOnClickListener {
            startTimer(npStudyMinutes.value, npBreakMinutes.value)
        }

        btnEnd.setOnClickListener {
            stopTimer()
        }

        if (TimerService.isRunning) {
            showRunning(TimerService.currentPhase)
        } else {
            showIdle()
        }
    }

    private fun loadPreferences() {
        switchVibration.isChecked = prefs.getBoolean(PREF_VIBRATION, true)
        val savedUri = prefs.getString(PREF_RINGTONE_URI, "") ?: ""
        updateRingtoneLabel(savedUri)
    }

    private fun updateRingtoneLabel(uriString: String) {
        if (uriString.isEmpty()) {
            tvRingtoneName.text = "Default alarm"
        } else {
            try {
                val uri = Uri.parse(uriString)
                val ringtone = RingtoneManager.getRingtone(this, uri)
                val title = ringtone?.getTitle(this) ?: "Custom ringtone"
                tvRingtoneName.text = title
            } catch (_: Exception) {
                tvRingtoneName.text = "Custom ringtone"
            }
        }
    }

    private fun openRingtonePicker() {
        val savedUri = prefs.getString(PREF_RINGTONE_URI, "") ?: ""
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE,
                RingtoneManager.TYPE_ALARM or RingtoneManager.TYPE_RINGTONE or RingtoneManager.TYPE_NOTIFICATION)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Choose alarm sound")
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            if (savedUri.isNotEmpty()) {
                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(savedUri))
            }
        }
        ringtonePicker.launch(intent)
    }

    private fun setupNumberPickers() {
        npStudyMinutes.minValue = 1
        npStudyMinutes.maxValue = 120
        npStudyMinutes.value = prefs.getInt(PREF_STUDY_MINS, 45)
        npStudyMinutes.wrapSelectorWheel = false
        npStudyMinutes.setOnValueChangedListener { _, _, newVal ->
            prefs.edit().putInt(PREF_STUDY_MINS, newVal).apply()
        }

        npBreakMinutes.minValue = 1
        npBreakMinutes.maxValue = 60
        npBreakMinutes.value = prefs.getInt(PREF_BREAK_MINS, 5)
        npBreakMinutes.wrapSelectorWheel = false
        npBreakMinutes.setOnValueChangedListener { _, _, newVal ->
            prefs.edit().putInt(PREF_BREAK_MINS, newVal).apply()
        }
    }

    private fun startTimer(studyMins: Int, breakMins: Int) {
        val ringtoneUri = prefs.getString(PREF_RINGTONE_URI, "") ?: ""
        val vibrate = prefs.getBoolean(PREF_VIBRATION, true)

        val intent = Intent(this, TimerService::class.java).apply {
            action = TimerService.ACTION_START
            putExtra(TimerService.EXTRA_STUDY_MINS, studyMins)
            putExtra(TimerService.EXTRA_BREAK_MINS, breakMins)
            putExtra(TimerService.EXTRA_RINGTONE_URI, ringtoneUri)
            putExtra(TimerService.EXTRA_VIBRATE, vibrate)
        }
        ContextCompat.startForegroundService(this, intent)
        showRunning("STUDY")
    }

    private fun stopTimer() {
        startService(Intent(this, TimerService::class.java).apply {
            action = TimerService.ACTION_STOP
        })
        showIdle()
    }

    private fun showIdle() {
        layoutSettings.visibility = View.VISIBLE
        btnStart.visibility = View.VISIBLE
        btnEnd.visibility = View.GONE
        tvPhase.text = "Ready"
        tvTimer.text = "--:--"
        tvStatus.text = "Set your timers and press Start"
    }

    private fun showRunning(phase: String) {
        layoutSettings.visibility = View.GONE
        btnStart.visibility = View.GONE
        btnEnd.visibility = View.VISIBLE
        updatePhaseDisplay(phase)
    }

    private fun updatePhaseDisplay(phase: String) {
        if (phase == "STUDY") {
            tvPhase.text = "Study Time"
            tvStatus.text = "Stay focused — break coming up"
        } else {
            tvPhase.text = "Break Time"
            tvStatus.text = "Stand up, stretch, move around"
        }
    }

    private fun updateTimerDisplay(millis: Long, phase: String) {
        val totalSeconds = millis / 1000
        tvTimer.text = String.format("%02d:%02d", totalSeconds / 60, totalSeconds % 60)
        updatePhaseDisplay(phase)
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter().apply {
            addAction(TimerService.ACTION_TICK)
            addAction(TimerService.ACTION_PHASE_CHANGE)
            addAction(TimerService.ACTION_STOPPED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(timerReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(timerReceiver, filter)
        }
        if (TimerService.isRunning) showRunning(TimerService.currentPhase)
    }

    override fun onPause() {
        super.onPause()
        try { unregisterReceiver(timerReceiver) } catch (_: Exception) {}
    }

    companion object {
        const val PREFS_NAME       = "interim_prefs"
        const val PREF_VIBRATION   = "vibration"
        const val PREF_RINGTONE_URI = "ringtone_uri"
        const val PREF_STUDY_MINS  = "study_mins"
        const val PREF_BREAK_MINS  = "break_mins"
    }
}
