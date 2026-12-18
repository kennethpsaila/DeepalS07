package com.deepals07.app.ui

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.AirlineSeatReclineNormal
import androidx.compose.material.icons.filled.DepartureBoard
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepals07.app.api.VehicleStatus
import com.deepals07.app.data.CarState
import com.deepals07.app.ui.theme.Caution
import com.deepals07.app.ui.theme.EnergyCyan
import com.deepals07.app.ui.theme.HeatRed
import com.deepals07.app.ui.theme.InsightIndigo
import com.deepals07.app.ui.theme.WarmOrange

@Composable
fun ClimatePage(vm: AppViewModel, car: CarState, s: VehicleStatus, settings: com.deepals07.app.data.AppSettings) {
    // Phone: Cabin / Seats / Plan, one at a time.
    if (windowSize.compact) {
        var tab by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
        PageSingle {
            Segmented(listOf("Cabin", "Seats", "Plan"), tab, { tab = it })
            when (tab) {
                0 -> { ModesCard(vm, car, settings); CabinCard(s); ClimateControlCard(vm, car, s) }
                1 -> SeatsCard(vm, car, s)
                else -> DeparturePlanCard(vm, car)
            }
        }
        return
    }
    PageColumns(
        left = {
            ModesCard(vm, car, settings)
            CabinCard(s)
            ClimateControlCard(vm, car, s)
        },
        right = {
            SeatsCard(vm, car, s)
            DeparturePlanCard(vm, car)
        },
    )
}

@Composable
private fun CabinCard(s: VehicleStatus) {
    SectionCard("Cabin", accent = WarmOrange, icon = Icons.Filled.Thermostat) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TempBlock("Inside", s.insideTempC, Modifier.weight(1f))
            TempBlock("Outside", s.outsideTempC, Modifier.weight(1f))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            SpinningIcon(Icons.Filled.AcUnit, spinning = s.acOn == true, tint = if (s.acOn == true) EnergyCyan else MaterialTheme.colorScheme.outline, size = 36.dp)
            Spacer(Modifier.width(12.dp))
            Text(
                when (s.acOn) { true -> "Air conditioning on" + (s.targetTempC?.let { " · set to ${oneDecimal(it)}°" } ?: ""); false -> "Air conditioning off"; null -> "Air conditioning: –" },
                fontWeight = FontWeight.Medium,
            )
        }
        s.humidityPercent?.let { InfoRow("Cabin humidity", "${it.toInt()}%") }
        s.pm25?.let { InfoRow("Cabin PM2.5", "${it.toInt()} µg/m³") }
        s.defrostOn?.let { InfoRow("Front defrost", if (it) "On" else "Off") }
    }
}

/** A temperature whose colour slides from cool blue to warm orange. */
@Composable
private fun TempBlock(label: String, c: Double?, modifier: Modifier) {
    val f by animateFloatAsState((((c ?: 20.0) - 5.0) / 30.0).toFloat().coerceIn(0f, 1f), label = "temp")
    Column(modifier) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(tempText(c), fontSize = if (windowSize.narrow) 28.sp else 34.sp, fontWeight = FontWeight.Bold, color = accentText(lerp(EnergyCyan, WarmOrange, f)))
    }
}

@Composable
private fun ClimateControlCard(vm: AppViewModel, car: CarState, s: VehicleStatus) {
    val busy = car.busy
    SectionCard("Start or stop the climate", accent = EnergyCyan, icon = Icons.Filled.Air) {
        var temp by remember { mutableFloatStateOf((s.targetTempC ?: 22.0).toFloat().coerceIn(18f, 32f)) }
        var minutes by remember { mutableIntStateOf(20) }
        // Round dial: drag the knob to choose 18-32 °C.
        TemperatureDial(
            value = temp, onValue = { temp = it }, enabled = !busy,
            size = if (windowSize.narrow) 200.dp else 230.dp,
            modifier = Modifier.fillMaxWidth(),
        )
        val minuteChoices = listOf(10, 20, 30)
        Segmented(minuteChoices.map { "$it min" }, minuteChoices.indexOf(minutes), { minutes = minuteChoices[it] })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val t = temp.toDouble()
            val m = minutes
            Button(
                onClick = { vm.command("Start climate") { c, id, _ -> c.setClimate(id, true, t, m) } },
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = accentText(EnergyCyan)),
                modifier = Modifier.weight(1f).height(52.dp),
            ) { Icon(Icons.Filled.AcUnit, null); Spacer(Modifier.width(8.dp)); Text("Start") }
            OutlinedButton(
                onClick = { vm.command("Stop climate") { c, id, _ -> c.setClimate(id, false, t, m) } },
                enabled = !busy, modifier = Modifier.weight(1f).height(52.dp),
            ) { Icon(Icons.Filled.PowerSettingsNew, null); Spacer(Modifier.width(8.dp)); Text("Stop") }
        }
        HorizontalDivider()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Front defrost")
                Text("May not work: not yet confirmed on a car", style = MaterialTheme.typography.bodySmall, color = Caution)
            }
            Segmented(
                listOf("Off", "On"), when (s.defrostOn) { true -> 1; false -> 0; null -> null },
                { on -> vm.command(if (on == 1) "Front defrost on" else "Front defrost off") { c, id, _ -> c.setFrontDefrost(id, on == 1) } },
                modifier = Modifier.width(132.dp), enabled = !busy,
            )
        }
    }
}

@Composable
private fun SeatsCard(vm: AppViewModel, car: CarState, s: VehicleStatus) {
    val busy = car.busy
    var cooling by rememberSaveable { mutableStateOf(false) }
    SectionCard("Seats & steering wheel", accent = HeatRed, icon = CarSeatIcon) {
        Segmented(listOf("Heating", "Cooling"), if (cooling) 1 else 0, { cooling = it == 1 })
        Text(
            "Tap a seat to step through Off, 1, 2 and 3 bars.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val levels = if (cooling) s.seatVent else s.seatHeat
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(true to "Driver", false to "Passenger").forEach { (driver, name) ->
                SeatTile(
                    label = name, level = levels[if (driver) 0 else 1], cooling = cooling, enabled = !busy,
                    modifier = Modifier.weight(1f), mirror = !driver,
                ) { level ->
                    if (cooling) vm.command("$name seat cooling ${if (level == 0) "off" else level}") { c, id, _ -> c.setSeatVent(id, driver, level) }
                    else vm.command("$name seat heating ${if (level == 0) "off" else level}") { c, id, _ -> c.setSeatHeat(id, driver, level) }
                }
            }
        }
        // Tap the wheel picture to turn its heating on or off.
        SteeringWheelTile(s.steeringHeaterOn, enabled = !busy) { on ->
            vm.command(if (on) "Steering wheel heat on" else "Steering wheel heat off") { c, id, _ -> c.setSteeringWheelHeat(id, on) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeparturePlanCard(vm: AppViewModel, car: CarState) {
    SectionCard("Departure plan (experimental)", accent = InsightIndigo, icon = Icons.Filled.DepartureBoard) {
        Text(
            "Warm up or cool the car before you leave. Found in the official app but not yet confirmed on a real car, so it may be refused or do nothing.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        var depart by remember { mutableStateOf("07:30") }
        var days by remember { mutableStateOf(setOf(1, 2, 3, 4, 5)) }
        val departWire = toWireTime(depart)
        TimeField("Leave at", depart, { depart = it }, departWire != null, Modifier.fillMaxWidth())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEachIndexed { i, name ->
                val day = i + 1
                AccentChip(name, day in days, InsightIndigo) { days = if (day in days) days - day else days + day }
            }
        }
        val weeks = days.sorted().joinToString(",")
        OutlinedButton(
            onClick = { vm.command("Add departure plan ${hhmm(departWire)}") { c, id, _ -> c.addDeparturePlan(id, departWire!!, weeks) } },
            enabled = !car.busy && departWire != null && days.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Add departure plan") }
        Text(
            "The app can't read departure plans back from the car, so to change or remove one, use the official Deepal app.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
