package com.deepalhome.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepalhome.app.ui.theme.BatteryGreen
import com.deepalhome.app.ui.theme.EnergyCyan
import com.deepalhome.app.ui.theme.HeatRed
import com.deepalhome.app.ui.theme.LocalDarkTheme
import com.deepalhome.app.ui.theme.WarmOrange
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ======================================================================= seats

val HeatColors = listOf(WarmOrange, HeatRed)
val CoolColors = listOf(EnergyCyan, Color(0xFF007AFF))

/**
 * A seat with a three-bar level meter beside it. Each tap steps Off → 1 → 2 → 3 → Off.
 * Bars are orange-red for heating and blue for cooling.
 */
@Composable
fun SeatTile(
    label: String,
    level: Int?,
    cooling: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    mirror: Boolean = false,
    onLevel: (Int) -> Unit,
) {
    val lv = (level ?: 0).coerceIn(0, 3)
    val colors = if (cooling) CoolColors else HeatColors
    val dark = LocalDarkTheme.current
    val empty = if (dark) Color(0xFF3A3A3C) else Color(0xFFE5E5EA)
    val seatColor = if (lv > 0) lerp(colors[0], colors[1], (lv - 1) / 2f) else if (dark) Color(0xFF8E8E93) else Color(0xFFAEAEB2)
    val fills = (1..3).map { i -> animateFloatAsState(if (lv >= i) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "bar$i").value }
    val word = if (cooling) "cooling" else "heating"
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (lv > 0) colors[1].copy(alpha = if (dark) 0.22f else 0.10f) else MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = "Change $word level") { onLevel((lv + 1) % 4) }
            .semantics { contentDescription = "$label seat $word"; stateDescription = if (lv == 0) "Off" else "Level $lv of 3" }
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Canvas(Modifier.fillMaxWidth().height(96.dp)) {
            val seatW = size.height * 0.69f
            val gap = size.width * 0.06f
            val barW = size.height * 0.13f
            val totalW = seatW + gap + 3 * barW + 2 * barW * 0.55f
            val x0 = (size.width - totalW) / 2
            val seatLeft = if (mirror) x0 + totalW - seatW else x0
            val barsLeft = if (mirror) x0 else x0 + seatW + gap
            drawSeat(Offset(seatLeft, 0f), Size(seatW, size.height), seatColor, mirror)
            // Three rising bars, like a signal meter.
            for (i in 0 until 3) {
                val h = size.height * (0.38f + 0.24f * i)
                val left = barsLeft + i * barW * 1.55f
                val top = size.height - h
                drawRoundRect(empty, Offset(left, top), Size(barW, h), CornerRadius(barW / 2))
                val f = fills[i]
                if (f > 0.01f) {
                    val fh = h * f
                    drawRoundRect(
                        Brush.verticalGradient(listOf(colors[1], colors[0]), startY = size.height - h, endY = size.height),
                        Offset(left, size.height - fh), Size(barW, fh), CornerRadius(barW / 2),
                    )
                }
            }
        }
        Text(label, style = MaterialTheme.typography.titleSmall)
        Text(
            if (lv == 0) "Off" else "Level $lv",
            style = MaterialTheme.typography.bodySmall,
            color = if (lv == 0) MaterialTheme.colorScheme.onSurfaceVariant else accentText(colors[1]),
        )
    }
}

/** A sport bucket seat seen from the front: integrated headrest with belt slots, shoulder wings,
 *  side bolsters with a V-shaped centre panel, a cushion and two seat rails. Symmetric, so it
 *  looks the same for driver and passenger. */
private fun DrawScope.drawSeat(at: Offset, sz: Size, color: Color, @Suppress("UNUSED_PARAMETER") mirror: Boolean) {
    val w = sz.width
    val h = sz.height
    val hi = Color.White.copy(alpha = 0.28f)
    fun Path.m(x: Float, y: Float) = moveTo(w * x, h * y)
    fun Path.l(x: Float, y: Float) = lineTo(w * x, h * y)
    fun Path.c(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) =
        cubicTo(w * x1, h * y1, w * x2, h * y2, w * x3, h * y3)
    withTransform({ translate(at.x, at.y) }) {
        // rails
        drawRoundRect(color.copy(alpha = 0.7f), Offset(w * 0.22f, h * 0.88f), Size(w * 0.08f, h * 0.11f), CornerRadius(w * 0.02f))
        drawRoundRect(color.copy(alpha = 0.7f), Offset(w * 0.70f, h * 0.88f), Size(w * 0.08f, h * 0.11f), CornerRadius(w * 0.02f))
        // backrest with the two belt slots cut out
        drawPath(Path().apply {
            fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
            m(0.39f, 0.02f); c(0.46f, 0.005f, 0.54f, 0.005f, 0.61f, 0.02f); c(0.65f, 0.03f, 0.66f, 0.06f, 0.66f, 0.1f); l(0.68f, 0.18f); c(0.8f, 0.19f, 0.9f, 0.23f, 0.91f, 0.3f); c(0.91f, 0.4f, 0.86f, 0.46f, 0.84f, 0.52f); c(0.88f, 0.58f, 0.9f, 0.64f, 0.88f, 0.72f); l(0.12f, 0.72f); c(0.1f, 0.64f, 0.12f, 0.58f, 0.16f, 0.52f); c(0.14f, 0.46f, 0.09f, 0.4f, 0.09f, 0.3f); c(0.1f, 0.23f, 0.2f, 0.19f, 0.32f, 0.18f); l(0.34f, 0.1f); c(0.34f, 0.06f, 0.35f, 0.03f, 0.39f, 0.02f); close()
            m(0.29f, 0.205f); l(0.43f, 0.215f); l(0.41f, 0.275f); l(0.3f, 0.27f); close()
            m(0.71f, 0.205f); l(0.57f, 0.215f); l(0.59f, 0.275f); l(0.7f, 0.27f); close()
        }, color)
        // centre panel and bolster seams
        drawPath(Path().apply { m(0.33f, 0.31f); c(0.44f, 0.29f, 0.56f, 0.29f, 0.67f, 0.31f); l(0.6f, 0.5f); c(0.58f, 0.56f, 0.57f, 0.62f, 0.57f, 0.68f); l(0.43f, 0.68f); c(0.43f, 0.62f, 0.42f, 0.56f, 0.4f, 0.5f); close() }, hi)
        val seam = Stroke(w * 0.03f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawPath(Path().apply { m(0.22f, 0.31f); c(0.18f, 0.42f, 0.25f, 0.52f, 0.22f, 0.64f) }, hi, style = seam)
        drawPath(Path().apply { m(0.78f, 0.31f); c(0.82f, 0.42f, 0.75f, 0.52f, 0.78f, 0.64f) }, hi, style = seam)
        // cushion, with a faint edge where it meets the backrest
        val cushion = Path().apply { m(0.17f, 0.66f); l(0.83f, 0.66f); c(0.9f, 0.67f, 0.93f, 0.74f, 0.92f, 0.82f); l(0.9f, 0.87f); c(0.7f, 0.9f, 0.3f, 0.9f, 0.1f, 0.87f); l(0.08f, 0.82f); c(0.07f, 0.74f, 0.1f, 0.67f, 0.17f, 0.66f); close() }
        drawPath(cushion, color)
        drawPath(cushion, Color.Black.copy(alpha = 0.12f), style = Stroke(w * 0.015f))
        drawPath(Path().apply { m(0.34f, 0.7f); l(0.66f, 0.7f); l(0.68f, 0.855f); c(0.56f, 0.87f, 0.44f, 0.87f, 0.32f, 0.855f); close() }, hi)
    }
}

// ======================================================================= temperature dial

/**
 * A round temperature dial: drag the knob round the ring (or tap anywhere on it) to set
 * 18–32 °C in half-degree steps. The ring shades from cool blue to warm red.
 */
@Composable
fun TemperatureDial(
    value: Float,
    onValue: (Float) -> Unit,
    modifier: Modifier = Modifier,
    min: Float = 18f,
    max: Float = 32f,
    size: Dp = 230.dp,
    enabled: Boolean = true,
) {
    val start = 135f
    val sweep = 270f
    val frac = ((value - min) / (max - min)).coerceIn(0f, 1f)
    val shown by animateFloatAsState(frac, tween(120), label = "dial")
    val track = if (LocalDarkTheme.current) Color(0xFF3A3A3C) else Color(0xFFE5E5EA)
    val warm = lerp(EnergyCyan, HeatRed, frac)

    fun pick(pos: Offset, w: Float) {
        val c = w / 2
        var ang = (atan2(pos.y - c, pos.x - c) * 180 / PI).toFloat()
        if (ang < 0) ang += 360f
        var rel = ang - start
        if (rel < 0) rel += 360f
        if (rel > sweep) rel = if (rel - sweep < (360 - rel)) sweep else 0f // in the gap at the bottom: snap to the nearer end
        val v = min + (max - min) * (rel / sweep)
        onValue(((v * 2).roundToInt() / 2f).coerceIn(min, max))
    }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(size)
                .semantics {
                    contentDescription = "Temperature"
                    stateDescription = "${oneDecimal(value.toDouble())} degrees"
                    setProgress { target -> onValue(((target.coerceIn(min, max) * 2).roundToInt() / 2f)); true }
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectDragGestures(onDragStart = { pick(it, this.size.width.toFloat()) }) { change, _ ->
                        pick(change.position, this.size.width.toFloat())
                    }
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { pick(it, this.size.width.toFloat()) }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.matchParentSizeCompat()) {
                val stroke = this.size.minDimension * 0.085f
                val inset = stroke / 2 + this.size.minDimension * 0.06f
                val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
                val tl = Offset(inset, inset)
                drawArc(track, start, sweep, false, tl, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                // tick marks every 2 °C
                val c = Offset(this.size.width / 2, this.size.height / 2)
                val rOuter = this.size.minDimension / 2 - this.size.minDimension * 0.005f
                for (i in 0..7) {
                    val a = Math.toRadians((start + sweep * i / 7f).toDouble())
                    val p1 = Offset(c.x + (rOuter) * cos(a).toFloat(), c.y + (rOuter) * sin(a).toFloat())
                    val p2 = Offset(c.x + (rOuter - this.size.minDimension * 0.035f) * cos(a).toFloat(), c.y + (rOuter - this.size.minDimension * 0.035f) * sin(a).toFloat())
                    drawLine(track, p1, p2, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                }
                // filled part, shading cool → warm
                val steps = 40
                val upto = (steps * shown).roundToInt().coerceAtLeast(1)
                for (i in 0 until upto) {
                    val f0 = i / steps.toFloat()
                    val col = if (f0 < 0.5f) lerp(EnergyCyan, WarmOrange, f0 * 2) else lerp(WarmOrange, HeatRed, (f0 - 0.5f) * 2)
                    drawArc(col, start + sweep * f0, sweep / steps + 0.8f, false, tl, arcSize, style = Stroke(stroke, cap = if (i == 0) StrokeCap.Round else StrokeCap.Butt))
                }
                // knob
                val a = Math.toRadians((start + sweep * shown).toDouble())
                val r = arcSize.width / 2
                val k = Offset(c.x + r * cos(a).toFloat(), c.y + r * sin(a).toFloat())
                drawCircle(Color.Black.copy(alpha = 0.12f), stroke * 0.78f, k + Offset(0f, 2.dp.toPx()))
                drawCircle(Color.White, stroke * 0.75f, k)
                drawCircle(warm, stroke * 0.32f, k)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${oneDecimal(value.toDouble())}°", fontSize = (size.value * 0.2f).sp, fontWeight = FontWeight.Bold, color = accentText(warm))
                Text(
                    when { frac < 0.25f -> "Cool"; frac < 0.6f -> "Comfortable"; else -> "Warm" },
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            FilledTonalIconButton(onClick = { onValue((value - 0.5f).coerceAtLeast(min)) }, enabled = enabled) { Icon(Icons.Filled.Remove, "Cooler") }
            Text("Drag the dial", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FilledTonalIconButton(onClick = { onValue((value + 0.5f).coerceAtMost(max)) }, enabled = enabled) { Icon(Icons.Filled.Add, "Warmer") }
        }
    }
}

/** matchParentSize is only available inside a BoxScope; this keeps the call site tidy. */
@Composable
private fun Modifier.matchParentSizeCompat(): Modifier = this.then(Modifier.fillMaxWidth().aspectRatio(1f))

// ======================================================================= charging car

// The same original electric SUV as the app icon, in a 108 × 108 box.
private const val CAR_BODY = "M26.5,66.5 L26.5,59 C26.5,57 27.6,55.6 29.6,54.9 L33.4,53.6 C36.2,49.6 40.6,46.2 45.6,44.6 C49,43.6 52.6,43.2 56.4,43.2 L62.4,43.2 C66,43.2 69.2,44.3 71.9,46.4 L76.6,50.6 C80.4,51.3 82.7,53 83.4,55.6 L83.9,58 C84.2,59.6 84.3,61.4 84.3,63.2 L84.3,66.5 C84.3,67.9 83.2,69 81.8,69 L79.6,69 A7.1,7.1 0 0,0 65.4,69 L44.6,69 A7.1,7.1 0 0,0 30.4,69 L29,69 C27.6,69 26.5,67.9 26.5,66.5 Z"
private const val CAR_GLASS = "M43.6,48 C47.8,45.9 52.4,45.2 56.6,45.2 L62.2,45.2 C65,45.2 67.4,46 69.6,47.6 L74.6,52.2 L40.8,52.2 C41.5,50.5 42.4,49.1 43.6,48 Z"

/**
 * The car from the side with its battery showing through the floor. The cells fill up to
 * the charge level; while charging, a light sweeps through them, the top cell pulses and
 * energy flows along the cable into the charge port.
 */
@Composable
fun ChargingCar(soc: Int?, charging: Boolean, plugged: Boolean, modifier: Modifier = Modifier) {
    val body = remember { PathParser().parsePathString(CAR_BODY).toPath() }
    val glass = remember { PathParser().parsePathString(CAR_GLASS).toPath() }
    val dark = LocalDarkTheme.current
    val t = rememberInfiniteTransition(label = "carcharge")
    val sweep by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "sweep")
    val pulse by t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "pulse")
    val fill by animateFloatAsState(((soc ?: 0) / 100f).coerceIn(0f, 1f), tween(1400), label = "fill")
    val cellColor = when {
        soc == null -> Color(0xFF9AA8B6)
        soc < 20 -> HeatRed
        soc < 35 -> WarmOrange
        else -> BatteryGreen
    }
    val bodyTop = if (dark) Color(0xFF3A3A3C) else Color.White
    val bodyBottom = if (dark) Color(0xFF2C2C2E) else Color(0xFFE3EAF4)
    val outline = if (dark) Color(0xFF636366) else Color(0xFFB8C6D8)
    val glassColor = if (dark) Color(0xFF1C2A22) else Color(0xFF2E3F57)
    val cable = if (dark) Color(0xFF8E8E93) else Color(0xFF6C6C70)

    Canvas(modifier.fillMaxWidth().aspectRatio(2.3f)) {
        // Map the 108-unit car (x 26..85, y 43..76) into the right-hand part of the canvas; the cable takes the left.
        val unitsW = 74f
        val s = size.width / unitsW
        val ox = -18.5f * s
        val oy = -(43f * s) + (size.height - 33f * s) / 2
        fun P(x: Float, y: Float) = Offset(ox + x * s, oy + y * s)

        // ground shadow
        drawOval(Color.Black.copy(alpha = if (dark) 0.35f else 0.08f), P(25f, 73f), Size(62f * s, 3.2f * s))

        // charging cable from a wall plug on the left into the rear charge port
        val port = P(28.2f, 57.5f)
        val plug = P(19.5f, 70f)
        if (plugged) {
            val path = Path().apply {
                moveTo(plug.x, plug.y)
                cubicTo(plug.x + 4 * s, plug.y - 2 * s, port.x - 6 * s, port.y + 10 * s, port.x, port.y)
            }
            drawPath(path, cable, style = Stroke(1.1f * s, cap = StrokeCap.Round))
            drawRoundRect(cable, Offset(plug.x - 1.6f * s, plug.y - 1.2f * s), Size(3.2f * s, 5f * s), CornerRadius(0.8f * s))
            if (charging) {
                // energy dots travelling along the cable (sampled on the same curve)
                for (i in 0 until 4) {
                    val u = ((sweep + i / 4f) % 1f)
                    val a = 1 - u
                    val c1 = Offset(plug.x + 4 * s, plug.y - 2 * s)
                    val c2 = Offset(port.x - 6 * s, port.y + 10 * s)
                    val x = a * a * a * plug.x + 3 * a * a * u * c1.x + 3 * a * u * u * c2.x + u * u * u * port.x
                    val y = a * a * a * plug.y + 3 * a * a * u * c1.y + 3 * a * u * u * c2.y + u * u * u * port.y
                    drawCircle(BatteryGreen.copy(alpha = 0.4f + 0.6f * sin(u * PI).toFloat()), 0.9f * s, Offset(x, y))
                }
            }
        }

        withTransform({ translate(ox, oy); scale(s, s, pivot = Offset.Zero) }) {
            drawPath(body, Brush.verticalGradient(listOf(bodyTop, bodyBottom), startY = 43f, endY = 69f))
            drawPath(body, outline, style = Stroke(0.35f))
            drawPath(glass, glassColor)
            // headlight and tail light
            drawLine(Color(0xFF22E3F5), Offset(77.6f, 54.2f), Offset(83.2f, 55.4f), strokeWidth = 0.9f, cap = StrokeCap.Round)
            drawLine(HeatRed, Offset(27.4f, 56.6f), Offset(32.4f, 55.0f), strokeWidth = 0.9f, cap = StrokeCap.Round)
            // the battery pack, seen through the floor
            clipPath(body) {
                val left = 36.5f
                val top = 59.6f
                val w = 39f
                val h = 5.6f
                drawRoundRect(if (dark) Color(0xFF1C1C1E) else Color(0xFFF7FBF8), Offset(left, top), Size(w, h), CornerRadius(1.2f))
                drawRoundRect(outline, Offset(left, top), Size(w, h), CornerRadius(1.2f), style = Stroke(0.3f))
                val cells = 10
                val gap = 0.5f
                val cw = (w - gap * (cells + 1)) / cells
                val lit = fill * cells
                for (i in 0 until cells) {
                    val x = left + gap + i * (cw + gap)
                    val amount = (lit - i).coerceIn(0f, 1f)
                    if (amount <= 0f) continue
                    val isTop = charging && i == lit.toInt().coerceAtMost(cells - 1) && amount < 1f || (charging && i == cells - 1 && lit >= cells)
                    val alpha = if (isTop) pulse else 1f
                    drawRoundRect(cellColor.copy(alpha = alpha), Offset(x, top + gap), Size(cw * amount, h - 2 * gap), CornerRadius(0.6f))
                }
                if (charging) {
                    // a soft light sweeping through the charged cells
                    val sx = left + (w * fill) * sweep
                    drawRect(
                        Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.7f), Color.Transparent), startX = sx - 4f, endX = sx + 4f),
                        Offset(left, top), Size(w * fill, h),
                    )
                }
            }
            // wheels
            for (cx in listOf(37.5f, 72.5f)) {
                drawCircle(Color(0xFF1C1C1E), 6.2f, Offset(cx, 69f))
                drawCircle(if (dark) Color(0xFF8E8E93) else Color(0xFFE5E5EA), 4.1f, Offset(cx, 69f))
                for (k in 0 until 5) {
                    val a = Math.toRadians(k * 72.0 - 90)
                    drawLine(Color(0xFFAEAEB2), Offset(cx, 69f), Offset(cx + 3.6f * cos(a).toFloat(), 69f + 3.6f * sin(a).toFloat()), strokeWidth = 0.6f)
                }
                drawCircle(BatteryGreen, 1.2f, Offset(cx, 69f))
            }
            // glowing charge port while plugged in
            if (plugged) drawCircle(BatteryGreen.copy(alpha = if (charging) pulse else 0.6f), 1.1f, Offset(28.2f, 57.5f))
        }
    }
}
