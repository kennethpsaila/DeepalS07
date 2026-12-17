package com.deepalhome.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.deepalhome.app.data.AppSettings
import com.deepalhome.app.data.CarState
import com.deepalhome.app.ui.theme.Good

@Composable
fun SettingsScreen(vm: AppViewModel, car: CarState, settings: AppSettings) {
    BackHandler { vm.showSettings = false }
    var confirmLogout by remember { mutableStateOf(false) }
    fun update(s: AppSettings) = vm.updateSettings(s)

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.showSettings = false }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // -------------------------------------------------- PIN
                SectionCard("Remote-control PIN") {
                    Text(
                        "The same PIN you use for remote control in the official app (on the account you logged in with). " +
                            "Needed for lock, unlock, windows and boot. It is stored encrypted on this tablet.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    var pin by remember { mutableStateOf("") }
                    if (car.hasPin) Text("A PIN is saved.", color = Good)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = pin,
                            onValueChange = { pin = it.filter(Char::isDigit).take(8) },
                            label = { Text(if (car.hasPin) "New PIN" else "PIN") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = { vm.setPin(pin); pin = "" }, enabled = pin.length >= 4) { Text("Save") }
                        if (car.hasPin) {
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(onClick = { vm.setPin(null) }) { Text("Remove") }
                        }
                    }
                }

                // -------------------------------------------------- display
                SectionCard("Display") {
                    SwitchRow("Keep the screen on while the app is open", settings.keepScreenOn) { update(settings.copy(keepScreenOn = it)) }
                    SwitchRow("Dark theme", settings.darkMode) { update(settings.copy(darkMode = it)) }
                    Text("Refresh while open", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 5, 10).forEach { m ->
                            FilterChip(selected = settings.refreshMinutes == m, onClick = { update(settings.copy(refreshMinutes = m)) }, label = { Text("Every $m min") })
                        }
                    }
                    Text(
                        "This reads what the car last reported to the cloud. \"Ask car for fresh data\" wakes the car's connection; use that sparingly.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // -------------------------------------------------- alerts
                SectionCard("Alerts") {
                    Text(
                        "Checked about every 15 minutes in the background, and on every refresh while the app is open.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SwitchRow("Charging finished or stopped", settings.alertChargingDone) { update(settings.copy(alertChargingDone = it)) }
                    SwitchRow("Battery low (below ${settings.lowBatteryPercent}%)", settings.alertLowBattery) { update(settings.copy(alertLowBattery = it)) }
                    if (settings.alertLowBattery) {
                        Slider(
                            value = settings.lowBatteryPercent.toFloat(),
                            onValueChange = { update(settings.copy(lowBatteryPercent = (it / 5).toInt() * 5)) },
                            valueRange = 5f..50f, steps = 8,
                        )
                    }
                    SwitchRow("Car left unlocked", settings.alertUnlocked) { update(settings.copy(alertUnlocked = it)) }
                    SwitchRow("Door, boot or window left open", settings.alertOpenWhileParked) { update(settings.copy(alertOpenWhileParked = it)) }
                    SwitchRow("Tyre pressure warning", settings.alertTyres) { update(settings.copy(alertTyres = it)) }
                    SwitchRow("Warning lights", settings.alertWarnings) { update(settings.copy(alertWarnings = it)) }
                }

                // -------------------------------------------------- account
                SectionCard("Account") {
                    InfoRow("Account", car.accountLabel ?: "–")
                    InfoRow("Region", car.environment.label)
                    InfoRow("Country", car.country)
                    car.vehicle?.let { v ->
                        InfoRow("Car", v.displayName)
                        if (v.vin.length > 6) InfoRow("VIN", "•••" + v.vin.takeLast(6))
                    }
                    Button(
                        onClick = { confirmLogout = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    ) { Text("Log out") }
                }

                SectionCard("About") {
                    Text(
                        "Deepal Home is an unofficial app and is not made or supported by Changan or Deepal. " +
                            "It talks to the same online service as the official app, based on the open-source deepal_sdk " +
                            "(github.com/Sunek0/ha-deepal-alternative, MIT licence). Changan can change that service at any time.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Log out?") },
            text = { Text("This removes your login, PIN and car data from this tablet.") },
            confirmButton = { Button(onClick = { confirmLogout = false; vm.logout() }) { Text("Log out") } },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
