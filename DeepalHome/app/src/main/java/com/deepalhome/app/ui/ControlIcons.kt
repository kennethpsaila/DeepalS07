package com.deepalhome.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Line icons for the Home controls, each showing the part of the car it works on
 * (a window with up/down arrows, the boot with its tailgate lifted, the car flashing its lights…).
 * Drawn on a 24×24 grid with rounded 1.7-wide strokes, so they tint like any other icon.
 */
object ControlIcons {
    private fun line(name: String, path: String): ImageVector =
        ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(
                pathData = addPathNodes(path),
                stroke = SolidColor(Color.Black), strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
            )
            .build()

    val Locked: ImageVector by lazy { line("Locked", "M8,10.5V7A4,4 0 0 1 16,7V10.5M6.5,10.5H17.5A2,2 0 0 1 19.5,12.5V19A2,2 0 0 1 17.5,21H6.5A2,2 0 0 1 4.5,19V12.5A2,2 0 0 1 6.5,10.5ZM12,14.3V17.2M11.8,14.3A0.2,0.2 0 1 0 12.2,14.3A0.2,0.2 0 1 0 11.8,14.3Z") }
    val Unlocked: ImageVector by lazy { line("Unlocked", "M8,10.5V7A4,4 0 0 1 15.7,5.4M6.5,10.5H17.5A2,2 0 0 1 19.5,12.5V19A2,2 0 0 1 17.5,21H6.5A2,2 0 0 1 4.5,19V12.5A2,2 0 0 1 6.5,10.5ZM12,14.3V17.2M11.8,14.3A0.2,0.2 0 1 0 12.2,14.3A0.2,0.2 0 1 0 11.8,14.3Z") }
    val Windows: ImageVector by lazy { line("Windows", "M3,12L8.5,4H19A2,2 0 0 1 21,6V19A2,2 0 0 1 19,21H5A2,2 0 0 1 3,19ZM6.6,11L10.2,6.2H18.6V11ZM12,14.2V19.4M10.4,15.8L12,14.2L13.6,15.8M10.4,17.8L12,19.4L13.6,17.8") }
    val Boot: ImageVector by lazy { line("Boot", "M3.8,16H2V12.8L5,11.6L8,7.5H15L15.6,11.8H20.2Q21.5,11.8 21.5,13.1V16H19.2M8.2,16H14.8M4,16A2,2 0 1 0 8,16A2,2 0 1 0 4,16ZM15,16A2,2 0 1 0 19,16A2,2 0 1 0 15,16ZM15,7.5L21.2,4.4M5.9,11.4L8.6,8.8H13.6V11.4Z") }
    val FindCar: ImageVector by lazy { line("FindCar", "M8.6,12L9.5,9.1Q9.9,8 11,8H13Q14.1,8 14.5,9.1L15.4,12M7,12H17Q18,12 18,13V16.5H6V13Q6,12 7,12ZM7,16.5V18.5H9V16.5M15,16.5V18.5H17V16.5M8.4,14.3H9.6M14.4,14.3H15.6M4.4,12.6L2.2,11.6M4.4,14.4H2M4.4,16.2L2.2,17.2M19.6,12.6L21.8,11.6M19.6,14.4H22M19.6,16.2L21.8,17.2") }
    val Alarm: ImageVector by lazy { line("Alarm", "M7,18V12.5A5,5 0 0 1 17,12.5V18M5,18H19V21H5ZM10,12.6A2,2 0 0 1 12,10.6M12,2V4.3M4.6,4.8L6.2,6.4M19.4,4.8L17.8,6.4M2.2,11.5H4.5M19.5,11.5H21.8") }
    val Climate: ImageVector by lazy { line("Climate", "M10.3,12A1.7,1.7 0 1 0 13.7,12A1.7,1.7 0 1 0 10.3,12ZM12,10.2C10.4,7.6 10.6,3.4 13.6,3.2C16.4,3 16.4,6.6 13.4,10.6M13.56,12.9C16.61,12.81 20.15,15.09 18.82,17.79C17.59,20.31 14.48,18.51 12.51,13.91M10.44,12.9C8.99,15.59 5.25,17.51 3.58,15.01C2.01,12.69 5.12,10.89 10.09,11.49") }
    val Sun: ImageVector by lazy { line("Sun", "M12,8A4,4 0 1 1 11.99,8ZM12,2.5L12,4.8M18.72,5.28L17.09,6.91M21.5,12L19.2,12M18.72,18.72L17.09,17.09M12,21.5L12,19.2M5.28,18.72L6.91,17.09M2.5,12L4.8,12M5.28,5.28L6.91,6.91") }
    val Snowflake: ImageVector by lazy { line("Snowflake", "M12,3L12,21M9.6,4.6L12,7L14.4,4.6M14.4,19.4L12,17L9.6,19.4M19.79,7.5L4.21,16.5M17.21,6.22L16.33,9.5L19.61,10.38M6.79,17.78L7.67,14.5L4.39,13.62M19.79,16.5L4.21,7.5M19.61,13.62L16.33,14.5L17.21,17.78M4.39,10.38L7.67,9.5L6.79,6.22") }
}
