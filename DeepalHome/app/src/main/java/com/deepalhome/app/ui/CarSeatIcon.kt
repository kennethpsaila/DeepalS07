package com.deepalhome.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** A small sport-seat icon (same shape as the seat drawn on the seat tiles). */
val CarSeatIcon: ImageVector by lazy {
    ImageVector.Builder(name = "CarSeat", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(pathData = addPathNodes("M7.35,20.80h1.33v2.48h-1.33ZM15.32,20.80h1.33v2.48h-1.33Z"), fill = SolidColor(Color.Black), fillAlpha = 0.7f)
        .addPath(pathData = addPathNodes("M10.17,1.45C11.34,1.11 12.66,1.11 13.83,1.45C14.49,1.67 14.66,2.35 14.66,3.25L14.99,5.05C16.98,5.28 18.64,6.17 18.81,7.75C18.81,10.00 17.98,11.35 17.64,12.70C18.31,14.05 18.64,15.40 18.31,17.20L5.69,17.20C5.36,15.40 5.69,14.05 6.36,12.70C6.02,11.35 5.19,10.00 5.19,7.75C5.36,6.17 7.02,5.28 9.01,5.05L9.34,3.25C9.34,2.35 9.51,1.67 10.17,1.45ZM8.51,5.61L10.84,5.84L10.51,7.19L8.68,7.08ZM15.49,5.61L13.16,5.84L13.49,7.19L15.32,7.08Z"), fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd)
        .addPath(pathData = addPathNodes("M6.52,15.85L17.48,15.85C18.64,16.08 19.14,17.65 18.97,19.45L18.64,20.57C15.32,21.25 8.68,21.25 5.36,20.57L5.03,19.45C4.86,17.65 5.36,16.08 6.52,15.85Z"), fill = SolidColor(Color.Black))
        .build()
}
