package com.dapr.pumpreminder

import android.content.Context
import android.content.SharedPreferences

/** key = string key for the label in [T]. */
data class Reminder(val id: Int, val key: String, val icon: String, val hour: Int, val minute: Int, val enabled: Boolean)

object Store {
    private const val PREFS = "pump_prefs"

    // Defaults: morning before the 6 AM supply, afternoon, night.
    private val DEFAULTS = listOf(
        Reminder(0, "morning", "🌅", 5, 30, true),
        Reminder(1, "afternoon", "☀️", 16, 0, true),
        Reminder(2, "night", "🌙", 22, 30, true),
    )

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun reminders(ctx: Context): List<Reminder> {
        val p = prefs(ctx)
        return DEFAULTS.map { d ->
            d.copy(
                hour = p.getInt("r${d.id}_h", d.hour),
                minute = p.getInt("r${d.id}_m", d.minute),
                enabled = p.getBoolean("r${d.id}_on", d.enabled),
            )
        }
    }

    fun reminder(ctx: Context, id: Int): Reminder = reminders(ctx).firstOrNull { it.id == id } ?: DEFAULTS[0]

    fun saveReminder(ctx: Context, r: Reminder) {
        prefs(ctx).edit()
            .putInt("r${r.id}_h", r.hour)
            .putInt("r${r.id}_m", r.minute)
            .putBoolean("r${r.id}_on", r.enabled)
            .apply()
    }

    fun pumpMinutes(ctx: Context): Int = prefs(ctx).getInt("pump_minutes", 25)
    fun setPumpMinutes(ctx: Context, m: Int) = prefs(ctx).edit().putInt("pump_minutes", m).apply()

    fun snoozeMinutes(ctx: Context): Int = prefs(ctx).getInt("snooze_minutes", 10)

    /** "en" or "bn" */
    fun lang(ctx: Context): String = prefs(ctx).getString("lang", "en") ?: "en"
    fun setLang(ctx: Context, l: String) = prefs(ctx).edit().putString("lang", l).apply()

    /** Epoch millis when the running pump timer ends, or 0 if no timer is running. */
    fun pumpEndAt(ctx: Context): Long = prefs(ctx).getLong("pump_end_at", 0L)

    /** Length of the current run in millis (for the progress ring). */
    fun pumpTotal(ctx: Context): Long = prefs(ctx).getLong("pump_total", 0L)

    fun setPumpRun(ctx: Context, endAt: Long, total: Long) =
        prefs(ctx).edit().putLong("pump_end_at", endAt).putLong("pump_total", total).apply()
}
