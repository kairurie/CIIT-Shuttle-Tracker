package ph.edu.ciit.shuttletracker.ui.figma

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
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
 * The whole canvas is scaled to the phone's width, so it looks the same on every device.
 */

const val DESIGN_W = 390f
const val DESIGN_H = 844f

/** Scale from design units to dp. Provided by [FigmaScreen]. */
val LocalFigmaScale = compositionLocalOf { 1f }

/**
 * A full screen. [background] fills the 390x844 canvas, [bottomFill] fills any extra space on taller phones.
 * Set [scrollable] = true on screens with text fields so they can scroll when the keyboard opens.
 */
@Composable
fun FigmaScreen(
    background: Color = Color.White,
    bottomFill: Color = background,
    scrollable: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(bottomFill)) {
        val scale = maxWidth.value / DESIGN_W
        val outer = if (scrollable) {
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
        } else {
            Modifier.fillMaxSize()
        }
        Box(outer) {
            CompositionLocalProvider(LocalFigmaScale provides scale) {
                Box(
                    modifier = Modifier
                        .size((DESIGN_W * scale).dp, (DESIGN_H * scale).dp)
                        .background(background)
                        .clipToBounds(),
                    content = content,
                )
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
