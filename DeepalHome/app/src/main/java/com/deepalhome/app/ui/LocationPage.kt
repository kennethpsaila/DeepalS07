package com.deepalhome.app.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.location.Geocoder
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.deepalhome.app.api.CarLocation
import com.deepalhome.app.api.VehicleStatus
import com.deepalhome.app.data.CarState
import com.deepalhome.app.ui.theme.Caution
import com.deepalhome.app.ui.theme.LocalDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Point
import java.util.Locale

val LocationTeal = com.deepalhome.app.ui.theme.TealAccent

/**
 * Where the car is: a map you can pan and zoom, the street address, and buttons to
 * navigate there with Google Maps, Waze or any other maps app.
 * Phone upright: map on top, details below. Tablet or phone sideways: map left, details right.
 */
@Composable
fun LocationPage(vm: AppViewModel, car: CarState, s: VehicleStatus, settings: com.deepalhome.app.data.AppSettings) {
    val threeD = settings.mapThreeD
    val setThreeD: (Boolean) -> Unit = { vm.updateSettings(settings.copy(mapThreeD = it)) }
    val loc = s.location
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = if (windowSize.compact) 12.dp else 16.dp, vertical = 8.dp).padding(bottom = LocalBottomInset.current)) {
        val sideBySide = maxWidth >= 700.dp && maxWidth > maxHeight * 1.1f
        if (sideBySide) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                MapPanel(loc, threeD, setThreeD, Modifier.weight(1.5f).fillMaxSize())
                Column(
                    Modifier.weight(1f).fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) { LocationDetails(vm, car, s, loc) }
            }
        } else {
            // The map doesn't scroll with the page, so dragging it moves the map, not the page.
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MapPanel(loc, threeD, setThreeD, Modifier.fillMaxWidth().weight(if (loc != null) 0.48f else 0.3f))
                Column(
                    Modifier.fillMaxWidth().weight(0.52f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) { LocationDetails(vm, car, s, loc) }
            }
        }
    }
}

// ---------------------------------------------------------------- map

@Composable
private fun MapPanel(loc: CarLocation?, threeD: Boolean, onThreeD: (Boolean) -> Unit, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        if (loc == null) {
            Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Map, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.height(8.dp))
                Text("No position from the car yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            CarMap(loc, threeD, onThreeD, Modifier.fillMaxSize())
        }
    }
}

/** OpenFreeMap's free vector map (OpenStreetMap data), which includes building heights for 3D. */
private const val MAP_STYLE = "https://tiles.openfreemap.org/styles/liberty"
private const val ZOOM = 16.5

/**
 * The live map (MapLibre). 2D looks straight down; 3D tilts the view and raises the buildings,
 * like the 3D view in Apple or Google Maps. Pinch to zoom, drag to pan, two-finger twist to rotate.
 */
@Composable
private fun CarMap(loc: CarLocation, threeD: Boolean, onThreeD: (Boolean) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    var recenter by remember { mutableStateOf(0) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).apply { onCreate(null) }
    }

    // Keep the map in step with the screen's lifecycle, and free it when leaving the page.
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
        mapView.onStart()
        mapView.onResume()
        lifecycle.addObserver(obs)
        onDispose {
            lifecycle.removeObserver(obs)
            mapView.onPause(); mapView.onStop(); mapView.onDestroy()
        }
    }

    LaunchedEffect(Unit) {
        mapView.getMapAsync { m ->
            m.uiSettings.isLogoEnabled = false
            m.uiSettings.isAttributionEnabled = false // shown as text below instead
            m.uiSettings.isCompassEnabled = true
            m.cameraPosition = camera(loc, threeD)
            m.setStyle(Style.Builder().fromUri(MAP_STYLE)) { st ->
                // The car: a soft halo and a dot with a white ring.
                st.addSource(GeoJsonSource("car", Point.fromLngLat(loc.longitude, loc.latitude)))
                st.addLayer(
                    CircleLayer("car-halo", "car").withProperties(
                        PropertyFactory.circleRadius(22f),
                        PropertyFactory.circleColor("#30B0C7"),
                        PropertyFactory.circleOpacity(0.22f),
                        PropertyFactory.circlePitchAlignment(Property.CIRCLE_PITCH_ALIGNMENT_MAP),
                    ),
                )
                st.addLayer(
                    CircleLayer("car-dot", "car").withProperties(
                        PropertyFactory.circleRadius(9f),
                        PropertyFactory.circleColor("#0A84FF"),
                        PropertyFactory.circleStrokeWidth(3f),
                        PropertyFactory.circleStrokeColor("#FFFFFF"),
                    ),
                )
                style = st
            }
            map = m
        }
    }

    // New position from the car, or "centre" tapped: move the dot and the view.
    LaunchedEffect(map, style, loc.latitude, loc.longitude, recenter) {
        val m = map ?: return@LaunchedEffect
        val st = style ?: return@LaunchedEffect
        st.getSourceAs<GeoJsonSource>("car")?.setGeoJson(Point.fromLngLat(loc.longitude, loc.latitude))
        m.animateCamera(CameraUpdateFactory.newCameraPosition(camera(loc, threeD)), 700)
    }
    // 2D / 3D switch: tilt the camera and show or hide the raised buildings.
    LaunchedEffect(map, style, threeD) {
        val m = map ?: return@LaunchedEffect
        val st = style ?: return@LaunchedEffect
        st.getLayer("building-3d")?.setProperties(PropertyFactory.visibility(if (threeD) Property.VISIBLE else Property.NONE))
        m.animateCamera(CameraUpdateFactory.newCameraPosition(camera(loc, threeD)), 900)
    }

    Box(modifier) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
        // 2D / 3D toggle, top left.
        Box(
            Modifier.align(Alignment.TopStart).padding(12.dp).width(112.dp)
                .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f), RoundedCornerShape(11.dp))
                .padding(2.dp),
        ) {
            Segmented(listOf("2D", "3D"), if (threeD) 1 else 0, { onThreeD(it == 1) })
        }
        SmallFloatingActionButton(
            onClick = { recenter++ },
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) { Icon(Icons.Filled.MyLocation, "Centre on the car", tint = MaterialTheme.colorScheme.primary) }
        Text(
            "© OpenFreeMap © OpenMapTiles © OpenStreetMap contributors",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF333333),
            modifier = Modifier.align(Alignment.BottomEnd)
                .background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(topStart = 8.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

private fun camera(loc: CarLocation, threeD: Boolean): CameraPosition =
    CameraPosition.Builder()
        .target(LatLng(loc.latitude, loc.longitude))
        .zoom(if (threeD) ZOOM + 0.3 else ZOOM)
        .tilt(if (threeD) 60.0 else 0.0)
        .bearing(if (threeD) 30.0 else 0.0)
        .build()

// ---------------------------------------------------------------- details

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocationDetails(vm: AppViewModel, car: CarState, s: VehicleStatus, loc: CarLocation?) {
    val context = LocalContext.current
    SectionCard("Car location", accent = LocationTeal, icon = Icons.Filled.Place) {
        if (loc == null) {
            Text(
                "Your car hasn't sent its position to the Changan cloud. European cars currently don't report it, " +
                    "so this page will show the map as soon as yours does. Asking the car for fresh data sometimes helps.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = { vm.refresh(askCar = true) }, enabled = !car.refreshing) {
                Icon(Icons.Filled.Sync, null); Spacer(Modifier.width(8.dp)); Text("Ask car for fresh data")
            }
        } else {
            var address by remember(loc.latitude, loc.longitude) { mutableStateOf<String?>(null) }
            LaunchedEffect(loc.latitude, loc.longitude) { address = lookUpAddress(context, loc) }
            Text(address ?: "Looking up the address…", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(coords(loc), color = MaterialTheme.colorScheme.onSurfaceVariant)
            loc.fixEpochSec?.let {
                Text("Position from " + relativeTime(it * 1000), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (s.speedKmh != null && s.speedKmh > 1) {
                Text("The car is moving (${oneDecimal(s.speedKmh)} km/h), so this may be out of date.", color = Caution, style = MaterialTheme.typography.bodySmall)
            }
            Button(
                onClick = { navigateTo(context, loc) },
                colors = ButtonDefaults.buttonColors(containerColor = accentText(LocationTeal)),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Icon(Icons.Filled.Directions, null); Spacer(Modifier.width(8.dp)); Text("Navigate to my car") }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { openInMaps(context, loc) }) {
                    Icon(Icons.Filled.Map, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Open in maps app")
                }
                FilledTonalButton(onClick = { share(context, loc) }) {
                    Icon(Icons.Filled.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Share")
                }
                FilledTonalButton(onClick = { copy(context, loc) }) {
                    Icon(Icons.Filled.ContentCopy, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Copy")
                }
            }
        }
    }
    // Lights and horn, for finding it in a car park.
    FindCarCard(vm, car, showLocation = false)
}

// ---------------------------------------------------------------- helpers

private fun coords(loc: CarLocation) = String.format(Locale.US, "%.6f, %.6f", loc.latitude, loc.longitude)

private fun mapsLink(loc: CarLocation) =
    String.format(Locale.US, "https://www.google.com/maps/search/?api=1&query=%.6f,%.6f", loc.latitude, loc.longitude)

private suspend fun lookUpAddress(context: Context, loc: CarLocation): String? = withContext(Dispatchers.IO) {
    try {
        if (!Geocoder.isPresent()) return@withContext null
        @Suppress("DEPRECATION")
        val a = Geocoder(context, Locale.getDefault()).getFromLocation(loc.latitude, loc.longitude, 1)?.firstOrNull()
            ?: return@withContext null
        (0..a.maxAddressLineIndex).mapNotNull { a.getAddressLine(it) }.joinToString(", ").ifBlank { null }
    } catch (ignored: Exception) {
        null
    }
}

private fun start(context: Context, intent: Intent): Boolean = try {
    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
} catch (e: ActivityNotFoundException) { false }

/** Turn-by-turn: Google Maps if installed, else Waze, else directions in the browser. */
private fun navigateTo(context: Context, loc: CarLocation) {
    val lat = loc.latitude
    val lng = loc.longitude
    val google = Intent(Intent.ACTION_VIEW, Uri.parse(String.format(Locale.US, "google.navigation:q=%.6f,%.6f&mode=w", lat, lng)))
        .setPackage("com.google.android.apps.maps")
    if (start(context, google)) return
    val waze = Intent(Intent.ACTION_VIEW, Uri.parse(String.format(Locale.US, "https://waze.com/ul?ll=%.6f,%.6f&navigate=yes", lat, lng)))
        .setPackage("com.waze")
    if (start(context, waze)) return
    start(context, Intent(Intent.ACTION_VIEW, Uri.parse(String.format(Locale.US, "https://www.google.com/maps/dir/?api=1&destination=%.6f,%.6f", lat, lng))))
}

/** Lets you choose any installed maps app. */
private fun openInMaps(context: Context, loc: CarLocation) {
    val geo = Uri.parse(String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f(My Deepal S07)", loc.latitude, loc.longitude, loc.latitude, loc.longitude))
    if (!start(context, Intent.createChooser(Intent(Intent.ACTION_VIEW, geo), "Open the car's location with"))) {
        start(context, Intent(Intent.ACTION_VIEW, Uri.parse(mapsLink(loc))))
    }
}

private fun share(context: Context, loc: CarLocation) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "My car is here: " + mapsLink(loc))
    start(context, Intent.createChooser(send, "Share the car's location"))
}

private fun copy(context: Context, loc: CarLocation) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Car location", coords(loc)))
    Toast.makeText(context, "Coordinates copied", Toast.LENGTH_SHORT).show()
}
