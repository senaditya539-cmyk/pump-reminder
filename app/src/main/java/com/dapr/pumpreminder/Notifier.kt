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
    private const val CH_TIMER = "pump_timer_v1"
    const val ID_ALARM = 1
    const val ID_TIMER = 2

    const val ACTION_START_PUMP = "com.dapr.pumpreminder.START_PUMP"
    const val ACTION_STOP_PUMP = "com.dapr.pumpreminder.STOP_PUMP"
    const val ACTION_SNOOZE = "com.dapr.pumpreminder.SNOOZE"
    const val ACTION_DISMISS = "com.dapr.pumpreminder.DISMISS"

    const val EXTRA_KIND = "kind"

    private fun nm(ctx: Context) = ctx.getSystemService(NotificationManager::class.java)

    fun ensureChannels(ctx: Context) {
        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val alarm = NotificationChannel(CH_ALARM, "Pump alarms", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Loud reminders to start or stop the water pump"
            setSound(
                alarmSound,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 800, 400, 800, 400, 800)
            setBypassDnd(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val timer = NotificationChannel(CH_TIMER, "Pump running", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Countdown while the pump is on"
            setSound(null, null)
        }
        nm(ctx).createNotificationChannels(listOf(alarm, timer))
    }

    private fun action(ctx: Context, action: String, rc: Int, id: Int = -1): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, rc,
            Intent(ctx, AlarmReceiver::class.java).setAction(action).putExtra(Scheduler.EXTRA_ID, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    fun showAlarm(ctx: Context, kind: Kind, id: Int) {
        ensureChannels(ctx)
        val title: String
        val text: String
        if (kind == Kind.REMIND) {
            val label = if (id >= 0) Store.reminder(ctx, id).label else "Water"
            title = "Start the water pump"
            text = "$label reminder - fill the tanks now (${Store.pumpMinutes(ctx)} min)"
        } else {
            title = "Turn OFF the pump"
            text = "${Store.pumpMinutes(ctx)} minutes are up. Switch the pump off."
        }

        val full = PendingIntent.getActivity(
            ctx, 10,
            Intent(ctx, AlarmActivity::class.java)
                .putExtra(EXTRA_KIND, kind.name)
                .putExtra(Scheduler.EXTRA_ID, id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val b = Notification.Builder(ctx, CH_ALARM)
            .setSmallIcon(R.drawable.ic_drop)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(full)
            .setFullScreenIntent(full, true)
            .setAutoCancel(false)
            .setOngoing(true)
            .setColor(0xFF0B6BCB.toInt())

        if (kind == Kind.REMIND) {
            b.addAction(Notification.Action.Builder(null, "Pump started", action(ctx, ACTION_START_PUMP, 20)).build())
            b.addAction(Notification.Action.Builder(null, "Snooze ${Store.snoozeMinutes(ctx)} min", action(ctx, ACTION_SNOOZE, 21, id)).build())
            b.addAction(Notification.Action.Builder(null, "Dismiss", action(ctx, ACTION_DISMISS, 22)).build())
        } else {
            b.addAction(Notification.Action.Builder(null, "Pump is off", action(ctx, ACTION_DISMISS, 23)).build())
            b.addAction(Notification.Action.Builder(null, "+5 min", action(ctx, ACTION_SNOOZE, 24, -2)).build())
        }

        val n = b.build()
        n.flags = n.flags or Notification.FLAG_INSISTENT // keep ringing until handled
        try { nm(ctx).notify(ID_ALARM, n) } catch (_: SecurityException) { }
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
            .setContentTitle("Pump is running")
            .setContentText("You'll get an alarm to switch it off")
            .setWhen(endAt)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setContentIntent(open)
            .setColor(0xFF0B6BCB.toInt())
            .addAction(Notification.Action.Builder(null, "Stop now", action(ctx, ACTION_STOP_PUMP, 30)).build())
            .build()
        try { nm(ctx).notify(ID_TIMER, n) } catch (_: SecurityException) { }
    }

    fun cancelTimer(ctx: Context) = nm(ctx).cancel(ID_TIMER)
}
