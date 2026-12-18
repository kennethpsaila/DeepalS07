package com.deepalhome.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TireRepair
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AirlineSeatReclineNormal
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Window
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepalhome.app.api.VehicleStatus
import com.deepalhome.app.data.AppSettings
import com.deepalhome.app.data.CarState
import com.deepalhome.app.ui.theme.BatteryGreen
import com.deepalhome.app.ui.theme.CarViolet
import com.deepalhome.app.ui.theme.EnergyCyan
import com.deepalhome.app.ui.theme.HeatRed
import com.deepalhome.app.ui.theme.InsightIndigo
import com.deepalhome.app.ui.theme.LocalDarkTheme
import com.deepalhome.app.ui.theme.SystemGray
import com.deepalhome.app.ui.theme.TealAccent
import kotlin.math.cos
import kotlin.math.sin

/**
 * Home, laid out like the official app (car at the top, big round controls, two large
 * tiles, shortcut grid) but with labels, live values and our own car drawing.
 */
@Composable
fun HomeScreen(vm: AppViewModel, car: CarState, s: VehicleStatus, settings: AppSettings) {
    var confirm by remember { mutableStateOf<PendingConfirm?>(null) }
    val size = windowSize
    val dark = LocalDarkTheme.current
    // Transparent: the app-wide grey-blue gradient shows through.
    val bg = Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))

    Box(Modifier.fillMaxSize().background(bg)) {
        if (size.expanded) {
            // Tablet: car and controls on the left, tiles on the right.
            Column(Modifier.fillMaxSize()) {
                HomeTopBar(vm, car, big = true)
                Row(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Hero(vm, car, s, settings, height = 300.dp)
                        ControlGrid(vm, car, s) { confirm = it }
                    }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        BigTiles(vm, car, s, tileHeight = 220.dp)
                        Shortcuts(vm, car, s)
                    }
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                HomeTopBar(vm, car, big = false)
                Hero(vm, car, s, settings, height = if (size.narrow) 210.dp else 240.dp)
                ControlPager(vm, car, s) { confirm = it }
                BigTiles(vm, car, s, tileHeight = if (size.narrow) 160.dp else 176.dp)
                Shortcuts(vm, car, s)
                Spacer(Modifier.height(LocalBottomInset.current))
            }
        }
    }
    ModeConfirm(vm, settings)
    ConfirmDialog(confirm, onDismiss = { confirm = null }) { p ->
        confirm = null
        if (p.label == "Alarm") vm.startAlarm() else vm.command(p.label, p.action)
    }
}

// ---------------------------------------------------------------- top bar and hero

@Composable
private fun HomeTopBar(vm: AppViewModel, car: CarState, big: Boolean) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = if (big) 24.dp else 4.dp, end = if (big) 16.dp else 0.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(car.vehicle?.displayName ?: "Deepal S07", style = if (big) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val carTime = car.status?.lastUpdatedEpochSec?.let { "Car reported " + relativeTime(it * 1000) }
            carTime?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (car.refreshing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        if (big) {
            TextButton(onClick = { vm.refresh(askCar = true) }, enabled = !car.refreshing) {
                Icon(Icons.Rounded.Sync, null, Modifier.size(20.dp)); Spacer(Modifier.width(6.dp)); Text("Ask car for fresh data")
            }
        } else {
            IconButton(onClick = { vm.refresh(askCar = true) }, enabled = !car.refreshing) { Icon(Icons.Rounded.Sync, "Ask car for fresh data") }
        }
        IconButton(onClick = { vm.refresh() }, enabled = !car.refreshing) { Icon(Icons.Rounded.Refresh, "Refresh") }
        if (!big) IconButton(onClick = { vm.page = Page.SETTINGS }) { Icon(Icons.Rounded.Settings, "Settings") }
    }
}

/** The car (your photo if you've chosen one, otherwise our drawing) with status chips under it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Hero(vm: AppViewModel, car: CarState, s: VehicleStatus, settings: AppSettings, height: Dp) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val photo = vm.banner
        if (photo != null) {
            if (settings.carPictureWhole) {
                // A picture of the car on a plain background: show all of it, on a white card.
                Image(
                    photo, contentDescription = "Your car", contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(height - 40.dp).clip(RoundedCornerShape(28.dp)).background(Color.White).padding(8.dp),
                )
            } else {
                Image(
                    photo, contentDescription = "Your car", contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(height - 40.dp).clip(RoundedCornerShape(28.dp)),
                )
            }
        } else if (s.chargerConnected) {
            // Plugged in: the same photo, with the battery, cable and energy animation on top.
            Box(Modifier.fillMaxWidth().height(height - 40.dp), contentAlignment = Alignment.Center) {
                ChargingScene(s.socPercent, s.charging == true, true, Modifier.fillMaxSize(), showPercent = true)
            }
        } else {
            // The owner's own S07, cut out from its photo (background removed), built in as the default Home picture.
            Image(
                androidx.compose.ui.res.painterResource(com.deepalhome.app.R.drawable.home_car),
                contentDescription = "Your Deepal S07", contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().height(height - 40.dp),
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            HeroChip(if (s.locked) "Locked" else "Unlocked", if (s.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen, if (s.locked) BatteryGreen else com.deepalhome.app.ui.theme.WarmOrange)
            val open = describeOpenShort(s)
            HeroChip(open ?: "All closed", null, if (open == null) null else com.deepalhome.app.ui.theme.WarmOrange)
            if (s.poweredOn) HeroChip("Car on", Icons.Rounded.PowerSettingsNew, EnergyCyan)
        }
    }
}

private fun describeOpenShort(s: VehicleStatus): String? {
    val parts = buildList {
        if (s.doorsOpen.any { it }) add("Door")
        if (s.trunkOpen) add("Boot")
        if (s.anyWindowOpen) add("Window")
    }
    return if (parts.isEmpty()) null else parts.joinToString(", ") + " open"
}

@Composable
private fun HeroChip(text: String, icon: ImageVector?, color: Color?) {
    val dark = LocalDarkTheme.current
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(if (dark) Color(0xFF1C1C1E) else Color.White.copy(alpha = 0.92f)).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(15.dp), tint = accentText(color ?: SystemGray)); Spacer(Modifier.width(5.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge, color = color?.let { accentText(it) } ?: MaterialTheme.colorScheme.onSurface)
    }
}

private const val HERO_BODY = "M26.5,66.5 L26.5,59 C26.5,57 27.6,55.6 29.6,54.9 L33.4,53.6 C36.2,49.6 40.6,46.2 45.6,44.6 C49,43.6 52.6,43.2 56.4,43.2 L62.4,43.2 C66,43.2 69.2,44.3 71.9,46.4 L76.6,50.6 C80.4,51.3 82.7,53 83.4,55.6 L83.9,58 C84.2,59.6 84.3,61.4 84.3,63.2 L84.3,66.5 C84.3,67.9 83.2,69 81.8,69 L79.6,69 A7.1,7.1 0 0,0 65.4,69 L44.6,69 A7.1,7.1 0 0,0 30.4,69 L29,69 C27.6,69 26.5,67.9 26.5,66.5 Z"
private const val HERO_GLASS = "M43.6,48 C47.8,45.9 52.4,45.2 56.6,45.2 L62.2,45.2 C65,45.2 67.4,46 69.6,47.6 L74.6,52.2 L40.8,52.2 C41.5,50.5 42.4,49.1 43.6,48 Z"

/** Our own electric SUV, large, gently floating on a soft green glow. */
@Composable
fun HeroCar(modifier: Modifier = Modifier) {
    val body = remember { PathParser().parsePathString(HERO_BODY).toPath() }
    val glass = remember { PathParser().parsePathString(HERO_GLASS).toPath() }
    val dark = LocalDarkTheme.current
    val t = rememberInfiniteTransition(label = "hero")
    val bob by t.animateFloat(0f, -0.35f, infiniteRepeatable(tween(2500), RepeatMode.Reverse), label = "bob")
    val glow by t.animateFloat(0.55f, 1f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "glow")
    Canvas(modifier.semantics { contentDescription = "Your Deepal S07" }) {
        // Fit the 68 × 34 unit car (x 21..89, y 39.5..73.5) into the space, centred.
        val s = minOf(size.width / 68f, size.height / 34f)
        val ox = (size.width - 68f * s) / 2 - 21f * s
        val oy = (size.height - 34f * s) / 2 - 39.5f * s
        withTransform({ translate(ox, oy); scale(s, s, pivot = Offset.Zero) }) {
            drawOval(Brush.radialGradient(listOf(BatteryGreen.copy(alpha = 0.25f), Color.Transparent), center = Offset(55f, 71f), radius = 30f), Offset(25f, 68f), Size(60f, 6f))
            drawOval(Color.Black.copy(alpha = if (dark) 0.5f else 0.18f), Offset(30f, 69.4f), Size(50f, 2.4f))
            withTransform({ translate(0f, bob) }) {
                drawPath(body, Brush.verticalGradient(
                    if (dark) listOf(Color(0xFF4A4A4E), Color(0xFF2C2C2E), Color(0xFF1C1C1E)) else listOf(Color.White, Color(0xFFEEF5F1), Color(0xFFC9D8CF)),
                    startY = 43f, endY = 69f,
                ))
                drawPath(body, if (dark) Color(0xFF636366) else Color(0xFFAFC2B6), style = Stroke(0.25f))
                drawLine(Color(0xFF2B3A31).copy(alpha = 0.85f), Offset(30.5f, 63.5f), Offset(44.6f, 63.5f), strokeWidth = 2.2f)
                drawLine(Color(0xFF2B3A31).copy(alpha = 0.85f), Offset(65.4f, 63.5f), Offset(80.5f, 63.5f), strokeWidth = 2.2f)
                drawPath(glass, Brush.linearGradient(listOf(Color(0xFF20352A), Color(0xFF3E6151)), start = Offset(41f, 45f), end = Offset(74f, 52f)))
                drawLine(Color.White.copy(alpha = 0.9f), Offset(40f, 55.2f), Offset(77f, 55.6f), strokeWidth = 0.5f)
                drawLine(Color(0xFF22E3F5).copy(alpha = glow), Offset(77.6f, 54.2f), Offset(83.2f, 55.4f), strokeWidth = 1f, cap = StrokeCap.Round)
                drawLine(HeatRed, Offset(27.4f, 56.6f), Offset(32.4f, 55f), strokeWidth = 1f, cap = StrokeCap.Round)
                for (cx in listOf(37.5f, 72.5f)) {
                    drawCircle(Color(0xFF1C1C1E), 6.2f, Offset(cx, 69f))
                    drawCircle(Color(0xFF3A3A3C), 4.3f, Offset(cx, 69f))
                    for (k in 0 until 5) {
                        val a = Math.toRadians(k * 72.0 - 75)
                        drawLine(Color(0xFFD1D1D6), Offset(cx, 69f), Offset(cx + 4f * cos(a).toFloat(), 69f + 4f * sin(a).toFloat()), strokeWidth = 1.1f)
                    }
                    drawCircle(BatteryGreen, 1.3f, Offset(cx, 69f))
                }
            }
        }
    }
}

// ---------------------------------------------------------------- round controls

private class RoundAction(
    val label: String,
    val icon: ImageVector,
    val active: Boolean,
    val tint: Color?,
    val enabled: Boolean,
    val activeColors: List<Color>? = null,
    val onClick: () -> Unit,
)

private val AlarmColors = listOf(Color(0xFFFF453A), Color(0xFFC7001E))

/** The current time, updated every second while the alarm runs (for its countdown). */
@Composable
private fun alarmClock(until: Long?): Long {
    val now by androidx.compose.runtime.produceState(System.currentTimeMillis(), until) {
        while (until != null && value < until) { kotlinx.coroutines.delay(500); value = System.currentTimeMillis() }
    }
    return now
}

private fun actions(vm: AppViewModel, car: CarState, s: VehicleStatus, ask: (PendingConfirm) -> Unit, now: Long = System.currentTimeMillis()): List<RoundAction> {
    val busy = car.busy
    val pin = car.hasPin
    val locking = car.scene?.name == com.deepalhome.app.data.Modes.LOCK_ALL && !car.scene.finished
    val fullyLocked = s.locked && !s.anyWindowOpen && !s.trunkOpen
    return listOf(
        // One lock button: green only when the doors are locked AND windows and boot are closed.
        // Tap when it isn't: closes windows and boot, then locks. Tap when it is: asks, then unlocks.
        RoundAction(
            if (locking) "Locking…" else if (fullyLocked) "Locked" else if (s.locked) "Lock all" else "Unlocked",
            if (fullyLocked || locking) ControlIcons.Locked else ControlIcons.Unlocked,
            fullyLocked || locking, if (fullyLocked) null else Color(0xFFC25E00), pin && !busy,
        ) {
            if (fullyLocked) ask(PendingConfirm("Unlock the car?", "Anyone near the car will be able to open it.", "Unlock") { c, id, p -> c.setDoors(id, unlock = true, pin = p) })
            else vm.lockAll()
        },
        RoundAction("Windows", ControlIcons.Windows, s.anyWindowOpen, null, pin && !busy) {
            if (s.anyWindowOpen) vm.command("Close windows") { c, id, p -> c.setWindows(id, false, p) }
            else ask(PendingConfirm("Open the windows?", "The windows will open part way. Close them before leaving the car.", "Open windows") { c, id, p -> c.setWindows(id, true, p) })
        },
        RoundAction("Boot", ControlIcons.Boot, s.trunkOpen, null, pin && !busy) {
            if (s.trunkOpen) vm.command("Close boot") { c, id, p -> c.setTrunk(id, false, p) }
            else ask(PendingConfirm("Open the boot?", "Make sure nothing is in the way.", "Open boot") { c, id, p -> c.setTrunk(id, true, p) })
        },
        RoundAction("Find car", ControlIcons.FindCar, false, null, !busy) {
            vm.command("Flash lights") { c, id, _ -> c.flashOrHonk(id, 1) }
        },
        alarmAction(vm, car, ask, now),
        RoundAction("Climate", ControlIcons.Climate, s.acOn == true, null, !busy) {
            if (s.acOn == true) vm.command("Stop climate") { c, id, _ -> c.setClimate(id, false, 22.0, 20) }
            else vm.command("Start climate") { c, id, _ -> c.setClimate(id, true, 22.0, 20) }
        },
        RoundAction("Summer", ControlIcons.Sun, car.scene?.name == "Summer Mode" && car.scene.finished == false, Color(0xFFD9480F), !busy) { vm.requestMode(true) },
        RoundAction("Winter", ControlIcons.Snowflake, car.scene?.name == "Winter Mode" && car.scene.finished == false, Color(0xFF0055B3), !busy) { vm.requestMode(false) },
    )
}

/** Alarm: asks first, then shows a countdown; tap again to stop. */
private fun alarmAction(vm: AppViewModel, car: CarState, ask: (PendingConfirm) -> Unit, now: Long): RoundAction {
    val until = car.alarmUntilMs
    val left = until?.let { ((it - now + 999) / 1000).coerceAtLeast(0) }
    return RoundAction(
        if (left != null) "Stop ${left}s" else "Alarm", ControlIcons.Alarm, until != null, Color(0xFFD70015),
        enabled = until != null || !car.busy, activeColors = AlarmColors,
    ) {
        if (until != null) vm.stopAlarm()
        else ask(PendingConfirm("Sound the alarm?", "The horn will sound and the lights will flash for about 30 seconds. You can stop it early.", "Alarm") { _, _, _ -> "" })
    }
}

/** A big white circle with an icon and a label underneath; green when that thing is on. */
@Composable
private fun RoundButton(a: RoundAction, size: Dp = 74.dp) {
    val dark = LocalDarkTheme.current
    val green = MaterialTheme.colorScheme.primary
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(size + 12.dp)) {
        Box(
            Modifier
                .size(size)
                .shadow(if (a.active) 10.dp else 6.dp, CircleShape, ambientColor = if (a.active) green else Color.Black, spotColor = if (a.active) green else Color.Black.copy(alpha = 0.3f))
                .clip(CircleShape)
                .background(
                    if (a.active) Brush.linearGradient(a.activeColors ?: listOf(Color(0xFF6E9BD3), Color(0xFF3A6EA5)))
                    else Brush.linearGradient(if (dark) listOf(Color(0x992C313B), Color(0x991C2029)) else listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.6f))),
                )
                .clickable(enabled = a.enabled, role = Role.Button, onClick = a.onClick)
                .semantics { stateDescription = if (a.active) "On" else "Off" },
            contentAlignment = Alignment.Center,
        ) {
            val tint = when {
                a.active -> Color.White
                !a.enabled -> MaterialTheme.colorScheme.outline
                a.tint != null -> if (dark) a.tint.copy(alpha = 1f) else a.tint
                else -> MaterialTheme.colorScheme.onSurface
            }
            Icon(a.icon, a.label, tint = tint, modifier = Modifier.size(size * 0.4f))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            a.label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (a.enabled) 0.85f else 0.45f),
            maxLines = 1,
        )
    }
}

/** Phone: four round buttons per page, swipe sideways for the rest, with page dots. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ControlPager(vm: AppViewModel, car: CarState, s: VehicleStatus, ask: (PendingConfirm) -> Unit) {
    val all = actions(vm, car, s, ask, alarmClock(car.alarmUntilMs))
    val pages = all.chunked(4)
    val pager = rememberPagerState { pages.size }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Vehicle control", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Text("Swipe for more", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        HorizontalPager(pager, Modifier.fillMaxWidth()) { p ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                pages[p].forEach { RoundButton(it, size = if (windowSize.narrow) 64.dp else 74.dp) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)) {
            repeat(pages.size) { i ->
                val w by animateFloatAsState(if (pager.currentPage == i) 18f else 6f, label = "dot")
                Box(Modifier.size(width = w.dp, height = 6.dp).clip(RoundedCornerShape(3.dp))
                    .background(if (pager.currentPage == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline))
            }
        }
        if (!car.hasPin) {
            Text("Add your remote-control PIN in Settings to use lock, windows and boot.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Tablet: all the round buttons in two rows of four. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ControlGrid(vm: AppViewModel, car: CarState, s: VehicleStatus, ask: (PendingConfirm) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Vehicle control", style = MaterialTheme.typography.titleLarge)
        actions(vm, car, s, ask, alarmClock(car.alarmUntilMs)).chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { row.forEach { RoundButton(it) } }
        }
    }
}

// ---------------------------------------------------------------- big tiles

@Composable
private fun BigTiles(vm: AppViewModel, car: CarState, s: VehicleStatus, tileHeight: Dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        ClimateTile(vm, car, s, Modifier.weight(1f).height(tileHeight))
        BatteryTile(vm, s, Modifier.weight(1f).height(tileHeight))
    }
}

@Composable
private fun HomeTile(modifier: Modifier, onClick: () -> Unit, content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = if (LocalDarkTheme.current) 0.08f else 0.75f)),
        modifier = modifier,
    ) { Box(Modifier.fillMaxSize()) { content() } }
}

/** Climate tile: cabin temperature and a big round power knob that starts or stops the climate. */
@Composable
private fun ClimateTile(vm: AppViewModel, car: CarState, s: VehicleStatus, modifier: Modifier) {
    val on = s.acOn == true
    val dark = LocalDarkTheme.current
    HomeTile(modifier, onClick = { vm.page = Page.CLIMATE }) {
        Column(Modifier.padding(16.dp)) {
            Text("Climate", style = MaterialTheme.typography.titleMedium)
            Text("Cabin ${tempText(s.insideTempC)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
            Text(if (on) (s.targetTempC?.let { tempText(it) } ?: "On") else "Off", fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(if (on) "Tap the knob to stop" else "Tap to start · 22°", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // The knob: a soft raised circle sitting in a shallow well.
        Box(
            Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 10.dp).size(84.dp)
                .shadow(12.dp, CircleShape, spotColor = if (on) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.25f))
                .clip(CircleShape)
                .background(
                    if (on) Brush.linearGradient(listOf(Color(0xFF6E9BD3), Color(0xFF3A6EA5)))
                    else Brush.linearGradient(if (dark) listOf(Color(0xFF3A3A3C), Color(0xFF2C2C2E)) else listOf(Color.White.copy(alpha = 0.9f), Color(0xCCE6ECF4))),
                )
                .clickable(enabled = !car.busy, role = Role.Button, onClickLabel = if (on) "Stop climate" else "Start climate") {
                    if (on) vm.command("Stop climate") { c, id, _ -> c.setClimate(id, false, 22.0, 20) }
                    else vm.command("Start climate") { c, id, _ -> c.setClimate(id, true, 22.0, 20) }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.PowerSettingsNew, if (on) "Stop climate" else "Start climate", tint = if (on) Color.White else MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
        }
    }
}

/** Battery tile: a 270° gauge with tick marks, the charge level and range. */
@Composable
private fun BatteryTile(vm: AppViewModel, s: VehicleStatus, modifier: Modifier) {
    val soc = s.socPercent
    val charging = s.charging == true
    val shown by animateFloatAsState(((soc ?: 0) / 100f).coerceIn(0f, 1f), tween(1200), label = "gauge")
    val pulse = rememberInfiniteTransition(label = "gp").animateFloat(0.4f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "p").value
    val track = if (LocalDarkTheme.current) Color(0xFF2C2C2E) else Color(0x80E6ECF4)
    val tick = MaterialTheme.colorScheme.outline
    val colors = when {
        soc != null && soc < 20 -> listOf(HeatRed, com.deepalhome.app.ui.theme.WarmOrange)
        soc != null && soc < 35 -> listOf(com.deepalhome.app.ui.theme.WarmOrange, com.deepalhome.app.ui.theme.SunYellow)
        else -> listOf(BatteryGreen, Color(0xFF7BE3A4))
    }
    HomeTile(modifier.semantics { contentDescription = "Battery ${soc ?: "unknown"} percent" }, onClick = { vm.page = Page.CHARGING }) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.height * 0.44f
            val c = Offset(size.width - r * 0.55f, size.height - r * 0.55f + 8.dp.toPx())
            val stroke = 16.dp.toPx()
            val tl = Offset(c.x - r, c.y - r)
            drawArc(track, 180f, 270f, false, tl, Size(r * 2, r * 2), style = Stroke(stroke, cap = StrokeCap.Round))
            if (shown > 0.005f) {
                drawArc(Brush.sweepGradient(listOf(colors[0], colors[1], colors[0]), center = c), 180f, 270f * shown, false, tl, Size(r * 2, r * 2), style = Stroke(stroke, cap = StrokeCap.Round))
                val a = Math.toRadians(180.0 + 270.0 * shown)
                val tip = Offset(c.x + r * cos(a).toFloat(), c.y + r * sin(a).toFloat())
                drawCircle(Color.White.copy(alpha = if (charging) pulse else 0.9f), stroke * 0.3f, tip)
            }
            for (i in 0..30) {
                val a = Math.toRadians(180.0 + 270.0 * i / 30)
                val r1 = r - stroke * 1.0f
                val r2 = r - stroke * 1.4f
                drawLine(tick, Offset(c.x + r1 * cos(a).toFloat(), c.y + r1 * sin(a).toFloat()), Offset(c.x + r2 * cos(a).toFloat(), c.y + r2 * sin(a).toFloat()), strokeWidth = 1.2.dp.toPx())
            }
        }
        Column(Modifier.padding(16.dp)) {
            Text("Battery", style = MaterialTheme.typography.titleMedium)
            Text(
                chargeLine(s)?.substringBefore(" ·")?.let { if (charging) it + (s.remainingChargeMin?.takeIf { m -> m > 0 }?.let { m -> " · " + formatMinutes(m) } ?: "") else it } ?: "Not charging",
                style = MaterialTheme.typography.bodySmall,
                color = if (charging) com.deepalhome.app.ui.theme.Charging else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Column(Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 14.dp), horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(soc?.toString() ?: "–", fontSize = 32.sp, fontWeight = FontWeight.Bold)
                Text("%", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 5.dp))
            }
            s.rangeKm?.let { Text("$it km", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (charging) Icon(Icons.Rounded.Bolt, null, tint = BatteryGreen.copy(alpha = pulse), modifier = Modifier.align(Alignment.BottomStart).padding(16.dp).size(24.dp))
    }
}

// ---------------------------------------------------------------- shortcuts

@Composable
private fun Shortcuts(vm: AppViewModel, car: CarState, s: VehicleStatus) {
    val weekAgo = System.currentTimeMillis() / 1000 - 7 * 86_400L
    val weekKm = vm.trips.filter { it.trip.startSec >= weekAgo }.sumOf { it.trip.distanceKm }
    val seat = when {
        (s.seatHeat[0] ?: 0) > 0 -> "Driver heating ${s.seatHeat[0]}"
        (s.seatVent[0] ?: 0) > 0 -> "Driver cooling ${s.seatVent[0]}"
        else -> "Heating and cooling off"
    }
    val items = listOf(
        Triple(Triple("Car position", s.location?.let { loc -> loc.fixEpochSec?.let { "Seen " + relativeTime(it * 1000) } ?: "Position known" } ?: "Not reported yet", Icons.Rounded.Place), TealAccent, Page.LOCATION),
        Triple(Triple("Schedule", if (s.chargeScheduleEnabled) "On · ${hhmm(s.chargeScheduleStart) ?: "?"} – ${hhmm(s.chargeScheduleEnd) ?: "?"}" else "Charging schedule off", Icons.Rounded.Schedule), InsightIndigo, Page.CHARGING),
        Triple(Triple("Trips", if (vm.trips.isEmpty()) "No trips yet" else "${oneDecimal(weekKm)} km this week", Icons.AutoMirrored.Filled.ShowChart), CarViolet, Page.TRIPS),
        Triple(Triple("Seats", seat, CarSeatIcon), HeatRed, Page.CLIMATE),
        Triple(Triple("Tyres", s.tyres.map { t -> t.pressureBar?.let { Math.round(barToPsi(it)).toString() } ?: "–" }.let { p -> if (p.all { it == "–" }) "No reading" else if (s.anyTyreAlarm) "Warning · check tyres" else p.joinToString(" · ") + " psi" }, Icons.Filled.TireRepair), EnergyCyan, Page.SECURITY),
        Triple(Triple("Software", "Versions and VIN", Icons.Filled.Memory), com.deepalhome.app.ui.theme.InsightIndigo, Page.CAR),
        Triple(Triple("Telemetry", "All car data", Icons.Filled.Insights), EnergyCyan, Page.TELEMETRY),
        Triple(Triple("Settings", "PIN, lock, alerts", Icons.Rounded.Settings), SystemGray, Page.SETTINGS),
    )
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        items.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { (info, color, page) ->
                    val (title, sub, icon) = info
                    Card(
                        onClick = { vm.page = page },
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = if (LocalDarkTheme.current) 0.08f else 0.75f)),
                        modifier = Modifier.weight(1f).heightIn(min = 104.dp),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(38.dp).background(color.copy(alpha = 0.14f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                                    Icon(icon, null, tint = accentText(color), modifier = Modifier.size(21.dp))
                                }
                                Spacer(Modifier.weight(1f))
                                Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(18.dp))
                            }
                            Column {
                                Text(title, style = MaterialTheme.typography.titleMedium)
                                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}
