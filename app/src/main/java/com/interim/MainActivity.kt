package com.interim

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.*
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

        tvPhase = findViewById(R.id.tvPhase)
        tvTimer = findViewById(R.id.tvTimer)
        tvStatus = findViewById(R.id.tvStatus)
        btnStart = findViewById(R.id.btnStart)
        btnEnd = findViewById(R.id.btnEnd)
        layoutSettings = findViewById(R.id.layoutSettings)
        npStudyMinutes = findViewById(R.id.npStudyMinutes)
        npBreakMinutes = findViewById(R.id.npBreakMinutes)

        setupNumberPickers()

        btnStart.setOnClickListener {
            val studyMins = npStudyMinutes.value
            val breakMins = npBreakMinutes.value
            startTimer(studyMins, breakMins)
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

    private fun setupNumberPickers() {
        npStudyMinutes.minValue = 1
        npStudyMinutes.maxValue = 120
        npStudyMinutes.value = 45
        npStudyMinutes.wrapSelectorWheel = false

        npBreakMinutes.minValue = 1
        npBreakMinutes.maxValue = 60
        npBreakMinutes.value = 5
        npBreakMinutes.wrapSelectorWheel = false
    }

    private fun startTimer(studyMins: Int, breakMins: Int) {
        val intent = Intent(this, TimerService::class.java).apply {
            action = TimerService.ACTION_START
            putExtra(TimerService.EXTRA_STUDY_MINS, studyMins)
            putExtra(TimerService.EXTRA_BREAK_MINS, breakMins)
        }
        ContextCompat.startForegroundService(this, intent)
        showRunning("STUDY")
    }

    private fun stopTimer() {
        val intent = Intent(this, TimerService::class.java).apply {
            action = TimerService.ACTION_STOP
        }
        startService(intent)
        showIdle()
    }

    private fun showIdle() {
        layoutSettings.visibility = View.VISIBLE
        btnStart.visibility = View.VISIBLE
        btnEnd.visibility = View.GONE
        tvPhase.text = "Interim"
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
        val totalSeconds = (millis / 1000)
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        tvTimer.text = String.format("%02d:%02d", minutes, seconds)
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
        if (TimerService.isRunning) {
            showRunning(TimerService.currentPhase)
        }
    }

    override fun onPause() {
        super.onPause()
        try { unregisterReceiver(timerReceiver) } catch (_: Exception) {}
    }
}
