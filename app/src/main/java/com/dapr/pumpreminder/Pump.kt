package com.dapr.pumpreminder

import android.content.Context

/** Pump run timer: start -> countdown notification -> loud alarm when time is up. */
object Pump {
    fun isRunning(ctx: Context) = Store.pumpEndAt(ctx) > System.currentTimeMillis()

    fun start(ctx: Context) {
        val end = System.currentTimeMillis() + Store.pumpMinutes(ctx) * 60_000L
        Store.setPumpEndAt(ctx, end)
        Scheduler.schedulePumpDone(ctx, end)
        Notifier.cancelAlarm(ctx)
        Notifier.showTimer(ctx, end)
    }

    fun stop(ctx: Context) {
        Store.setPumpEndAt(ctx, 0L)
        Scheduler.cancelPumpDone(ctx)
        Notifier.cancelTimer(ctx)
        Notifier.cancelAlarm(ctx)
    }

    /** Called when the timer runs out. */
    fun finished(ctx: Context) {
        Store.setPumpEndAt(ctx, 0L)
        Notifier.cancelTimer(ctx)
        Notifier.showAlarm(ctx, Notifier.Kind.PUMP_DONE, -1)
    }
}
