package com.deepalhome.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How much room the app has right now. Worked out from the window size every time it
 * changes (rotating, split screen, folding), so the layout rearranges itself:
 *
 *  - phone portrait (< 600 dp wide): bottom tabs, one column, smaller rings and car
 *  - phone landscape / small tablet (600–839 dp): side menu, one column
 *  - tablet (840 dp and wider): side menu, two columns
 */
data class WindowSize(val width: Dp, val height: Dp) {
    /** Phone held upright. */
    val compact: Boolean get() = width < 600.dp
    /** Wide enough for two columns of cards. */
    val expanded: Boolean get() = width >= 840.dp
    /** Not much height, e.g. a phone on its side. */
    val shortHeight: Boolean get() = height < 520.dp
    /** Very narrow phones (under 400 dp). */
    val narrow: Boolean get() = width < 400.dp
}

val LocalWindowSize = compositionLocalOf { WindowSize(1280.dp, 800.dp) }

val windowSize: WindowSize
    @Composable @ReadOnlyComposable get() = LocalWindowSize.current

/** Extra room at the bottom of scrolling pages so the floating phone tab bar never covers the last card. */
val LocalBottomInset = compositionLocalOf { 0.dp }
