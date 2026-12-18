package com.deepalhome.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepalhome.app.data.AppSettings
import com.deepalhome.app.data.SavedTrip
import com.deepalhome.app.data.TripDetector
import com.deepalhome.app.ui.theme.BatteryGreen
import com.deepalhome.app.ui.theme.ChargeBlue
import com.deepalhome.app.ui.theme.InsightIndigo
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

val TripsAccent = InsightIndigo

/** Every recorded trip, newest first, grouped by day, with totals for the last 7 days. */
@Composable
fun TripsPage(vm: AppViewModel, settings: AppSettings) {
    val trips = vm.trips
    var confirmDeleteAll by remember { mutableStateOf(false) }
    PageColumns(
        left = {
            TripSummaryCard(trips, settings)
            if (trips.isNotEmpty()) {
                val context = LocalContext.current
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { shareCsv(context, trips) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Export")
                    }
                    FilledTonalButton(
                        onClick = { confirmDeleteAll = true }, modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.filledTonalButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Icon(Icons.Filled.Delete, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Delete all") }
                }
            }
        },
        right = {
            if (trips.isEmpty()) {
                SectionCard("No trips yet", accent = TripsAccent, icon = Icons.Filled.Timeline) {
                    Text(
                        if (settings.recordTrips) "Your next drive will appear here once the car reports it. Trips are worked out from the car's status, " +
                            "so they appear after the car is switched off."
                        else "Trip recording is off. Turn it on in Settings.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            trips.groupBy { dayOf(it.trip.startSec) }.forEach { (day, list) ->
                Text(
                    dayLabel(day).uppercase(Locale.getDefault()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp),
                )
                androidx.compose.material3.Card(
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                    colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    list.forEachIndexed { i, t ->
                        if (i > 0) HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        TripRow(t) { vm.deleteTrip(t.id) }
                    }
                }
            }
        },
    )
    if (confirmDeleteAll) {
        AlertDialog(
            containerColor = com.deepalhome.app.ui.theme.DialogColor,
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text("Delete all trips?") },
            text = { Text("This removes every recorded trip from this device. It can't be undone.") },
            confirmButton = {
                Button(onClick = { confirmDeleteAll = false; vm.deleteAllTrips() }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text("Delete all") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteAll = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun TripSummaryCard(trips: List<SavedTrip>, settings: AppSettings) {
    val weekAgo = System.currentTimeMillis() / 1000 - 7 * 86_400L
    val week = trips.filter { it.trip.startSec >= weekAgo }.map { it.trip }
    val km = week.sumOf { it.distanceKm }
    val used = week.mapNotNull { it.socUsed }.filter { it > 0 }.sum()
    val minutes = week.sumOf { it.durationSec } / 60
    SectionCard("Last 7 days", accent = TripsAccent, icon = Icons.Filled.Timeline) {
        Row(Modifier.fillMaxWidth()) {
            Stat("Distance", "${oneDecimal(km)} km", Modifier.weight(1f))
            Stat("Trips", "${week.size}", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth()) {
            Stat("Driving", formatMinutes(minutes.toInt()), Modifier.weight(1f))
            Stat("Battery used", "$used%", Modifier.weight(1f))
        }
        Text(
            "Trips are kept for ${settings.tripKeepDays} days (change in Settings). Times come from the car's status reports, " +
                "so they can be a few minutes out, especially while the app is closed.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 26.sp, fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TripRow(saved: SavedTrip, onDelete: () -> Unit) {
    val t = saved.trip
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${clock(t.startSec)} – ${clock(t.endSec)}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    listOfNotNull(
                        formatMinutes((t.durationSec / 60).toInt().coerceAtLeast(1)),
                        avgSpeed(t)?.let { "avg $it km/h" },
                        t.socUsed?.takeIf { it > 0 }?.let { "−$it% battery" },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text("${oneDecimal(t.distanceKm)} km", style = MaterialTheme.typography.titleMedium, color = accentText(ChargeBlue))
            Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.rotate(if (open) 90f else 0f))
        }
        AnimatedVisibility(open) {
            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                InfoRow("Odometer", "${t.startOdo.toLong()} → ${t.endOdo.toLong()} km")
                if (t.startSoc != null && t.endSoc != null) InfoRow("Battery", "${t.startSoc}% → ${t.endSoc}%")
                if (t.startRange != null && t.endRange != null) InfoRow("Range", "${t.startRange} → ${t.endRange} km")
                if (t.maxSpeed > 0) InfoRow("Top speed seen", "${t.maxSpeed.toInt()} km/h")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (t.startLat != null && t.startLng != null) {
                        FilledTonalButton(onClick = { openMap(context, t.startLat, t.startLng, "Trip start") }) {
                            Icon(Icons.Filled.Map, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Start on map")
                        }
                    }
                    if (t.endLat != null && t.endLng != null) {
                        FilledTonalButton(onClick = { openMap(context, t.endLat, t.endLng, "Trip end") }) {
                            Icon(Icons.Filled.Map, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("End on map")
                        }
                    }
                    TextButton(onClick = onDelete) { Text("Delete trip", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

/** Settings card: record trips on/off and how long to keep them. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripsSettingsCard(vm: AppViewModel, settings: AppSettings, update: (AppSettings) -> Unit) {
    SectionCard("Trips", accent = TripsAccent, icon = Icons.Filled.Timeline) {
        SwitchRow("Record trips", settings.recordTrips) { update(settings.copy(recordTrips = it)) }
        Text("Keep trips for", style = MaterialTheme.typography.bodyMedium)
        val choices = listOf(7, 30, 90, 365)
        Segmented(
            choices.map { if (it == 365) "1 year" else "$it days" },
            choices.indexOf(settings.tripKeepDays).takeIf { it >= 0 },
            { update(settings.copy(tripKeepDays = choices[it])); vm.purgeTrips(choices[it]) },
        )
        var custom by remember(settings.tripKeepDays) { mutableStateOf(settings.tripKeepDays.toString()) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = custom,
                onValueChange = { custom = it.filter(Char::isDigit).take(4) },
                label = { Text("Or a number of days") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            val days = custom.toIntOrNull()
            Button(
                onClick = { days?.let { update(settings.copy(tripKeepDays = it)); vm.purgeTrips(it) } },
                enabled = days != null && days in 1..3650 && days != settings.tripKeepDays,
            ) { Text("Set") }
        }
        Text(
            "Trips older than this are deleted automatically. They're stored on this device only and removed if you log out.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------- helpers

private val zone: ZoneId get() = ZoneId.systemDefault()
private fun dayOf(sec: Long): LocalDate = Instant.ofEpochSecond(sec).atZone(zone).toLocalDate()
private fun clock(sec: Long): String = DateTimeFormatter.ofPattern("HH:mm").format(Instant.ofEpochSecond(sec).atZone(zone))

private fun dayLabel(d: LocalDate): String {
    val today = LocalDate.now(zone)
    return when (d) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault()).format(d)
    }
}

private fun avgSpeed(t: TripDetector.Trip): Int? {
    val h = t.durationSec / 3600.0
    return if (h >= 1.0 / 60 && t.distanceKm > 0) (t.distanceKm / h).toInt().takeIf { it in 1..250 } else null
}

private fun openMap(context: Context, lat: Double, lng: Double, label: String) {
    val uri = Uri.parse(String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f(%s)", lat, lng, lat, lng, Uri.encode(label)))
    try { context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (ignored: Exception) { }
}

/** Shares all trips as a CSV table (opens in Excel or Google Sheets). */
private fun shareCsv(context: Context, trips: List<SavedTrip>) {
    val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    val sb = StringBuilder("start,end,distance_km,duration_min,start_soc,end_soc,start_odo_km,end_odo_km,start_lat,start_lng,end_lat,end_lng\n")
    trips.sortedBy { it.trip.startSec }.forEach { s ->
        val t = s.trip
        sb.append(fmt.format(Instant.ofEpochSecond(t.startSec).atZone(zone))).append(',')
            .append(fmt.format(Instant.ofEpochSecond(t.endSec).atZone(zone))).append(',')
            .append(String.format(Locale.US, "%.1f", t.distanceKm)).append(',')
            .append(t.durationSec / 60).append(',')
            .append(t.startSoc ?: "").append(',').append(t.endSoc ?: "").append(',')
            .append(String.format(Locale.US, "%.1f", t.startOdo)).append(',').append(String.format(Locale.US, "%.1f", t.endOdo)).append(',')
            .append(t.startLat ?: "").append(',').append(t.startLng ?: "").append(',')
            .append(t.endLat ?: "").append(',').append(t.endLng ?: "").append('\n')
    }
    val send = Intent(Intent.ACTION_SEND).setType("text/csv")
        .putExtra(Intent.EXTRA_SUBJECT, "Deepal S07 trips")
        .putExtra(Intent.EXTRA_TEXT, sb.toString())
    try { context.startActivity(Intent.createChooser(send, "Export trips").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (ignored: Exception) { }
}
