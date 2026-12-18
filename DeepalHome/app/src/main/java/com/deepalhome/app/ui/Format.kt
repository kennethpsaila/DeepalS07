package com.deepalhome.app.ui

import com.deepalhome.app.api.VehicleStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun chargeLine(s: VehicleStatus): String? = when {
    s.charging == true -> "Charging" + (s.remainingChargeMin?.takeIf { it > 0 }?.let { " · ${formatMinutes(it)} left" } ?: "")
    s.chargeComplete -> "Charge complete"
    s.chargerConnected -> "Plugged in"
    else -> null
}

fun formatMinutes(m: Int): String = if (m >= 60) "${m / 60} h ${m % 60} min" else "$m min"

fun relativeTime(epochMs: Long): String {
    val seconds = (System.currentTimeMillis() - epochMs) / 1000
    return when {
        seconds < 60 -> "just now"
        seconds < 3600 -> "${seconds / 60} min ago"
        seconds < 86_400 -> "${seconds / 3600} h ago"
        else -> DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.getDefault())
            .format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))
    }
}

fun oneDecimal(v: Double): String = String.format(Locale.getDefault(), "%.1f", v)

fun tempText(c: Double?): String = c?.let { oneDecimal(it) + "°" } ?: "–"

/** "2300" (the car's format) -> "23:00" for display. */
fun hhmm(t: String?): String? {
    val d = t?.filter(Char::isDigit) ?: return null
    return if (d.length == 4) d.substring(0, 2) + ":" + d.substring(2) else t
}

/** "23:00", "2300" or "7:30" -> "2300"/"0730" (the car's format), or null if not a valid time. */
fun toWireTime(text: String): String? {
    var d = text.trim().replace(":", "").replace(".", "")
    if (d.length == 3) d = "0$d"
    if (d.length != 4 || !d.all(Char::isDigit)) return null
    val h = d.substring(0, 2).toInt()
    val m = d.substring(2).toInt()
    return if (h <= 23 && m <= 59) d else null
}
