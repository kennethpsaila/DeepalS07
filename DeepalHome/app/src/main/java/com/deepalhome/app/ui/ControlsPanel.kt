package com.deepalhome.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepalhome.app.api.DeepalClient
import com.deepalhome.app.data.CarState
import com.deepalhome.app.data.CommandPhase
import com.deepalhome.app.ui.theme.Caution

private data class PendingConfirm(
    val title: String,
    val text: String,
    val label: String,
    val action: (DeepalClient, String, String?) -> String,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControlsPanel(vm: AppViewModel, car: CarState) {
    val s = car.status ?: return
    val busy = car.command?.phase == CommandPhase.SENDING || car.command?.phase == CommandPhase.WAITING
    var confirm by remember { mutableStateOf<PendingConfirm?>(null) }

    fun send(label: String, action: (DeepalClient, String, String?) -> String) = vm.command(label, action)

    SectionCard("Remote control") {
        // ----------------------------------------------------------- climate
        Text("Climate", style = MaterialTheme.typography.titleSmall)
        var temp by remember { mutableFloatStateOf((s.targetTempC ?: 22.0).toFloat().coerceIn(18f, 32f)) }
        var minutes by remember { mutableIntStateOf(20) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedIconButton(onClick = { temp = (temp - 0.5f).coerceAtLeast(18f) }) { Icon(Icons.Filled.Remove, "Cooler") }
            Text(
                oneDecimal(temp.toDouble()) + "°C",
                fontSize = 28.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.width(110.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            OutlinedIconButton(onClick = { temp = (temp + 0.5f).coerceAtMost(32f) }) { Icon(Icons.Filled.Add, "Warmer") }
        }
        // Run time on its own row so it never wraps on a narrow tablet column.
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(10, 20, 30).forEach { m ->
                FilterChip(selected = minutes == m, onClick = { minutes = m }, label = { Text("$m min", maxLines = 1) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val t = temp.toDouble()
            val m = minutes
            Button(onClick = { send("Start climate") { c, id, _ -> c.setClimate(id, true, t, m) } }, enabled = !busy, modifier = Modifier.weight(1f).height(52.dp)) {
                Icon(Icons.Filled.AcUnit, null); Spacer(Modifier.width(8.dp)); Text("Start")
            }
            OutlinedButton(onClick = { send("Stop climate") { c, id, _ -> c.setClimate(id, false, t, m) } }, enabled = !busy, modifier = Modifier.weight(1f).height(52.dp)) {
                Icon(Icons.Filled.PowerSettingsNew, null); Spacer(Modifier.width(8.dp)); Text("Stop")
            }
        }

        SeatLevels("Seat heating", s.seatHeat, busy) { driver, name, level ->
            send("$name seat heat ${if (level == 0) "off" else level}") { c, id, _ -> c.setSeatHeat(id, driver, level) }
        }
        SeatLevels("Seat ventilation", s.seatVent, busy) { driver, name, level ->
            send("$name seat ventilation ${if (level == 0) "off" else level}") { c, id, _ -> c.setSeatVent(id, driver, level) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Steering wheel heat", Modifier.weight(1f))
            FilterChip(selected = s.steeringHeaterOn == true, enabled = !busy, onClick = { send("Steering wheel heat on") { c, id, _ -> c.setSteeringWheelHeat(id, true) } }, label = { Text("On") })
            Spacer(Modifier.width(6.dp))
            FilterChip(selected = s.steeringHeaterOn == false, enabled = !busy, onClick = { send("Steering wheel heat off") { c, id, _ -> c.setSteeringWheelHeat(id, false) } }, label = { Text("Off") })
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Front defrost")
                Text("May not work: not yet confirmed on a car", style = MaterialTheme.typography.bodySmall, color = Caution)
            }
            FilterChip(selected = s.defrostOn == true, enabled = !busy, onClick = { send("Front defrost on") { c, id, _ -> c.setFrontDefrost(id, true) } }, label = { Text("On") })
            Spacer(Modifier.width(6.dp))
            FilterChip(selected = s.defrostOn == false, enabled = !busy, onClick = { send("Front defrost off") { c, id, _ -> c.setFrontDefrost(id, false) } }, label = { Text("Off") })
        }

        HorizontalDivider()

        // ----------------------------------------------------------- locks (PIN)
        Text("Locks, windows & boot", style = MaterialTheme.typography.titleSmall)
        if (!car.hasPin) {
            Text(
                "Add your remote-control PIN in Settings to use these.",
                color = Caution, style = MaterialTheme.typography.bodyMedium,
            )
        }
        val pinOk = car.hasPin && !busy
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlButton("Lock", Icons.Filled.Lock, pinOk, Modifier.weight(1f)) {
                send("Lock") { c, id, pin -> c.setDoors(id, unlock = false, pin = pin) }
            }
            ControlButton("Unlock", Icons.Filled.LockOpen, pinOk, Modifier.weight(1f)) {
                confirm = PendingConfirm("Unlock the car?", "Anyone near the car will be able to open it.", "Unlock") { c, id, pin -> c.setDoors(id, unlock = true, pin = pin) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlButton("Open windows", null, pinOk, Modifier.weight(1f)) {
                confirm = PendingConfirm("Open the windows?", "Make sure nobody's hands or pets are near the windows, and that it isn't going to rain.", "Open windows") { c, id, pin -> c.setWindows(id, true, pin) }
            }
            ControlButton("Close windows", null, pinOk, Modifier.weight(1f)) {
                send("Close windows") { c, id, pin -> c.setWindows(id, false, pin) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlButton("Open boot", null, pinOk, Modifier.weight(1f)) {
                confirm = PendingConfirm("Open the boot?", "Make sure there is room behind the car.", "Open boot") { c, id, pin -> c.setTrunk(id, true, pin) }
            }
            ControlButton("Close boot", null, pinOk, Modifier.weight(1f)) {
                send("Close boot") { c, id, pin -> c.setTrunk(id, false, pin) }
            }
        }

        HorizontalDivider()

        // ----------------------------------------------------------- charge limit
        Text("Charge limit", style = MaterialTheme.typography.titleSmall)
        var limit by remember { mutableFloatStateOf(((s.chargeLimitPercent ?: 90) / 5 * 5).coerceIn(60, 100).toFloat()) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Slider(value = limit, onValueChange = { limit = it }, valueRange = 60f..100f, steps = 7, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Text("${limit.toInt()}%", fontWeight = FontWeight.SemiBold, modifier = Modifier.width(52.dp))
            val target = limit.toInt()
            FilledTonalButton(onClick = { send("Set charge limit to $target%") { c, id, _ -> c.setChargeLimit(id, target) } }, enabled = !busy && target != s.chargeLimitPercent) {
                Text("Set")
            }
        }

        HorizontalDivider()

        // ----------------------------------------------------------- charging schedule
        Text("Charging schedule", style = MaterialTheme.typography.titleSmall)
        Text(
            if (s.chargeScheduleEnabled && s.chargeScheduleStart != null)
                "Now: on, ${hhmm(s.chargeScheduleStart)} – ${hhmm(s.chargeScheduleEnd) ?: "full"}"
            else "Now: off",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        var start by remember { mutableStateOf(hhmm(s.chargeScheduleStart) ?: "23:00") }
        var end by remember { mutableStateOf(hhmm(s.chargeScheduleEnd) ?: "07:00") }
        val startWire = toWireTime(start)
        val endWire = toWireTime(end)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TimeField("Start", start, { start = it }, startWire != null, Modifier.weight(1f))
            TimeField("End", end, { end = it }, endWire != null, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { vm.setChargeSchedule(startWire!!, endWire!!, true) },
                enabled = !busy && startWire != null && endWire != null,
                modifier = Modifier.weight(1f).height(52.dp),
            ) { Text("Save & turn on") }
            OutlinedButton(
                onClick = { vm.setChargeSchedule(startWire ?: "0000", endWire ?: "0000", false) },
                enabled = !busy && s.chargePlanId != null,
                modifier = Modifier.weight(1f).height(52.dp),
            ) { Text("Turn off") }
        }

        HorizontalDivider()

        // ----------------------------------------------------------- experimental
        Text("Experimental", style = MaterialTheme.typography.titleSmall, color = Caution)
        Text(
            "Departure plans were found in the official app but nobody has confirmed them on a real car yet. " +
                "They may be refused or do nothing.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("Departure plan (pre-heat or cool before you leave)", style = MaterialTheme.typography.bodyMedium)
        var depart by remember { mutableStateOf("07:30") }
        var days by remember { mutableStateOf(setOf(1, 2, 3, 4, 5)) }
        val departWire = toWireTime(depart)
        TimeField("Leave at", depart, { depart = it }, departWire != null, Modifier.fillMaxWidth())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEachIndexed { i, name ->
                val day = i + 1
                FilterChip(
                    selected = day in days,
                    onClick = { days = if (day in days) days - day else days + day },
                    label = { Text(name) },
                )
            }
        }
        val weeks = days.sorted().joinToString(",")
        OutlinedButton(
            onClick = { send("Add departure plan ${hhmm(departWire)}") { c, id, _ -> c.addDeparturePlan(id, departWire!!, weeks) } },
            enabled = !busy && departWire != null && days.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Add departure plan") }
        Text(
            "The app can't read departure plans back from the car, so to change or remove one, use the official Deepal app.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    confirm?.let { pending ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(pending.title) },
            text = { Text(pending.text) },
            confirmButton = {
                Button(onClick = { confirm = null; send(pending.label, pending.action) }) { Text(pending.label) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ControlButton(label: String, icon: ImageVector?, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, enabled = enabled, modifier = modifier.height(52.dp).fillMaxWidth()) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeatLevels(title: String, levels: List<Int?>, busy: Boolean, onPick: (Boolean, String, Int) -> Unit) {
    Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    listOf(true to "Driver", false to "Passenger").forEach { (driver, name) ->
        val current = levels[if (driver) 0 else 1]
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(name, Modifier.width(90.dp).align(Alignment.CenterVertically))
            (0..3).forEach { level ->
                FilterChip(
                    selected = current == level,
                    enabled = !busy,
                    onClick = { onPick(driver, name, level) },
                    label = { Text(if (level == 0) "Off" else "$level") },
                )
            }
        }
    }
}

@Composable
private fun TimeField(label: String, value: String, onChange: (String) -> Unit, valid: Boolean, modifier: Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { c -> c.isDigit() || c == ':' }.take(5)) },
        label = { Text(label) },
        placeholder = { Text("HH:MM") },
        isError = !valid,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}
