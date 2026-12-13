package com.dapr.pumpreminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object Scheduler {
    const val ACTION_REMIND = "com.dapr.pumpreminder.REMIND"
    const val ACTION_PUMP_DONE = "com.dapr.pumpreminder.PUMP_DONE"
    const val EXTRA_ID = "id"

    private const val RC_PUMP_DONE = 900
    private const val RC_SNOOZE_BASE = 500

    private fun am(ctx: Context) = ctx.getSystemService(AlarmManager::class.java)

    private fun broadcast(ctx: Context, action: String, rc: Int, id: Int = -1): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java).setAction(action).putExtra(EXTRA_ID, id)
        return PendingIntent.getBroadcast(
            ctx, rc, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openApp(ctx: Context): PendingIntent =
        PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    /** Uses the alarm-clock API: exact, fires in Doze, shows the alarm icon in the status bar. */
    private fun setExact(ctx: Context, at: Long, pi: PendingIntent) {
        val am = am(ctx)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setAlarmClock(AlarmManager.AlarmClockInfo(at, openApp(ctx)), pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun nextTrigger(r: Reminder, now: Long = System.currentTimeMillis()): Long {
        val c = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, r.hour)
            set(Calendar.MINUTE, r.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (c.timeInMillis <= now) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    fun scheduleAll(ctx: Context) {
        for (r in Store.reminders(ctx)) {
            val pi = broadcast(ctx, ACTION_REMIND, r.id, r.id)
            if (r.enabled) setExact(ctx, nextTrigger(r), pi) else am(ctx).cancel(pi)
        }
        // Restore a pump timer that was running before a reboot/update.
        val end = Store.pumpEndAt(ctx)
        if (end > 0) {
            if (end > System.currentTimeMillis()) schedulePumpDone(ctx, end)
            else schedulePumpDone(ctx, System.currentTimeMillis() + 1000)
        }
    }

    fun snooze(ctx: Context, id: Int) {
        val at = System.currentTimeMillis() + Store.snoozeMinutes(ctx) * 60_000L
        setExact(ctx, at, broadcast(ctx, ACTION_REMIND, RC_SNOOZE_BASE + id, id))
    }

    fun schedulePumpDone(ctx: Context, at: Long) =
        setExact(ctx, at, broadcast(ctx, ACTION_PUMP_DONE, RC_PUMP_DONE))

    fun cancelPumpDone(ctx: Context) =
        am(ctx).cancel(broadcast(ctx, ACTION_PUMP_DONE, RC_PUMP_DONE))

    /** The soonest enabled reminder, or null if all are off. */
    fun nextReminder(ctx: Context): Pair<Reminder, Long>? =
        Store.reminders(ctx).filter { it.enabled }.map { it to nextTrigger(it) }.minByOrNull { it.second }
}
