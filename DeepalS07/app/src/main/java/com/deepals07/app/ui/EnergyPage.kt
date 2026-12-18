package com.deepals07.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EvStation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepals07.app.data.AppSettings
import com.deepals07.app.data.CarState
import com.deepals07.app.data.EnergyAnalysis
import com.deepals07.app.data.EnergyAnalysis.Use
import com.deepals07.app.data.EnergyStore
import com.deepals07.app.ui.theme.LocalDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/** Colour pairs (top, bottom) for each use. */
private val UseColors = mapOf(
    Use.DRIVING to (Color(0xFF6FA8E8) to Color(0xFF2F6DB5)),
    Use.CLIMATE to (Color(0xFF6ED3F5) to Color(0xFF1E9CD0)),
    Use.HEATING to (Color(0xFFFFB547) to Color(0xFFFF6A1A)),
    Use.STANDBY to (Color(0xFFB8BEC8) to Color(0xFF7D8590)),
    Use.PHONE to (Color(0xFFD29BFF) to Color(0xFF9B4DE0)),
)
private fun Use.color() = UseColors.getValue(this).second
private fun Use.icon(): ImageVector = when (this) {
    Use.DRIVING -> Icons.Filled.DirectionsCar
    Use.CLIMATE -> ControlIcons.Climate
    Use.HEATING -> CarSeatIcon
    Use.STANDBY -> Icons.Filled.Bedtime
    Use.PHONE -> Icons.Filled.Smartphone
}
private fun Use.short(): String = when (this) {
    Use.DRIVING -> "Driving"
    Use.CLIMATE -> "Climate"
    Use.HEATING -> "Heating"
    Use.STANDBY -> "Standby"
    Use.PHONE -> "Phone"
}
private fun Use.hint(): String = when (this) {
    Use.DRIVING -> "Car switched on"
    Use.CLIMATE -> "A/C or heating, parked"
    Use.HEATING -> "Seats and wheel, parked"
    Use.STANDBY -> "Parked, nothing on"
    Use.PHONE -> "Charging your phone in the car"
}

/** Loads the report for the last [days] days (today included) from the saved readings. */
@Composable
fun rememberEnergyReport(days: Int, car: CarState, usableKwh: Double): EnergyAnalysis.Report? {
    val context = LocalContext.current
    val reportTime = car.status?.lastUpdatedEpochSec
    val r by produceState<EnergyAnalysis.Report?>(null, days, reportTime, usableKwh) {
        value = withContext(Dispatchers.IO) {
            val zone = ZoneId.systemDefault()
            val now = System.currentTimeMillis() / 1000
            val from = LocalDate.now().minusDays((days - 1).toLong()).atStartOfDay(zone).toEpochSecond()
            // one reading from before the period, so the first stretch counts too
            val samples = runCatching { EnergyStore.get(context).since(from - 6 * 3600) }.getOrDefault(emptyList())
            EnergyAnalysis.analyse(samples, from - 6 * 3600, now, zone, usableKwh).let { rep ->
                rep.copy(days = rep.days.filter { !it.date.atStartOfDay(zone).toEpochSecond().let { t -> t < from } })
            }
        }
    }
    return r
}

/** Energy page (under More, and from the bar at the bottom of Home). */
@Composable
fun EnergyPage(vm: AppViewModel, car: CarState, settings: AppSettings) {
    PageSingle { EnergyContent(vm, car, settings) }
}

@Composable
fun ColumnScope.EnergyContent(vm: AppViewModel, car: CarState, settings: AppSettings) {
    var period by rememberSaveable { mutableIntStateOf(0) }
    val days = if (period == 0) 7 else 30
    val kwhPerPct = EnergyAnalysis.usableKwh(settings.battery) / 100.0
    val r = rememberEnergyReport(days, car, EnergyAnalysis.usableKwh(settings.battery))

    Segmented(listOf("Last 7 days", "Last 30 days"), period, { period = it })
    if (r == null) {
        Text("Working it out…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val empty = r.firstSampleSec == null || (r.totalUsed == 0.0 && r.charged == 0.0)

    // trips in the period, for kWh per 100 km
    val zone = ZoneId.systemDefault()
    val fromSec = r.days.firstOrNull()?.date?.atStartOfDay(zone)?.toEpochSecond() ?: r.fromSec
    val km = vm.trips.filter { it.trip.startSec >= fromSec }.sumOf { it.trip.distanceKm }
    val driveKwh = r.used.getValue(Use.DRIVING) * kwhPerPct

    SummaryHero(r, days, kwhPerPct, empty)
    if (empty) {
        BatteryChoice(vm, settings)
        return
    }
    // ring and the four uses
    androidx.compose.material3.Card(
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Ring(r, Modifier.size(190.dp), kwhPerPct) }
            Use.entries.filter { it != Use.PHONE }.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { u -> UseTile(u, r, kwhPerPct, Modifier.weight(1f)) }
                }
            }
            PhoneTile(r, kwhPerPct, if (km >= 5) driveKwh / km else 0.17)
        }
    }
    // each day
    androidx.compose.material3.Card(
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Each day", style = MaterialTheme.typography.titleMedium)
            DayBars(r, kwhPerPct)
        }
    }
    // charging and efficiency
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatTile(Icons.Filled.EvStation, Color(0xFF22C55E), "Charged", "+${oneDecimal(r.charged * kwhPerPct)} kWh",
            "${r.chargeSessions} session${if (r.chargeSessions == 1) "" else "s"}", Modifier.weight(1f))
        StatTile(Icons.Filled.Speed, Color(0xFF5856D6), "Driving", if (km >= 5) "${oneDecimal(driveKwh / km * 100)}" else "–",
            if (km >= 5) "kWh/100 km · ${Math.round(km)} km" else "Not enough trips yet", Modifier.weight(1f))
    }
    BatteryChoice(vm, settings)
    Text(
        "Estimates: the car only reports its battery %, so each drop is put down to what was on at the time. " +
            "Climate and heating used while driving count as driving. Readings come about every 15 minutes, starting from when you installed this version.",
        fontSize = 12.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp),
    )
}

/** Gradient card at the top: total used, share of the battery, charged. */
@Composable
private fun SummaryHero(r: EnergyAnalysis.Report, days: Int, kwhPerPct: Double, empty: Boolean) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF2C5A8A), Color(0xFF4F86C6), Color(0xFF6E7FD8))))
    ) {
        // soft light shapes
        Canvas(Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.10f), size.height * 0.9f, Offset(size.width * 0.95f, -size.height * 0.1f))
            drawCircle(Color.White.copy(alpha = 0.06f), size.height * 0.6f, Offset(size.width * 0.75f, size.height * 1.1f))
        }
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Bolt, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Energy used · last $days days", color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            if (empty) {
                Text("Collecting…", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                Text(
                    "The app saves a reading every time it checks the car (about every 15 minutes). Come back in a day or two to see where your battery went.",
                    color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp),
                )
            } else {
                Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 6.dp)) {
                    Text(oneDecimal(r.totalUsed * kwhPerPct), color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold)
                    Text(" kWh", color = Color.White.copy(alpha = 0.85f), fontSize = 18.sp, modifier = Modifier.padding(bottom = 8.dp))
                }
                Text(
                    "${Math.round(r.totalUsed)}% of a full battery · about ${oneDecimal(r.totalUsed * kwhPerPct / days)} kWh a day",
                    color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp,
                )
                Spacer(Modifier.height(12.dp))
                UseStrip(r, Modifier.fillMaxWidth().height(10.dp))
            }
        }
    }
}

/** One thin bar split by use (also used on Home). */
@Composable
fun UseStrip(r: EnergyAnalysis.Report, modifier: Modifier) {
    val total = r.totalUsed
    Canvas(modifier.clip(RoundedCornerShape(50))) {
        drawRect(Color.White.copy(alpha = 0.25f))
        if (total <= 0) return@Canvas
        var x = 0f
        Use.entries.forEach { u ->
            val w = (r.used.getValue(u) / total * size.width).toFloat()
            if (w > 0) {
                val (a, b) = UseColors.getValue(u)
                drawRect(Brush.horizontalGradient(listOf(a, b), x, x + w), Offset(x, 0f), Size(w, size.height))
                x += w
            }
        }
    }
}

/** Ring chart that sweeps in, with rounded segments and a soft glow. */
@Composable
private fun Ring(r: EnergyAnalysis.Report, modifier: Modifier, kwhPerPct: Double) {
    val total = r.totalUsed
    val sweep = remember(r) { Animatable(0f) }
    LaunchedEffect(r) { sweep.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    Box(modifier.semantics { contentDescription = "${oneDecimal(total * kwhPerPct)} kilowatt hours used" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = size.minDimension * 0.12f
            val inset = stroke / 2 + 4.dp.toPx()
            val arc = Size(size.width - inset * 2, size.height - inset * 2)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
            if (total > 0) {
                var start = -90f
                val gap = 2f
                Use.entries.forEach { u ->
                    val full = (r.used.getValue(u) / total * 360f).toFloat()
                    val s = full * sweep.value
                    if (full > gap + 0.5f) {
                        val (a, b) = UseColors.getValue(u)
                        // glow
                        drawArc(b.copy(alpha = 0.16f), start + gap / 2, s - gap, false, Offset(inset, inset), arc, style = Stroke(stroke * 1.8f, cap = StrokeCap.Butt))
                        drawArc(Brush.sweepGradient(listOf(a, b, a), center), start + gap / 2, s - gap, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Butt))
                    }
                    start += full * sweep.value
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(oneDecimal(total * kwhPerPct), fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("kWh used", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Wide tile for phone charging: tiny next to driving, so it says what it's worth in range. */
@Composable
private fun PhoneTile(r: EnergyAnalysis.Report, kwhPerPct: Double, kwhPerKm: Double) {
    val dark = LocalDarkTheme.current
    val kwh = r.used.getValue(Use.PHONE) * kwhPerPct
    val (a, b) = UseColors.getValue(Use.PHONE)
    val metres = if (kwhPerKm > 0) kwh / kwhPerKm * 1000 else 0.0
    val share = if (r.totalUsed > 0) r.used.getValue(Use.PHONE) / r.totalUsed * 100 else 0.0
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(b.copy(alpha = if (dark) 0.16f else 0.09f)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).background(Brush.linearGradient(listOf(a, b)), CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Smartphone, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Phone charging", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(
                if (kwh <= 0.0) "None measured yet. Counted when your phone charges while the car is on."
                else "About ${if (metres >= 1000) oneDecimal(metres / 1000) + " km" else "${Math.round(metres / 10) * 10} m"} of range" + (if (share >= 0.1) " · ${oneDecimal(share)}%" else ""),
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (kwh > 0.0) Text(
            if (kwh < 1) "${Math.round(kwh * 1000)} Wh" else "${oneDecimal(kwh)} kWh",
            fontSize = 20.sp, fontWeight = FontWeight.Bold, color = accentText(b),
        )
    }
}

@Composable
private fun UseTile(u: Use, r: EnergyAnalysis.Report, kwhPerPct: Double, modifier: Modifier) {
    val dark = LocalDarkTheme.current
    val pct = r.used.getValue(u)
    val share = if (r.totalUsed > 0) pct / r.totalUsed else 0.0
    val (a, b) = UseColors.getValue(u)
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(b.copy(alpha = if (dark) 0.16f else 0.09f)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(32.dp).background(Brush.linearGradient(listOf(a, b)), CircleShape), contentAlignment = Alignment.Center) {
                Icon(u.icon(), null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.weight(1f))
            Text("${Math.round(share * 100)}%", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = accentText(b))
        }
        Text(u.short(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text("${oneDecimal(pct * kwhPerPct)} kWh", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(u.hint(), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(b.copy(alpha = 0.18f))) {
            Box(Modifier.fillMaxWidth(share.toFloat().coerceIn(0f, 1f)).height(5.dp).background(Brush.horizontalGradient(listOf(a, b))))
        }
    }
}

/** A rounded stacked bar for each day; the busiest day is labelled. */
@Composable
private fun DayBars(r: EnergyAnalysis.Report, kwhPerPct: Double) {
    val maxDay = (r.days.maxOfOrNull { it.total } ?: 0.0).coerceAtLeast(1.0)
    val n = r.days.size.coerceAtLeast(1)
    val track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)
    val grow = remember(r) { Animatable(0f) }
    LaunchedEffect(r) { grow.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }
    val busiest = r.days.maxByOrNull { it.total }
    if (busiest != null && busiest.total > 0) {
        Text(
            "Busiest: ${busiest.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${busiest.date.dayOfMonth}, ${oneDecimal(busiest.total * kwhPerPct)} kWh",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Canvas(Modifier.fillMaxWidth().height(130.dp).semantics { contentDescription = "Battery used each day" }) {
        val slot = size.width / n
        val barW = (slot * 0.6f).coerceAtMost(26.dp.toPx())
        val radius = CornerRadius(barW / 2.4f)
        r.days.forEachIndexed { i, d ->
            val x = i * slot + (slot - barW) / 2
            drawRoundRect(track, Offset(x, 0f), Size(barW, size.height), radius)
            val totalH = (d.total / maxDay * size.height * grow.value).toFloat()
            if (totalH > 0f) {
                // clip the stack into one rounded bar
                val path = androidx.compose.ui.graphics.Path().apply {
                    addRoundRect(androidx.compose.ui.geometry.RoundRect(x, size.height - totalH, x + barW, size.height, radius))
                }
                clipPath(path) {
                    var top = size.height
                    Use.entries.forEach { u ->
                        val h = (d.used.getValue(u) / maxDay * size.height * grow.value).toFloat()
                        if (h > 0f) {
                            top -= h
                            val (a, b) = UseColors.getValue(u)
                            drawRect(Brush.verticalGradient(listOf(a, b), top, top + h), Offset(x, top), Size(barW, h))
                        }
                    }
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth()) {
        r.days.forEachIndexed { i, d ->
            val label = if (n <= 7) d.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3)
            else if (i % 5 == 0 || i == n - 1) d.date.dayOfMonth.toString() else ""
            Text(label, Modifier.weight(1f), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
    // legend
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Use.entries.forEach { u ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(u.color(), CircleShape))
                Spacer(Modifier.width(4.dp))
                Text(u.short(), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun StatTile(icon: ImageVector, color: Color, label: String, value: String, sub: String, modifier: Modifier) {
    val dark = LocalDarkTheme.current
    Column(
        modifier.clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, Color.White.copy(alpha = if (dark) 0.06f else 0.7f), RoundedCornerShape(22.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.size(34.dp).background(color.copy(alpha = 0.15f), RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = accentText(color), modifier = Modifier.size(20.dp))
        }
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(sub, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

/** Which battery the car has, for turning % into kWh. */
@Composable
private fun BatteryChoice(vm: AppViewModel, settings: AppSettings) {
    val options = listOf("LFP" to "78 kWh LFP", "NCM" to "79.97 kWh NCM", "UNKNOWN" to "Not sure")
    Text("Your battery", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
    Segmented(options.map { it.second }, options.indexOfFirst { it.first == settings.battery }.takeIf { it >= 0 }, { vm.updateSettings(settings.copy(battery = options[it].first)) })
}

/** The wide bar at the bottom of Home: last 7 days at a glance; tap to open the Energy page. */
@Composable
fun EnergyHomeBar(vm: AppViewModel, car: CarState, settings: AppSettings, onOpen: () -> Unit) {
    val r = rememberEnergyReport(7, car, EnergyAnalysis.usableKwh(settings.battery))
    val kwhPerPct = EnergyAnalysis.usableKwh(settings.battery) / 100.0
    val has = r != null && r.firstSampleSec != null && r.totalUsed > 0
    Box(
        Modifier.fillMaxWidth().heightIn(min = 92.dp).clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF2C5A8A), Color(0xFF4F86C6), Color(0xFF6E7FD8))))
            .clickable(role = Role.Button, onClick = onOpen)
            .semantics { contentDescription = "Energy usage" },
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.10f), size.height * 1.1f, Offset(size.width * 0.98f, -size.height * 0.2f))
        }
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).background(Color.White.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Bolt, null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Energy usage", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (has) "Last 7 days: ${oneDecimal(r!!.totalUsed * kwhPerPct)} kWh · " +
                        "${Math.round(r.used.getValue(Use.DRIVING) / r.totalUsed * 100)}% driving"
                    else "See where your battery goes",
                    color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, maxLines = 1,
                )
                if (has) UseStrip(r!!, Modifier.fillMaxWidth().height(6.dp))
            }
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Filled.ChevronRight, null, tint = Color.White)
        }
    }
}
