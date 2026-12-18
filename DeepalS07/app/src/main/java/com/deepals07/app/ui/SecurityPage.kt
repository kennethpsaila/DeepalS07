package com.deepals07.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepals07.app.R
import com.deepals07.app.api.VehicleStatus
import com.deepals07.app.data.CarState
import com.deepals07.app.ui.theme.LocalDarkTheme

private val OkFill = Color(0xFF9BE8AE)
private val OkInk = Color(0xFF1E7B3A)
private val BadFill = Color(0xFFFF3B30)
private val BadInk = Color(0xFFD70015)
/** The top-down picture is 500 × 900. */
private const val TOP_ASPECT = 900f / 500f

private enum class SecurityTab(val title: String) { DOORS("Doors"), WINDOWS("Windows"), TYRES("Tyres"), LIST("List") }

/**
 * Security: the car seen from above with a green (closed) or red (open) badge on every door,
 * the bonnet, the boot and the central locking; tabs switch to the windows and the tyres.
 * Tapping a badge that has a remote command (locks, boot, windows) offers that command.
 */
@Composable
fun SecurityPage(vm: AppViewModel, car: CarState, s: VehicleStatus) {
    var tab by rememberSaveable { mutableStateOf(SecurityTab.DOORS) }
    var confirm by remember { mutableStateOf<PendingConfirm?>(null) }
    val canControl = car.hasPin && !car.busy
    // Phone: the open/closed list is a fourth tab. Tablet: it sits beside the car instead.
    val compact = windowSize.compact
    val tabs = if (compact) SecurityTab.entries else SecurityTab.entries - SecurityTab.LIST
    val current = if (!compact && tab == SecurityTab.LIST) SecurityTab.DOORS else tab
    PageColumns(
        left = {
            SecuritySummary(s, current)
            // Equal-width tabs, so all four names fit on one line on a phone.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tabs.forEach { t -> TabPill(t.title, t == current, Modifier.weight(1f)) { tab = t } }
            }
            if (current == SecurityTab.LIST) {
                OpenClosedList(s)
            } else {
                TopView(s, current, canControl, vm) { confirm = it }
                if (current != SecurityTab.TYRES) SecurityControls(vm, s, canControl) { confirm = it }
            }
            if (!car.hasPin) {
                Text(
                    "Add your remote-control PIN in Settings to lock, unlock, or open and close the boot and windows from here.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                )
            }
        },
        right = { if (!compact) OpenClosedList(s) },
    )
    ConfirmDialog(confirm, onDismiss = { confirm = null }) { p -> confirm = null; vm.command(p.label, p.action) }
}

/** One line under the title: all closed, or what's open. */
@Composable
private fun SecuritySummary(s: VehicleStatus, tab: SecurityTab) {
    val (ok, text) = when (tab) {
        SecurityTab.DOORS, SecurityTab.LIST -> {
            val open = openItems(s)
            (open.isEmpty() && s.locked) to when {
                open.isEmpty() && s.locked -> "All closed and locked"
                open.isEmpty() -> "All closed, but not locked"
                else -> "${open.size} open: ${open.joinToString(", ")}" + if (!s.locked) " · unlocked" else ""
            }
        }
        SecurityTab.WINDOWS -> {
            val open = WindowNames.indices.filter { s.windowsOpen.getOrElse(it) { false } }
            open.isEmpty() to if (open.isEmpty()) "All windows closed" else "${open.size} open: " + open.joinToString(", ") { i -> WindowNames[i].lowercase() + (s.windowOpenings.getOrNull(i)?.let { " $it%" } ?: "") }
        }
        SecurityTab.TYRES -> !s.anyTyreAlarm to if (s.anyTyreAlarm) "Tyre warning: check the tyre in red" else if (s.tyres.all { it.pressureBar == null }) "No tyre readings yet" else "All tyres OK"
    }
    Text(
        text, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
        color = if (ok) accentText(OkInk) else accentText(BadInk), modifier = Modifier.fillMaxWidth(),
    )
}

private val DoorNames = listOf("Front left", "Front right", "Rear left", "Rear right")
private val WindowNames = listOf("Front left", "Front right", "Rear left", "Rear right")

private fun openItems(s: VehicleStatus): List<String> = buildList {
    DoorNames.forEachIndexed { i, n -> if (s.doorsOpen.getOrElse(i) { false }) add(n.lowercase() + " door") }
    if (s.trunkOpen) add("boot")
    if (s.hoodOpen == true) add("bonnet")
}

@Composable
private fun TabPill(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val dark = LocalDarkTheme.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) (if (dark) Color(0xFF3A3F48) else Color(0xFFE2E6EC)) else (if (dark) Color(0xFF1E222A) else Color.White),
        border = BorderStroke(1.dp, if (selected) (if (dark) Color(0xFF4A505A) else Color(0xFFCFD5DD)) else (if (dark) Color(0xFF2C313B) else Color(0xFFE6E9EE))),
        shadowElevation = if (selected) 0.dp else 2.dp,
        modifier = modifier,
    ) {
        Text(
            text, fontSize = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
        )
    }
}

/** The top-down car with the badges for the chosen tab. */
@Composable
private fun TopView(s: VehicleStatus, tab: SecurityTab, canControl: Boolean, vm: AppViewModel, ask: (PendingConfirm) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.TopCenter) {
        val w = minOf(maxWidth, 440.dp)
        val iw = w * (if (windowSize.compact) 0.64f else 0.72f)
        val ih = iw * TOP_ASPECT
        val left = (w - iw) / 2
        Box(Modifier.width(w).height(ih)) {
            Image(
                painterResource(R.drawable.top_car), contentDescription = "Your car from above",
                contentScale = ContentScale.Fit,
                modifier = Modifier.align(Alignment.TopCenter).width(iw).height(ih),
            )
            // Positions are fractions of the picture (0 = left/top edge, 1 = right/bottom edge).
            fun x(f: Float): Dp = left + iw * f
            fun y(f: Float): Dp = ih * f
            when (tab) {
                SecurityTab.DOORS -> {
                    s.hoodOpen?.let { open -> Badge(x(0.5f), y(0.17f), !open, if (open) "Bonnet open" else "Bonnet", if (open) ControlIcons.Unlocked else ControlIcons.Locked) }
                    val side = listOf(0.01f, 0.99f, 0.01f, 0.99f)
                    val ys = listOf(0.52f, 0.52f, 0.70f, 0.70f)
                    DoorNames.forEachIndexed { i, n ->
                        val open = s.doorsOpen.getOrElse(i) { false }
                        Badge(x(side[i]), y(ys[i]), !open, if (open) "Open" else n, if (open) ControlIcons.Unlocked else ControlIcons.Locked)
                    }
                    // Central locking, on the roof.
                    Badge(
                        x(0.5f), y(0.55f), s.locked, if (s.locked) "Locked" else "Unlocked",
                        if (s.locked) ControlIcons.Locked else ControlIcons.Unlocked,
                        onClick = if (!canControl) null else {
                            {
                                if (s.locked) ask(PendingConfirm("Unlock the car?", "Anyone near the car will be able to open it.", "Unlock") { c, id, p -> c.setDoors(id, unlock = true, pin = p) })
                                else vm.lockAll()
                            }
                        },
                    )
                    Badge(
                        x(0.5f), y(0.93f), !s.trunkOpen, if (s.trunkOpen) "Boot open" else "Boot",
                        if (s.trunkOpen) ControlIcons.Unlocked else ControlIcons.Locked,
                        onClick = if (!canControl) null else {
                            {
                                if (s.trunkOpen) vm.command("Close boot") { c, id, p -> c.setTrunk(id, false, p) }
                                else ask(PendingConfirm("Open the boot?", "Make sure nothing is in the way.", "Open boot") { c, id, p -> c.setTrunk(id, true, p) })
                            }
                        },
                    )
                }
                SecurityTab.WINDOWS -> {
                    val side = listOf(0.01f, 0.99f, 0.01f, 0.99f)
                    val ys = listOf(0.52f, 0.52f, 0.70f, 0.70f)
                    val anyOpen = s.anyWindowOpen
                    WindowNames.forEachIndexed { i, _ ->
                        val open = s.windowsOpen.getOrElse(i) { false }
                        val pct = s.windowOpenings.getOrNull(i)
                        Badge(
                            x(side[i]), y(ys[i]), !open, if (open) (pct?.let { "$it% open" } ?: "Open") else "Closed", ControlIcons.Windows,
                            onClick = if (!canControl) null else {
                                {
                                    if (anyOpen) vm.command("Close windows") { c, id, p -> c.setWindows(id, false, p) }
                                    else ask(PendingConfirm("Open the windows?", "The windows will open part way. Close them before leaving the car.", "Open windows") { c, id, p -> c.setWindows(id, true, p) })
                                }
                            },
                        )
                    }
                }
                SecurityTab.LIST -> Unit
                SecurityTab.TYRES -> {
                    val xs = listOf(0.14f, 0.86f, 0.14f, 0.86f)
                    val ys = listOf(0.27f, 0.27f, 0.75f, 0.75f)
                    s.tyres.take(4).forEachIndexed { i, t -> TyreChip(x(xs[i]), y(ys[i]), alignEnd = i % 2 == 0, t) }
                }
            }
        }
    }
}

/** A round badge centred on (cx, cy): green ring with a closed padlock, or red with it open. */
@Composable
private fun Badge(cx: Dp, cy: Dp, ok: Boolean, label: String, icon: ImageVector, onClick: (() -> Unit)? = null) {
    val fill = if (ok) OkFill else BadFill
    val ink = if (ok) OkInk else Color.White
    Column(
        Modifier.offset(cx - 60.dp, cy - 25.dp).width(120.dp)
            .semantics { contentDescription = label + if (onClick != null) ", double tap to change" else "" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(50.dp).background(fill.copy(alpha = 0.32f), CircleShape), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(36.dp).shadow(4.dp, CircleShape).clip(CircleShape).background(fill)
                    .border(3.dp, Color.White, CircleShape)
                    .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, tint = ink, modifier = Modifier.size(19.dp)) }
        }
        Text(
            label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (ok) OkInk else BadInk, maxLines = 1,
            modifier = Modifier.offset(y = (-2).dp).background(Color.White.copy(alpha = 0.92f), RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun TyreChip(x: Dp, cy: Dp, alignEnd: Boolean, t: com.deepals07.app.api.TyreStatus) {
    val psi = t.pressureBar?.let { Math.round(barToPsi(it)) }
    val ok = !t.alarm
    val w = 78.dp
    Column(
        Modifier.offset(if (alignEnd) x - w else x, cy - 28.dp).width(w)
            .clip(RoundedCornerShape(14.dp))
            .background(if (ok) Color(0xFFE3F6E8) else Color(0xFFFFE5E3))
            .border(2.dp, Color.White, RoundedCornerShape(14.dp))
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(psi?.toString() ?: "–", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = if (ok) Color(0xFF1C2533) else BadInk)
            Text(" psi", fontSize = 11.sp, color = Color(0xFF55606F), modifier = Modifier.padding(bottom = 3.dp))
        }
        Text(if (!ok) "Low" else if (psi == null) "No reading" else "OK", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (ok) OkInk else BadInk)
    }
}

/** Everything open or closed, as a plain list (beside the car on a tablet, under it on a phone). */
@Composable
private fun OpenClosedList(s: VehicleStatus) {
    SectionCard("Open and closed", accent = com.deepals07.app.ui.theme.CarViolet, icon = Icons.Filled.Checklist) {
        @Composable
        fun row(name: String, open: Boolean?, openText: String = "Open", closedText: String = "Closed") {
            Row(Modifier.fillMaxWidth().heightIn(min = 34.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(if (open == null) Color(0xFF8E8E93) else if (open) BadFill else Color(0xFF34C759), CircleShape))
                Spacer(Modifier.width(12.dp))
                Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text(
                    if (open == null) "No reading" else if (open) openText else closedText,
                    fontWeight = FontWeight.SemiBold,
                    color = if (open == true) accentText(BadInk) else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        row("Central locking", !s.locked, openText = "Unlocked", closedText = "Locked")
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        DoorNames.forEachIndexed { i, n -> row("$n door", s.doorsOpen.getOrElse(i) { false }) }
        row("Boot", s.trunkOpen)
        row("Bonnet", s.hoodOpen)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        WindowNames.forEachIndexed { i, n ->
            val pct = s.windowOpenings.getOrNull(i)
            row("$n window", s.windowsOpen.getOrElse(i) { false }, openText = pct?.let { "$it% open" } ?: "Open")
        }
    }
}

/** The lock buttons that used to be on the Car page: lock everything, unlock, windows, boot. */
@Composable
private fun SecurityControls(vm: AppViewModel, s: VehicleStatus, enabled: Boolean, ask: (PendingConfirm) -> Unit) {
    val dark = LocalDarkTheme.current
    @Composable
    fun Btn(icon: ImageVector, label: String, filled: Boolean, tint: Color, onClick: () -> Unit) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Surface(
                onClick = onClick, enabled = enabled, shape = CircleShape,
                color = if (filled) Color(0xFF34C759) else (if (dark) Color(0xFF2C313B) else Color.White),
                shadowElevation = 3.dp, modifier = Modifier.size(54.dp),
            ) { Box(contentAlignment = Alignment.Center) { Icon(icon, label, tint = if (filled) Color.White else tint, modifier = Modifier.size(24.dp)) } }
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
    androidx.compose.material3.Card(
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(22.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            Btn(ControlIcons.Locked, "Lock all", true, Color.White) { vm.lockAll() }
            Btn(ControlIcons.Unlocked, "Unlock", false, Color(0xFFC25E00)) {
                ask(PendingConfirm("Unlock the car?", "Anyone near the car will be able to open it.", "Unlock") { c, id, p -> c.setDoors(id, unlock = true, pin = p) })
            }
            Btn(ControlIcons.Windows, if (s.anyWindowOpen) "Close windows" else "Windows", false, MaterialTheme.colorScheme.onSurface) {
                if (s.anyWindowOpen) vm.command("Close windows") { c, id, p -> c.setWindows(id, false, p) }
                else ask(PendingConfirm("Open the windows?", "The windows will open part way. Close them before leaving the car.", "Open windows") { c, id, p -> c.setWindows(id, true, p) })
            }
            Btn(ControlIcons.Boot, if (s.trunkOpen) "Close boot" else "Boot", false, MaterialTheme.colorScheme.onSurface) {
                if (s.trunkOpen) vm.command("Close boot") { c, id, p -> c.setTrunk(id, false, p) }
                else ask(PendingConfirm("Open the boot?", "Make sure nothing is in the way.", "Open boot") { c, id, p -> c.setTrunk(id, true, p) })
            }
        }
    }
}
