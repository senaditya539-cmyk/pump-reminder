package com.dapr.pumpreminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getIntExtra(Scheduler.EXTRA_ID, -1)
        when (intent.action) {
            Scheduler.ACTION_REMIND -> {
                Scheduler.scheduleAll(ctx) // queue tomorrow's reminder
                if (!Pump.isRunning(ctx)) Notifier.showAlarm(ctx, Notifier.Kind.REMIND, id)
            }
            Scheduler.ACTION_PUMP_DONE -> Pump.finished(ctx)
            Notifier.ACTION_START_PUMP -> Pump.start(ctx)
            Notifier.ACTION_STOP_PUMP -> Pump.stop(ctx)
            Notifier.ACTION_DISMISS -> Notifier.cancelAlarm(ctx)
            Notifier.ACTION_SNOOZE -> {
                Notifier.cancelAlarm(ctx)
                if (id == -2) Pump.start(ctx, 5) // "5 more minutes" on the pump-off alarm
                else Scheduler.snooze(ctx, id)
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Scheduler.scheduleAll(ctx)
        val end = Store.pumpEndAt(ctx)
        if (end > System.currentTimeMillis()) Notifier.showTimer(ctx, end)
    }
}
