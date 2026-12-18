package com.deepals07.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.TireRepair
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepals07.app.api.TyreStatus
import com.deepals07.app.api.VehicleStatus
import com.deepals07.app.data.CarState
import com.deepals07.app.ui.theme.BatteryGreen
import com.deepals07.app.ui.theme.EnergyCyan
import com.deepals07.app.ui.theme.HeatRed
import com.deepals07.app.ui.theme.LocalDarkTheme
import com.deepals07.app.ui.theme.SystemGray

/** 1 bar = 14.5038 psi. */
fun barToPsi(bar: Double): Double = bar * 14.5038

/** Pressure of each tyre in psi (bar and temperature underneath), laid out like the wheels. */
@Composable
fun TyresCard(s: VehicleStatus) {
    SectionCard("Tyre pressure", accent = EnergyCyan, icon = Icons.Filled.TireRepair) {
        val names = listOf("Front left", "Front right", "Rear left", "Rear right")
        for (row in 0..1) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (col in 0..1) {
                    val i = row * 2 + col
                    TyreTile(names[i], s.tyres.getOrNull(i), Modifier.weight(1f))
                }
            }
        }
        Text(
            if (s.anyTyreAlarm) "The car reports a tyre warning. Check the tyre shown in red."
            else "All tyres as reported by the car. Readings update when the car sends new data, usually while driving.",
            style = MaterialTheme.typography.bodySmall,
            color = if (s.anyTyreAlarm) accentText(HeatRed) else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TyreTile(name: String, t: TyreStatus?, modifier: Modifier) {
    val dark = LocalDarkTheme.current
    val alarm = t?.alarm == true
    val psi = t?.pressureBar?.let { barToPsi(it) }
    val tint = when {
        alarm -> HeatRed
        psi == null -> SystemGray
        else -> BatteryGreen
    }
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(tint.copy(alpha = if (dark) 0.18f else 0.10f))
            .padding(vertical = 14.dp, horizontal = 10.dp)
            .semantics { contentDescription = "$name tyre ${psi?.let { "${Math.round(it)} psi" } ?: "no reading"}${if (alarm) ", warning" else ""}" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(psi?.let { Math.round(it).toString() } ?: "–", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = if (alarm) accentText(HeatRed) else MaterialTheme.colorScheme.onSurface)
            Text(" psi", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
        }
        val sub = listOfNotNull(t?.pressureBar?.let { oneDecimal(it) + " bar" }, t?.temperatureC?.let { "${it.toInt()}°C" }).joinToString(" · ")
        if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            when { alarm -> "Warning"; psi == null -> "No reading"; else -> "OK" },
            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
            color = accentText(tint), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Software versions: whatever version fields Changan's cloud sends for the car, plus this app's version. */
@Composable
fun SoftwareCard(car: CarState) {
    val context = LocalContext.current
    val appVersion = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
    val found = (car.vehicle?.softwareVersions.orEmpty() + com.deepals07.app.api.findSoftwareVersions(car.raw))
        .distinctBy { it.first.lowercase() }
    SectionCard("Software", accent = com.deepals07.app.ui.theme.InsightIndigo, icon = Icons.Filled.Memory) {
        if (found.isEmpty()) {
            InfoRow("Car software", "Not shared by Changan")
            Text(
                "Changan's cloud doesn't send the car's software version to apps. You can see it in the car: on the screen, open Settings, then System (or About).",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            found.forEach { (k, v) -> InfoRow(friendlyVersionName(k), v) }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        car.vehicle?.let { v ->
            InfoRow("Model", listOfNotNull(v.seriesName, v.modelName).joinToString(" "))
            if (v.vin.isNotBlank()) InfoRow("VIN", v.vin)
        }
        InfoRow("Deepal S07 app", appVersion ?: "–")
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.padding(start = 12.dp))
    }
}

/** Turns a cloud key like "tboxSoftwareVersion" into "T-box software version". */
private fun friendlyVersionName(key: String): String {
    val known = mapOf("tbox" to "T-box", "hu" to "Head unit", "dhu" to "Head unit", "ota" to "OTA", "fota" to "OTA", "sw" to "Software", "ver" to "version")
    val words = key.replace(Regex("([a-z])([A-Z])"), "$1 $2").replace('_', ' ').split(' ').filter { it.isNotBlank() }
    val text = words.joinToString(" ") { w -> known[w.lowercase()] ?: w.lowercase() }
    return text.replaceFirstChar { it.uppercase() }
}

/** About the car: warning lights and software (what used to sit on the Car page). */
@Composable
fun AboutCarPage(car: CarState, s: VehicleStatus) {
    PageSingle {
        SectionCard("Warning lights", accent = HeatRed, icon = Icons.Filled.Warning) {
            Text(
                if (s.warnings.isEmpty()) "No warning lights on." else s.warnings.joinToString(", "),
                color = if (s.warnings.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else accentText(HeatRed),
            )
        }
        SoftwareCard(car)
    }
}
