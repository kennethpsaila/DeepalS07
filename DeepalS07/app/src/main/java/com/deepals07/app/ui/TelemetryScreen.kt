package com.deepals07.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material.icons.filled.NotificationsActive
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.deepals07.app.api.DeepalClient
import com.deepals07.app.api.VehicleStatus
import com.deepals07.app.data.CarState
import com.deepals07.app.data.CommandPhase
import com.deepals07.app.ui.theme.Danger
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

// ---------------------------------------------------------------- find car

@Composable
fun FindCarCard(vm: AppViewModel, car: CarState, showLocation: Boolean = true) {
    val s = car.status ?: return
    val busy = car.command?.phase == CommandPhase.SENDING || car.command?.phase == CommandPhase.WAITING
    val context = LocalContext.current
    var confirm by remember { mutableStateOf<Triple<String, String, Int>?>(null) }

    SectionCard(if (showLocation) "Find car" else "Lights & horn", accent = com.deepals07.app.ui.theme.SunYellow, icon = Icons.Filled.LocationOn) {
        val loc = s.location
        if (!showLocation) {
            Text("Handy for spotting the car in a big car park.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (loc != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocationOn, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(String.format(Locale.US, "%.5f, %.5f", loc.latitude, loc.longitude), fontWeight = FontWeight.Medium)
                    loc.fixEpochSec?.let {
                        Text("Position from " + relativeTime(it * 1000), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Button(
                onClick = {
                    val geo = String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f(My Deepal)", loc.latitude, loc.longitude, loc.latitude, loc.longitude)
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(geo)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (e: ActivityNotFoundException) {
                        val web = String.format(Locale.US, "https://www.google.com/maps/search/?api=1&query=%.6f,%.6f", loc.latitude, loc.longitude)
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(web)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Icon(Icons.Filled.Map, null); Spacer(Modifier.width(8.dp)); Text("Open in Maps")
            }
        } else {
            Text(
                "Your car hasn't reported its location to the Changan cloud. European cars currently don't send it, " +
                    "so use the lights or horn below when you're nearby.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { vm.command("Flash lights") { c, id, _ -> c.flashOrHonk(id, 1) } }, enabled = !busy, modifier = Modifier.weight(1f).height(52.dp)) {
                Icon(Icons.Filled.FlashOn, null, Modifier.size(20.dp)); Spacer(Modifier.width(6.dp)); Text("Lights")
            }
            FilledTonalButton(onClick = { confirm = Triple("Sound the horn?", "Horn", 2) }, enabled = !busy, modifier = Modifier.weight(1f).height(52.dp)) {
                Icon(Icons.Filled.Campaign, null, Modifier.size(20.dp)); Spacer(Modifier.width(6.dp)); Text("Horn")
            }
            FilledTonalButton(onClick = { confirm = Triple("Flash the lights and sound the horn?", "Lights and horn", 3) }, enabled = !busy, modifier = Modifier.weight(1f).height(52.dp)) {
                Text("Both")
            }
        }
        // Alarm: lights and horn together for 30 seconds (tap again to stop).
        val alarmOn = car.alarmUntilMs != null
        Button(
            onClick = { if (alarmOn) vm.stopAlarm() else confirm = Triple("Sound the alarm?", "Alarm", 0) },
            enabled = alarmOn || !busy,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD70015)),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Icon(Icons.Filled.NotificationsActive, null); Spacer(Modifier.width(8.dp))
            Text(if (alarmOn) "Stop alarm" else "Alarm (30 seconds)")
        }
    }

    confirm?.let { (title, label, type) ->
        AlertDialog(
            containerColor = com.deepals07.app.ui.theme.DialogColor,
            onDismissRequest = { confirm = null },
            title = { Text(title) },
            text = { Text(if (type == 0) "The horn will sound and the lights will flash for about 30 seconds. You can stop it early." else "The horn will sound at the car's location.") },
            confirmButton = {
                Button(onClick = {
                    confirm = null
                    if (type == 0) vm.startAlarm() else vm.command(label) { c: DeepalClient, id: String, _: String? -> c.flashOrHonk(id, type) }
                }) { Text(label) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
}

// ---------------------------------------------------------------- telemetry

@Composable
fun TelemetryCard(car: CarState) {
    val s = car.status ?: return
    var showRaw by remember { mutableStateOf(false) }

    SectionCard("Telemetry", accent = com.deepals07.app.ui.theme.InsightIndigo, icon = Icons.Filled.Map) {
        Text(
            "Everything the car reports to the Changan cloud. \"–\" means the car didn't report that value.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Fold("Car", startOpen = true) {
            InfoRow("Last report from car", s.lastUpdatedEpochSec?.let { relativeTime(it * 1000) } ?: "–")
            InfoRow("Cloud connection", yn(s.connected, "Online", "Offline"))
            InfoRow("Power", s.powerStatus?.let { "${if (it == 0) "Off" else "On"} (code $it)" } ?: "–")
            InfoRow("Gear (raw code)", s.gear ?: "–")
            InfoRow("Parking brake (raw code)", num(s.parkingBrake))
            InfoRow("Vehicle status (raw code)", num(s.vehicleStatusCode))
            InfoRow("Speed", s.speedKmh?.let { "${oneDecimal(it)} km/h" } ?: "–")
            InfoRow("Odometer", s.odometerKm?.let { "${it.toLong()} km" } ?: "–")
        }

        Fold("Battery & charging", startOpen = false) {
            InfoRow("State of charge", s.socPercent?.let { "$it%" } ?: "–")
            InfoRow("Range", s.rangeKm?.let { "$it km" } ?: "–")
            InfoRow("Charging state", (chargeLine(s) ?: "Not plugged in") + (s.chargeStatusRaw?.let { " (code $it)" } ?: ""))
            InfoRow("Charger connected", yn(s.chargerConnected))
            InfoRow("AC charger connected", yn(s.acGunConnected))
            InfoRow("DC charger connected", yn(s.dcGunConnected))
            InfoRow("Charge current", amps(s.chargeCurrentA))
            InfoRow("AC charge current", amps(s.acChargeCurrentA))
            InfoRow("DC charge current", amps(s.dcChargeCurrentA))
            InfoRow("Pack voltage", s.batteryVoltageV?.let { "${oneDecimal(it)} V" } ?: "–")
            InfoRow("Pack current", s.batteryCurrentA?.let { "${oneDecimal(it)} A" } ?: "–")
            InfoRow("Time to target", s.remainingChargeMin?.let { formatMinutes(it) } ?: "–")
            InfoRow("Charge limit", s.chargeLimitPercent?.let { "$it%" } ?: "–")
            InfoRow("Charging schedule", if (s.chargeScheduleEnabled) "On" else "Off")
            InfoRow("Schedule times", s.chargeScheduleStart?.let { "${hhmm(it)} – ${hhmm(s.chargeScheduleEnd) ?: "full"}" } ?: "–")
            InfoRow("Schedule plan / time zone", listOfNotNull(s.chargePlanId?.let { "plan $it" }, s.chargePlanTimeZone).joinToString(" · ").ifEmpty { "–" })
        }

        if (listOf(s.fuelPercent, s.fuelRangeKm, s.fuelVolumeL, s.fuelTankL, s.fuelTempC).any { it != null }) {
            Fold("Fuel", startOpen = false) {
                InfoRow("Fuel level", s.fuelPercent?.let { "$it%" } ?: "–")
                InfoRow("Fuel range", s.fuelRangeKm?.let { "$it km" } ?: "–")
                InfoRow("Fuel in tank", s.fuelVolumeL?.let { "${oneDecimal(it)} L" + (s.fuelTankL?.let { t -> " of ${oneDecimal(t)} L" } ?: "") } ?: "–")
                InfoRow("Fuel temperature", s.fuelTempC?.let { "${oneDecimal(it)} °C" } ?: "–")
            }
        }

        Fold("Doors & locks", startOpen = false) {
            InfoRow("Car", if (s.locked) "Locked" else "Unlocked")
            InfoRow("Driver side lock", yn(s.driverLocked, "Locked", "Unlocked"))
            InfoRow("Passenger side lock", yn(s.passengerLocked, "Locked", "Unlocked"))
            listOf("Driver door", "Passenger door", "Rear left door", "Rear right door").forEachIndexed { i, name ->
                InfoRow(name, openClosed(s.doorsOpen[i]))
            }
            InfoRow("Boot", openClosed(s.trunkOpen))
            InfoRow("Bonnet", s.hoodOpen?.let { openClosed(it) } ?: "–")
        }

        Fold("Windows", startOpen = false) {
            listOf("Front left", "Front right", "Rear left", "Rear right").forEachIndexed { i, name ->
                val opening = s.windowOpenings[i]?.let { " ($it%)" } ?: ""
                InfoRow(name, openClosed(s.windowsOpen[i]) + opening)
            }
        }

        Fold("Climate", startOpen = false) {
            InfoRow("Air conditioning", yn(s.acOn, "On", "Off"))
            InfoRow("Set temperature", s.targetTempC?.let { "${oneDecimal(it)} °C" } ?: "–")
            InfoRow("Cabin temperature", s.insideTempC?.let { "${oneDecimal(it)} °C" } ?: "–")
            InfoRow("Outside temperature", s.outsideTempC?.let { "${oneDecimal(it)} °C" } ?: "–")
            InfoRow("Cabin humidity", s.humidityPercent?.let { "${it.toInt()}%" } ?: "–")
            InfoRow("Cabin PM2.5", s.pm25?.let { "${it.toInt()} µg/m³" } ?: "–")
            InfoRow("Air quality level", num(s.airQualityLevel))
            InfoRow("Fan level", num(s.fanLevel))
            InfoRow("Front defrost", yn(s.defrostOn, "On", "Off"))
            InfoRow("Steering wheel heating", yn(s.steeringHeaterOn, "On", "Off") + (s.steeringHeaterLevel?.let { " (level $it)" } ?: ""))
            listOf("Driver", "Passenger", "Rear left", "Rear right").forEachIndexed { i, name ->
                InfoRow("$name seat heat / ventilation", "${level(s.seatHeat[i])} / ${level(s.seatVent[i])}")
            }
        }

        Fold("Lights", startOpen = false) {
            InfoRow("Low beam", yn(s.lowBeam, "On", "Off"))
            InfoRow("High beam", yn(s.highBeam, "On", "Off"))
            InfoRow("Position lights", yn(s.positionLamp, "On", "Off"))
            InfoRow("Front fog lights", yn(s.frontFog, "On", "Off"))
            InfoRow("Rear fog light", yn(s.rearFog, "On", "Off"))
            InfoRow("Left indicator", yn(s.leftTurn, "On", "Off"))
            InfoRow("Right indicator", yn(s.rightTurn, "On", "Off"))
        }

        Fold("Tyres", startOpen = false) {
            listOf("Front left", "Front right", "Rear left", "Rear right").forEachIndexed { i, name ->
                val t = s.tyres[i]
                val text = listOfNotNull(
                    t.pressureBar?.let { String.format(Locale.getDefault(), "%.2f bar", it) },
                    t.temperatureC?.let { "${it.toInt()} °C" },
                    if (t.alarm) "ALARM" else null,
                ).joinToString(" · ").ifEmpty { "–" }
                InfoRow(name, text, if (t.alarm) Danger else androidx.compose.ui.graphics.Color.Unspecified)
            }
        }

        Fold("Warning lights", startOpen = false) {
            Text(if (s.warnings.isEmpty()) "None reported" else s.warnings.joinToString(", "), color = if (s.warnings.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else Danger)
        }

        Fold("Location", startOpen = false) {
            InfoRow(
                "Position",
                s.location?.let { String.format(Locale.US, "%.5f, %.5f", it.latitude, it.longitude) } ?: "Not reported",
            )
        }
        HorizontalDivider()
        val rawLines = remember(car.raw) { car.raw?.let { flatten(it) } ?: emptyList() }
        TextButton(onClick = { showRaw = !showRaw }, enabled = rawLines.isNotEmpty()) {
            Text(if (showRaw) "Hide raw values" else "Show all raw values (${rawLines.size})")
        }
        if (showRaw) {
            Text(
                "Exactly what the cloud sent, for troubleshooting. Some codes have no known meaning yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            rawLines.forEach { (path, value) ->
                Row(Modifier.fillMaxWidth()) {
                    Text(path, Modifier.weight(1f), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(value, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/** A group of readings that folds open and shut when its title is tapped. */
@Composable
private fun Fold(title: String, startOpen: Boolean = false, content: @Composable () -> Unit) {
    var open by androidx.compose.runtime.saveable.rememberSaveable(title) { mutableStateOf(startOpen) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = androidx.compose.ui.semantics.Role.Button) { open = !open }
            .semantics { stateDescription = if (open) "Expanded" else "Collapsed" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Icon(
            Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = if (open) 90f else 0f },
        )
    }
    androidx.compose.animation.AnimatedVisibility(open) { Column { content() } }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
}

@Composable
private fun Group(title: String) {
    Spacer(Modifier.height(4.dp))
    Text(title, style = MaterialTheme.typography.titleSmall, color = accentText(com.deepals07.app.ui.theme.InsightIndigo))
}

private fun yn(b: Boolean?, yes: String = "Yes", no: String = "No"): String = when (b) { true -> yes; false -> no; null -> "–" }
private fun openClosed(open: Boolean): String = if (open) "Open" else "Closed"
private fun num(v: Int?): String = v?.toString() ?: "–"
private fun amps(v: Double?): String = v?.let { "${oneDecimal(it)} A" } ?: "–"
private fun level(v: Int?): String = when (v) { null -> "–"; 0 -> "off"; else -> "$v" }

/** Every leaf value in the raw payload as ("section.field", "value"), in the order sent. */
private fun flatten(o: JSONObject): List<Pair<String, String>> {
    val out = mutableListOf<Pair<String, String>>()
    fun walk(prefix: String, v: Any?) {
        when (v) {
            is JSONObject -> {
                val keys = v.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    walk(if (prefix.isEmpty()) k else "$prefix.$k", v.opt(k))
                }
            }
            is JSONArray -> for (i in 0 until v.length()) walk("$prefix[$i]", v.opt(i))
            null, JSONObject.NULL -> out += prefix to "null"
            else -> out += prefix to v.toString()
        }
    }
    walk("", o)
    return out
}
