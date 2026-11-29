package ph.edu.ciit.shuttletracker.student

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.ui.components.PinLogo
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaCircle
import ph.edu.ciit.shuttletracker.ui.figma.FigmaIcon
import ph.edu.ciit.shuttletracker.ui.figma.FigmaScreen
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Frame "Allow location". */
@Composable
fun AllowLocationScreen(onAllow: () -> Unit, onNotNow: () -> Unit) {
    val e = rememberEnter(600)
    val pulse = rememberPulse(1f, 1.07f, 1100)
    val fade = Modifier.slideY(e, 24f, fade = true)
    val halo = Modifier.graphicsLayer { scaleX = pulse; scaleY = pulse }

    FigmaScreen(background = Brand.PageBg) {
        FigmaBox(0f, 0f, 390f, 270f, Brand.Navy)
        DimmedGlitch(150f, 36f, 240f, 81f)
        PinLogo(27f, 39f, 31f)
        FigmaText("SHUTTLE TRACKER", 80f, 58f, 11f, Brand.White, FontWeight.Medium, w = 240f, letterSpacing = 0.5f)
        FigmaText(
            "A smoother ride,\nfrom stop to stop.", 24f, 141f, 28f, Brand.White, FontWeight.Bold,
            w = 342f, h = 68f, lineHeight = 34f, modifier = Modifier.slideY(e, 16f, fade = true),
        )

        FigmaCircle(137f, 316f, 116f, SC.LiveChip, modifier = halo.then(fade))
        FigmaIcon(Icons.Outlined.MyLocation, 169f, 348f, 52f, Brand.Navy, modifier = fade)
        FigmaText("Allow location", 24f, 478f, 28f, Brand.Navy, FontWeight.Bold, w = 342f, align = TextAlign.Center, modifier = fade)
        FigmaText(
            "Used to detect where you are and tell you when you've arrived. Never shared with other students.",
            39f, 531f, 14f, SC.Muted, w = 312f, h = 54f, align = TextAlign.Center, lineHeight = 18f, modifier = fade,
        )
        SButton("Allow while using the app", 24f, 692f, 342f, 52f, onAllow, size = 13f, modifier = fade)
        STextButton("Not now", 24f, 765f, 342f, 37f, Brand.Navy, 14f, onNotNow, modifier = fade)
    }
}
