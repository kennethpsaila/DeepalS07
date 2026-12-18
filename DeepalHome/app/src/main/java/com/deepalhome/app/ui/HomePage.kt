package com.deepalhome.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.TouchApp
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepalhome.app.api.VehicleStatus
import com.deepalhome.app.data.CarState
import com.deepalhome.app.notify.Alerts
import com.deepalhome.app.ui.theme.BatteryGreen
import com.deepalhome.app.ui.theme.CarViolet
import com.deepalhome.app.ui.theme.ChargeBlue
import com.deepalhome.app.ui.theme.EnergyCyan
import com.deepalhome.app.ui.theme.HeatRed
import com.deepalhome.app.ui.theme.SunYellow
import com.deepalhome.app.ui.theme.WarmOrange

@Composable
fun HomePage(vm: AppViewModel, car: CarState, s: VehicleStatus, settings: com.deepalhome.app.data.AppSettings) {
    var confirm by remember { mutableStateOf<PendingConfirm?>(null) }
    PageColumns(
        left = {
            vm.banner?.let { HomeBanner(it, car.vehicle?.displayName) }
            BatteryHero(s) { vm.page = Page.CHARGING }
            ModesCard(vm, car, settings)
            QuickActions(vm, car) { confirm = it }
        },
        right = {
            CarStatusCard(car, s) { vm.page = Page.CAR }
            ClimateSummary(s) { vm.page = Page.CLIMATE }
        },
    )
    ConfirmDialog(confirm, onDismiss = { confirm = null }) { p -> confirm = null; vm.command(p.label, p.action) }
}

/** The user's own photo across the top of Home, with the car's name over it. */
@Composable
private fun HomeBanner(photo: ImageBitmap, carName: String?) {
    val compact = windowSize.compact
    Box(Modifier.fillMaxWidth().height(if (compact) 160.dp else 200.dp).clip(RoundedCornerShape(24.dp))) {
        Image(photo, contentDescription = "Your car", contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color(0xB3000000)),
            ),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
            Text("Deepal S07", color = Color.White, fontSize = if (compact) 22.sp else 26.sp, fontWeight = FontWeight.Bold)
            carName?.takeIf { it.isNotBlank() && it != "Deepal S07" }?.let {
                Text(it, color = Color.White.copy(alpha = 0.9f), fontSize = 15.sp)
            }
        }
    }
}

/** The battery at a glance: a white card with the coloured ring, like Apple's battery widget. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BatteryHero(s: VehicleStatus, onOpen: () -> Unit) {
    val charging = s.charging == true
    val narrow = windowSize.narrow
    val compact = windowSize.compact
    androidx.compose.material3.Card(
        onClick = onOpen,
        shape = RoundedCornerShape(20.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(if (compact) 16.dp else 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedBatteryRing(
                    soc = s.socPercent, charging = charging, size = if (narrow) 118.dp else if (compact) 136.dp else 168.dp,
                    caption = chargeLine(s)?.substringBefore(" ·"),
                )
                Spacer(Modifier.width(if (compact) 14.dp else 22.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Range", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(s.rangeKm?.let { "$it km" } ?: "–", fontSize = if (narrow) 30.sp else if (compact) 34.sp else 42.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    chargeLine(s)?.let { Text(it, color = if (charging) com.deepalhome.app.ui.theme.Charging else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium) }
                    s.chargeLimitPercent?.let { Text("Charge limit $it%", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    s.odometerKm?.let { Text("Odometer ${it.toLong()} km", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            if (s.chargerConnected) ChargingFlow(active = charging, plugged = true)
        }
    }
}

@Composable
private fun QuickActions(vm: AppViewModel, car: CarState, onConfirm: (PendingConfirm) -> Unit) {
    val busy = car.busy
    SectionCard("Quick actions", accent = BatteryGreen, icon = Icons.Filled.TouchApp) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlButton("Lock", Icons.Filled.Lock, car.hasPin && !busy, Modifier.weight(1f), accent = BatteryGreen) {
                vm.command("Lock") { c, id, pin -> c.setDoors(id, unlock = false, pin = pin) }
            }
            ControlButton("Unlock", Icons.Filled.LockOpen, car.hasPin && !busy, Modifier.weight(1f), accent = WarmOrange) {
                onConfirm(PendingConfirm("Unlock the car?", "Anyone near the car will be able to open it.", "Unlock") { c, id, pin -> c.setDoors(id, unlock = true, pin = pin) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlButton("Start climate", Icons.Filled.AcUnit, !busy, Modifier.weight(1f), accent = EnergyCyan) {
                vm.command("Start climate") { c, id, _ -> c.setClimate(id, true, 22.0, 20) }
            }
            ControlButton("Stop climate", Icons.Filled.PowerSettingsNew, !busy, Modifier.weight(1f), accent = Color(0xFF64748B)) {
                vm.command("Stop climate") { c, id, _ -> c.setClimate(id, false, 22.0, 20) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlButton("Lights", Icons.Filled.FlashOn, !busy, Modifier.weight(1f), accent = SunYellow) {
                vm.command("Flash lights") { c, id, _ -> c.flashOrHonk(id, 1) }
            }
            ControlButton("Horn", Icons.Filled.Campaign, !busy, Modifier.weight(1f), accent = HeatRed) {
                onConfirm(PendingConfirm("Sound the horn?", "The horn will sound at the car's location.", "Horn") { c, id, _ -> c.flashOrHonk(id, 2) })
            }
        }
        if (!car.hasPin) {
            Text(
                "Add your remote-control PIN in Settings to lock and unlock.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text("Start climate uses 22 °C for 20 min. Choose your own on the Climate page.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CarStatusCard(car: CarState, s: VehicleStatus, onOpen: () -> Unit) {
    SectionCard("Your car", accent = CarViolet, icon = Icons.Filled.DirectionsCar) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LockBadge(s.locked, busy = car.busy && busyPartFor(car.command?.label) == CarPart.DOORS)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(if (s.locked) "Locked" else "Unlocked", fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                Text(if (s.poweredOn) "Car is on" else "Car is off", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            AnimatedCar(s, if (car.busy) busyPartFor(car.command?.label) else null, carWidth = 110.dp)
        }
        val openNow = s.anyDoorOpen || s.anyWindowOpen
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusPill(if (openNow) Alerts.describeOpen(s).removeSuffix(".") else "All closed", if (openNow) WarmOrange else BatteryGreen)
            if (s.anyTyreAlarm) StatusPill("Tyre warning", HeatRed, Icons.Filled.Warning)
            if (s.warnings.isNotEmpty()) StatusPill("${s.warnings.size} warning light(s)", HeatRed, Icons.Filled.Warning)
            if (s.charging == true) StatusPill("Charging", ChargeBlue, Icons.Filled.Bolt)
        }
        androidx.compose.material3.TextButton(onClick = onOpen) { Text("Doors, windows & boot controls") }
    }
}

@Composable
private fun ClimateSummary(s: VehicleStatus, onOpen: () -> Unit) {
    SectionCard("Climate", accent = WarmOrange, icon = Icons.Filled.Thermostat) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Inside", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(tempText(s.insideTempC), fontSize = if (windowSize.narrow) 24.sp else 30.sp, fontWeight = FontWeight.SemiBold)
            }
            Column(Modifier.weight(1f)) {
                Text("Outside", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(tempText(s.outsideTempC), fontSize = if (windowSize.narrow) 24.sp else 30.sp, fontWeight = FontWeight.SemiBold)
            }
            SpinningIcon(Icons.Filled.AcUnit, spinning = s.acOn == true, tint = if (s.acOn == true) EnergyCyan else MaterialTheme.colorScheme.outline, size = 40.dp)
        }
        Text(
            when (s.acOn) { true -> "Air conditioning on" + (s.targetTempC?.let { " · set to ${oneDecimal(it)}°" } ?: ""); false -> "Air conditioning off"; null -> "Air conditioning: –" },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        androidx.compose.material3.TextButton(onClick = onOpen) { Text("Climate controls") }
    }
}
