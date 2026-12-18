package com.deepalhome.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EvStation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepalhome.app.api.VehicleStatus
import com.deepalhome.app.ui.theme.BatteryGreen
import com.deepalhome.app.ui.theme.Caution
import com.deepalhome.app.ui.theme.ChargeBlue
import com.deepalhome.app.ui.theme.Danger
import com.deepalhome.app.ui.theme.EnergyCyan
import com.deepalhome.app.ui.theme.Good
import com.deepalhome.app.ui.theme.HeatRed
import com.deepalhome.app.ui.theme.SunYellow
import com.deepalhome.app.ui.theme.WarmOrange

// ---------------------------------------------------------------- battery

/** Ring colours for a state of charge: green when healthy, orange then red when low, blue when charging. */
fun batteryColors(soc: Int?, charging: Boolean): List<Color> = when {
    charging -> listOf(ChargeBlue, EnergyCyan)
    soc == null -> listOf(Color(0xFF9AA8B6), Color(0xFF9AA8B6))
    soc < 20 -> listOf(HeatRed, WarmOrange)
    soc < 35 -> listOf(WarmOrange, SunYellow)
    else -> listOf(BatteryGreen, EnergyCyan)
}

/**
 * The battery as a 270° ring. It fills up when it first appears; while
 * charging a bright spark runs along the filled part and the ring glows.
 */
@Composable
fun AnimatedBatteryRing(
    soc: Int?,
    charging: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    caption: String? = null,
    captionColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val fraction by animateFloatAsState(
        targetValue = if (started) (soc ?: 0).coerceIn(0, 100) / 100f else 0f,
        animationSpec = tween(1400, easing = FastOutSlowInEasing),
        label = "soc",
    )
    val shown = (fraction * 100).toInt()
    val colors = batteryColors(soc, charging)

    val pulse = rememberInfiniteTransition(label = "charging")
    val spark by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "spark")
    val glow by pulse.animateFloat(0.15f, 0.45f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "glow")
    val boltScale by pulse.animateFloat(0.85f, 1.15f, infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bolt")

    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(10.dp)) {
            val strokePx = this.size.minDimension * 0.11f
            if (charging) {
                drawArc(colors.last().copy(alpha = glow), 135f, 270f * fraction, false, style = Stroke(strokePx * 1.9f, cap = StrokeCap.Round))
            }
            drawArc(trackColor, 135f, 270f, false, style = Stroke(strokePx, cap = StrokeCap.Round))
            if (fraction > 0f) {
                drawArc(
                    Brush.sweepGradient(listOf(colors.first(), colors.last(), colors.first())),
                    135f, 270f * fraction, false, style = Stroke(strokePx, cap = StrokeCap.Round),
                )
            }
            if (charging && fraction > 0.02f) {
                val head = 135f + 270f * fraction * spark
                drawArc(Color.White.copy(alpha = 0.85f), head - 8f, 8f, false, style = Stroke(strokePx * 0.55f, cap = StrokeCap.Round))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (charging) {
                Icon(
                    Icons.Filled.Bolt, null, tint = colors.last(),
                    modifier = Modifier.size(22.dp).graphicsLayer { scaleX = boltScale; scaleY = boltScale },
                )
            }
            Text(if (soc == null) "–" else "$shown%", fontSize = (size.value * 0.22f).sp, fontWeight = FontWeight.Bold, color = textColor)
            if (caption != null) Text(caption, style = MaterialTheme.typography.bodySmall, color = captionColor)
        }
    }
}

/**
 * A charging cable from the charger to the battery. While charging, energy
 * dots flow along it; when only plugged in it stays still.
 */
@Composable
fun ChargingFlow(active: Boolean, plugged: Boolean, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    val flow = rememberInfiniteTransition(label = "flow")
    val t by flow.animateFloat(0f, 1f, infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart), label = "t")
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.EvStation, "Charger", tint = if (plugged) ChargeBlue else tint, modifier = Modifier.size(28.dp))
        Canvas(Modifier.weight(1f).height(24.dp).padding(horizontal = 8.dp)) {
            val y = size.height / 2
            drawLine(if (plugged) ChargeBlue.copy(alpha = 0.35f) else trackColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
            if (active) {
                val n = 6
                for (i in 0 until n) {
                    val p = (t + i / n.toFloat()) % 1f
                    val x = p * size.width
                    val fade = 1f - kotlin.math.abs(p - 0.5f) * 1.2f
                    drawCircle(EnergyCyan.copy(alpha = fade.coerceIn(0.2f, 1f)), radius = 5.dp.toPx(), center = Offset(x, y))
                }
            }
        }
        Icon(Icons.Filled.BatteryChargingFull, "Battery", tint = if (active) BatteryGreen else tint, modifier = Modifier.size(28.dp))
    }
}

// ---------------------------------------------------------------- car

/** Which part of the car a command in progress is acting on (it pulses). */
enum class CarPart { DOORS, WINDOWS, TRUNK, LIGHTS }

fun busyPartFor(label: String?): CarPart? {
    val l = label?.lowercase() ?: return null
    return when {
        "boot" in l -> CarPart.TRUNK
        "window" in l -> CarPart.WINDOWS
        "lock" in l -> CarPart.DOORS
        "light" in l || "horn" in l -> CarPart.LIGHTS
        else -> null
    }
}

/**
 * Top view of the car, front at the top. Doors swing open, windows slide
 * down by how far they are open, and the boot and bonnet lift, all animated.
 * Tyres turn red on a pressure alarm. The part a command is acting on pulses.
 */
@Composable
fun AnimatedCar(s: VehicleStatus, busyPart: CarPart?, modifier: Modifier = Modifier, carWidth: Dp = 130.dp) {
    val springSpec = spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
    val doors = (0 until 4).map { i -> animateFloatAsState(if (s.doorsOpen[i]) 1f else 0f, springSpec, label = "door$i").value }
    val windows = (0 until 4).map { i ->
        val target = when {
            s.windowOpenings[i] != null -> (s.windowOpenings[i]!! / 100f).coerceIn(0f, 1f)
            s.windowsOpen[i] -> 0.6f
            else -> 0f
        }
        animateFloatAsState(target, tween(900, easing = FastOutSlowInEasing), label = "window$i").value
    }
    val trunk by animateFloatAsState(if (s.trunkOpen) 1f else 0f, springSpec, label = "trunk")
    val hood by animateFloatAsState(if (s.hoodOpen == true) 1f else 0f, springSpec, label = "hood")
    val pulseT = rememberInfiniteTransition(label = "busy")
    val pulse by pulseT.animateFloat(0.25f, 1f, infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "pulse")

    val body = MaterialTheme.colorScheme.surfaceContainerHighest
    val outline = MaterialTheme.colorScheme.outline
    val glass = EnergyCyan.copy(alpha = 0.35f)
    val open = Caution
    val alarm = Danger
    val tyre = MaterialTheme.colorScheme.onSurfaceVariant
    val lights = SunYellow

    Box(modifier.width(carWidth * 1.9f).height(carWidth * 2.1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.width(carWidth).height(carWidth * 2f)) {
            val w = size.width
            val h = size.height
            drawCar(
                w, h, s, doors, windows, trunk, hood, busyPart, pulse,
                body, outline, glass, open, alarm, tyre, lights,
            )
        }
    }
}

private fun DrawScope.drawCar(
    w: Float, h: Float, s: VehicleStatus,
    doors: List<Float>, windows: List<Float>, trunk: Float, hood: Float,
    busyPart: CarPart?, pulse: Float,
    body: Color, outline: Color, glass: Color, open: Color, alarm: Color, tyre: Color, lights: Color,
) {
    val thin = 2.dp.toPx()
    // Tyres (under the body)
    val tyreW = w * 0.13f
    val tyreH = h * 0.12f
    listOf(Offset(-tyreW * 0.45f, h * 0.17f), Offset(w - tyreW * 0.55f, h * 0.17f), Offset(-tyreW * 0.45f, h * 0.71f), Offset(w - tyreW * 0.55f, h * 0.71f))
        .forEachIndexed { i, o ->
            drawRoundRect(if (s.tyres[i].alarm) alarm else tyre, o, Size(tyreW, tyreH), CornerRadius(tyreW * 0.4f))
        }

    // Headlight glow while lights/horn command runs
    if (busyPart == CarPart.LIGHTS) {
        drawCircle(lights.copy(alpha = 0.55f * pulse), radius = w * 0.22f, center = Offset(w * 0.22f, h * 0.02f))
        drawCircle(lights.copy(alpha = 0.55f * pulse), radius = w * 0.22f, center = Offset(w * 0.78f, h * 0.02f))
    }

    // Body
    val r = CornerRadius(w * 0.32f)
    drawRoundRect(body, Offset.Zero, Size(w, h), r)
    drawRoundRect(outline, Offset.Zero, Size(w, h), r, style = Stroke(thin))

    // Bonnet: lifts forward when open
    val hoodLift = hood * h * 0.05f
    val hoodColor = if (hood > 0.01f) open.copy(alpha = 0.25f + 0.5f * hood) else outline.copy(alpha = 0.5f)
    drawRoundRect(hoodColor, Offset(w * 0.12f, h * 0.05f - hoodLift), Size(w * 0.76f, h * 0.16f), CornerRadius(w * 0.12f))

    // Windscreen, roof, rear window
    drawRoundRect(glass, Offset(w * 0.14f, h * 0.24f), Size(w * 0.72f, h * 0.12f), CornerRadius(w * 0.06f))
    drawRoundRect(outline.copy(alpha = 0.25f), Offset(w * 0.18f, h * 0.38f), Size(w * 0.64f, h * 0.31f), CornerRadius(w * 0.06f))
    drawRoundRect(glass, Offset(w * 0.18f, h * 0.71f), Size(w * 0.64f, h * 0.1f), CornerRadius(w * 0.06f))

    // Boot / tailgate: lifts backwards out of the body when open
    val trunkOut = trunk * h * 0.07f
    val trunkBusy = busyPart == CarPart.TRUNK
    val trunkColor = when {
        trunk > 0.01f -> open.copy(alpha = 0.35f + 0.55f * trunk)
        trunkBusy -> open.copy(alpha = 0.3f * pulse + 0.1f)
        else -> outline.copy(alpha = 0.5f)
    }
    drawRoundRect(trunkColor, Offset(w * 0.12f, h * 0.84f + trunkOut), Size(w * 0.76f, h * 0.12f), CornerRadius(w * 0.1f))
    if (trunk > 0.01f) {
        // hinge struts
        drawLine(open, Offset(w * 0.2f, h * 0.84f), Offset(w * 0.2f, h * 0.84f + trunkOut), strokeWidth = thin)
        drawLine(open, Offset(w * 0.8f, h * 0.84f), Offset(w * 0.8f, h * 0.84f + trunkOut), strokeWidth = thin)
    }

    // Doors (driver = front left) swing outwards on their front hinge; windows slide down inside them
    val doorThick = w * 0.07f
    val doorLen = h * 0.15f
    for (i in 0 until 4) {
        val left = i % 2 == 0
        val top = if (i < 2) h * 0.38f else h * 0.545f
        val hingeX = if (left) doorThick / 2 else w - doorThick / 2
        val angle = (if (left) 1f else -1f) * 58f * doors[i]
        val doorsBusy = busyPart == CarPart.DOORS
        val doorColor = when {
            doors[i] > 0.01f -> open
            doorsBusy -> open.copy(alpha = 0.35f + 0.5f * pulse)
            else -> outline
        }
        rotate(angle, pivot = Offset(hingeX, top)) {
            drawRoundRect(doorColor, Offset(hingeX - doorThick / 2, top), Size(doorThick, doorLen), CornerRadius(doorThick / 2))
            // Window strip inside the door
            val gx = if (left) hingeX + doorThick * 0.9f else hingeX - doorThick * 1.6f
            val gh = doorLen - 10.dp.toPx()
            val openPart = gh * windows[i]
            val winBusy = busyPart == CarPart.WINDOWS
            drawRoundRect(
                if (winBusy) glass.copy(alpha = 0.3f + 0.5f * pulse) else glass,
                Offset(gx, top + 5.dp.toPx() + openPart), Size(doorThick * 0.7f, gh - openPart), CornerRadius(3.dp.toPx()),
            )
            if (windows[i] > 0.01f) {
                drawRoundRect(open.copy(alpha = 0.55f), Offset(gx, top + 5.dp.toPx()), Size(doorThick * 0.7f, openPart), CornerRadius(3.dp.toPx()))
            }
        }
    }
}

/** A padlock whose shackle lifts and swings open when the car is unlocked. */
@Composable
fun LockBadge(locked: Boolean, busy: Boolean, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val openness by animateFloatAsState(
        if (locked) 0f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "shackle",
    )
    val pulseT = rememberInfiniteTransition(label = "lockBusy")
    val pulse by pulseT.animateFloat(1f, 1.12f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "lockPulse")
    val color = if (locked) Good else Caution
    Canvas(modifier.size(size).graphicsLayer { if (busy) { scaleX = pulse; scaleY = pulse } }) {
        val w = this.size.width
        val h = this.size.height
        val bodyTop = h * 0.45f
        drawRoundRect(color, Offset(w * 0.15f, bodyTop), Size(w * 0.7f, h * 0.5f), CornerRadius(w * 0.12f))
        drawCircle(Color.White, radius = w * 0.07f, center = Offset(w * 0.5f, bodyTop + h * 0.22f))
        val lift = openness * h * 0.12f
        rotate(-25f * openness, pivot = Offset(w * 0.3f, bodyTop)) {
            drawArc(
                color, 180f, 180f, false,
                topLeft = Offset(w * 0.3f, h * 0.12f - lift), size = Size(w * 0.4f, h * 0.5f),
                style = Stroke(w * 0.1f, cap = StrokeCap.Round),
            )
        }
    }
}

/** An icon that spins while [spinning] (for example the fan while the air conditioning runs). */
@Composable
fun SpinningIcon(icon: ImageVector, spinning: Boolean, tint: Color, modifier: Modifier = Modifier, size: Dp = 32.dp) {
    val spin = rememberInfiniteTransition(label = "spin")
    val angle by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "angle")
    Icon(icon, null, tint = tint, modifier = modifier.size(size).graphicsLayer { rotationZ = if (spinning) angle else 0f })
}

/** Rising heat waves above a heated seat level (0 = none). */
@Composable
fun HeatWaves(level: Int?, modifier: Modifier = Modifier) {
    val lv = (level ?: 0).coerceIn(0, 3)
    if (lv == 0) { Spacer(modifier.size(24.dp)); return }
    val rise = rememberInfiniteTransition(label = "heat")
    val t by rise.animateFloat(0f, 1f, infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart), label = "rise")
    Canvas(modifier.size(24.dp)) {
        for (i in 0 until lv) {
            val x = size.width * (0.25f + 0.25f * i)
            val y = size.height * (1f - t)
            drawLine(HeatRed.copy(alpha = 1f - t), Offset(x, y + size.height * 0.35f), Offset(x, y), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}
