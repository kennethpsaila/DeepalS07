package com.deepals07.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepals07.app.api.VehicleStatus
import com.deepals07.app.data.CarState
import com.deepals07.app.ui.theme.BatteryGreen
import com.deepals07.app.ui.theme.ChargeBlue
import com.deepals07.app.ui.theme.Charging
import com.deepals07.app.ui.theme.EnergyCyan
import com.deepals07.app.ui.theme.InsightIndigo

@Composable
fun ChargingPage(vm: AppViewModel, car: CarState, s: VehicleStatus) {
    // Phone: one part at a time (Now / Limit / Schedule) so the page doesn't scroll much.
    if (windowSize.compact) {
        var tab by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
        PageSingle {
            Segmented(listOf("Now", "Limit", "Schedule"), tab, { tab = it })
            when (tab) {
                0 -> { BatteryCard(s, ownPhoto = vm.banner == null); ChargingDetails(s) }
                1 -> ChargeLimitCard(vm, car, s)
                else -> ScheduleCard(vm, car, s)
            }
        }
        return
    }
    PageColumns(
        left = {
            BatteryCard(s, ownPhoto = vm.banner == null)
            ChargingDetails(s)
        },
        right = {
            ChargeLimitCard(vm, car, s)
            ScheduleCard(vm, car, s)
        },
    )
}

@Composable
private fun BatteryCard(s: VehicleStatus, ownPhoto: Boolean) {
    val charging = s.charging == true
    SectionCard("Battery", accent = BatteryGreen, icon = Icons.Filled.BatteryChargingFull) {
        if (ownPhoto) {
            // Your car with a glowing battery pack, energy flowing in and a counting percentage.
            ChargingScene(s.socPercent, charging, s.chargerConnected, Modifier.fillMaxWidth())
        } else {
            // A picture of your own was chosen in Settings: use the drawn car, which has the battery built in.
            Text("${s.socPercent ?: "–"}%", fontSize = 34.sp, fontWeight = FontWeight.Bold)
            ChargingCar(s.socPercent, charging, s.chargerConnected, Modifier.fillMaxWidth())
        }
        // Three quick numbers under the picture.
        Row(Modifier.fillMaxWidth()) {
            ChargeStat("Range", s.rangeKm?.let { "$it km" } ?: "–", Modifier.weight(1f))
            ChargeStat(
                "To target",
                s.remainingChargeMin?.takeIf { charging && it > 0 }?.let { formatMinutes(it) } ?: if (s.chargeComplete) "Done" else "–",
                Modifier.weight(1f),
            )
            val v = s.batteryVoltageV
            val a = s.batteryCurrentA ?: s.dcChargeCurrentA ?: s.chargeCurrentA
            ChargeStat("Power", if (charging && v != null && a != null) oneDecimal(Math.abs(v * a) / 1000) + " kW" else "–", Modifier.weight(1f))
        }
        Text(
            when {
                charging -> "Energy is flowing into the battery."
                s.chargeComplete -> "Charge complete. The cable is still connected."
                s.chargerConnected -> "Plugged in, not charging right now."
                else -> "Not plugged in."
            },
            color = if (charging) Charging else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ChargeStat(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun ChargingDetails(s: VehicleStatus) {
    SectionCard("Charging details", accent = ChargeBlue, icon = Icons.Filled.Bolt) {
        InfoRow("Status", chargeLine(s) ?: "Not plugged in", if (s.charging == true) Charging else androidx.compose.ui.graphics.Color.Unspecified)
        val v = s.batteryVoltageV
        val a = s.batteryCurrentA ?: s.dcChargeCurrentA ?: s.chargeCurrentA
        if (s.charging == true && v != null && a != null) InfoRow("Power", oneDecimal(Math.abs(v * a) / 1000) + " kW")
        a?.takeIf { s.charging == true }?.let { InfoRow("Current", oneDecimal(Math.abs(it)) + " A") }
        v?.let { InfoRow("Pack voltage", "${it.toInt()} V") }
        val gun = when {
            s.dcGunConnected == true -> "DC fast charger"
            s.acGunConnected == true -> "AC charger"
            s.chargerConnected -> "Charger"
            else -> "Nothing"
        }
        InfoRow("Connected to", gun)
        s.chargeLimitPercent?.let { InfoRow("Charge limit", "$it%") }
    }
}

@Composable
private fun ChargeLimitCard(vm: AppViewModel, car: CarState, s: VehicleStatus) {
    SectionCard("Charge limit", accent = EnergyCyan, icon = Icons.Filled.Speed) {
        var limit by remember { mutableFloatStateOf(((s.chargeLimitPercent ?: 90) / 5 * 5).coerceIn(60, 100).toFloat()) }
        Text("${limit.toInt()}%", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = accentText(EnergyCyan))
        Slider(
            value = limit, onValueChange = { limit = it }, valueRange = 60f..100f, steps = 7,
            colors = SliderDefaults.colors(thumbColor = EnergyCyan, activeTrackColor = EnergyCyan),
        )
        val target = limit.toInt()
        Button(
            onClick = { vm.command("Set charge limit to $target%") { c, id, _ -> c.setChargeLimit(id, target) } },
            enabled = !car.busy && target != s.chargeLimitPercent,
            colors = ButtonDefaults.buttonColors(containerColor = accentText(EnergyCyan)),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Set limit to $target%") }
    }
}

@Composable
private fun ScheduleCard(vm: AppViewModel, car: CarState, s: VehicleStatus) {
    SectionCard("Charging schedule", accent = InsightIndigo, icon = Icons.Filled.Schedule) {
        Text(
            if (s.chargeScheduleEnabled && s.chargeScheduleStart != null)
                "On: ${hhmm(s.chargeScheduleStart)} – ${hhmm(s.chargeScheduleEnd) ?: "full"}"
            else "Off",
            fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
        )
        var start by remember { mutableStateOf(hhmm(s.chargeScheduleStart) ?: "23:00") }
        var end by remember { mutableStateOf(hhmm(s.chargeScheduleEnd) ?: "07:00") }
        val startWire = toWireTime(start)
        val endWire = toWireTime(end)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimeField("Start", start, { start = it }, startWire != null, Modifier.weight(1f))
            TimeField("End", end, { end = it }, endWire != null, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { vm.setChargeSchedule(startWire!!, endWire!!, true) },
                enabled = !car.busy && startWire != null && endWire != null,
                colors = ButtonDefaults.buttonColors(containerColor = accentText(InsightIndigo)),
                modifier = Modifier.weight(1f).height(52.dp),
            ) { Text("Save & turn on") }
            OutlinedButton(
                onClick = { vm.setChargeSchedule(startWire ?: "0000", endWire ?: "0000", false) },
                enabled = !car.busy && s.chargePlanId != null,
                modifier = Modifier.weight(1f).height(52.dp),
            ) { Text("Turn off") }
        }
    }
}
