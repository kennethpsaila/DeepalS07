package com.deepalhome.app.ui

import android.content.Context
import android.content.Intent
import android.location.Geocoder
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.EvStation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.deepalhome.app.api.VehicleStatus
import com.deepalhome.app.data.RoutePlanner
import com.deepalhome.app.data.RoutePlanner.Plan
import com.deepalhome.app.ui.theme.BatteryGreen
import com.deepalhome.app.ui.theme.EnergyCyan
import com.deepalhome.app.ui.theme.HeatRed
import com.deepalhome.app.ui.theme.LocalDarkTheme
import com.deepalhome.app.ui.theme.WarmOrange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import java.util.Locale

/**
 * Plan route: pick a destination (search, or long-press the map), and the app checks whether the
 * car's range gets it there; if not, it suggests charging stops along the way.
 */
@Composable
fun PlanRoutePage(vm: AppViewModel, s: VehicleStatus) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = if (windowSize.compact) 12.dp else 16.dp, vertical = 8.dp).padding(bottom = LocalBottomInset.current)) {
        val sideBySide = maxWidth >= 700.dp && maxWidth > maxHeight * 1.1f
        val map: @Composable (Modifier) -> Unit = { m -> RouteMap(vm, s, m) }
        val panel: @Composable () -> Unit = { RoutePanel(vm, s) }
        if (sideBySide) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                map(Modifier.weight(1.5f).fillMaxSize())
                Column(Modifier.weight(1f).fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) { panel() }
            }
        } else {
            // The map stays put, so dragging it moves the map, not the page.
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                map(Modifier.fillMaxWidth().weight(0.42f))
                Column(Modifier.fillMaxWidth().weight(0.58f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) { panel() }
            }
        }
    }
}

// ---------------------------------------------------------------- search and results

@Composable
private fun RoutePanel(vm: AppViewModel, s: VehicleStatus) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<AppViewModel.RouteDestination>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searchMessage by remember { mutableStateOf<String?>(null) }

    fun search() {
        if (query.isBlank()) return
        focus.clearFocus()
        searching = true; searchMessage = null
        scope.launch {
            results = searchPlaces(context, query.trim())
            searching = false
            if (results.isEmpty()) searchMessage = "Nothing found. Try adding the town or country."
        }
    }

    SectionCard("Plan route", accent = EnergyCyan, icon = Icons.Filled.Directions) {
        Text(
            "Battery ${s.socPercent ?: "–"}% · ${s.rangeKm ?: "–"} km range now",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            placeholder = { Text("Search an address or place") },
            singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = {
                if (searching) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else if (query.isNotEmpty()) IconButton(onClick = { query = ""; results = emptyList(); searchMessage = null }) { Icon(Icons.Filled.Close, "Clear search") }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { search() }),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        results.forEach { r ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .clickable { results = emptyList(); query = r.label; vm.planRoute(r) }
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Place, null, tint = HeatRed, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(r.label, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        searchMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (vm.routeDestination == null && results.isEmpty()) {
            Text("Or press and hold anywhere on the map to drop a pin.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    val dest = vm.routeDestination ?: return
    SectionCard("To ${dest.label}", accent = HeatRed, icon = Icons.Filled.Place) {
        vm.routeBusy?.let { busy ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text(busy)
            }
        }
        vm.routeError?.let { Text(it, color = accentText(HeatRed)) }
        vm.routePlan?.let { PlanResult(it) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            vm.routePlan?.let { plan ->
                Button(onClick = { navigate(context, plan, dest) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Directions, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Navigate")
                }
            }
            OutlinedButton(onClick = { vm.clearRoute(); query = "" }, modifier = Modifier.weight(1f)) { Text("Clear") }
        }
    }
    if (vm.routePlan != null) {
        Text(
            "How this is worked out: the car's own range estimate, using only 90% of it to allow for speed, hills and air " +
                "conditioning, and keeping ${RoutePlanner.RESERVE_PERCENT}% in reserve on arrival. Charging stops assume you charge to " +
                "${RoutePlanner.CHARGE_TO}%. Charger locations come from OpenStreetMap; check they're working and compatible before relying on them. " +
                "Routes by OSRM. © OpenStreetMap contributors.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun PlanResult(plan: Plan) {
    val r = plan.route
    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Fact("Distance", "${Math.round(r.distanceKm)} km")
        Fact("Driving", formatMinutes(Math.round(r.durationMin).toInt()))
        when (plan) {
            is Plan.Direct -> Fact("On arrival", "≈${plan.arrivePercent}%")
            is Plan.WithStops -> Fact("On arrival", "≈${plan.arrivePercent}%")
            is Plan.NotReachable -> Fact("Stops", "${plan.stops.size}")
        }
    }
    when (plan) {
        is Plan.Direct -> Verdict(BatteryGreen, "You'll make it", "No charging needed. You should arrive with about ${plan.arrivePercent}% (${Math.round(plan.arriveRangeKm)} km) left.")
        is Plan.WithStops -> {
            Verdict(
                WarmOrange,
                if (plan.stops.size == 1) "Charge once on the way" else "Charge ${plan.stops.size} times on the way",
                "Your ${plan.startPercent}% (${plan.startRangeKm.toInt()} km) isn't enough with a safe margin. Suggested stops:",
            )
            plan.stops.forEachIndexed { i, st -> StopRow(i + 1, st) }
        }
        is Plan.NotReachable -> {
            Verdict(
                HeatRed, "Can't plan this trip safely",
                if (plan.stops.isEmpty()) "No public chargers were found within reach along this route. Charge before leaving, or pick a different route."
                else "After the stops below there's a stretch of about ${Math.round(plan.route.distanceKm - plan.stuckAtKm)} km with no charger found within reach. Charge fully before leaving and check a charging app for that stretch.",
            )
            plan.stops.forEachIndexed { i, st -> StopRow(i + 1, st) }
        }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Verdict(color: Color, title: String, text: String) {
    val dark = LocalDarkTheme.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(color.copy(alpha = if (dark) 0.2f else 0.12f)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = accentText(color))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun StopRow(n: Int, st: RoutePlanner.Stop) {
    val c = st.charger.charger
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.size(28.dp).background(BatteryGreen, CircleShape), contentAlignment = Alignment.Center) {
            Text("$n", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(c.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val details = listOfNotNull(
                "after ${Math.round(st.charger.alongKm)} km",
                c.powerKw?.let { "${Math.round(it)} kW" + if (it >= 50) " fast" else "" },
                c.operator,
                st.charger.offRouteKm.takeIf { it >= 0.3 }?.let { "${oneDecimal(it)} km off route" },
            ).joinToString(" · ")
            Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Arrive with ≈${st.arrivePercent}%, charge to ${st.chargeToPercent}%", style = MaterialTheme.typography.bodySmall, color = accentText(BatteryGreen))
        }
        Icon(Icons.Filled.EvStation, null, tint = accentText(BatteryGreen), modifier = Modifier.size(22.dp))
    }
}

// ---------------------------------------------------------------- map

private const val ROUTE_STYLE = "https://tiles.openfreemap.org/styles/liberty"

@Composable
private fun RouteMap(vm: AppViewModel, s: VehicleStatus, modifier: Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    val onPick by rememberUpdatedState<(RoutePlanner.LatLon) -> Unit> { p ->
        scope.launch {
            val label = placeName(context, p) ?: String.format(Locale.US, "%.5f, %.5f", p.lat, p.lon)
            vm.planRoute(AppViewModel.RouteDestination(label, p))
        }
    }
    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).apply { onCreate(null) }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        mapView.onStart(); mapView.onResume()
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs); mapView.onPause(); mapView.onStop(); mapView.onDestroy() }
    }

    LaunchedEffect(Unit) {
        mapView.getMapAsync { m ->
            m.uiSettings.isLogoEnabled = false
            m.uiSettings.isAttributionEnabled = false
            val start = s.location
            m.cameraPosition = CameraPosition.Builder()
                .target(if (start != null) LatLng(start.latitude, start.longitude) else LatLng(35.9, 14.45))
                .zoom(if (start != null) 10.0 else 8.0).build()
            m.addOnMapLongClickListener { ll -> onPick(RoutePlanner.LatLon(ll.latitude, ll.longitude)); true }
            m.setStyle(Style.Builder().fromUri(ROUTE_STYLE)) { st ->
                st.getLayer("building-3d")?.setProperties(PropertyFactory.visibility(Property.NONE))
                st.addSource(GeoJsonSource("route"))
                st.addLayer(LineLayer("route-casing", "route").withProperties(
                    PropertyFactory.lineColor("#FFFFFF"), PropertyFactory.lineWidth(9f),
                    PropertyFactory.lineCap(Property.LINE_CAP_ROUND), PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                ))
                st.addLayer(LineLayer("route-line", "route").withProperties(
                    PropertyFactory.lineColor("#0A84FF"), PropertyFactory.lineWidth(5.5f),
                    PropertyFactory.lineCap(Property.LINE_CAP_ROUND), PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                ))
                st.addSource(GeoJsonSource("chargers"))
                st.addLayer(CircleLayer("chargers-dot", "chargers").withProperties(
                    PropertyFactory.circleRadius(4f), PropertyFactory.circleColor("#8E8E93"),
                    PropertyFactory.circleStrokeWidth(1.5f), PropertyFactory.circleStrokeColor("#FFFFFF"),
                ))
                st.addSource(GeoJsonSource("stops"))
                st.addLayer(CircleLayer("stops-dot", "stops").withProperties(
                    PropertyFactory.circleRadius(10f), PropertyFactory.circleColor("#34C759"),
                    PropertyFactory.circleStrokeWidth(3f), PropertyFactory.circleStrokeColor("#FFFFFF"),
                ))
                st.addSource(GeoJsonSource("car"))
                st.addLayer(CircleLayer("car-dot", "car").withProperties(
                    PropertyFactory.circleRadius(8f), PropertyFactory.circleColor("#0A84FF"),
                    PropertyFactory.circleStrokeWidth(3f), PropertyFactory.circleStrokeColor("#FFFFFF"),
                ))
                st.addSource(GeoJsonSource("dest"))
                st.addLayer(CircleLayer("dest-dot", "dest").withProperties(
                    PropertyFactory.circleRadius(9f), PropertyFactory.circleColor("#FF3B30"),
                    PropertyFactory.circleStrokeWidth(3f), PropertyFactory.circleStrokeColor("#FFFFFF"),
                ))
                style = st
            }
            map = m
        }
    }

    // Draw the car, destination, route, chargers and stops whenever they change.
    val plan = vm.routePlan
    val dest = vm.routeDestination
    val chargers = vm.routeChargers
    LaunchedEffect(map, style, plan, dest, chargers, s.location) {
        val m = map ?: return@LaunchedEffect
        val st = style ?: return@LaunchedEffect
        val empty = FeatureCollection.fromFeatures(emptyList<Feature>())
        st.getSourceAs<GeoJsonSource>("car")?.setGeoJson(s.location?.let { Point.fromLngLat(it.longitude, it.latitude) }?.let { FeatureCollection.fromFeature(Feature.fromGeometry(it)) } ?: empty)
        st.getSourceAs<GeoJsonSource>("dest")?.setGeoJson(dest?.let { FeatureCollection.fromFeature(Feature.fromGeometry(Point.fromLngLat(it.position.lon, it.position.lat))) } ?: empty)
        st.getSourceAs<GeoJsonSource>("route")?.setGeoJson(
            plan?.let { p -> FeatureCollection.fromFeature(Feature.fromGeometry(LineString.fromLngLats(p.route.points.map { Point.fromLngLat(it.lon, it.lat) }))) } ?: empty,
        )
        st.getSourceAs<GeoJsonSource>("chargers")?.setGeoJson(
            FeatureCollection.fromFeatures(chargers.map { Feature.fromGeometry(Point.fromLngLat(it.charger.position.lon, it.charger.position.lat)) }),
        )
        val stops = when (plan) { is Plan.WithStops -> plan.stops; is Plan.NotReachable -> plan.stops; else -> emptyList() }
        st.getSourceAs<GeoJsonSource>("stops")?.setGeoJson(
            FeatureCollection.fromFeatures(stops.map { Feature.fromGeometry(Point.fromLngLat(it.charger.charger.position.lon, it.charger.charger.position.lat)) }),
        )
        // Fit the whole trip on screen.
        val pts = plan?.route?.points ?: listOfNotNull(dest?.position, s.location?.let { RoutePlanner.LatLon(it.latitude, it.longitude) })
        if (pts.size >= 2) {
            val b = LatLngBounds.Builder()
            pts.forEach { b.include(LatLng(it.lat, it.lon)) }
            runCatching { m.animateCamera(CameraUpdateFactory.newLatLngBounds(b.build(), 80), 800) }
        } else if (pts.size == 1) {
            m.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(pts[0].lat, pts[0].lon), 12.0), 800)
        }
    }

    Box(modifier.clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
        Text(
            "© OpenFreeMap © OpenStreetMap contributors",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF333333),
            modifier = Modifier.align(Alignment.BottomEnd)
                .background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(topStart = 8.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

// ---------------------------------------------------------------- helpers

/** Address search with the phone's built-in geocoder. */
private suspend fun searchPlaces(context: Context, query: String): List<AppViewModel.RouteDestination> = withContext(Dispatchers.IO) {
    try {
        if (!Geocoder.isPresent()) return@withContext emptyList()
        @Suppress("DEPRECATION")
        Geocoder(context, Locale.getDefault()).getFromLocationName(query, 5).orEmpty().map { a ->
            val label = (0..a.maxAddressLineIndex).joinToString(", ") { a.getAddressLine(it) }.ifBlank { a.featureName ?: query }
            AppViewModel.RouteDestination(label, RoutePlanner.LatLon(a.latitude, a.longitude))
        }
    } catch (e: Exception) {
        emptyList()
    }
}

/** A short name for a point picked on the map. */
private suspend fun placeName(context: Context, p: RoutePlanner.LatLon): String? = withContext(Dispatchers.IO) {
    try {
        if (!Geocoder.isPresent()) return@withContext null
        @Suppress("DEPRECATION")
        Geocoder(context, Locale.getDefault()).getFromLocation(p.lat, p.lon, 1)?.firstOrNull()?.getAddressLine(0)
    } catch (e: Exception) {
        null
    }
}

/** Opens Google Maps with the charging stops as waypoints (or any maps app with just the destination). */
private fun navigate(context: Context, plan: Plan, dest: AppViewModel.RouteDestination) {
    val stops = when (plan) { is Plan.WithStops -> plan.stops; is Plan.NotReachable -> plan.stops; else -> emptyList() }
    val waypoints = stops.joinToString("%7C") { String.format(Locale.US, "%.6f,%.6f", it.charger.charger.position.lat, it.charger.charger.position.lon) }
    val url = String.format(Locale.US, "https://www.google.com/maps/dir/?api=1&destination=%.6f,%.6f&travelmode=driving", dest.position.lat, dest.position.lon) +
        if (waypoints.isNotEmpty()) "&waypoints=$waypoints" else ""
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        val geo = Uri.parse(String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f", dest.position.lat, dest.position.lon, dest.position.lat, dest.position.lon))
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, geo).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
