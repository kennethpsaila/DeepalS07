package com.deepalhome.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepalhome.app.data.AppSettings
import com.deepalhome.app.data.CarState
import com.deepalhome.app.data.Modes
import com.deepalhome.app.data.SceneProgress
import com.deepalhome.app.data.StepState
import com.deepalhome.app.ui.theme.Caution
import com.deepalhome.app.ui.theme.Danger
import com.deepalhome.app.ui.theme.Good
import com.deepalhome.app.ui.theme.WarmOrange

// Deep enough that white text on them is readable.
private val SummerColors = listOf(Color(0xFFD9480F), Color(0xFFC2255C))
private val WinterColors = listOf(Color(0xFF0062CC), Color(0xFF5856D6))

/** The two big Summer Mode / Winter Mode tiles. */
@Composable
fun ModesCard(vm: AppViewModel, car: CarState, settings: AppSettings) {
    val running = car.scene?.finished == false
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ModeTile("Summer Mode", "Cool it down", Icons.Filled.WbSunny, SummerColors, !running && !car.busy, Modifier.weight(1f)) { vm.requestMode(true) }
        ModeTile("Winter Mode", "Warm it up", Icons.Filled.AcUnit, WinterColors, !running && !car.busy, Modifier.weight(1f)) { vm.requestMode(false) }
    }
    ModeConfirm(vm, settings)
}

/**
 * The "Start Summer/Winter Mode?" question. Shown whenever something asks for a mode:
 * the tiles, the round buttons on Home, or the home-screen widget.
 */
@Composable
fun ModeConfirm(vm: AppViewModel, settings: AppSettings) {
    val summer = vm.modeRequest ?: return
    val steps = if (summer) Modes.summer(settings) else Modes.winter(settings)
    val opensCar = settings.modeUnlock || (summer && settings.modeWindows)
    AlertDialog(
        containerColor = com.deepalhome.app.ui.theme.DialogColor,
        onDismissRequest = { vm.modeRequest = null },
        title = { Text(if (summer) "Start Summer Mode?" else "Start Winter Mode?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("The app will send these to the car, one after the other:")
                steps.forEach { Text("•  " + it.label, style = MaterialTheme.typography.bodyMedium) }
                if (opensCar) {
                    Spacer(Modifier.size(4.dp))
                    Text(
                        if (summer && settings.modeWindows) "The car will stay unlocked with the windows down until you close and lock it. Only use this when you're about to get in."
                        else "The car will stay unlocked until you lock it. Only use this when you're about to get in.",
                        color = Caution, style = MaterialTheme.typography.bodySmall,
                    )
                }
                Text("Change what's included in Settings.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { Button(onClick = { vm.modeRequest = null; vm.runMode(summer) }) { Text("Start") } },
        dismissButton = { TextButton(onClick = { vm.modeRequest = null }) { Text("Cancel") } },
    )
}

@Composable
private fun ModeTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    colors: List<Color>,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(colors))
            .clickable(enabled = enabled, onClick = onClick)
            .heightIn(min = 112.dp)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(38.dp).background(Color.White.copy(alpha = 0.22f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.weight(1f, fill = false))
        Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Color.White.copy(alpha = 0.92f), style = MaterialTheme.typography.bodyMedium)
    }
}

/** The progress sheet while a mode runs, with a tick, cross or spinner for each step. */
@Composable
fun SceneDialog(scene: SceneProgress, onHide: () -> Unit, onClose: () -> Unit) {
    AlertDialog(
        containerColor = com.deepalhome.app.ui.theme.DialogColor,
        onDismissRequest = { if (scene.finished) onClose() else onHide() },
        icon = {
            val summer = scene.name.startsWith("Summer")
            val lock = scene.name == com.deepalhome.app.data.Modes.LOCK_ALL
            Box(
                Modifier.size(48.dp).background(
                    Brush.linearGradient(if (lock) listOf(Color(0xFF34C759), Color(0xFF1E8E3E)) else if (summer) SummerColors else WinterColors),
                    RoundedCornerShape(14.dp),
                ),
                contentAlignment = Alignment.Center,
            ) { Icon(if (lock) ControlIcons.Locked else if (summer) ControlIcons.Sun else ControlIcons.Snowflake, null, tint = Color.White) }
        },
        title = { Text(scene.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                scene.steps.forEach { st ->
                    Row(verticalAlignment = Alignment.Top) {
                        Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                            when (st.state) {
                                StepState.WAITING -> Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.outline, CircleShape))
                                StepState.RUNNING -> CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                StepState.DONE -> Icon(Icons.Filled.Check, "Done", tint = Good, modifier = Modifier.size(20.dp))
                                StepState.FAILED -> Icon(Icons.Filled.Close, "Didn't work", tint = Danger, modifier = Modifier.size(20.dp))
                                StepState.SKIPPED -> Icon(Icons.Filled.Remove, "Skipped", tint = Caution, modifier = Modifier.size(20.dp))
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(st.label, style = MaterialTheme.typography.bodyLarge)
                            st.message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
                Text(
                    when {
                        !scene.finished -> "Each step waits for the car to answer, so this can take a couple of minutes."
                        scene.failedCount == 0 -> "All done."
                        else -> "${scene.doneCount} of ${scene.steps.size} worked. Some features may not be available on your car."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            if (scene.finished) Button(onClick = onClose) { Text("Done") }
            else TextButton(onClick = onHide) { Text("Hide") }
        },
    )
}

/** Settings card: what Summer and Winter Mode include. */
@Composable
fun ModesSettingsCard(settings: AppSettings, update: (AppSettings) -> Unit) {
    SectionCard("Summer & Winter Mode", accent = WarmOrange, icon = Icons.Filled.Thermostat) {
        Text(
            "Summer Mode: air conditioning to max cold, seat cooling to max, windows down and doors unlocked. " +
                "Winter Mode: heating to max hot, front demister on, seat heating to max, steering wheel heating on and doors unlocked.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
        )
        SwitchRow("Unlock the doors", settings.modeUnlock) { update(settings.copy(modeUnlock = it)) }
        SwitchRow("Put the windows down (Summer)", settings.modeWindows) { update(settings.copy(modeWindows = it)) }
        SwitchRow("Include the passenger seat", settings.modePassengerSeat) { update(settings.copy(modePassengerSeat = it)) }
        Text("Run the climate for", style = MaterialTheme.typography.bodyMedium)
        val mins = listOf(10, 20, 30)
        Segmented(mins.map { "$it min" }, mins.indexOf(settings.modeMinutes).takeIf { it >= 0 }, { update(settings.copy(modeMinutes = mins[it])) })
        Text(
            "Unlocking and windows need your remote-control PIN. Seat cooling and the front demister may not be available on every car; " +
                "if the car refuses a step, the others still run.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
