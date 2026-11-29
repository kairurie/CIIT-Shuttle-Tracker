package ph.edu.ciit.shuttletracker.student

import androidx.compose.runtime.Composable
import ph.edu.ciit.shuttletracker.data.Tower
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Frame "15 · Delay". Tap the Live chip = back to normal waiting. */
@Composable
fun DelayScreen(
    waitSec: Int,
    slideIn: Boolean,
    onBack: () -> Unit,
    onNotify: () -> Unit,
    onChange: () -> Unit,
    onClear: () -> Unit,
) {
    val sec = waitSec + 300
    LiveScreen(
        slideIn = slideIn, onBack = onBack, from = Tower.GLITCH,
        shuttleProgress = 0.55f + 0.45f * (1f - waitSec / 360f),
        title = "Shuttle is delayed", sub = "Live driver GPS · Traffic on Campus Loop",
        belowBanner = "Delayed about 5 minutes, traffic", belowBg = SC.Peach, belowFg = SC.Brown,
        heading = "SHUTTLE ARRIVES IN", etaText = etaMinutesText(sec), etaColor = SC.EtaOrange,
        chip = SheetChip.Live, clock = clockPlus(sec), onChip = onClear,
        seatsLeft = 5, waiting = 10,
    ) { sheet ->
        SButton("Notify Driver: I'm waiting", 24f, 722f, 342f, 52f, onNotify, modifier = sheet)
        STextButton("Change destination", 60f, 791f, 270f, 24f, Brand.Navy, 14f, onChange, modifier = sheet)
    }
}
