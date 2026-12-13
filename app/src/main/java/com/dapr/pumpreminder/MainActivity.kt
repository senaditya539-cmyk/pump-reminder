package com.dapr.pumpreminder

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.format.DateFormat
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import com.dapr.pumpreminder.Ui.button
import com.dapr.pumpreminder.Ui.card
import com.dapr.pumpreminder.Ui.dp
import com.dapr.pumpreminder.Ui.row
import com.dapr.pumpreminder.Ui.text
import java.util.Calendar

class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var root: LinearLayout
    private lateinit var countdown: TextView
    private lateinit var countdownSub: TextView
    private lateinit var minutesText: TextView
    private lateinit var pumpButton: android.widget.Button
    private lateinit var nextText: TextView
    private lateinit var warnings: LinearLayout

    private val tick = object : Runnable {
        override fun run() {
            renderPump()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Ui.BLUE
        Notifier.ensureChannels(this)
        Scheduler.scheduleAll(this)
        buildUi()
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        renderReminders()
        renderWarnings()
        handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        renderWarnings()
    }

    // ---------- UI ----------

    private lateinit var remindersBox: LinearLayout

    private fun buildUi() {
        val scroll = ScrollView(this).apply { setBackgroundColor(Ui.BG); isFillViewport = true }
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(28))
        }
        scroll.addView(root)

        // Header
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = Ui.rounded(Ui.BLUE, dp(22).toFloat())
            setPadding(dp(20), dp(20), dp(20), dp(20))
            layoutParams = Ui.fullWidth(this@MainActivity, 10)
        }
        header.addView(text("Pump Reminder", 26f, Color.WHITE, bold = true))
        header.addView(text("Never miss the 6 AM water supply", 15f, 0xCCFFFFFF.toInt()))
        nextText = text("", 14f, Color.WHITE).apply { setPadding(0, dp(12), 0, 0) }
        header.addView(nextText)
        root.addView(header)

        warnings = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(warnings)

        // Pump timer card
        val pump = card()
        pump.addView(text("PUMP TIMER", 13f, Ui.MUTED, bold = true))
        countdown = text("25:00", 56f, Ui.INK, bold = true).apply { gravity = Gravity.CENTER }
        pump.addView(countdown, Ui.fullWidth(this, 6))
        countdownSub = text("", 14f, Ui.MUTED).apply { gravity = Gravity.CENTER }
        pump.addView(countdownSub, Ui.fullWidth(this))

        val minus = button("−", Ui.BG, Ui.BLUE) { changeMinutes(-5) }.apply { textSize = 24f }
        val plus = button("+", Ui.BG, Ui.BLUE) { changeMinutes(+5) }.apply { textSize = 24f }
        minutesText = text("", 18f, Ui.INK, bold = true).apply { gravity = Gravity.CENTER }
        val stepper = row(minus, minutesText, plus)
        minus.layoutParams = LinearLayout.LayoutParams(dp(64), dp(52))
        plus.layoutParams = LinearLayout.LayoutParams(dp(64), dp(52))
        minutesText.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        minutesText.setOnClickListener { pickMinutes() }
        pump.addView(stepper, Ui.fullWidth(this, 14))

        pumpButton = button("Start pump") { togglePump() }
        pump.addView(pumpButton, Ui.fullWidth(this, 12))
        root.addView(pump)

        // Reminders card
        val rem = card()
        rem.addView(text("DAILY REMINDERS", 13f, Ui.MUTED, bold = true))
        rem.addView(text("Tap a time to change it. Alarms ring every day.", 14f, Ui.MUTED).apply {
            setPadding(0, dp(2), 0, dp(4))
        })
        remindersBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        rem.addView(remindersBox)
        root.addView(rem)

        // Test
        val test = button("Test alarm now", Color.WHITE, Ui.BLUE) {
            Notifier.showAlarm(this, Notifier.Kind.REMIND, 0)
        }
        root.addView(test, Ui.fullWidth(this, 14))

        setContentView(scroll)
    }

    private fun renderReminders() {
        remindersBox.removeAllViews()
        for (r in Store.reminders(this)) {
            val label = text(r.label, 17f, Ui.INK, bold = true)
            val time = text(formatTime(r.hour, r.minute), 22f, if (r.enabled) Ui.BLUE else Ui.MUTED, bold = true).apply {
                setPadding(dp(12), dp(6), dp(12), dp(6))
                background = Ui.rounded(Ui.BG, dp(10).toFloat())
                setOnClickListener {
                    TimePickerDialog(this@MainActivity, { _, h, m ->
                        Store.saveReminder(this@MainActivity, r.copy(hour = h, minute = m, enabled = true))
                        Scheduler.scheduleAll(this@MainActivity)
                        renderReminders()
                    }, r.hour, r.minute, DateFormat.is24HourFormat(this@MainActivity)).show()
                }
            }
            val sw = Switch(this).apply {
                isChecked = r.enabled
                setOnCheckedChangeListener { _, on ->
                    Store.saveReminder(this@MainActivity, r.copy(enabled = on))
                    Scheduler.scheduleAll(this@MainActivity)
                    renderReminders()
                }
            }
            val line = row(label, Ui.spacer(this), time, sw)
            sw.setPadding(dp(10), 0, 0, 0)
            line.setPadding(0, dp(10), 0, dp(10))
            remindersBox.addView(line, Ui.fullWidth(this))
        }
        renderNext()
    }

    private fun renderNext() {
        val next = Scheduler.nextReminder(this)
        nextText.text = if (next == null) "All reminders are off" else {
            val (r, at) = next
            val c = Calendar.getInstance().apply { timeInMillis = at }
            val today = Calendar.getInstance()
            val day = if (c.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)) "Today" else "Tomorrow"
            "Next alarm: $day ${formatTime(r.hour, r.minute)} (${r.label})"
        }
    }

    private fun renderPump() {
        val mins = Store.pumpMinutes(this)
        minutesText.text = "$mins min"
        val end = Store.pumpEndAt(this)
        val left = end - System.currentTimeMillis()
        if (end > 0 && left > 0) {
            val s = (left + 999) / 1000
            countdown.text = String.format("%02d:%02d", s / 60, s % 60)
            countdown.setTextColor(Ui.BLUE)
            countdownSub.text = "Pump is ON - alarm when time is up"
            pumpButton.text = "Stop pump"
            pumpButton.background = Ui.rounded(Ui.RED, dp(14).toFloat())
        } else {
            countdown.text = String.format("%02d:00", mins)
            countdown.setTextColor(Ui.INK)
            countdownSub.text = "Press Start when you switch the pump on"
            pumpButton.text = "Start pump"
            pumpButton.background = Ui.rounded(Ui.BLUE, dp(14).toFloat())
        }
    }

    private fun renderWarnings() {
        warnings.removeAllViews()
        val nm = getSystemService(NotificationManager::class.java)
        if (!nm.areNotificationsEnabled()) {
            addWarning("Notifications are off, so alarms can't ring.", "Allow notifications") {
                startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
            }
        }
        if (Build.VERSION.SDK_INT >= 34 && !nm.canUseFullScreenIntent()) {
            addWarning("Allow full-screen alarms so the reminder shows on the lock screen.", "Allow full-screen alarms") {
                startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName")))
            }
        }
        val pm = getSystemService(PowerManager::class.java)
        if (!pm.isIgnoringBatteryOptimizations(packageName)) {
            addWarning("Some phones block alarms to save battery. Set this app to \"Don't optimise\" / \"Unrestricted\".", "Battery settings") {
                try {
                    startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
                } catch (e: Exception) {
                    startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            }
        }
    }

    private fun addWarning(msg: String, action: String, onClick: () -> Unit) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = Ui.rounded(Ui.AMBER_BG, dp(16).toFloat())
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        box.addView(text(msg, 14f, Ui.INK))
        box.addView(button(action, Ui.BLUE_DARK) { onClick() }, Ui.fullWidth(this, 10))
        warnings.addView(box, Ui.fullWidth(this, 14))
    }

    // ---------- actions ----------

    private fun togglePump() {
        if (Pump.isRunning(this)) Pump.stop(this) else Pump.start(this)
        renderPump()
    }

    private fun changeMinutes(delta: Int) {
        val m = (Store.pumpMinutes(this) + delta).coerceIn(5, 120)
        Store.setPumpMinutes(this, m)
        renderPump()
    }

    private fun pickMinutes() {
        val picker = android.widget.NumberPicker(this).apply {
            minValue = 1; maxValue = 120; value = Store.pumpMinutes(this@MainActivity)
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("Pump run time (minutes)")
            .setView(picker)
            .setPositiveButton("Save") { _, _ -> Store.setPumpMinutes(this, picker.value); renderPump() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun formatTime(h: Int, m: Int): String {
        if (DateFormat.is24HourFormat(this)) return String.format("%02d:%02d", h, m)
        val ampm = if (h < 12) "AM" else "PM"
        val h12 = if (h % 12 == 0) 12 else h % 12
        return String.format("%d:%02d %s", h12, m, ampm)
    }
}
