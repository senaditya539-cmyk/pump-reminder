package com.dapr.pumpreminder

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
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
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextClock
import android.widget.TextView
import com.dapr.pumpreminder.Ui.bigButton
import com.dapr.pumpreminder.Ui.card
import com.dapr.pumpreminder.Ui.chip
import com.dapr.pumpreminder.Ui.dp
import com.dapr.pumpreminder.Ui.row
import com.dapr.pumpreminder.Ui.text
import java.util.Calendar

class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var content: FrameLayout
    private lateinit var navBar: LinearLayout
    private var tab = 0 // 0 = home, 1 = settings

    // Home screen views that change every second
    private var ring: RingView? = null
    private var statusTitle: TextView? = null
    private var statusHint: TextView? = null
    private var actionBox: FrameLayout? = null
    private var nextText: TextView? = null
    private var lastRunning: Boolean? = null

    private val tick = object : Runnable {
        override fun run() {
            if (tab == 0) updateHome()
            handler.postDelayed(this, 1000)
        }
    }

    private fun s(key: String) = T.s(this, key)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Ui.BG
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        window.navigationBarColor = Color.WHITE
        Notifier.ensureChannels(this)
        Scheduler.scheduleAll(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Ui.BG)
        }
        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        navBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.WHITE)
            elevation = dp(8).toFloat()
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        root.addView(navBar, Ui.fullWidth(this))
        setContentView(root)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        show(tab)
        handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        show(tab)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (tab != 0) show(0) else super.onBackPressed()
    }

    // ---------------- navigation ----------------

    private fun show(t: Int) {
        tab = t
        content.removeAllViews()
        content.addView(if (t == 0) buildHome() else buildSettings())
        buildNav()
    }

    private fun buildNav() {
        navBar.removeAllViews()
        fun item(icon: String, label: String, index: Int): LinearLayout {
            val selected = tab == index
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                minimumHeight = dp(68)
                background = Ui.pressable(Ui.rounded(if (selected) Ui.BLUE_LIGHT else Color.WHITE, dp(18).toFloat()))
                isClickable = true
                addView(text(icon, 24f, center = true))
                addView(text(label, 16f, if (selected) Ui.BLUE else Ui.MUTED, bold = true, center = true))
                setOnClickListener { show(index) }
            }
        }
        navBar.addView(item("🏠", s("tab_home"), 0), Ui.weight(this))
        navBar.addView(item("⚙️", s("tab_settings"), 1), Ui.weight(this, 12))
    }

    private fun page(): Pair<ScrollView, LinearLayout> {
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(24))
        }
        scroll.addView(col)
        return scroll to col
    }

    // ---------------- home ----------------

    private fun buildHome(): View {
        val (scroll, col) = page()

        // Clock and date, large, so it's easy to see the time.
        val clock = TextClock(this).apply {
            format12Hour = "h:mm a"
            format24Hour = "HH:mm"
            textSize = 38f
            setTextColor(Ui.INK)
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        val date = TextClock(this).apply {
            format12Hour = "EEEE, d MMMM"
            format24Hour = "EEEE, d MMMM"
            textSize = 18f
            setTextColor(Ui.MUTED)
            gravity = Gravity.CENTER
        }
        col.addView(clock, Ui.fullWidth(this))
        col.addView(date, Ui.fullWidth(this))

        if (phoneProblems() > 0) {
            val warn = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = Ui.pressable(Ui.rounded(Ui.RED_LIGHT, dp(20).toFloat(), dp(2), Ui.RED))
                setPadding(dp(18), dp(14), dp(18), dp(14))
                isClickable = true
                addView(text("⚠️  " + s("blocked"), 18f, Ui.RED, bold = true))
                addView(text(s("blocked_fix"), 17f, Ui.INK))
                setOnClickListener { show(1) }
            }
            col.addView(warn, Ui.fullWidth(this, 14))
        }

        // Status card: ring + title + hint
        val status = card()
        ring = RingView(this)
        val ringBox = FrameLayout(this)
        ringBox.addView(ring, FrameLayout.LayoutParams(dp(230), dp(230), Gravity.CENTER))
        status.addView(ringBox, Ui.fullWidth(this))
        statusTitle = text("", 28f, Ui.INK, bold = true, center = true)
        status.addView(statusTitle, Ui.fullWidth(this, 10))
        statusHint = text("", 17f, Ui.MUTED, center = true)
        status.addView(statusHint, Ui.fullWidth(this, 4))
        col.addView(status, Ui.fullWidth(this, 16))

        actionBox = FrameLayout(this)
        col.addView(actionBox, Ui.fullWidth(this, 16))

        // Next reminder
        val next = card()
        val bell = text("⏰", 30f)
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(text(s("next"), 16f, Ui.MUTED))
        nextText = text("", 22f, Ui.INK, bold = true)
        texts.addView(nextText)
        next.addView(row(bell, texts).also { texts.setPadding(dp(14), 0, 0, 0) })
        next.isClickable = true
        next.setOnClickListener { show(1) }
        col.addView(next, Ui.fullWidth(this, 16))

        lastRunning = null
        updateHome()
        return scroll
    }

    private fun updateHome() {
        val ring = ring ?: return
        val end = Store.pumpEndAt(this)
        val left = end - System.currentTimeMillis()
        val running = end > 0 && left > 0
        if (running) {
            val total = Store.pumpTotal(this).takeIf { it > 0 } ?: (Store.pumpMinutes(this) * 60_000L)
            val secs = (left + 999) / 1000
            ring.big = String.format("%d:%02d", secs / 60, secs % 60)
            ring.small = s("minutes") + " " + s("left")
            ring.color = Ui.GREEN
            ring.trackColor = Ui.GREEN_LIGHT
            ring.progress = left.toFloat() / total
            statusTitle?.text = "💧 " + s("pump_on")
            statusTitle?.setTextColor(Ui.GREEN)
            statusHint?.text = s("hint_on")
        } else {
            ring.big = Store.pumpMinutes(this).toString()
            ring.small = s("minutes")
            ring.color = Ui.LINE
            ring.trackColor = Ui.LINE
            ring.progress = 1f
            statusTitle?.text = s("pump_off")
            statusTitle?.setTextColor(Ui.INK)
            statusHint?.text = s("hint_off")
        }

        if (running != lastRunning) {
            lastRunning = running
            actionBox?.removeAllViews()
            val btn = if (running) {
                bigButton("■  " + s("btn_off"), s("btn_off_sub"), Ui.RED) {
                    Pump.stop(this); updateHome()
                }
            } else {
                bigButton("▶  " + s("btn_on"), T.f(this, "btn_on_sub", Store.pumpMinutes(this)), Ui.GREEN, height = 110) {
                    Pump.start(this); updateHome()
                }
            }
            actionBox?.addView(btn)
        }

        val n = Scheduler.nextReminder(this)
        nextText?.text = if (n == null) s("no_alarms") else {
            val (r, at) = n
            val c = Calendar.getInstance().apply { timeInMillis = at }
            val today = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) == c.get(Calendar.DAY_OF_YEAR)
            "${s(if (today) "today" else "tomorrow")}, ${formatTime(r.hour, r.minute)} · ${s(r.key)}"
        }
    }

    // ---------------- settings ----------------

    private fun sectionTitle(t: String, hint: String? = null): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(text(t, 21f, Ui.INK, bold = true))
        if (hint != null) box.addView(text(hint, 16f, Ui.MUTED))
        return box
    }

    private fun buildSettings(): View {
        ring = null; statusTitle = null; statusHint = null; actionBox = null; nextText = null
        val (scroll, col) = page()
        col.addView(text(s("tab_settings"), 30f, Ui.INK, bold = true), Ui.fullWidth(this, 4))

        // Reminder times
        val times = card()
        times.addView(sectionTitle(s("sec_times"), s("sec_times_hint")))
        for (r in Store.reminders(this)) {
            val icon = text(r.icon, 28f)
            val label = text(s(r.key), 19f, Ui.INK, bold = true).apply { setPadding(dp(10), 0, dp(6), 0) }
            val time = text(formatTime(r.hour, r.minute), 21f, if (r.enabled) Ui.BLUE else Ui.MUTED, bold = true, center = true).apply {
                setPadding(dp(14), dp(10), dp(14), dp(10))
                background = Ui.pressable(Ui.rounded(Ui.BLUE_LIGHT, dp(14).toFloat()))
                isClickable = true
                setOnClickListener {
                    TimePickerDialog(this@MainActivity, { _, h, m ->
                        Store.saveReminder(this@MainActivity, r.copy(hour = h, minute = m, enabled = true))
                        Scheduler.scheduleAll(this@MainActivity)
                        show(1)
                    }, r.hour, r.minute, DateFormat.is24HourFormat(this@MainActivity)).show()
                }
            }
            val sw = Switch(this).apply {
                isChecked = r.enabled
                scaleX = 1.3f; scaleY = 1.3f
                setPadding(dp(14), 0, 0, 0)
                setOnCheckedChangeListener { _, on ->
                    Store.saveReminder(this@MainActivity, r.copy(enabled = on))
                    Scheduler.scheduleAll(this@MainActivity)
                    show(1)
                }
            }
            val line = row(icon, label, Ui.spacer(this), time, sw)
            line.setPadding(0, dp(14), 0, 0)
            times.addView(line, Ui.fullWidth(this))
        }
        col.addView(times, Ui.fullWidth(this, 14))

        // Pump duration
        val dur = card()
        dur.addView(sectionTitle(s("sec_duration")))
        val current = Store.pumpMinutes(this)
        val presets = listOf(15, 20, 25, 30, 40)
        val chips = presets.map { m ->
            chip("$m ${s("min")}", m == current) { Store.setPumpMinutes(this, m); show(1) }
        } + chip(if (current in presets) s("other") else "$current ${s("min")}", current !in presets) { pickMinutes() }
        chips.chunked(3).forEachIndexed { i, rowChips ->
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            rowChips.forEachIndexed { j, c -> r.addView(c, Ui.weight(this, if (j == 0) 0 else 10)) }
            dur.addView(r, Ui.fullWidth(this, if (i == 0) 12 else 10))
        }
        col.addView(dur, Ui.fullWidth(this, 14))

        // Language
        val lang = card()
        lang.addView(sectionTitle(s("sec_lang")))
        val bn = T.isBangla(this)
        val lr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        lr.addView(chip("English", !bn) { setLang("en") }, Ui.weight(this))
        lr.addView(chip("বাংলা", bn) { setLang("bn") }, Ui.weight(this, 10))
        lang.addView(lr, Ui.fullWidth(this, 12))
        col.addView(lang, Ui.fullWidth(this, 14))

        // Phone setup checklist
        val phone = card()
        phone.addView(sectionTitle(s("sec_phone"), s("sec_phone_hint")))
        for ((ok, labelKey, fix) in phoneChecks()) {
            val mark = text(if (ok) "✅" else "⚠️", 22f)
            val label = text(s(labelKey), 17f, Ui.INK).apply { setPadding(dp(10), 0, dp(8), 0) }
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(12), 0, 0)
                addView(mark)
                addView(label, Ui.weight(this@MainActivity))
                if (!ok) addView(text(s("fix"), 17f, Color.WHITE, bold = true, center = true).apply {
                    setPadding(dp(16), dp(10), dp(16), dp(10))
                    background = Ui.pressable(Ui.rounded(Ui.RED, dp(14).toFloat()), 0x55FFFFFF)
                    isClickable = true
                    setOnClickListener { fix() }
                })
            }
            phone.addView(line, Ui.fullWidth(this))
        }
        col.addView(phone, Ui.fullWidth(this, 14))

        col.addView(bigButton("🔔  " + s("test"), null, Color.WHITE, Ui.BLUE, stroke = Ui.BLUE, height = 72) {
            Notifier.showAlarm(this, Notifier.Kind.REMIND, 0)
            startActivity(
                Intent(this, AlarmActivity::class.java)
                    .putExtra(Notifier.EXTRA_KIND, Notifier.Kind.REMIND.name)
                    .putExtra(Scheduler.EXTRA_ID, 0)
            )
        }, Ui.fullWidth(this, 16))

        val version = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (e: Exception) { "" }
        col.addView(text("Pump Reminder $version", 13f, Ui.MUTED, center = true), Ui.fullWidth(this, 16))
        return scroll
    }

    private fun setLang(l: String) {
        Store.setLang(this, l)
        val end = Store.pumpEndAt(this)
        if (end > System.currentTimeMillis()) Notifier.showTimer(this, end)
        show(1)
    }

    private fun pickMinutes() {
        val picker = NumberPicker(this).apply {
            minValue = 1; maxValue = 120; value = Store.pumpMinutes(this@MainActivity)
        }
        AlertDialog.Builder(this)
            .setTitle(s("sec_duration"))
            .setView(picker)
            .setPositiveButton(s("save")) { _, _ -> Store.setPumpMinutes(this, picker.value); show(1) }
            .setNegativeButton(s("cancel"), null)
            .show()
    }

    // ---------------- phone checks ----------------

    private data class Check(val ok: Boolean, val labelKey: String, val fix: () -> Unit)

    private fun phoneChecks(): List<Check> {
        val nm = getSystemService(NotificationManager::class.java)
        val pm = getSystemService(PowerManager::class.java)
        val list = mutableListOf(
            Check(nm.areNotificationsEnabled(), "chk_notif") {
                startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
            }
        )
        if (Build.VERSION.SDK_INT >= 34) {
            list += Check(nm.canUseFullScreenIntent(), "chk_full") {
                safeStart(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName")))
            }
        }
        list += Check(pm.isIgnoringBatteryOptimizations(packageName), "chk_battery") {
            if (!safeStart(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))) {
                safeStart(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }
        return list
    }

    private fun phoneProblems() = phoneChecks().count { !it.ok }

    private fun safeStart(i: Intent): Boolean = try { startActivity(i); true } catch (e: Exception) { false }

    private fun formatTime(h: Int, m: Int): String {
        if (DateFormat.is24HourFormat(this)) return String.format("%02d:%02d", h, m)
        val ampm = if (h < 12) "AM" else "PM"
        val h12 = if (h % 12 == 0) 12 else h % 12
        return String.format("%d:%02d %s", h12, m, ampm)
    }
}
