package ph.edu.ciit.shuttletracker.student

import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.R
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.ui.components.GlitchTexture
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaCircle
import ph.edu.ciit.shuttletracker.ui.figma.FigmaIcon
import ph.edu.ciit.shuttletracker.ui.figma.FigmaImage
import ph.edu.ciit.shuttletracker.ui.figma.FigmaScreen
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.figma.figma
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Frame "10 · You have arrived" with the REAL left / arrived tower and the measured ride time. */
@Composable
internal fun ArrivedScreen(info: ArrivedInfo, onClose: () -> Unit) {
    val e = rememberEnter(650)
    val e2 = rememberEnter(500, 250)
    val pop = Modifier.graphicsLayer { scaleX = e; scaleY = e; alpha = e }
    val up = Modifier.slideY(e2, 20f, fade = true)
    val wave = listOf(Brand.Orange, Brand.Pink, Brand.Yellow, Brand.Teal, Brand.Blue)
    val img = if (info.arrived == Tower.GLITCH) R.drawable.tower_glitch else R.drawable.tower_interweave
    val name = if (info.arrived == Tower.GLITCH) "Glitch\nTower" else "Interweave\nTower"
    val ride = info.rideSec?.let { if (it < 60) "$it s" else "${(it + 30) / 60} min" } ?: "—"

    FigmaScreen(background = Brand.Navy) {
        GlitchTexture(0f, 36f, 390f, 137f)
        FigmaBox(0f, 36f, 390f, 137f, Brand.Navy, alpha = 0.6f)
        FigmaText("SHUTTLE TRACKER", 24f, 16f, 12f, Brand.White, FontWeight.Medium, w = 342f, align = TextAlign.Center, letterSpacing = 0.5f)

        FigmaCircle(131f, 201f, 128f, Brand.Cyan, shadow = 10f, shadowColor = Brand.Cyan.copy(alpha = 0.5f), modifier = pop)
        FigmaIcon(Icons.Filled.Check, 147f, 217f, 96f, Color.White, modifier = pop, contentDescription = "Arrived")

        FigmaText("You have arrived!", 24f, 355f, 32f, Brand.White, FontWeight.Bold, w = 342f, h = 38f, align = TextAlign.Center, modifier = up)
        FigmaText("Welcome to ${info.arrived.label}", 24f, 401f, 14f, SC.OnNavy, w = 342f, align = TextAlign.Center, modifier = up)

        FigmaBox(43f, 447f, 304f, 126f, SC.CardOnNavy, radius = 32f, modifier = up)
        FigmaImage(img, 55f, 459f, 116f, 100f, radius = 24f, modifier = up)
        FigmaText(name, 187f, 479f, 26f, Brand.White, FontWeight.Bold, w = 144f, h = 62f, lineHeight = 31f, modifier = up)

        FigmaText("YOUR TRIP", 24f, 600f, 12f, SC.OnNavy, FontWeight.SemiBold, w = 342f, align = TextAlign.Center, letterSpacing = 0.5f, modifier = up)
        listOf(
            Triple(24f, "Left", info.left.short), Triple(141f, "Arrived", info.arrived.short), Triple(258f, "Ride time", ride),
        ).forEach { (x, label, value) ->
            FigmaText(label, x, 626f, 12f, SC.OnNavy, w = 108f, align = TextAlign.Center, modifier = up)
            FigmaText(value, x, 647f, 16f, Brand.White, FontWeight.Bold, w = 108f, align = TextAlign.Center, modifier = up, maxLines = 1)
        }

        SButton("Close", 24f, 697f, 342f, 52f, onClose, bg = Color.White, fg = Brand.Navy, modifier = up)

        // woven chevron line + dashed line along the bottom
        Canvas(Modifier.figma(0f, 760f, 390f, 70f)) {
            val k = size.width / 390f
            val period = 78f * k
            var i = -1
            while (i * period < size.width + period) {
                val x0 = i * period
                val c = wave[((i % 5) + 5) % 5]
                drawLine(c, Offset(x0, 22f * k), Offset(x0 + period / 2, 44f * k), 4.5f * k, StrokeCap.Round)
                drawLine(c, Offset(x0 + period / 2, 44f * k), Offset(x0 + period, 22f * k), 4.5f * k, StrokeCap.Round)
                i++
            }
            drawLine(
                Color.White.copy(alpha = 0.18f), Offset(0f, 58f * k), Offset(size.width, 58f * k), 1.5f * k,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f * k, 5f * k)),
            )
        }
    }
}
