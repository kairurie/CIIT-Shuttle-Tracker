package ph.edu.ciit.shuttletracker.student

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
import ph.edu.ciit.shuttletracker.data.Tower
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.theme.Brand
import androidx.compose.ui.graphics.Color

/** Green confirmation card + cooldown note + the two links, shared with the arriving screen. */
@Composable
internal fun NotifiedControls(sheet: Modifier, onChange: () -> Unit, onCancel: () -> Unit) {
    FigmaBox(24f, 722f, 342f, 52f, SC.NotifiedBg, radius = 20f, modifier = sheet)
    FigmaText(
        "✓  Driver notified, they know you're waiting", 24f, 741f, 13f, SC.NotifiedText, FontWeight.SemiBold,
        w = 342f, align = TextAlign.Center, modifier = sheet,
    )
    FigmaText(
        "Notifications locked · 1 min", 24f, 783f, 10f, SC.Muted, FontWeight.Medium,
        w = 342f, align = TextAlign.Center, modifier = sheet,
    )
    STextButton("Change destination", 24f, 791f, 180f, 24f, Brand.Navy, 14f, onChange, modifier = sheet)
    STextButton("Cancel waiting", 221f, 791f, 145f, 24f, SC.Red, 14f, onCancel, modifier = sheet)
}

/** Frame "04 · Driver notified — toast". The toast slides in, stays ~2.6 s and slides away. */
@Composable
fun DriverNotifiedScreen(
    waitSec: Int,
    slideIn: Boolean,
    onBack: () -> Unit,
    onChange: () -> Unit,
    onCancel: () -> Unit,
) {
    var show by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(2600); show = false }
    val v = animVis(show, 380)

    LiveScreen(
        slideIn = slideIn, onBack = onBack, from = Tower.GLITCH,
        shuttleProgress = 0.55f + 0.45f * (1f - waitSec / 360f),
        title = "Shuttle is on the way", sub = "Updating live",
        heading = "SHUTTLE ARRIVES IN", etaText = etaMinutesText(waitSec), etaColor = Brand.Navy,
        chip = SheetChip.Live, clock = clockPlus(waitSec),
        seatsLeft = 5, waiting = 11,
        overlay = {
            if (v > 0.01f) {
                val m = Modifier.slideY(v, 28f, fade = true)
                FigmaBox(64f, 426f, 262f, 44f, Brand.Navy, radius = 16f, shadow = 8f, modifier = m)
                FigmaText(
                    "✓  Driver notified", 64f, 441f, 13f, Color.White, FontWeight.SemiBold,
                    w = 262f, align = TextAlign.Center, modifier = m,
                )
            }
        },
    ) { sheet -> NotifiedControls(sheet, onChange, onCancel) }
}
