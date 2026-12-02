package com.gforce.deferit.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * DeferIT Screen Scaling Utility
 *
 * Baseline device: Google Pixel 6 (411dp wide, 891dp tall)
 * All dp/sp values in the app were designed at this resolution.
 *
 * Usage:
 *   val s = rememberScale()
 *   Modifier.size(s.dp(40))       // instead of 40.dp
 *   fontSize = s.sp(16)           // instead of 16.sp
 *   Modifier.height(s.dp(52))     // instead of 52.dp
 *
 * For padding/spacing you can also use s.dp() directly:
 *   Modifier.padding(horizontal = s.dp(16), vertical = s.dp(12))
 */

private const val BASE_WIDTH_DP = 411f
private const val BASE_HEIGHT_DP = 891f

data class ScreenScale(
    val widthFactor: Float,  // width-based scale (for sizes, padding, spacing)
    val heightFactor: Float, // height-based scale (for vertical sizes)
    val fontFactor: Float    // font scale (conservative — never shrinks fonts aggressively)
) {
    /** Scale a dp value by screen width */
    fun dp(value: Number): Dp = (value.toFloat() * widthFactor).dp

    /** Scale a vertical dp value by screen height */
    fun vdp(value: Number): Dp = (value.toFloat() * heightFactor).dp

    /** Scale a font sp value */
    fun sp(value: Number): TextUnit = (value.toFloat() * fontFactor).sp

    /** Scale a dp value, but clamp to a minimum so tiny phones never break UI */
    fun dpMin(value: Number, min: Number): Dp = maxOf(
        (value.toFloat() * widthFactor).dp,
        min.toFloat().dp
    )
}

@Composable
fun rememberScale(): ScreenScale {
    val config = LocalConfiguration.current
    return remember(config.screenWidthDp, config.screenHeightDp) {
        val w = config.screenWidthDp.toFloat()
        val h = config.screenHeightDp.toFloat()
        val wFactor = (w / BASE_WIDTH_DP).coerceIn(0.75f, 1.4f)
        val hFactor = (h / BASE_HEIGHT_DP).coerceIn(0.75f, 1.4f)
        // Font scaling: use width factor but clamp more tightly so text stays readable
        val fFactor = (w / BASE_WIDTH_DP).coerceIn(0.85f, 1.25f)
        ScreenScale(
            widthFactor = wFactor,
            heightFactor = hFactor,
            fontFactor = fFactor
        )
    }
}

/**
 * Convenience — use when you only need a scale factor inline (e.g. inside Canvas draw)
 */
@Composable
fun rememberWidthFactor(): Float {
    val config = LocalConfiguration.current
    return remember(config.screenWidthDp) {
        (config.screenWidthDp.toFloat() / BASE_WIDTH_DP).coerceIn(0.75f, 1.4f)
    }
}
