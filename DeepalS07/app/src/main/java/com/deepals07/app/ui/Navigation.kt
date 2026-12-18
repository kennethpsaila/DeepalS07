package com.deepals07.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepals07.app.data.AppSettings
import com.deepals07.app.data.CarState
import com.deepals07.app.data.CommandPhase
import com.deepals07.app.ui.theme.BatteryGreen
import com.deepals07.app.ui.theme.CarViolet
import com.deepals07.app.ui.theme.ChargeBlue
import com.deepals07.app.ui.theme.Danger
import com.deepals07.app.ui.theme.EnergyCyan
import com.deepals07.app.ui.theme.Good
import com.deepals07.app.ui.theme.InsightIndigo
import com.deepals07.app.ui.theme.LocalDarkTheme
import com.deepals07.app.ui.theme.SystemGray
import com.deepals07.app.ui.theme.WarmOrange

/** The app's pages, each with its own colour. MORE only exists on phones (the list behind the "More" tab). */
enum class Page(val title: String, val icon: ImageVector, val accent: Color) {
    HOME("Home", Icons.Rounded.Home, BatteryGreen),
    CHARGING("Charging", Icons.Rounded.BatteryChargingFull, ChargeBlue),
    CLIMATE("Climate", Icons.Rounded.AcUnit, WarmOrange),
    SECURITY("Security", Icons.Rounded.Shield, BatteryGreen),
    LOCATION("Location", Icons.Rounded.Place, LocationTeal),
    PLAN_ROUTE("Plan route", Icons.Rounded.Directions, EnergyCyan),
    TRIPS("Trips", Icons.Rounded.Timeline, InsightIndigo),
    ENERGY("Energy usage", Icons.Rounded.Bolt, ChargeBlue),
    TELEMETRY("Telemetry", Icons.Rounded.Insights, EnergyCyan),
    ABOUT("About the car", Icons.Rounded.Info, CarViolet),
    SETTINGS("Settings", Icons.Rounded.Settings, SystemGray),
    MORE("More", Icons.Rounded.MoreHoriz, SystemGray),
}

/** Phone tab bar: four main pages plus More (Apple's tab bars hold five). */
private val PhoneTabs = listOf(Page.HOME, Page.CHARGING, Page.CLIMATE, Page.SECURITY, Page.MORE)
/** Pages listed under More on a phone. */
private val MorePages = listOf(Page.LOCATION, Page.PLAN_ROUTE, Page.ENERGY, Page.TRIPS, Page.TELEMETRY, Page.ABOUT, Page.SETTINGS)
/** Everything shown in the tablet sidebar. */
private val SidebarPages = Page.entries.filter { it != Page.MORE }

@Composable
fun MainScaffold(vm: AppViewModel, car: CarState, settings: AppSettings) {
    val darkBg = LocalDarkTheme.current
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .background(Brush.linearGradient(if (darkBg) com.deepals07.app.ui.theme.AppBackgroundDark else com.deepals07.app.ui.theme.AppBackgroundLight))
            .drawBehind {
                // Two faint glows so the see-through cards have something soft to show.
                drawCircle(Brush.radialGradient(listOf(Color(0xFF9DB9DE).copy(alpha = if (darkBg) 0.18f else 0.45f), Color.Transparent), center = Offset(size.width * 0.9f, size.height * 0.05f), radius = size.width * 0.8f), radius = size.width * 0.8f, center = Offset(size.width * 0.9f, size.height * 0.05f))
                drawCircle(Brush.radialGradient(listOf(Color(0xFFB9C8DC).copy(alpha = if (darkBg) 0.12f else 0.40f), Color.Transparent), center = Offset(size.width * 0.05f, size.height * 0.7f), radius = size.width * 0.7f), radius = size.width * 0.7f, center = Offset(size.width * 0.05f, size.height * 0.7f))
            },
    ) {
        val size = WindowSize(maxWidth, maxHeight)
        CompositionLocalProvider(LocalWindowSize provides size) {
            // Leaving a phone layout for a tablet one: there is no More page there.
            androidx.compose.runtime.LaunchedEffect(size.compact) {
                if (!size.compact && vm.page == Page.MORE) vm.page = Page.HOME
            }
            when {
                size.expanded && !size.shortHeight -> Row(Modifier.fillMaxSize()) {
                    Sidebar(vm, car)
                    Column(Modifier.weight(1f).fillMaxHeight()) { PageArea(vm, car, settings) }
                }
                !size.compact -> Row(Modifier.fillMaxSize()) {
                    SlimRail(vm, size.shortHeight)
                    Column(Modifier.weight(1f).fillMaxHeight()) { PageArea(vm, car, settings) }
                }
                // Phone: the tab bar floats over the page, so cards scroll underneath its frosted glass.
                else -> Box(Modifier.fillMaxSize()) {
                    CompositionLocalProvider(LocalBottomInset provides 92.dp) {
                        Column(Modifier.fillMaxSize()) { PageArea(vm, car, settings) }
                    }
                    TabBar(vm, Modifier.align(Alignment.BottomCenter))
                }
            }
        }
    }
    // Summer / Winter Mode progress
    car.scene?.let { scene ->
        if (!vm.sceneHidden || scene.finished) {
            SceneDialog(scene, onHide = { vm.sceneHidden = true }, onClose = { vm.clearScene(); vm.sceneHidden = false })
        }
    }
}

// ---------------------------------------------------------------- phone tab bar

/**
 * Apple-style floating tab bar: a rounded, see-through capsule with a soft shadow,
 * rounded icons, and a translucent pill behind the open tab.
 */
@Composable
private fun TabBar(vm: AppViewModel, modifier: Modifier = Modifier) {
    val selectedTab = if (vm.page in MorePages) Page.MORE else vm.page
    val dark = LocalDarkTheme.current
    val glass = if (dark) Color(0xFF1C2029).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.62f)
    val rim = if (dark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.9f)
    Row(
        modifier
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .fillMaxWidth()
            .height(66.dp)
            .shadow(18.dp, RoundedCornerShape(33.dp), ambientColor = Color.Black.copy(alpha = 0.18f), spotColor = Color.Black.copy(alpha = 0.18f))
            .clip(RoundedCornerShape(33.dp))
            .background(glass)
            .border(0.75.dp, rim, RoundedCornerShape(33.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PhoneTabs.forEach { p ->
            val on = p == selectedTab
            val pill by androidx.compose.animation.animateColorAsState(
                if (on) MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.28f else 0.13f) else Color.Transparent, label = "tab",
            )
            val tint = if (on) MaterialTheme.colorScheme.primary else if (dark) Color(0xFFAEAEB2) else Color(0xFF3C3C43).copy(alpha = 0.72f)
            Column(
                Modifier.weight(1f).fillMaxHeight()
                    .clip(RoundedCornerShape(27.dp))
                    .background(pill)
                    .selectable(selected = on, role = Role.Tab) { vm.page = p },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(p.icon, null, tint = tint, modifier = Modifier.size(25.dp))
                Text(p.title, color = tint, fontSize = 10.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

// ---------------------------------------------------------------- tablet sidebar

@Composable
private fun Sidebar(vm: AppViewModel, car: CarState) {
    Column(
        Modifier.width(260.dp).fillMaxHeight()
            .background(Color.White.copy(alpha = if (LocalDarkTheme.current) 0.04f else 0.45f))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(Modifier.padding(start = 8.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            AppMark()
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Deepal S07", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                car.vehicle?.displayName?.takeIf { it.isNotBlank() && it != "Deepal S07" }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        SidebarPages.forEach { p ->
            val on = vm.page == p
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .selectable(selected = on, role = Role.Tab) { vm.page = p }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (on) {
                    Icon(p.icon, null, tint = Color.White, modifier = Modifier.size(22.dp).padding(1.dp))
                } else {
                    AppIcon(p.icon, p.accent, size = 28.dp)
                }
                Spacer(Modifier.width(12.dp))
                Text(p.title, style = MaterialTheme.typography.bodyLarge, color = if (on) Color.White else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

/** Phone on its side / small tablet: a narrow strip of icons. */
@Composable
private fun SlimRail(vm: AppViewModel, short: Boolean) {
    Column(
        Modifier.width(76.dp).fillMaxHeight()
            .background(Color.White.copy(alpha = if (LocalDarkTheme.current) 0.04f else 0.45f))
            .verticalScroll(rememberScrollState())
            .padding(vertical = if (short) 6.dp else 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (short) 2.dp else 8.dp),
    ) {
        if (!short) { AppMark(); Spacer(Modifier.height(8.dp)) }
        SidebarPages.forEach { p ->
            val on = vm.page == p
            val tint = if (on) MaterialTheme.colorScheme.primary else SystemGray
            Column(
                Modifier.width(68.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
                    .selectable(selected = on, role = Role.Tab) { vm.page = p }
                    .padding(vertical = if (short) 4.dp else 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(p.icon, null, tint = tint, modifier = Modifier.size(24.dp))
                if (!short) Text(p.title, color = tint, fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

@Composable
private fun AppMark(modifier: Modifier = Modifier) {
    Box(
        modifier.size(40.dp).background(Brush.linearGradient(listOf(Color(0xFF3A6EA5), Color(0xFF8FB4E0))), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Filled.DirectionsCar, "Deepal S07", tint = Color.White, modifier = Modifier.size(24.dp)) }
}

// ---------------------------------------------------------------- page area

@Composable
private fun PageArea(vm: AppViewModel, car: CarState, settings: AppSettings) {
    // Home draws its own top bar (car name, refresh, settings), like the official app.
    if (vm.page != Page.HOME) PageHeader(vm, car)
    car.error?.let { Banner(it, Danger, onClose = null) }
    car.command?.let { cmd ->
        val color = when (cmd.phase) {
            CommandPhase.DONE -> Good
            CommandPhase.FAILED -> Danger
            else -> MaterialTheme.colorScheme.primary
        }
        val text = when (cmd.phase) {
            CommandPhase.SENDING -> "${cmd.label}: sending…"
            CommandPhase.WAITING -> "${cmd.label}: waiting for the car…"
            else -> "${cmd.label}: ${cmd.message ?: ""}"
        }
        Banner(text, color, onClose = if (cmd.phase == CommandPhase.DONE || cmd.phase == CommandPhase.FAILED) vm::clearCommand else null)
    }
    if (vm.sceneHidden) car.scene?.takeIf { !it.finished }?.let { sc ->
        Banner("${sc.name}: ${sc.doneCount} of ${sc.steps.size} done…", MaterialTheme.colorScheme.primary, onClose = null)
    }
    AnimatedContent(
        targetState = vm.page,
        transitionSpec = { fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 30 } togetherWith fadeOut(tween(120)) },
        label = "page",
        modifier = Modifier.fillMaxSize(),
    ) { page ->
        val s = car.status
        val needsStatus = page !in setOf(Page.SETTINGS, Page.MORE, Page.TRIPS, Page.ENERGY)
        if (s == null && needsStatus) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text("Getting your car's status…")
                }
            }
        } else when (page) {
            Page.HOME -> HomeScreen(vm, car, s!!, settings)
            Page.CHARGING -> ChargingPage(vm, car, s!!)
            Page.CLIMATE -> ClimatePage(vm, car, s!!, settings)
            Page.SECURITY -> SecurityPage(vm, car, s!!)
            Page.ABOUT -> AboutCarPage(car, s!!)
            Page.ENERGY -> EnergyPage(vm, car, settings)
            Page.LOCATION -> LocationPage(vm, car, s!!, settings)
            Page.PLAN_ROUTE -> PlanRoutePage(vm, s!!)
            Page.TRIPS -> TripsPage(vm, settings)
            Page.TELEMETRY -> PageSingle { TelemetryCard(car) }
            Page.SETTINGS -> SettingsScreen(vm, car, settings)
            Page.MORE -> MorePage(vm)
        }
    }
}

/** The list behind the phone's More tab, like an Apple settings list. */
@Composable
private fun MorePage(vm: AppViewModel) {
    PageSingle {
        androidx.compose.material3.Card(
            shape = RoundedCornerShape(20.dp),
            colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth(),
        ) {
            MorePages.forEachIndexed { i, p ->
                if (i > 0) HorizontalDivider(Modifier.padding(start = 58.dp), thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable { vm.page = p }.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(p.icon, p.accent, size = 30.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(p.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }
}

@Composable
private fun PageHeader(vm: AppViewModel, car: CarState) {
    val v = car.vehicle
    val compact = windowSize.compact
    val inMore = compact && vm.page in MorePages
    Column(Modifier.fillMaxWidth().padding(start = if (compact) 16.dp else 24.dp, end = 8.dp, top = if (compact) 4.dp else 12.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
            if (inMore) {
                // Apple-style back link to the More list.
                TextButton(onClick = { vm.page = Page.MORE }, contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 0.dp, end = 8.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBackIos, null, Modifier.size(18.dp))
                    Text("More", style = MaterialTheme.typography.bodyLarge)
                }
            }
            Spacer(Modifier.weight(1f))
            if (car.refreshing) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                if (car.askingCar && !compact) {
                    Spacer(Modifier.width(8.dp))
                    Text("Asking the car…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(4.dp))
            }
            if (vm.page != Page.MORE && vm.page != Page.SETTINGS && vm.page != Page.TRIPS) {
                if (compact) {
                    IconButton(onClick = { vm.refresh(askCar = true) }, enabled = !car.refreshing) {
                        Icon(Icons.Filled.Sync, "Ask car for fresh data", tint = MaterialTheme.colorScheme.primary)
                    }
                } else {
                    TextButton(onClick = { vm.refresh(askCar = true) }, enabled = !car.refreshing) {
                        Icon(Icons.Filled.Sync, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ask car for fresh data", style = MaterialTheme.typography.bodyLarge)
                    }
                }
                IconButton(onClick = { vm.refresh() }, enabled = !car.refreshing) {
                    Icon(Icons.Filled.Refresh, "Refresh", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        // Large title, Apple style.
        Text(
            vm.page.title,
            style = if (compact) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineLarge,
        )
        if (vm.page != Page.MORE && vm.page != Page.SETTINGS) {
            val carTime = car.status?.lastUpdatedEpochSec?.let { "car reported " + relativeTime(it * 1000) }
            val checked = car.fetchedAtMs?.let { "checked " + relativeTime(it) }
            Text(
                listOfNotNull(v?.displayName, carTime, checked).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
    }
}
