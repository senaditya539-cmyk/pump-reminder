package com.dapr.pumpreminder

import android.content.Context

/** Pump run timer: start -> countdown notification -> loud alarm when time is up. */
object Pump {
    fun isRunning(ctx: Context) = Store.pumpEndAt(ctx) > System.currentTimeMillis()

    fun start(ctx: Context, minutes: Int = Store.pumpMinutes(ctx)) {
        val total = minutes * 60_000L
        val end = System.currentTimeMillis() + total
        Store.setPumpRun(ctx, end, total)
        Scheduler.schedulePumpDone(ctx, end)
        Notifier.cancelAlarm(ctx)
        Notifier.showTimer(ctx, end)
    }

    fun stop(ctx: Context) {
        Store.setPumpRun(ctx, 0L, 0L)
        Scheduler.cancelPumpDone(ctx)
        Notifier.cancelTimer(ctx)
        Notifier.cancelAlarm(ctx)
    }

    /** Called when the timer runs out. */
    fun finished(ctx: Context) {
        Store.setPumpRun(ctx, 0L, 0L)
        Notifier.cancelTimer(ctx)
        Notifier.showAlarm(ctx, Notifier.Kind.PUMP_DONE, -1)
    }
}
