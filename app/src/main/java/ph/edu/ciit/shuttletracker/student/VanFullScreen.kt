package ph.edu.ciit.shuttletracker.student

import androidx.compose.runtime.Composable
import ph.edu.ciit.shuttletracker.data.Tower
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Frame "13 · Van full". Tap the "Van full" chip = back to normal waiting. */
@Composable
fun VanFullScreen(
    waitSec: Int,
    slideIn: Boolean,
    onBack: () -> Unit,
    onNotify: () -> Unit,
    onChange: () -> Unit,
    onClear: () -> Unit,
) {
    LiveScreen(
        slideIn = slideIn, onBack = onBack, from = Tower.GLITCH,
        shuttleProgress = 0.55f + 0.45f * (1f - waitSec / 360f),
        title = "This shuttle is full", sub = "Notify the driver for the next trip",
        belowBanner = "Next trip leaves in 10 min", belowBg = SC.PinkBg, belowFg = SC.Red,
        heading = "SHUTTLE ARRIVES IN", etaText = etaMinutesText(waitSec), etaColor = Brand.Navy,
        chip = SheetChip.VanFull, clock = clockPlus(waitSec), onChip = onClear,
        seatsLeft = 0, waiting = 10,
    ) { sheet ->
        SButton("Notify Driver: I'm waiting for next trip", 24f, 722f, 342f, 52f, onNotify, modifier = sheet)
        STextButton("Change destination", 60f, 791f, 270f, 24f, Brand.Navy, 14f, onChange, modifier = sheet)
    }
}
