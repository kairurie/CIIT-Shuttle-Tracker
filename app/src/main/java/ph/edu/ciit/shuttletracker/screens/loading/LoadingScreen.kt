package ph.edu.ciit.shuttletracker.screens.loading

import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
import ph.edu.ciit.shuttletracker.ui.components.*
import ph.edu.ciit.shuttletracker.ui.figma.*
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/**
 * Loading screen. The logo pops in and floats; under it the dot travels from the start point to the next
 * location point and then back to the start, over and over, until [onFinished] (after ~3.6 s).
 */
@Composable
fun LoadingScreen(onFinished: () -> Unit) {
    LaunchedEffect(Unit) { delay(3600); onFinished() }

    val intro = remember { Animatable(0f) }
    LaunchedEffect(Unit) { intro.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }

    val inf = rememberInfiniteTransition(label = "loading")
    val float by inf.animateFloat(-5f, 5f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "float")
    // 0 -> 1 -> 0 : dot goes to the next point and comes back to the start
    val travel by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "travel")

    FigmaScreen(background = Brand.Navy) {
        GlitchTexture(0f, 62f, 390f, 54f)
        InterweaveBand(0f, 629f, 390f, 54f, alpha = 0.9f)

        // logo (pin 110 x 156 at x133, y252)
        PinLogo(x = 133f, y = 252f, w = 110f, offsetY = float * intro.value + (1f - intro.value) * 30f, alpha = intro.value)

        // track under the pin: start point -- 5 small dots -- next point
        val startX = 132f; val endX = 243f; val trackY = 433f
        FigmaCircle(startX - 5f, trackY - 5f, 10f, Brand.White)                         // start point
        for (i in 1..5) {
            val dx = startX + (endX - startX) * i / 6f
            FigmaCircle(dx - 2f, trackY - 2f, 4f, Brand.MutedOnNavy, alpha = 0.55f)
        }
        FigmaCircle(endX - 5f, trackY - 5f, 10f, Color.Transparent, borderColor = Brand.Cyan, borderWidth = 2f) // next point
        // the travelling dot
        val dotX = startX + (endX - startX) * travel
        FigmaCircle(dotX - 7f, trackY - 7f, 14f, Brand.Cyan, shadow = 6f, shadowColor = Brand.Cyan.copy(alpha = 0.6f))

        FigmaText("CIIT Shuttle Tracker", 0f, 465f, 24f, Brand.White, FontWeight.Bold, w = 390f, align = TextAlign.Center)
        FigmaText("Interweave  ↔  Glitch", 0f, 504f, 14f, Brand.MutedOnNavy, FontWeight.Medium, w = 390f, align = TextAlign.Center)
    }
}
