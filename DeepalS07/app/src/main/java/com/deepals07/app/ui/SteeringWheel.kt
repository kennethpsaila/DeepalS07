package com.deepals07.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.StartOffset
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepals07.app.ui.theme.HeatRed
import com.deepals07.app.ui.theme.LocalDarkTheme

/**
 * Steering wheel heating as a picture of the wheel: tap it to turn heating on or off.
 * When on, the rim glows orange-red and heat waves rise above it.
 */
@Composable
fun SteeringWheelTile(on: Boolean?, enabled: Boolean, onToggle: (Boolean) -> Unit) {
    val dark = LocalDarkTheme.current
    val heating = on == true
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(if (heating) HeatRed.copy(alpha = if (dark) 0.2f else 0.1f) else (if (dark) Color(0xFF2A2F38) else Color(0xFFE8EDF3)))
            .clickable(enabled = enabled, role = Role.Switch) { onToggle(!heating) }
            .semantics {
                contentDescription = "Steering wheel heating"
                stateDescription = when (on) { true -> "On"; false -> "Off"; null -> "Unknown" }
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SteeringWheelPicture(heating, Modifier.size(100.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text("Steering wheel", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(
                when (on) { true -> "Heating on"; false -> "Heating off"; null -> "Heating: no reading" },
                fontSize = 14.sp, fontWeight = FontWeight.Medium,
                color = if (heating) accentText(HeatRed) else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                if (heating) "Tap the wheel to turn off" else "Tap the wheel to turn on",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/** The wheel itself, drawn on a 120 × 120 grid. */
@Composable
fun SteeringWheelPicture(heating: Boolean, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "heat")
    val waves = (0..2).map { i ->
        t.animateFloat(0.2f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse, StartOffset(i * 300)), label = "wave$i")
    }
    val w0 by waves[0]; val w1 by waves[1]; val w2 by waves[2]
    Canvas(modifier) {
        val k = size.minDimension / 120f
        fun o(x: Float, y: Float) = Offset(x * k, y * k)
        val centre = o(60f, 66f)
        if (heating) {
            // heat waves
            listOf(-22f to w0, 0f to w1, 22f to w2).forEach { (dx, a) ->
                val x = 60f + dx
                val p = Path().apply { moveTo(x * k, 16 * k); cubicTo((x - 5) * k, 11 * k, (x + 5) * k, 7 * k, x * k, 2 * k) }
                drawPath(p, Brush.verticalGradient(listOf(Color(0xFFFF9F0A), Color(0xFFFF3B30)), 2 * k, 16 * k), alpha = a, style = Stroke(3 * k, cap = StrokeCap.Round))
            }
            // soft glow around the rim
            for (i in 1..4) drawCircle(Color(0xFFFF6B2C).copy(alpha = 0.07f), 44 * k, centre, style = Stroke((11 + i * 5) * k))
        }
        // shadow
        drawCircle(Color.Black.copy(alpha = 0.12f), 47 * k, centre + o(0f, 3f), style = Stroke(9 * k))
        // spokes
        val spoke = Brush.verticalGradient(listOf(Color(0xFF5A6069), Color(0xFF2B2F35)), 60 * k, 110 * k)
        drawShape(spoke, k, listOf(42f to 63f, 19f to 60f, 18f to 74f, 44f to 82f))
        drawShape(spoke, k, listOf(78f to 63f, 101f to 60f, 102f to 74f, 76f to 82f))
        drawShape(spoke, k, listOf(52f to 82f, 68f to 82f, 71f to 110f, 49f to 110f))
        // rim
        val rim = if (heating) listOf(Color(0xFFFF9F0A), Color(0xFFFF3B30)) else listOf(Color(0xFF4A4F57), Color(0xFF23272D))
        drawCircle(Brush.verticalGradient(rim, 22 * k, 110 * k), 44 * k, centre, style = Stroke(11 * k))
        drawCircle(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.Transparent), 19 * k, 66 * k), 44 * k, centre - o(0f, 3f), style = Stroke(4 * k))
        // hub
        drawRoundRect(
            Brush.radialGradient(listOf(Color(0xFF6B717A), Color(0xFF262A30)), o(55f, 64f), 30 * k),
            topLeft = o(38f, 56f), size = Size(44 * k, 30 * k), cornerRadius = CornerRadius(14 * k),
        )
        drawRoundRect(Color(0xFF9AA1AA).copy(alpha = 0.8f), topLeft = o(52f, 67f), size = Size(16 * k, 7 * k), cornerRadius = CornerRadius(3.5f * k))
        drawCircle(Color(0xFF8B929B), 2.2f * k, o(43f, 71f))
        drawCircle(Color(0xFF8B929B), 2.2f * k, o(77f, 71f))
    }
}

private fun DrawScope.drawShape(brush: Brush, k: Float, pts: List<Pair<Float, Float>>) {
    val p = Path().apply {
        moveTo(pts[0].first * k, pts[0].second * k)
        pts.drop(1).forEach { (x, y) -> lineTo(x * k, y * k) }
        close()
    }
    drawPath(p, brush)
}
