package com.deepalhome.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.deepalhome.app.R
import com.deepalhome.app.data.CarRepository
import com.deepalhome.app.data.CommandPhase
import com.deepalhome.app.data.TripStore
import com.deepalhome.app.ui.MainActivity
import com.deepalhome.app.ui.chargeLine
import com.deepalhome.app.ui.formatMinutes
import com.deepalhome.app.ui.oneDecimal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// ------------------------------------------------------------------ providers (one per widget kind)

class BatteryWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        CarRepository.init(context)
        ids.forEach { manager.updateAppWidget(it, Widgets.battery(context)) }
    }
}

class ControlsWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        CarRepository.init(context)
        ids.forEach { manager.updateAppWidget(it, Widgets.controls(context)) }
    }
}

class ModesWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, Widgets.modes(context)) }
    }
}

class TripsWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        CarRepository.init(context)
        ids.forEach { manager.updateAppWidget(it, Widgets.trips(context)) }
    }
}

/**
 * The extra home-screen widgets: Battery (small square), Controls (lock, climate, lights),
 * Summer & Winter Mode, and Trips. The original Status widget lives in StatusWidget.kt.
 */
object Widgets {
    const val ACTION = "com.deepalhome.app.WIDGET_ACTION"
    const val EXTRA_COMMAND = "command"
    /** Extra on the launch intent: "summer" or "winter" opens the app with that mode's confirmation. */
    const val EXTRA_MODE = "deepal.mode"
    private const val PREFS = "widgets"

    fun updateAll(context: Context) {
        val m = AppWidgetManager.getInstance(context)
        fun each(cls: Class<*>, render: () -> RemoteViews) {
            val ids = m.getAppWidgetIds(ComponentName(context, cls))
            if (ids.isNotEmpty()) { val v = render(); ids.forEach { m.updateAppWidget(it, v) } }
        }
        each(BatteryWidgetProvider::class.java) { battery(context) }
        each(ControlsWidgetProvider::class.java) { controls(context) }
        each(ModesWidgetProvider::class.java) { modes(context) }
        each(TripsWidgetProvider::class.java) { trips(context) }
    }

    private fun openApp(context: Context, code: Int, mode: String? = null): PendingIntent {
        val i = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (mode != null) i.putExtra(EXTRA_MODE, mode)
        return PendingIntent.getActivity(context, code, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun command(context: Context, cmd: String, code: Int): PendingIntent {
        val i = Intent(context, WidgetActionReceiver::class.java).setAction(ACTION).putExtra(EXTRA_COMMAND, cmd)
        return PendingIntent.getBroadcast(context, code, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    // ---- Battery
    fun battery(context: Context): RemoteViews {
        val st = CarRepository.state.value
        val s = st.status
        val v = RemoteViews(context.packageName, R.layout.widget_battery)
        if (!st.loggedIn || s == null) {
            v.setTextViewText(R.id.wb_soc, "--")
            v.setTextViewText(R.id.wb_range, if (st.loggedIn) "Waiting…" else "Log in")
            v.setTextViewText(R.id.wb_line, "")
            v.setProgressBar(R.id.wb_bar, 100, 0, false)
        } else {
            v.setTextViewText(R.id.wb_soc, s.socPercent?.let { "$it%" } ?: "--")
            v.setProgressBar(R.id.wb_bar, 100, s.socPercent ?: 0, false)
            v.setTextViewText(R.id.wb_range, s.rangeKm?.let { "$it km" } ?: "")
            v.setTextViewText(R.id.wb_line, chargeLine(s)?.substringBefore(" ·") ?: if (s.locked) "Locked" else "Unlocked")
        }
        v.setOnClickPendingIntent(R.id.wb_root, openApp(context, 10))
        return v
    }

    // ---- Controls
    fun controls(context: Context): RemoteViews {
        val v = RemoteViews(context.packageName, R.layout.widget_controls)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // Show the last widget command's result for half an hour, then go back to the car's state.
        val last = prefs.getString("last", null)?.takeIf { System.currentTimeMillis() - prefs.getLong("lastAt", 0) < 30 * 60_000 }
        val s = CarRepository.state.value.status
        val head = last ?: listOfNotNull(
            "Deepal S07",
            s?.let { if (it.locked) "Locked" else "Unlocked" },
            s?.socPercent?.let { "$it%" },
        ).joinToString(" · ")
        v.setTextViewText(R.id.wc_status, head)
        v.setOnClickPendingIntent(R.id.wc_lock, command(context, "lock", 21))
        v.setOnClickPendingIntent(R.id.wc_ac_on, command(context, "climate_on", 22))
        v.setOnClickPendingIntent(R.id.wc_ac_off, command(context, "climate_off", 23))
        v.setOnClickPendingIntent(R.id.wc_lights, command(context, "lights", 24))
        v.setOnClickPendingIntent(R.id.wc_alarm, command(context, "alarm", 25))
        v.setOnClickPendingIntent(R.id.wc_status, openApp(context, 20))
        return v
    }

    // ---- Summer & Winter Mode (opens the app, which asks you to confirm)
    fun modes(context: Context): RemoteViews {
        val v = RemoteViews(context.packageName, R.layout.widget_modes)
        v.setOnClickPendingIntent(R.id.wm_summer, openApp(context, 31, "summer"))
        v.setOnClickPendingIntent(R.id.wm_winter, openApp(context, 32, "winter"))
        return v
    }

    // ---- Trips
    fun trips(context: Context): RemoteViews {
        val v = RemoteViews(context.packageName, R.layout.widget_trips)
        val all = runCatching { TripStore.get(context).all() }.getOrDefault(emptyList())
        val weekAgo = System.currentTimeMillis() / 1000 - 7 * 86_400L
        val week = all.filter { it.trip.startSec >= weekAgo }
        v.setTextViewText(R.id.wt_week, "${oneDecimal(week.sumOf { it.trip.distanceKm })} km")
        v.setTextViewText(R.id.wt_week_sub, "${week.size} trips in the last 7 days")
        val last = all.firstOrNull()?.trip
        v.setTextViewText(
            R.id.wt_last,
            if (last == null) "No trips recorded yet"
            else {
                val fmt = DateTimeFormatter.ofPattern("EEE HH:mm")
                "Last: ${fmt.format(Instant.ofEpochSecond(last.startSec).atZone(ZoneId.systemDefault()))} · " +
                    "${oneDecimal(last.distanceKm)} km · ${formatMinutes((last.durationSec / 60).toInt().coerceAtLeast(1))}"
            },
        )
        v.setOnClickPendingIntent(R.id.wt_root, openApp(context, 40))
        return v
    }

    fun setLast(context: Context, text: String?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("last", text).putLong("lastAt", System.currentTimeMillis()).apply()
        updateAll(context)
    }
}

/** Receives taps on the Controls widget and hands the command to a background job. */
class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Widgets.ACTION) return
        val cmd = intent.getStringExtra(Widgets.EXTRA_COMMAND) ?: return
        if (cmd !in WidgetCommandWorker.LABELS) return
        Widgets.setLast(context, "${WidgetCommandWorker.LABELS[cmd]}: sending…")
        val work = OneTimeWorkRequestBuilder<WidgetCommandWorker>().setInputData(workDataOf("cmd" to cmd)).build()
        WorkManager.getInstance(context).enqueueUniqueWork("widget-command", ExistingWorkPolicy.REPLACE, work)
    }
}

/** Sends one command from the Controls widget and shows how it went on the widget. */
class WidgetCommandWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    companion object {
        val LABELS = mapOf("lock" to "Lock", "climate_on" to "Climate on", "climate_off" to "Climate off", "lights" to "Flash lights", "alarm" to "Alarm")
    }

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        CarRepository.init(ctx)
        val cmd = inputData.getString("cmd") ?: return Result.failure()
        val label = LABELS[cmd] ?: return Result.failure()
        if (!CarRepository.state.value.loggedIn) {
            Widgets.setLast(ctx, "Open the app to log in")
            return Result.failure()
        }
        if (cmd == "lock" && !CarRepository.state.value.hasPin) {
            Widgets.setLast(ctx, "Lock needs your PIN (app Settings)")
            return Result.failure()
        }
        if (cmd == "lock") {
            // Lock everything: windows, boot, then doors.
            Widgets.setLast(ctx, "Locking: closing windows and boot…")
            CarRepository.runScene(com.deepalhome.app.data.Modes.LOCK_ALL, com.deepalhome.app.data.Modes.lockAll())
            val sc = CarRepository.state.value.scene
            Widgets.setLast(ctx, when {
                sc == null -> "Lock: didn't work"
                sc.failedCount == 0 -> "Locked: windows and boot closed"
                else -> "Lock: ${sc.doneCount} of ${sc.steps.size} steps worked"
            })
            CarRepository.clearScene()
            return Result.success()
        }
        if (cmd == "alarm") {
            // Lights and horn for 30 seconds.
            Widgets.setLast(ctx, "Alarm: sounding for 30 s…")
            CarRepository.runAlarm(30)
            val failed = CarRepository.state.value.command?.phase == CommandPhase.FAILED
            Widgets.setLast(ctx, if (failed) "Alarm: ${CarRepository.state.value.command?.message ?: "didn't work"}" else "Alarm: done")
            CarRepository.clearCommand()
            return Result.success()
        }
        val phase = CarRepository.runCommand(label) { c, id, pin ->
            when (cmd) {
                "lock" -> c.setDoors(id, unlock = false, pin = pin)
                "climate_on" -> c.setClimate(id, true, 22.0, 20)
                "climate_off" -> c.setClimate(id, false, 22.0, 20)
                else -> c.flashOrHonk(id, 1)
            }
        }
        val msg = if (phase == CommandPhase.DONE) "$label: done" else "$label: ${CarRepository.state.value.command?.message ?: "didn't work"}"
        CarRepository.clearCommand()
        Widgets.setLast(ctx, msg)
        return Result.success()
    }
}
