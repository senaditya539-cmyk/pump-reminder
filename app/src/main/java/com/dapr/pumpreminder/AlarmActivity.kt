package com.dapr.pumpreminder

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.dapr.pumpreminder.Ui.bigButton
import com.dapr.pumpreminder.Ui.dp
import com.dapr.pumpreminder.Ui.text
import java.util.Locale

/**
 * Full-screen alarm shown over the lock screen.
 * It rings for a few seconds, then speaks the message out loud, and repeats
 * until someone presses a button (max 10 minutes).
 */
class AlarmActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private var ringtone: Ringtone? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speakLocale: Locale = Locale.ENGLISH
    private var sounding = false
    private var startedAt = 0L
    private var kind = Notifier.Kind.REMIND
    private var reminderId = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT < 27) {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val t = tts ?: return@TextToSpeech
                t.setAudioAttributes(Notifier.ALARM_ATTRS)
                t.setSpeechRate(0.85f)
                val bn = Locale("bn", "IN")
                speakLocale = if (T.isBangla(this) && t.isLanguageAvailable(bn) >= TextToSpeech.LANG_AVAILABLE) bn else Locale.ENGLISH
                t.language = speakLocale
                t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) { handler.postDelayed(cycle, 600) }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { handler.postDelayed(cycle, 600) }
                })
                ttsReady = true
            }
        }
        render(intent)
        startSound()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        render(intent)
        startSound()
    }

    private fun render(intent: Intent) {
        kind = runCatching {
            Notifier.Kind.valueOf(intent.getStringExtra(Notifier.EXTRA_KIND) ?: "REMIND")
        }.getOrDefault(Notifier.Kind.REMIND)
        reminderId = intent.getIntExtra(Scheduler.EXTRA_ID, -1)
        // This screen plays its own sound, so quiet the notification's ringing.
        Notifier.quietAlarm(this, kind, reminderId)

        val remind = kind == Notifier.Kind.REMIND
        val bg = if (remind) Ui.GREEN else Ui.RED
        val darker = if (remind) 0xFF146C2E.toInt() else 0xFFA50E0E.toInt()
        window.statusBarColor = bg
        window.navigationBarColor = bg

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(32), dp(24), dp(32))
        }

        // Big icon in a soft circle
        val icon = text(if (remind) "💧" else "⏰", 76f, center = true).apply {
            background = Ui.rounded(0x33FFFFFF, dp(90).toFloat())
        }
        val iconBox = FrameLayout(this)
        iconBox.addView(icon, FrameLayout.LayoutParams(dp(170), dp(170), Gravity.CENTER))
        col.addView(iconBox, Ui.fullWidth(this))

        col.addView(text(T.s(this, if (remind) "alarm_on_title" else "alarm_off_title"), 40f, Color.WHITE, bold = true, center = true), Ui.fullWidth(this, 24))
        col.addView(text(T.s(this, if (remind) "alarm_on_sub" else "alarm_off_sub"), 26f, Color.WHITE, center = true), Ui.fullWidth(this, 8))

        if (remind) {
            col.addView(bigButton("✓  " + T.s(this, "alarm_on_btn"), T.f(this, "btn_on_sub", Store.pumpMinutes(this)), Color.WHITE, Ui.GREEN, height = 120) {
                stopSound(); Pump.start(this); openHome()
            }, Ui.fullWidth(this, 40))
            col.addView(bigButton(T.f(this, "alarm_snooze", Store.snoozeMinutes(this)), null, darker, Color.WHITE, height = 72) {
                stopSound(); Notifier.cancelAlarm(this); Scheduler.snooze(this, reminderId); finish()
            }, Ui.fullWidth(this, 14))
            col.addView(text(T.s(this, "dismiss"), 18f, Color.WHITE, center = true).apply {
                alpha = 0.85f
                setPadding(dp(12), dp(16), dp(12), dp(16))
                isClickable = true
                setOnClickListener { stopSound(); Notifier.cancelAlarm(this@AlarmActivity); finish() }
            }, Ui.fullWidth(this, 10))
        } else {
            col.addView(bigButton("✓  " + T.s(this, "alarm_off_btn"), null, Color.WHITE, Ui.RED, height = 120) {
                stopSound(); Pump.stop(this); openHome()
            }, Ui.fullWidth(this, 40))
            col.addView(bigButton(T.s(this, "alarm_more"), null, darker, Color.WHITE, height = 72) {
                stopSound(); Notifier.cancelAlarm(this); Pump.start(this, 5); finish()
            }, Ui.fullWidth(this, 14))
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(bg)
            addView(col)
        }
        setContentView(scroll)
    }

    private fun openHome() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        finish()
    }

    // ---------------- sound: ring -> speak -> ring ... ----------------

    private val cycle: Runnable = object : Runnable {
        override fun run() {
            if (!sounding) return
            if (System.currentTimeMillis() - startedAt > 10 * 60_000L) { stopSound(); return }
            ring()
            handler.postDelayed({
                if (!sounding) return@postDelayed
                ringtone?.stop()
                if (ttsReady) speak() else handler.postDelayed(this, 1500)
            }, 5000)
        }
    }

    private fun ring() {
        try {
            if (ringtone == null) {
                ringtone = RingtoneManager.getRingtone(this, Notifier.alarmSound())?.apply {
                    audioAttributes = Notifier.ALARM_ATTRS
                }
            }
            ringtone?.play()
        } catch (_: Exception) { }
    }

    private fun speak() {
        val key = if (kind == Notifier.Kind.REMIND) "speak_on" else "speak_off"
        val msg = if (speakLocale.language == "bn") T.s(this, key) else T.en(key)
        val r = tts?.speak(msg, TextToSpeech.QUEUE_FLUSH, null, "pump") ?: TextToSpeech.ERROR
        if (r != TextToSpeech.SUCCESS) handler.postDelayed(cycle, 1500)
    }

    private fun startSound() {
        if (sounding) return
        sounding = true
        startedAt = System.currentTimeMillis()
        vibrate()
        handler.post(cycle)
    }

    private fun stopSound() {
        sounding = false
        handler.removeCallbacksAndMessages(null)
        try { ringtone?.stop() } catch (_: Exception) { }
        try { tts?.stop() } catch (_: Exception) { }
        try { getSystemService(Vibrator::class.java)?.cancel() } catch (_: Exception) { }
    }

    private fun vibrate() {
        try {
            val v = getSystemService(Vibrator::class.java) ?: return
            v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 900, 600, 900, 600), 0))
        } catch (_: Exception) { }
    }

    override fun onDestroy() {
        stopSound()
        tts?.shutdown()
        super.onDestroy()
    }
}
