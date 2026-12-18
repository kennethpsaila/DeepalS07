package com.deepalhome.app.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepalhome.app.R
import com.deepalhome.app.ui.theme.BatteryGreen
import com.deepalhome.app.ui.theme.HeatRed
import com.deepalhome.app.ui.theme.LocalDarkTheme
import com.deepalhome.app.ui.theme.WarmOrange
import kotlin.math.PI
import kotlin.math.sin

/*
 * Where things are in the built-in car photo (res/drawable-nodpi/home_car.webp, 1400 × 675),
 * as fractions of its width and height. Measured on the cut-out.
 */
private const val PHOTO_ASPECT = 1400f / 675f
private val PORT = Offset(0.714f, 0.37f)           // charge flap on the rear wing
private val BAND_FRONT_TOP = Offset(0.20f, 0.60f) // battery pack: a band along the floor between the wheels
private val BAND_REAR_TOP = Offset(0.565f, 0.73f)
private const val BAND_THICK = 0.068f
// X-ray battery pack inside the floor: near bottom edge (front, rear), height, and the depth direction into the car.
private val PACK_NEAR_FRONT = Offset(0.21f, 0.575f)
private val PACK_NEAR_REAR = Offset(0.578f, 0.705f)
private const val PACK_HEIGHT = 0.085f
private val PACK_DEPTH = Offset(-0.022f, -0.05f)
private val CABLE_START = Offset(1.03f, 1.02f)     // the cable comes in from the charger off to the bottom right
private val CABLE_C1 = Offset(0.97f, 0.62f)
private val CABLE_C2 = Offset(0.80f, 0.40f)

private val EnergyA = Color(0xFF4F86C6)
private val EnergyB = Color(0xFF8FD3FF)

/**
 * The charging scene: your car (the built-in photo), a glowing battery pack along its floor
 * that fills up cell by cell with light running through it, energy flowing down the cable
 * into the charge port, a ring pulsing out from the port, sparks rising from the battery and
 * a soft glow under the car. Calm and still when not charging.
 */
@Composable
fun ChargingScene(
    soc: Int?,
    charging: Boolean,
    plugged: Boolean,
    modifier: Modifier = Modifier,
    showPercent: Boolean = true,
    /** See-through car with the battery pack visible inside. On while the cable is plugged in. */
    xray: Boolean = plugged,
) {
    val dark = LocalDarkTheme.current
    val t = rememberInfiniteTransition(label = "scene")
    val flow by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "flow")
    val sweep by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing)), label = "sweep")
    val ring by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "ring")
    val breathe by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "breathe")
    val spark by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "spark")

    // Fill the battery up from empty when the scene appears, then follow the real level.
    val fill = remember { Animatable(0f) }
    LaunchedEffect(soc) { fill.animateTo(((soc ?: 0) / 100f).coerceIn(0f, 1f), tween(1800, easing = FastOutSlowInEasing)) }
    val shownPercent = (fill.value * 100).toInt()

    val cellColor = when {
        soc == null -> Color(0xFF9AA8B6)
        soc < 20 -> HeatRed
        soc < 35 -> WarmOrange
        else -> BatteryGreen
    }
    val xr by animateFloatAsState(if (xray) 1f else 0f, tween(900), label = "xray")
    val glowAlpha by animateFloatAsState(if (charging) 0.22f + 0.18f * breathe else if (plugged) 0.12f else 0.06f, label = "glow")

    androidx.compose.foundation.layout.Column(modifier) {
    if (showPercent) {
        androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (!xray) {
                Text("$shownPercent", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = if (dark) Color.White else Color(0xFF0E1A2B))
                Text("%", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = if (dark) Color(0xFFAEB7C4) else Color(0xFF55606F), modifier = Modifier.padding(top = 10.dp, start = 2.dp))
            }
            if (charging || xray) {
                Text(
                    if (charging) "⚡ Charging" else "Plugged in", fontSize = 15.sp, fontWeight = FontWeight.Medium,
                    color = com.deepalhome.app.ui.theme.Charging, modifier = Modifier.padding(start = if (xray) 0.dp else 8.dp),
                )
            }
            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            if (xray) {
                // The percentage, top right above the car: battery green on a see-through frosted pill.
                val pctColor = if (cellColor == BatteryGreen) Color(0xFF22C55E) else cellColor
                Box(
                    Modifier
                        .background(Color.White.copy(alpha = if (dark) 0.10f else 0.45f), androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                        .border(1.dp, Color.White.copy(alpha = if (dark) 0.15f else 0.7f), androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 0.dp),
                ) {
                    Text("$shownPercent%", fontSize = 46.sp, fontWeight = FontWeight.Bold, color = pctColor.copy(alpha = 0.92f))
                }
            }
        }
    }
    Box(Modifier.fillMaxWidth().aspectRatio(PHOTO_ASPECT).semantics {
        contentDescription = "Your car, battery ${soc ?: "unknown"} percent" + if (charging) ", charging" else ""
    }) {
        // 1. Soft glow on the ground under the car (behind the photo).
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.43f, size.height * 0.86f)
            drawOval(
                Brush.radialGradient(listOf(EnergyA.copy(alpha = glowAlpha), Color.Transparent), center = c, radius = size.width * 0.42f),
                topLeft = Offset(c.x - size.width * 0.46f, c.y - size.height * 0.16f),
                size = Size(size.width * 0.92f, size.height * 0.32f),
            )
        }

        // 2. The car: the normal photo, cross-fading to a blue glass version while plugged in.
        Image(
            painterResource(R.drawable.home_car), contentDescription = null, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().alpha(1f - xr),
        )
        if (xr > 0.01f) Image(
            painterResource(R.drawable.home_car_glass), contentDescription = null, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().alpha(xr),
        )

        // 2b. The battery as one block in the floor, filling green from the front.
        if (xr > 0.01f) Canvas(Modifier.fillMaxSize().alpha(xr)) {
            drawBatteryBlock(fill.value, charging, cellColor, breathe, sweep, spark, dark)
        }

        // 3. Battery, cable, energy, port ring and sparks on top.
        Canvas(Modifier.fillMaxSize()) {
            fun P(o: Offset) = Offset(o.x * size.width, o.y * size.height)
            val w = size.width
            val h = size.height

            // ---- battery pack band (a slanted glass strip following the car's floor), when not in X-ray
            val ft = P(BAND_FRONT_TOP)
            val rt = P(BAND_REAR_TOP)
            val thick = BAND_THICK * h
            val band = Path().apply {
                moveTo(ft.x, ft.y); lineTo(rt.x, rt.y); lineTo(rt.x, rt.y + thick); lineTo(ft.x, ft.y + thick); close()
            }
            fun along(f: Float, down: Float = 0f) = Offset(ft.x + (rt.x - ft.x) * f, ft.y + (rt.y - ft.y) * f + thick * down)
            if (xr < 0.99f) clipPath(band) {
                drawPath(band, Color.White.copy(alpha = (if (dark) 0.12f else 0.45f) * (1f - xr)))
                val cells = 12
                val gap = 0.012f
                val lit = fill.value * cells
                for (i in 0 until cells) {
                    val amount = (lit - i).coerceIn(0f, 1f)
                    if (amount <= 0f) continue
                    val a = i / cells.toFloat() + gap / 2
                    val b = a + (1f / cells - gap) * amount
                    val topCell = charging && i == lit.toInt().coerceAtMost(cells - 1)
                    val col = lerp(cellColor, EnergyB, 0.25f * (i / cells.toFloat()))
                    val p = Path().apply {
                        val p1 = along(a, 0.15f); val p2 = along(b, 0.15f); val p3 = along(b, 0.85f); val p4 = along(a, 0.85f)
                        moveTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); lineTo(p4.x, p4.y); close()
                    }
                    drawPath(p, col.copy(alpha = (if (topCell) 0.45f + 0.55f * breathe else 0.95f) * (1f - xr)))
                }
                if (charging) {
                    // light sweeping through the charged part
                    val sx = along(fill.value * sweep).x
                    drawRect(
                        Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.85f), Color.Transparent), startX = sx - w * 0.05f, endX = sx + w * 0.05f),
                        topLeft = Offset(ft.x, ft.y - thick), size = Size(rt.x - ft.x, rt.y - ft.y + thick * 3),
                    )
                }
            }
            if (xr < 0.99f) drawPath(band, Color.White.copy(alpha = (if (dark) 0.3f else 0.85f) * (1f - xr)), style = Stroke(1.2.dp.toPx()))

            // ---- sparks rising from the battery while charging
            if (charging && xr < 0.5f) {
                for (k in 0 until 9) {
                    val phase = (spark + k / 9f) % 1f
                    val base = along(0.08f + 0.84f * ((k * 0.37f) % 1f) * fill.value.coerceAtLeast(0.2f))
                    val y = base.y - phase * h * 0.16f
                    val x = base.x + sin((phase * 2 * PI + k).toFloat()) * w * 0.006f
                    val alpha = sin((phase * PI).toFloat())
                    drawCircle(EnergyB.copy(alpha = alpha * 0.9f), radius = w * (0.0035f + 0.002f * (k % 3)), center = Offset(x, y))
                }
            }

            // ---- charging cable into the port
            if (plugged) {
                val s0 = P(CABLE_START); val c1 = P(CABLE_C1); val c2 = P(CABLE_C2); val port = P(PORT)
                val cable = Path().apply { moveTo(s0.x, s0.y); cubicTo(c1.x, c1.y, c2.x, c2.y, port.x, port.y) }
                drawPath(cable, Color(0xFF1C2230), style = Stroke(w * 0.014f, cap = StrokeCap.Round))
                drawPath(cable, Color.White.copy(alpha = 0.18f), style = Stroke(w * 0.004f, cap = StrokeCap.Round))
                if (charging) {
                    // energy pulses travelling up the cable
                    for (i in 0 until 6) {
                        val u = (flow + i / 6f) % 1f
                        val pt = bezier(s0, c1, c2, port, u)
                        val r = w * 0.012f
                        drawCircle(Brush.radialGradient(listOf(EnergyB.copy(alpha = 0.9f), Color.Transparent), center = pt, radius = r * 2.2f), radius = r * 2.2f, center = pt)
                        drawCircle(Color.White, radius = r * 0.45f, center = pt)
                    }
                    // ring pulsing out of the port
                    val rr = w * (0.015f + 0.05f * ring)
                    drawCircle(EnergyB.copy(alpha = (1f - ring) * 0.8f), radius = rr, center = port, style = Stroke(w * 0.004f))
                }
                // the plug head and a glowing port light
                drawCircle(Brush.radialGradient(listOf((if (charging) EnergyB else BatteryGreen).copy(alpha = if (charging) 0.55f + 0.45f * breathe else 0.5f), Color.Transparent), center = port, radius = w * 0.03f), radius = w * 0.03f, center = port)
                drawCircle(Color(0xFF1C2230), radius = w * 0.011f, center = port)
                drawCircle(if (charging) EnergyB else BatteryGreen, radius = w * 0.005f, center = port)
            }
        }

    }
    }
}

/**
 * The battery as one solid block in the car's floor, like the car's own screen: the charged
 * part is green (from the front), the rest white. While charging, the green edge glows and
 * moves gently, light sweeps along the green part and sparks rise from it.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBatteryBlock(
    fill: Float, charging: Boolean, cellColor: Color, breathe: Float, sweep: Float, phase: Float, dark: Boolean,
) {
    val w = size.width
    val h = size.height
    fun P(o: Offset) = Offset(o.x * w, o.y * h)
    fun lerpO(a: Offset, b: Offset, t: Float) = Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
    fun quad(a: Offset, b: Offset, c: Offset, d: Offset) = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close() }
    val nf = P(PACK_NEAR_FRONT); val nr = P(PACK_NEAR_REAR)
    val up = Offset(0f, -PACK_HEIGHT * h)
    val dep = Offset(PACK_DEPTH.x * w, PACK_DEPTH.y * h)
    val nfT = nf + up; val nrT = nr + up

    // the empty block: white, slightly see-through
    val emptyTop = if (dark) Color(0xFFDDE6F2).copy(alpha = 0.75f) else Color.White.copy(alpha = 0.95f)
    val emptySide = if (dark) Color(0xFFC6D2E2).copy(alpha = 0.75f) else Color(0xFFF1F4F8).copy(alpha = 0.95f)
    drawPath(quad(nfT, nrT, nrT + dep, nfT + dep), emptyTop)
    drawPath(quad(nf, nr, nrT, nfT), emptySide)

    // the charged part, with a gently moving front edge while charging
    val wobble = if (charging) sin(phase * 2 * PI * 2).toFloat() * 0.006f else 0f
    val f = (fill + wobble).coerceIn(0f, 1f)
    if (f > 0f) {
        val e = lerpO(nf, nr, f); val eT = lerpO(nfT, nrT, f)
        val green = if (cellColor == BatteryGreen) Color(0xFF22C55E) else cellColor
        val greenTop = lerp(green, Color.White, 0.4f)
        val side = quad(nf, e, eT, nfT)
        drawPath(side, Brush.verticalGradient(listOf(greenTop, green), startY = nfT.y, endY = nf.y))
        drawPath(quad(nfT, eT, eT + dep, nfT + dep), greenTop)
        // subtle module lines
        for (k in 1 until 10) {
            val t = k / 10f
            if (t >= f) break
            val a = lerpO(nf, nr, t); val b = lerpO(nfT, nrT, t)
            drawLine(Color.White.copy(alpha = 0.18f), a, b, strokeWidth = 1.dp.toPx())
        }
        if (charging) {
            // light sweeping through the green part
            val x = nf.x + (e.x - nf.x) * sweep
            clipPath(side) {
                drawRect(
                    Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.7f), Color.Transparent), startX = x - w * 0.04f, endX = x + w * 0.04f),
                    topLeft = Offset(nf.x, nrT.y - h * 0.3f), size = Size(e.x - nf.x, h * 0.6f),
                )
            }
            // the glowing front edge where new energy is arriving
            drawLine(Color.White.copy(alpha = 0.5f + 0.5f * breathe), e, eT, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFB9F5CF).copy(alpha = 0.7f * breathe), Color.Transparent), center = lerpO(e, eT, 0.5f), radius = w * 0.05f), radius = w * 0.05f, center = lerpO(e, eT, 0.5f))
            // sparks rising from the green part
            for (k in 0 until 7) {
                val u = (phase + k / 7f) % 1f
                val base = lerpO(nfT, eT, (0.1f + 0.8f * ((k * 0.37f) % 1f)))
                val y = base.y - u * h * 0.14f
                drawCircle(Color(0xFFB9F5CF).copy(alpha = sin((u * PI).toFloat()) * 0.9f), radius = w * 0.004f, center = Offset(base.x + sin((u * 6 + k).toDouble()).toFloat() * w * 0.005f, y))
            }
        }
    }
    val edge = Color.White.copy(alpha = if (dark) 0.5f else 0.9f)
    drawPath(quad(nfT, nrT, nrT + dep, nfT + dep), edge, style = Stroke(1.dp.toPx()))
    drawPath(quad(nf, nr, nrT, nfT), edge, style = Stroke(1.dp.toPx()))
}

private fun bezier(p0: Offset, p1: Offset, p2: Offset, p3: Offset, t: Float): Offset {
    val a = 1 - t
    return Offset(
        a * a * a * p0.x + 3 * a * a * t * p1.x + 3 * a * t * t * p2.x + t * t * t * p3.x,
        a * a * a * p0.y + 3 * a * a * t * p1.y + 3 * a * t * t * p2.y + t * t * t * p3.y,
    )
}

