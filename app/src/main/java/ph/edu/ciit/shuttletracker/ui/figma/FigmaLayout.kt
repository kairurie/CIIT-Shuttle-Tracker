package ph.edu.ciit.shuttletracker.ui.figma

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * FREE-POSITIONED LAYERS
 * ----------------------
 * Every screen is drawn on a 390 x 844 canvas (the Figma frame size). Every element is its OWN layer placed
 * with plain x / y / width / height numbers copied from Figma. Nothing is nested, constrained or bound to
 * anything else, so to move something you only change its numbers.
 *
 * The canvas is scaled to the phone's width. It sits below the status bar / cutout and above the navigation
 * bar, and scrolls vertically when the phone is shorter than the scaled canvas (360x640 phones), so bottom
 * controls are never cut off.
 */

const val DESIGN_W = 390f
const val DESIGN_H = 844f

/** Smallest text size allowed anywhere (design units ~ sp on a 390-wide phone). */
const val MIN_TEXT = 12f

/** Free-positioned text can't reflow, so very large system font scales are capped. */
const val MAX_FONT_SCALE = 1.15f

/** Scale from design units to dp. Provided by [FigmaScreen]. */
val LocalFigmaScale = compositionLocalOf { 1f }

/**
 * A full screen. [background] fills the canvas and the status-bar strip, [bottomFill] fills any extra space
 * on taller phones and behind the navigation bar. [height] lets long screens use a taller canvas (it scrolls).
 */
@Composable
fun FigmaScreen(
    background: Color = Color.White,
    bottomFill: Color = background,
    @Suppress("UNUSED_PARAMETER") scrollable: Boolean = true,
    height: Float = DESIGN_H,
    topInsetColor: Color = background,
    content: @Composable BoxScope.() -> Unit,
) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale.coerceAtMost(MAX_FONT_SCALE))) {
        BoxWithConstraints(Modifier.fillMaxSize().background(bottomFill)) {
            val scale = maxWidth.value / DESIGN_W
            Column(Modifier.fillMaxSize()) {
                Spacer(
                    Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                        .background(topInsetColor),
                )
                Box(Modifier.weight(1f).fillMaxWidth().imePadding().verticalScroll(rememberScrollState())) {
                    CompositionLocalProvider(LocalFigmaScale provides scale) {
                        Box(
                            modifier = Modifier
                                .size((DESIGN_W * scale).dp, (height * scale).dp)
                                .background(background)
                                .clipToBounds(),
                            content = content,
                        )
                    }
                }
                Spacer(Modifier.fillMaxWidth().windowInsetsBottomHeight(WindowInsets.navigationBars).background(bottomFill))
            }
        }
    }
}

/** Design units -> dp. */
@Composable
fun fdp(v: Float): Dp = (v * LocalFigmaScale.current).dp

/** Design units -> sp (font sizes). */
@Composable
fun fsp(v: Float): TextUnit = (v * LocalFigmaScale.current).sp

/**
 * Places a layer at (x, y) from the top-left of the screen, optionally with a fixed width / height.
 * This is the only positioning used in the app.
 */
@Composable
fun Modifier.figma(x: Float, y: Float, w: Float? = null, h: Float? = null): Modifier {
    val s = LocalFigmaScale.current
    var m = this.offset((x * s).dp, (y * s).dp)
    m = when {
        w != null && h != null -> m.size((w * s).dp, (h * s).dp)
        w != null -> m.width((w * s).dp)
        h != null -> m.height((h * s).dp)
        else -> m
    }
    return m
}
