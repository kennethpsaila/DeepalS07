package com.deepalhome.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepalhome.app.api.VehicleStatus
import com.deepalhome.app.data.CarState
import com.deepalhome.app.data.CommandPhase
import com.deepalhome.app.notify.Alerts
import com.deepalhome.app.ui.theme.Caution
import com.deepalhome.app.ui.theme.Charging
import com.deepalhome.app.ui.theme.Danger
import com.deepalhome.app.ui.theme.Good

@Composable
fun DashboardScreen(vm: AppViewModel, car: CarState) {
    val s = car.status
    Column(Modifier.fillMaxSize()) {
        TopBar(vm, car)
        car.error?.let { Banner(it, Danger, onClose = null) }
        car.command?.let { cmd ->
            val color = when (cmd.phase) {
                CommandPhase.DONE -> Good
                CommandPhase.FAILED -> Danger
                else -> MaterialTheme.colorScheme.primary
            }
            val text = when (cmd.phase) {
                CommandPhase.SENDING -> "${cmd.label}: sending…"
                CommandPhase.WAITING -> "${cmd.label}: waiting for the car…"
                else -> "${cmd.label}: ${cmd.message ?: ""}"
            }
            Banner(text, color, onClose = if (cmd.phase == CommandPhase.DONE || cmd.phase == CommandPhase.FAILED) vm::clearCommand else null)
        }
        if (s == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text("Getting your car's status…")
                }
            }
        } else {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val pad = Modifier.padding(horizontal = 8.dp)
            when {
                maxWidth >= 1000.dp -> Row(Modifier.fillMaxSize().padding(8.dp)) {
                    ScrollColumn(Modifier.weight(1f).then(pad)) { BatteryCard(s); ChargingCard(s); FindCarCard(vm, car) }
                    ScrollColumn(Modifier.weight(1f).then(pad)) { SecurityCard(s); ClimateCard(s); TelemetryCard(car) }
                    ScrollColumn(Modifier.weight(1.1f).then(pad)) { ControlsPanel(vm, car) }
                }
                maxWidth >= 640.dp -> Row(Modifier.fillMaxSize().padding(8.dp)) {
                    ScrollColumn(Modifier.weight(1f).then(pad)) { BatteryCard(s); ChargingCard(s); ClimateCard(s); TelemetryCard(car) }
                    ScrollColumn(Modifier.weight(1f).then(pad)) { SecurityCard(s); FindCarCard(vm, car); ControlsPanel(vm, car) }
                }
                else -> ScrollColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                    BatteryCard(s); ChargingCard(s); SecurityCard(s); FindCarCard(vm, car); ClimateCard(s); ControlsPanel(vm, car); TelemetryCard(car)
                }
            }
        }
        }
    }
}

@Composable
private fun ScrollColumn(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

@Composable
private fun TopBar(vm: AppViewModel, car: CarState) {
    val v = car.vehicle
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(v?.displayName ?: "Deepal", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            val carTime = car.status?.lastUpdatedEpochSec?.let { "Car reported " + relativeTime(it * 1000) }
            val checked = car.fetchedAtMs?.let { "checked " + relativeTime(it) }
            Text(
                listOfNotNull(v?.licensePlate, carTime, checked).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (car.refreshing) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
            if (car.askingCar) Text("Asking the car…", style = MaterialTheme.typography.bodyMedium)
        }
        TextButton(onClick = { vm.refresh(askCar = true) }, enabled = !car.refreshing) {
            Icon(Icons.Filled.Sync, null)
            Spacer(Modifier.width(6.dp))
            Text("Ask car for fresh data")
        }
        IconButton(onClick = { vm.refresh() }, enabled = !car.refreshing) { Icon(Icons.Filled.Refresh, "Refresh") }
        IconButton(onClick = { vm.showSettings = true }) { Icon(Icons.Filled.Settings, "Settings") }
    }
}

@Composable
private fun Banner(text: String, color: Color, onClose: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            .background(color.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
        if (onClose != null) IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) { Icon(Icons.Filled.Close, "Dismiss") }
    }
}

@Composable
fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

@Composable
fun InfoRow(label: String, value: String, valueColor: Color = Color.Unspecified) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Medium, color = valueColor, textAlign = TextAlign.End)
    }
}

// ---------------------------------------------------------------- battery

@Composable
private fun BatteryCard(s: VehicleStatus) {
    SectionCard("Battery") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val soc = s.socPercent
            val ringColor = when {
                s.charging == true -> Charging
                soc == null -> MaterialTheme.colorScheme.outline
                soc < 20 -> Danger
                soc < 35 -> Caution
                else -> Good
            }
            val track = MaterialTheme.colorScheme.surfaceVariant
            Box(Modifier.size(170.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize().padding(8.dp)) {
                    val stroke = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(track, startAngle = 135f, sweepAngle = 270f, useCenter = false, style = stroke)
                    drawArc(ringColor, startAngle = 135f, sweepAngle = 270f * ((soc ?: 0) / 100f), useCenter = false, style = stroke)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(soc?.let { "$it%" } ?: "–", fontSize = 40.sp, fontWeight = FontWeight.Bold)
                    chargeLine(s)?.let { Text(it.substringBefore(" ·"), color = ringColor, style = MaterialTheme.typography.bodySmall) }
                }
            }
            Spacer(Modifier.width(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Range", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(s.rangeKm?.let { "$it km" } ?: "–", fontSize = 34.sp, fontWeight = FontWeight.SemiBold)
                s.fuelPercent?.let { fuel ->
                    Text("Fuel $fuel%" + (s.fuelRangeKm?.let { " · $it km" } ?: ""), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                s.odometerKm?.let { Text("Odometer ${it.toLong()} km", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

@Composable
private fun ChargingCard(s: VehicleStatus) {
    SectionCard("Charging") {
        val state = chargeLine(s) ?: "Not plugged in"
        InfoRow("Status", state, if (s.charging == true) Charging else Color.Unspecified)
        if (s.charging == true) {
            s.remainingChargeMin?.takeIf { it > 0 }?.let { InfoRow("Time to target", formatMinutes(it)) }
            val v = s.batteryVoltageV
            val a = s.batteryCurrentA ?: s.dcChargeCurrentA ?: s.chargeCurrentA
            if (v != null && a != null) InfoRow("Power", oneDecimal(Math.abs(v * a) / 1000) + " kW")
            a?.let { InfoRow("Current", oneDecimal(Math.abs(it)) + " A") }
            v?.let { InfoRow("Pack voltage", "${it.toInt()} V") }
        }
        if (s.chargerConnected) {
            val gun = when {
                s.dcGunConnected == true -> "DC fast charger"
                s.acGunConnected == true -> "AC charger"
                else -> null
            }
            gun?.let { InfoRow("Connected to", it) }
        }
        s.chargeLimitPercent?.let { InfoRow("Charge limit", "$it%") }
        if (s.chargeScheduleStart != null) {
            InfoRow(
                "Schedule",
                if (s.chargeScheduleEnabled) "${hhmm(s.chargeScheduleStart)} – ${hhmm(s.chargeScheduleEnd) ?: "full"}" else "Off",
            )
        }
    }
}

// ---------------------------------------------------------------- security

@Composable
private fun SecurityCard(s: VehicleStatus) {
    SectionCard("Doors, windows & tyres") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val color = if (s.locked) Good else Caution
            Icon(if (s.locked) Icons.Filled.Lock else Icons.Filled.LockOpen, null, tint = color, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(10.dp))
            Text(if (s.locked) "Locked" else "Unlocked", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = color)
            Spacer(Modifier.weight(1f))
            Text(if (s.poweredOn) "Car is on" else "Car is off", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TyreColumn(s, front = 0, rear = 2, align = Alignment.End)
            CarDiagram(s, Modifier.weight(1f).padding(horizontal = 12.dp))
            TyreColumn(s, front = 1, rear = 3, align = Alignment.Start)
        }
        val openText = if (s.anyDoorOpen || s.anyWindowOpen) Alerts.describeOpen(s) else "Doors, boot and windows closed"
        Text(openText, color = if (s.anyDoorOpen || s.anyWindowOpen) Caution else MaterialTheme.colorScheme.onSurfaceVariant)
        if (s.warnings.isNotEmpty()) {
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Warning, null, tint = Danger)
                Spacer(Modifier.width(8.dp))
                Text("Warning lights: " + s.warnings.joinToString(", "), color = Danger)
            }
        }
    }
}

@Composable
private fun TyreColumn(s: VehicleStatus, front: Int, rear: Int, align: Alignment.Horizontal) {
    Column(
        Modifier.height(240.dp).padding(vertical = 36.dp),
        horizontalAlignment = align,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        listOf(front, rear).forEach { i ->
            val t = s.tyres[i]
            Column(horizontalAlignment = align) {
                Text(
                    t.pressureBar?.let { oneDecimal(it) + " bar" } ?: "–",
                    fontWeight = FontWeight.SemiBold,
                    color = if (t.alarm) Danger else Color.Unspecified,
                )
                t.temperatureC?.let { Text("${it.toInt()}°C", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

/** Simple top view of the car (front at the top): open doors, boot, bonnet and windows turn orange. */
@Composable
private fun CarDiagram(s: VehicleStatus, modifier: Modifier) {
    val body = MaterialTheme.colorScheme.surfaceVariant
    val line = MaterialTheme.colorScheme.outline
    val glass = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    Canvas(modifier.height(240.dp)) {
        val h = size.height
        val w = minOf(size.width, h * 0.5f)
        val ox = (size.width - w) / 2f
        fun o(x: Float, y: Float) = Offset(ox + x, y)
        val thin = 2.dp.toPx()
        val thick = 6.dp.toPx()
        val r = CornerRadius(w * 0.3f, w * 0.3f)
        drawRoundRect(body, topLeft = o(0f, 0f), size = Size(w, h), cornerRadius = r)
        drawRoundRect(line, topLeft = o(0f, 0f), size = Size(w, h), cornerRadius = r, style = Stroke(thin))
        // Bonnet line (front) and boot line (rear)
        drawLine(if (s.hoodOpen == true) Caution else line, o(w * 0.15f, h * 0.22f), o(w * 0.85f, h * 0.22f), strokeWidth = if (s.hoodOpen == true) thick else thin)
        drawLine(if (s.trunkOpen) Caution else line, o(w * 0.15f, h * 0.85f), o(w * 0.85f, h * 0.85f), strokeWidth = if (s.trunkOpen) thick else thin)
        if (s.trunkOpen) drawRect(Caution.copy(alpha = 0.3f), o(w * 0.1f, h * 0.85f), Size(w * 0.8f, h * 0.12f))
        // Windscreen and rear window
        drawRoundRect(glass, o(w * 0.15f, h * 0.25f), Size(w * 0.7f, h * 0.12f), CornerRadius(12f, 12f))
        drawRoundRect(glass, o(w * 0.18f, h * 0.72f), Size(w * 0.64f, h * 0.1f), CornerRadius(12f, 12f))
        // Doors in order: driver (front left), passenger (front right), rear left, rear right
        val doorW = 8.dp.toPx()
        val doorH = h * 0.15f
        for (i in 0 until 4) {
            val left = i % 2 == 0
            val top = if (i < 2) h * 0.39f else h * 0.555f
            val x = if (left) 0f else w - doorW
            drawRect(if (s.doorsOpen[i]) Caution else line, o(x, top), Size(doorW, doorH))
            val wx = if (left) doorW + 4.dp.toPx() else w - doorW - 10.dp.toPx()
            drawRect(if (s.windowsOpen[i]) Caution else glass, o(wx, top + 6.dp.toPx()), Size(6.dp.toPx(), doorH - 12.dp.toPx()))
        }
    }
}

// ---------------------------------------------------------------- climate

@Composable
private fun ClimateCard(s: VehicleStatus) {
    SectionCard("Climate") {
        Row {
            Column(Modifier.weight(1f)) {
                Text("Inside", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(tempText(s.insideTempC), fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
            }
            Column(Modifier.weight(1f)) {
                Text("Outside", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(tempText(s.outsideTempC), fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        InfoRow(
            "Air conditioning",
            when (s.acOn) { true -> "On" + (s.targetTempC?.let { " · set to ${oneDecimal(it)}°" } ?: ""); false -> "Off"; null -> "–" },
            if (s.acOn == true) Charging else Color.Unspecified,
        )
        s.humidityPercent?.let { InfoRow("Cabin humidity", "${it.toInt()}%") }
        s.pm25?.let { InfoRow("Cabin PM2.5", "${it.toInt()} µg/m³") }
        if (s.defrostOn == true) InfoRow("Defrost", "On")
        val heat = s.seatHeat.take(2)
        if (heat.any { it != null }) {
            InfoRow("Seat heating (driver / passenger)", heat.joinToString(" / ") { lvl -> if (lvl == null) "–" else if (lvl == 0) "off" else "$lvl" })
        }
        s.steeringHeaterOn?.let { InfoRow("Steering wheel heating", if (it) "On" else "Off") }
    }
}
