package com.dapr.pumpreminder

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import com.dapr.pumpreminder.Ui.button
import com.dapr.pumpreminder.Ui.dp
import com.dapr.pumpreminder.Ui.text

/** Full-screen alarm shown over the lock screen. The sound comes from the notification. */
class AlarmActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT < 27) {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        render(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        render(intent)
    }

    private fun render(intent: Intent) {
        val kind = runCatching {
            Notifier.Kind.valueOf(intent.getStringExtra(Notifier.EXTRA_KIND) ?: "REMIND")
        }.getOrDefault(Notifier.Kind.REMIND)
        val id = intent.getIntExtra(Scheduler.EXTRA_ID, -1)
        val bg = if (kind == Notifier.Kind.REMIND) Ui.BLUE else Ui.RED
        window.statusBarColor = bg

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(bg)
            setPadding(dp(28), dp(40), dp(28), dp(40))
        }
        val icon = text("💧", 72f, Color.WHITE).apply { gravity = Gravity.CENTER }
        root.addView(icon, Ui.fullWidth(this))

        val mins = Store.pumpMinutes(this)
        if (kind == Notifier.Kind.REMIND) {
            root.addView(text("Start the water pump", 30f, Color.WHITE, bold = true).apply { gravity = Gravity.CENTER }, Ui.fullWidth(this, 16))
            root.addView(text("Water is coming. Run the pump for $mins minutes.", 17f, 0xDDFFFFFF.toInt()).apply { gravity = Gravity.CENTER }, Ui.fullWidth(this, 8))
            root.addView(button("Pump started - start $mins min timer", Color.WHITE, Ui.BLUE) {
                Pump.start(this); finish()
            }, Ui.fullWidth(this, 36))
            root.addView(button("Snooze ${Store.snoozeMinutes(this)} min", Ui.BLUE_DARK) {
                Notifier.cancelAlarm(this); Scheduler.snooze(this, id); finish()
            }, Ui.fullWidth(this, 12))
            root.addView(button("Dismiss", Ui.BLUE_DARK) {
                Notifier.cancelAlarm(this); finish()
            }, Ui.fullWidth(this, 12))
        } else {
            root.addView(text("Turn OFF the pump", 30f, Color.WHITE, bold = true).apply { gravity = Gravity.CENTER }, Ui.fullWidth(this, 16))
            root.addView(text("$mins minutes are up. Switch the pump off now.", 17f, 0xDDFFFFFF.toInt()).apply { gravity = Gravity.CENTER }, Ui.fullWidth(this, 8))
            root.addView(button("Pump is off", Color.WHITE, Ui.RED) {
                Notifier.cancelAlarm(this); finish()
            }, Ui.fullWidth(this, 36))
            root.addView(button("Run 5 more minutes", 0xFFA83333.toInt()) {
                sendBroadcast(
                    Intent(this, AlarmReceiver::class.java)
                        .setAction(Notifier.ACTION_SNOOZE)
                        .putExtra(Scheduler.EXTRA_ID, -2)
                )
                finish()
            }, Ui.fullWidth(this, 12))
        }
        setContentView(root)
    }
}
