package com.deepalhome.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.deepalhome.app.R
import com.deepalhome.app.data.CarRepository
import com.deepalhome.app.ui.MainActivity
import com.deepalhome.app.ui.chargeLine
import com.deepalhome.app.ui.relativeTime

/** Home-screen widget: battery, range, charging and lock state at a glance. */
class StatusWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        CarRepository.init(context)
        ids.forEach { manager.updateAppWidget(it, StatusWidget.render(context)) }
    }
}

object StatusWidget {

    fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        Widgets.updateAll(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, StatusWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val views = render(context)
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    fun render(context: Context): RemoteViews {
        val state = CarRepository.state.value
        val s = state.status
        val views = RemoteViews(context.packageName, R.layout.widget_status)
        views.setTextViewText(R.id.widget_name, state.vehicle?.displayName ?: "Deepal")
        if (!state.loggedIn || s == null) {
            views.setTextViewText(R.id.widget_soc, "--")
            views.setTextViewText(R.id.widget_range, if (state.loggedIn) "Waiting for data" else "Open the app to log in")
            views.setTextViewText(R.id.widget_line, "")
            views.setTextViewText(R.id.widget_updated, "")
            views.setProgressBar(R.id.widget_bar, 100, 0, false)
        } else {
            views.setTextViewText(R.id.widget_soc, s.socPercent?.let { "$it%" } ?: "--")
            views.setTextViewText(R.id.widget_range, s.rangeKm?.let { "$it km" } ?: "")
            views.setProgressBar(R.id.widget_bar, 100, s.socPercent ?: 0, false)
            val lock = if (s.locked) "Locked" else "Unlocked"
            views.setTextViewText(R.id.widget_line, listOfNotNull(chargeLine(s), lock).joinToString(" · "))
            views.setTextViewText(R.id.widget_updated, s.lastUpdatedEpochSec?.let { "Car data " + relativeTime(it * 1000) } ?: "")
        }
        val intent = Intent(context, MainActivity::class.java)
        val pending = PendingIntent.getActivity(context, 1, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        views.setOnClickPendingIntent(R.id.widget_root, pending)
        return views
    }
}
