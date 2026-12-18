package com.deepalhome.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** True while the dark theme is in use. */
val LocalDarkTheme = staticCompositionLocalOf { false }

// ---- Accents in the style of Apple's system colours, one per area of the app
// (fills, icons, rings; for small text use accentText(), which darkens them on white).
val BatteryGreen = Color(0xFF34C759)
// Charging uses the theme's soft blue.
val ChargeBlue = Color(0xFF4F86C6)
val EnergyCyan = Color(0xFF32ADE6)
val WarmOrange = Color(0xFFFF9500)
val HeatRed = Color(0xFFFF3B30)
val CarViolet = Color(0xFFAF52DE)
val InsightIndigo = Color(0xFF5856D6)
val SunYellow = Color(0xFFFFCC00)
val TealAccent = Color(0xFF30B0C7)
val SystemGray = Color(0xFF8E8E93)

// ---- Status colours, darker in the light theme so text stays readable on white.
val Good: Color
    @Composable @ReadOnlyComposable
    get() = if (LocalDarkTheme.current) Color(0xFF30D158) else Color(0xFF1E8E3E)

val Caution: Color
    @Composable @ReadOnlyComposable
    get() = if (LocalDarkTheme.current) Color(0xFFFF9F0A) else Color(0xFFC25E00)

val Danger: Color
    @Composable @ReadOnlyComposable
    get() = if (LocalDarkTheme.current) Color(0xFFFF453A) else Color(0xFFD70015)

val Charging: Color
    @Composable @ReadOnlyComposable
    get() = if (LocalDarkTheme.current) Color(0xFF8FB8EA) else Color(0xFF2C5A8A)

// Light: grey-blue. Cards are see-through white (frosted glass) over a soft gradient background.
/** The app-wide background: a soft grey-blue gradient with two faint glows, visible through the cards. */
val AppBackgroundLight = listOf(Color(0xFFE6ECF4), Color(0xFFF3F5F9), Color(0xFFE2E9F3))
val AppBackgroundDark = listOf(Color(0xFF0D1220), Color(0xFF05070C))

private val LightColors = lightColorScheme(
    primary = Color(0xFF3A6EA5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE7F4),
    onPrimaryContainer = Color(0xFF0E2A4A),
    secondary = Color(0xFF5856D6),
    secondaryContainer = Color(0xFFE9E8FB),
    onSecondaryContainer = Color(0xFF1E1C5C),
    tertiary = Color(0xFFFF9500),
    tertiaryContainer = Color(0xFFFFEBCC),
    background = Color(0xFFEEF2F7),
    onBackground = Color(0xFF0E1A2B),
    surface = Color(0xFFEEF2F7),
    onSurface = Color(0xFF0E1A2B),
    surfaceVariant = Color(0xFFE1E7EF),
    onSurfaceVariant = Color(0xFF55606F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xC8FFFFFF),
    // Cards: 70% white, so the gradient behind shows through like frosted glass.
    surfaceContainer = Color(0xB3FFFFFF),
    surfaceContainerHigh = Color(0x99E6ECF4),
    surfaceContainerHighest = Color(0xFFDCE3EE),
    outline = Color(0xFFC2CCDA),
    outlineVariant = Color(0xFFE1E7EF),
    error = Color(0xFFD70015),
)

// Dark: true black background with raised grey cards, like iOS dark mode.
private val DarkColors = darkColorScheme(
    primary = Color(0xFF8FB8EA),
    onPrimary = Color(0xFF0B2340),
    primaryContainer = Color(0xFF1E3A5C),
    onPrimaryContainer = Color(0xFFD6E5F7),
    secondary = Color(0xFF5E5CE6),
    secondaryContainer = Color(0xFF2A2970),
    onSecondaryContainer = Color(0xFFE6E5FF),
    tertiary = Color(0xFFFF9F0A),
    tertiaryContainer = Color(0xFF5A3500),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFFAEAEB2),
    surfaceContainerLowest = Color(0xFF1C1C1E),
    surfaceContainerLow = Color(0xCC1C1F26),
    surfaceContainer = Color(0xB31C2029),
    surfaceContainerHigh = Color(0x992C313B),
    surfaceContainerHighest = Color(0xFF3A3A3C),
    outline = Color(0xFF48484A),
    outlineVariant = Color(0xFF38383A),
    error = Color(0xFFFF453A),
)

/** Type scale modelled on Apple's: big bold titles, 17 sp body, slightly tighter letter spacing. */
private val AppTypography = Typography().let { t ->
    t.copy(
        headlineLarge = t.headlineLarge.copy(fontSize = 34.sp, lineHeight = 41.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp),
        headlineMedium = t.headlineMedium.copy(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp),
        headlineSmall = t.headlineSmall.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
        titleLarge = t.titleLarge.copy(fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
        titleSmall = t.titleSmall.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
        bodyLarge = t.bodyLarge.copy(fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = 0.sp),
        bodyMedium = t.bodyMedium.copy(fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = 0.sp),
        bodySmall = t.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.sp),
        labelLarge = t.labelLarge.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
        labelMedium = t.labelMedium.copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp),
        labelSmall = t.labelSmall.copy(fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
    )
}

/** Rounded-rectangle buttons and cards rather than Material's pill shapes. */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun DeepalTheme(dark: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDarkTheme provides dark) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

/** Solid background for pop-ups (the theme's see-through card colours made them hard to read). */
val DialogColor: Color
    @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable
    get() = if (LocalDarkTheme.current) Color(0xFF1E222A) else Color(0xFFF8FAFD)
