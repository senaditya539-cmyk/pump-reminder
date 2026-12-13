package com.dapr.pumpreminder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager

object Notifier {
    enum class Kind { REMIND, PUMP_DONE }

    private const val CH_ALARM = "pump_alarm_v1"
    private const val CH_SILENT = "pump_alarm_silent_v1"
    private const val CH_TIMER = "pump_timer_v1"
    const val ID_ALARM = 1
    const val ID_TIMER = 2

    const val ACTION_START_PUMP = "com.dapr.pumpreminder.START_PUMP"
    const val ACTION_STOP_PUMP = "com.dapr.pumpreminder.STOP_PUMP"
    const val ACTION_SNOOZE = "com.dapr.pumpreminder.SNOOZE"
    const val ACTION_DISMISS = "com.dapr.pumpreminder.DISMISS"

    const val EXTRA_KIND = "kind"

    const val GREEN = 0xFF1E8E3E.toInt()
    const val RED = 0xFFD93025.toInt()

    private fun nm(ctx: Context) = ctx.getSystemService(NotificationManager::class.java)

    val ALARM_ATTRS: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    fun alarmSound() = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

    fun ensureChannels(ctx: Context) {
        val alarm = NotificationChannel(CH_ALARM, "Pump alarms", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Loud reminders to start or stop the water pump"
            setSound(alarmSound(), ALARM_ATTRS)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 800, 400, 800, 400, 800)
            setBypassDnd(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        // Used while the full-screen alarm is open: it plays its own sound + voice.
        val silent = NotificationChannel(CH_SILENT, "Pump alarm (screen open)", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val timer = NotificationChannel(CH_TIMER, "Pump running", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Countdown while the pump is on"
            setSound(null, null)
        }
        nm(ctx).createNotificationChannels(listOf(alarm, silent, timer))
    }

    private fun action(ctx: Context, action: String, rc: Int, id: Int = -1): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, rc,
            Intent(ctx, AlarmReceiver::class.java).setAction(action).putExtra(Scheduler.EXTRA_ID, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun build(ctx: Context, kind: Kind, id: Int, loud: Boolean): Notification {
        ensureChannels(ctx)
        val remind = kind == Kind.REMIND
        val title = T.s(ctx, if (remind) "alarm_on_title" else "alarm_off_title")
        val text = T.s(ctx, if (remind) "alarm_on_sub" else "alarm_off_sub")

        val full = PendingIntent.getActivity(
            ctx, 10,
            Intent(ctx, AlarmActivity::class.java)
                .putExtra(EXTRA_KIND, kind.name)
                .putExtra(Scheduler.EXTRA_ID, id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val b = Notification.Builder(ctx, if (loud) CH_ALARM else CH_SILENT)
            .setSmallIcon(R.drawable.ic_drop)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(full)
            .setFullScreenIntent(full, true)
            .setOngoing(true)
            .setOnlyAlertOnce(!loud)
            .setColor(if (remind) GREEN else RED)

        if (remind) {
            b.addAction(Notification.Action.Builder(null, T.s(ctx, "alarm_on_btn"), action(ctx, ACTION_START_PUMP, 20)).build())
            b.addAction(Notification.Action.Builder(null, T.f(ctx, "alarm_snooze", Store.snoozeMinutes(ctx)), action(ctx, ACTION_SNOOZE, 21, id)).build())
        } else {
            b.addAction(Notification.Action.Builder(null, T.s(ctx, "alarm_off_btn"), action(ctx, ACTION_DISMISS, 23)).build())
            b.addAction(Notification.Action.Builder(null, T.s(ctx, "alarm_more"), action(ctx, ACTION_SNOOZE, 24, -2)).build())
        }

        val n = b.build()
        if (loud) n.flags = n.flags or Notification.FLAG_INSISTENT // keep ringing until handled
        return n
    }

    fun showAlarm(ctx: Context, kind: Kind, id: Int) {
        try { nm(ctx).notify(ID_ALARM, build(ctx, kind, id, loud = true)) } catch (_: SecurityException) { }
    }

    /** Swap the ringing notification for a quiet one (the alarm screen takes over the sound). */
    fun quietAlarm(ctx: Context, kind: Kind, id: Int) {
        try {
            nm(ctx).cancel(ID_ALARM)
            nm(ctx).notify(ID_ALARM, build(ctx, kind, id, loud = false))
        } catch (_: SecurityException) { }
    }

    fun cancelAlarm(ctx: Context) = nm(ctx).cancel(ID_ALARM)

    fun showTimer(ctx: Context, endAt: Long) {
        ensureChannels(ctx)
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(ctx, CH_TIMER)
            .setSmallIcon(R.drawable.ic_drop)
            .setContentTitle(T.s(ctx, "notif_running"))
            .setContentText(T.s(ctx, "notif_running_sub"))
            .setWhen(endAt)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setContentIntent(open)
            .setColor(GREEN)
            .addAction(Notification.Action.Builder(null, T.s(ctx, "stop_now"), action(ctx, ACTION_STOP_PUMP, 30)).build())
            .build()
        try { nm(ctx).notify(ID_TIMER, n) } catch (_: SecurityException) { }
    }

    fun cancelTimer(ctx: Context) = nm(ctx).cancel(ID_TIMER)
}
