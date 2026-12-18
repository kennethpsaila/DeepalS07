package com.deepals07.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Timeline
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tablet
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
import com.deepals07.app.data.AppSettings
import com.deepals07.app.data.CarState
import com.deepals07.app.ui.theme.Good

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: AppViewModel, car: CarState, settings: AppSettings) {
    var confirmLogout by remember { mutableStateOf(false) }
    // null = the short menu; otherwise the section being shown on its own.
    var section by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    androidx.activity.compose.BackHandler(enabled = section != null) { section = null }
    fun update(s: AppSettings) = vm.updateSettings(s)

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(if (windowSize.compact) 12.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (section == null) {
                    SettingsMenu(car, settings) { section = it }
                } else {
                    TextButton(onClick = { section = null }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null); Spacer(Modifier.width(6.dp)); Text("All settings")
                    }
                }

                if (section == "pin") {
                    SectionCard("Remote-control PIN", accent = com.deepals07.app.ui.theme.CarViolet, icon = Icons.Filled.Lock) {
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
                }

                if (section == "lock") {
                    AppLockCard(vm)
                }

                if (section == "modes") {
                    ModesSettingsCard(settings) { update(it) }
                }

                if (section == "trips") {
                    TripsSettingsCard(vm, settings) { update(it) }
                }

                if (section == "display") {
                    SectionCard("Display", accent = com.deepals07.app.ui.theme.ChargeBlue, icon = Icons.Filled.Tablet) {
                        SwitchRow("Keep the screen on while the app is open", settings.keepScreenOn) { update(settings.copy(keepScreenOn = it)) }
                        SwitchRow("Dark theme", settings.darkMode) { update(settings.copy(darkMode = it)) }
                        SwitchRow("Opening animation", settings.openingAnimation) { update(settings.copy(openingAnimation = it)) }
                        Text("Refresh while open", style = MaterialTheme.typography.bodyMedium)
                        val refreshChoices = listOf(1, 2, 5, 10)
                        Segmented(
                            refreshChoices.map { "$it min" },
                            refreshChoices.indexOf(settings.refreshMinutes).takeIf { it >= 0 },
                            { update(settings.copy(refreshMinutes = refreshChoices[it])) },
                        )
                        Text(
                            "This reads what the car last reported to the cloud. \"Ask car for fresh data\" wakes the car's connection; use that sparingly.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (section == "picture") {
                    SectionCard("Car picture", accent = com.deepals07.app.ui.theme.EnergyCyan, icon = Icons.Filled.PhotoLibrary) {
                        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                            if (uri != null) vm.setBanner(uri)
                        }
                        Text(
                            "Home shows the photo of your car that's built into the app. To use a different picture, choose one here: " +
                                "a photo you took, or a picture of the car on a plain background. It's copied into the app and stays on this device only.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        vm.banner?.let { photo ->
                            Image(
                                photo, contentDescription = "Current banner", contentScale = if (settings.carPictureWhole) ContentScale.Fit else ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(16.dp)),
                            )
                        }
                        if (vm.banner != null) {
                            Segmented(
                                listOf("Show whole car", "Fill the space"), if (settings.carPictureWhole) 0 else 1,
                                { update(settings.copy(carPictureWhole = it == 0)) },
                            )
                        }
                        vm.bannerError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { com.deepals07.app.data.AppLock.skipNextRelock = true; picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                enabled = !vm.bannerBusy,
                            ) { Text(if (vm.bannerBusy) "Saving…" else if (vm.banner == null) "Choose a picture" else "Change picture") }
                            if (vm.banner != null) OutlinedButton(onClick = { vm.removeBanner() }) { Text("Use the built-in photo") }
                        }
                    }
                }

                if (section == "alerts") {
                    SectionCard("Alerts", accent = com.deepals07.app.ui.theme.WarmOrange, icon = Icons.Filled.Notifications) {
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
                }

                if (section == "account") {
                    SectionCard("Account", accent = com.deepals07.app.ui.theme.BatteryGreen, icon = Icons.Filled.Person) {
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

                    SectionCard("About", accent = com.deepals07.app.ui.theme.InsightIndigo, icon = Icons.Filled.Info) {
                        Text(
                            "This Deepal S07 app is unofficial and is not made or supported by Changan or Deepal. " +
                                "It talks to the same online service as the official app, based on the open-source deepal_sdk " +
                                "(github.com/Sunek0/ha-deepal-alternative, MIT licence). Changan can change that service at any time.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.height(LocalBottomInset.current))
            }
        }
    }

    if (confirmLogout) {
        AlertDialog(
            containerColor = com.deepals07.app.ui.theme.DialogColor,
            onDismissRequest = { confirmLogout = false },
            title = { Text("Log out?") },
            text = { Text("This removes your login, PIN and car data from this tablet.") },
            confirmButton = { Button(onClick = { confirmLogout = false; vm.logout() }) { Text("Log out") } },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Cancel") } },
        )
    }
}

/** The short Settings menu: one row per section, grouped like the iPhone's Settings app. */
@Composable
private fun SettingsMenu(car: CarState, settings: AppSettings, open: (String) -> Unit) {
    data class Item(val key: String, val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val color: androidx.compose.ui.graphics.Color, val value: String)
    val alertsOn = listOf(settings.alertChargingDone, settings.alertLowBattery, settings.alertUnlocked, settings.alertOpenWhileParked, settings.alertTyres, settings.alertWarnings).count { it }
    val groups = listOf(
        "Car" to listOf(
            Item("pin", "Remote-control PIN", Icons.Filled.Lock, com.deepals07.app.ui.theme.CarViolet, if (car.hasPin) "Saved" else "Not set"),
            Item("picture", "Car picture", Icons.Filled.PhotoLibrary, com.deepals07.app.ui.theme.EnergyCyan, ""),
        ),
        "Security" to listOf(
            Item("lock", "App lock", Icons.Filled.Fingerprint, com.deepals07.app.ui.theme.HeatRed, ""),
            Item("alerts", "Alerts", Icons.Filled.Notifications, com.deepals07.app.ui.theme.WarmOrange, "$alertsOn on"),
        ),
        "Features" to listOf(
            Item("modes", "Summer & Winter Mode", Icons.Filled.Thermostat, com.deepals07.app.ui.theme.WarmOrange, ""),
            Item("trips", "Trips", Icons.Filled.Timeline, com.deepals07.app.ui.theme.InsightIndigo, if (settings.recordTrips) "${settings.tripKeepDays} days" else "Off"),
        ),
        "App" to listOf(
            Item("display", "Display", Icons.Filled.Tablet, com.deepals07.app.ui.theme.ChargeBlue, if (settings.darkMode) "Dark" else "Light"),
            Item("account", "Account", Icons.Filled.Person, com.deepals07.app.ui.theme.BatteryGreen, car.accountLabel ?: ""),
        ),
    )
    groups.forEach { (title, items) ->
        Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp))
        androidx.compose.material3.Card(
            colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = RoundedCornerShape(16.dp),
        ) {
            items.forEachIndexed { i, it ->
                if (i > 0) androidx.compose.material3.HorizontalDivider(Modifier.padding(start = 60.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Row(
                    Modifier.fillMaxWidth().clickable { open(it.key) }.heightIn(min = 52.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(it.icon, it.color, size = 30.dp)
                    Spacer(Modifier.width(14.dp))
                    Text(it.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    if (it.value.isNotEmpty()) Text(it.value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, modifier = Modifier.padding(end = 6.dp).widthIn(max = 150.dp))
                    Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }
}
