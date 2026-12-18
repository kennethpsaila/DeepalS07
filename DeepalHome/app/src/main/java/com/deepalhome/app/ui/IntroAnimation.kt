package com.deepalhome.app.ui

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deepalhome.app.R
import com.deepalhome.app.ui.theme.AppBackgroundDark
import com.deepalhome.app.ui.theme.AppBackgroundLight
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private const val CAR_ASPECT = 1400f / 675f
// Where the lamps sit on the photo (fractions of its width and height).
private val FRONT_LAMP = Offset(0.045f, 0.31f)
private val REAR_LAMP = Offset(0.935f, 0.345f)
private val Decelerate = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/**
 * The opening animation (about 2.4 s): the car glides in, a light sweeps across the paint,
 * the lamps flash twice as when it unlocks, the name rises in, then everything fades into the app.
 * A tap skips it. When the phone has animations switched off it ends at once.
 */
@Composable
fun IntroAnimation(dark: Boolean, soc: Int?, rangeKm: Int?, onDone: () -> Unit) {
    val context = LocalContext.current
    val drive = remember { Animatable(0f) }   // car slides in
    val sweep = remember { Animatable(0f) }   // light across the paint
    val flash = remember { Animatable(0f) }   // lamp brightness
    val title = remember { Animatable(0f) }   // name and battery line
    val exit = remember { Animatable(0f) }    // fade into the app

    LaunchedEffect(Unit) {
        val scale = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        if (scale == 0f) { onDone(); return@LaunchedEffect }
        coroutineScope {
            launch { drive.animateTo(1f, tween(900, easing = Decelerate)) }
            launch { kotlinx.coroutines.delay(550); sweep.animateTo(1f, tween(800, easing = LinearEasing)) }
            launch {
                kotlinx.coroutines.delay(800)
                repeat(2) {
                    flash.animateTo(1f, tween(110))
                    flash.animateTo(0f, tween(220))
                    kotlinx.coroutines.delay(60)
                }
            }
            launch { kotlinx.coroutines.delay(1000); title.animateTo(1f, tween(600, easing = Decelerate)) }
        }
        kotlinx.coroutines.delay(250)
        exit.animateTo(1f, tween(380))
        onDone()
    }

    val ink = if (dark) Color.White else Color(0xFF0E1A2B)
    val sub = if (dark) Color(0xFFAEB7C4) else Color(0xFF55606F)
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 1f - exit.value; val s = 1f + exit.value * 0.06f; scaleX = s; scaleY = s }
            .background(Brush.linearGradient(if (dark) AppBackgroundDark else AppBackgroundLight))
            .drawBehind {
                val c = Offset(size.width * 0.5f, size.height * 0.45f)
                drawCircle(Brush.radialGradient(listOf(Color(0xFF9DB9DE).copy(alpha = (if (dark) 0.22f else 0.55f) * drive.value), Color.Transparent), c, size.minDimension * 0.7f), size.minDimension * 0.7f, c)
            }
            .clickable(remember { MutableInteractionSource() }, indication = null) { onDone() },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().aspectRatio(CAR_ASPECT)) {
                // Shadow under the tyres grows as the car arrives.
                Canvas(Modifier.fillMaxSize()) {
                    val w = size.width * (0.35f + 0.55f * drive.value)
                    val cy = size.height * 0.9f
                    drawOval(
                        Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.28f * drive.value), Color.Transparent), Offset(size.width * 0.55f, cy), w / 2),
                        topLeft = Offset(size.width * 0.55f - w / 2, cy - size.height * 0.06f),
                        size = androidx.compose.ui.geometry.Size(w, size.height * 0.12f),
                    )
                }
                Image(
                    painterResource(R.drawable.home_car), contentDescription = "Your car",
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = (1f - drive.value) * size.width * 0.55f
                            alpha = drive.value.coerceIn(0f, 1f)
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                        .drawWithContent {
                            drawContent()
                            // A soft band of light passing over the paint only (kept inside the car's outline).
                            val x = -size.width * 0.3f + sweep.value * size.width * 1.6f
                            if (sweep.value in 0.001f..0.999f) drawRect(
                                Brush.linearGradient(
                                    listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent),
                                    start = Offset(x - size.width * 0.12f, 0f), end = Offset(x + size.width * 0.12f, size.height * 0.6f),
                                ),
                                blendMode = BlendMode.SrcAtop,
                            )
                        },
                )
                // Lamps flashing: white at the front, red at the back.
                Canvas(Modifier.fillMaxSize()) {
                    val f = flash.value
                    if (f > 0.01f) {
                        fun lamp(p: Offset, color: Color, r: Float) {
                            val c = Offset(p.x * size.width, p.y * size.height)
                            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.9f * f), color.copy(alpha = 0.35f * f), Color.Transparent), c, r), r, c, blendMode = BlendMode.Plus)
                        }
                        lamp(FRONT_LAMP, Color(0xFFFFF4D6), size.width * 0.09f)
                        lamp(REAR_LAMP, Color(0xFFFF3B30), size.width * 0.07f)
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            Column(
                Modifier.graphicsLayer { alpha = title.value; translationY = (1f - title.value) * 18.dp.toPx() },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Deepal S07", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = ink, letterSpacing = (-0.5).sp)
                val line = listOfNotNull(soc?.let { "$it%" }, rangeKm?.let { "$it km" }).joinToString("  ·  ")
                Text(line.ifEmpty { "Welcome back" }, fontSize = 16.sp, color = sub, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}
