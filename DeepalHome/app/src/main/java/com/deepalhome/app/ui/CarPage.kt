package com.deepalhome.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepalhome.app.api.VehicleStatus
import com.deepalhome.app.data.CarState
import com.deepalhome.app.notify.Alerts
import com.deepalhome.app.ui.theme.BatteryGreen
import com.deepalhome.app.ui.theme.Caution
import com.deepalhome.app.ui.theme.CarViolet
import com.deepalhome.app.ui.theme.Danger
import com.deepalhome.app.ui.theme.EnergyCyan
import com.deepalhome.app.ui.theme.HeatRed
import com.deepalhome.app.ui.theme.WarmOrange

@Composable
fun CarPage(vm: AppViewModel, car: CarState, s: VehicleStatus) {
    var confirm by remember { mutableStateOf<PendingConfirm?>(null) }
    PageColumns(
        left = {
            CarViewCard(car, s)
            TyresCard(s)
        },
        right = {
            AccessCard(vm, car) { confirm = it }
            if (s.warnings.isNotEmpty()) {
                SectionCard("Warning lights", accent = HeatRed, icon = Icons.Filled.Warning) {
                    Text(s.warnings.joinToString(", "), color = Danger)
                }
            }
            SoftwareCard(car)
        },
    )
    ConfirmDialog(confirm, onDismiss = { confirm = null }) { p -> confirm = null; vm.command(p.label, p.action) }
}

@Composable
private fun CarViewCard(car: CarState, s: VehicleStatus) {
    val busyPart = if (car.busy) busyPartFor(car.command?.label) else null
    SectionCard("Doors, windows & tyres", accent = CarViolet, icon = Icons.Filled.DirectionsCar) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LockBadge(s.locked, busy = busyPart == CarPart.DOORS, size = 52.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(if (s.locked) "Locked" else "Unlocked", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = if (s.locked) accentText(BatteryGreen) else Caution)
                Text(if (s.poweredOn) "Car is on" else "Car is off", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // The car drawing shrinks on phones so the tyre readings still fit either side of it.
        val carWidth = if (windowSize.narrow) 88.dp else if (windowSize.compact) 104.dp else 140.dp
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
            TyreColumn(s, 0, 2, Alignment.End, carWidth)
            AnimatedCar(s, busyPart, carWidth = carWidth)
            TyreColumn(s, 1, 3, Alignment.Start, carWidth)
        }
        val openNow = s.anyDoorOpen || s.anyWindowOpen
        StatusPill(if (openNow) Alerts.describeOpen(s).removeSuffix(".") else "Doors, boot and windows closed", if (openNow) WarmOrange else BatteryGreen)
        Text(
            "Doors swing open, windows slide down by how far they're open, and the boot and bonnet lift when the car reports them open. Whatever a command is working on pulses until the car answers.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TyreColumn(s: VehicleStatus, front: Int, rear: Int, align: Alignment.Horizontal, carWidth: androidx.compose.ui.unit.Dp) {
    // Same height as the car drawing, so the readings line up with the wheels.
    Column(
        Modifier.height(carWidth * 2.07f).padding(vertical = carWidth * 0.36f),
        horizontalAlignment = align,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        listOf(front, rear).forEach { i ->
            val t = s.tyres[i]
            Column(horizontalAlignment = align) {
                Text(t.pressureBar?.let { "${Math.round(barToPsi(it))} psi" } ?: "–", fontWeight = FontWeight.SemiBold, color = if (t.alarm) Danger else Color.Unspecified)
                t.temperatureC?.let { Text("${it.toInt()}°C", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

@Composable
private fun AccessCard(vm: AppViewModel, car: CarState, onConfirm: (PendingConfirm) -> Unit) {
    val pinOk = car.hasPin && !car.busy
    SectionCard("Locks, windows & boot", accent = CarViolet, icon = Icons.Filled.Security) {
        if (!car.hasPin) {
            Text("Add your remote-control PIN in Settings to use these.", color = Caution, style = MaterialTheme.typography.bodyMedium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlButton("Lock", Icons.Filled.Lock, pinOk, Modifier.weight(1f), accent = BatteryGreen) {
                vm.lockAll()
            }
            ControlButton("Unlock", Icons.Filled.LockOpen, pinOk, Modifier.weight(1f), accent = WarmOrange) {
                onConfirm(PendingConfirm("Unlock the car?", "Anyone near the car will be able to open it.", "Unlock") { c, id, pin -> c.setDoors(id, unlock = true, pin = pin) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlButton("Open windows", null, pinOk, Modifier.weight(1f), accent = EnergyCyan) {
                onConfirm(PendingConfirm("Open the windows?", "Make sure nobody's hands or pets are near the windows, and that it isn't going to rain.", "Open windows") { c, id, pin -> c.setWindows(id, true, pin) })
            }
            ControlButton("Close windows", null, pinOk, Modifier.weight(1f), accent = EnergyCyan) {
                vm.command("Close windows") { c, id, pin -> c.setWindows(id, false, pin) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlButton("Open boot", null, pinOk, Modifier.weight(1f), accent = CarViolet) {
                onConfirm(PendingConfirm("Open the boot?", "Make sure there is room behind the car.", "Open boot") { c, id, pin -> c.setTrunk(id, true, pin) })
            }
            ControlButton("Close boot", null, pinOk, Modifier.weight(1f), accent = CarViolet) {
                vm.command("Close boot") { c, id, pin -> c.setTrunk(id, false, pin) }
            }
        }
    }
}
