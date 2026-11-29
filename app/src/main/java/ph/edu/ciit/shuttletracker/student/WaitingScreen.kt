package ph.edu.ciit.shuttletracker.student

import androidx.compose.runtime.Composable
import ph.edu.ciit.shuttletracker.data.Tower
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Frame "03 · Waiting". Tap the Live chip = demo delay, tap "Seats left" = demo van full. */
@Composable
fun WaitingScreen(
    waitSec: Int,
    slideIn: Boolean,
    onBack: () -> Unit,
    onNotify: () -> Unit,
    onChange: () -> Unit,
    onDemoDelay: () -> Unit,
    onDemoFull: () -> Unit,
) {
    LiveScreen(
        slideIn = slideIn, onBack = onBack, from = Tower.GLITCH,
        shuttleProgress = 0.55f + 0.45f * (1f - waitSec / 360f),
        title = "Shuttle is on the way", sub = "Updating live",
        heading = "SHUTTLE ARRIVES IN", etaText = etaMinutesText(waitSec), etaColor = Brand.Navy,
        chip = SheetChip.Live, clock = clockPlus(waitSec), onChip = onDemoDelay,
        seatsLeft = 5, waiting = 10, onSeats = onDemoFull,
    ) { sheet ->
        SButton("Notify Driver: I'm waiting", 24f, 722f, 342f, 52f, onNotify, modifier = sheet)
        STextButton("Change destination", 60f, 791f, 270f, 24f, Brand.Navy, 14f, onChange, modifier = sheet)
    }
}
