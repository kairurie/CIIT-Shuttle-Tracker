package ph.edu.ciit.shuttletracker.student

import androidx.compose.runtime.Composable
import ph.edu.ciit.shuttletracker.data.Tower

/** Frame "07 · Shuttle arriving — 1 min". Tap "Get ready" = board now (demo). */
@Composable
fun ShuttleArrivingScreen(
    waitSec: Int,
    slideIn: Boolean,
    onBack: () -> Unit,
    onChange: () -> Unit,
    onCancel: () -> Unit,
    onBoardNow: () -> Unit,
) {
    LiveScreen(
        slideIn = slideIn, onBack = onBack, from = Tower.GLITCH,
        shuttleProgress = 0.55f + 0.45f * (1f - waitSec / 360f),
        title = "Shuttle is on the way", sub = "Updating live",
        topBanner = "Shuttle arriving in 1 min at Interweave",
        heading = "SHUTTLE ARRIVES IN", etaText = etaMinutesText(waitSec), etaColor = SC.EtaBlue,
        chip = SheetChip.GetReady, clock = clockPlus(waitSec), pulseEta = true, onChip = onBoardNow,
        seatsLeft = 5, waiting = 11,
    ) { sheet -> NotifiedControls(sheet, onChange, onCancel) }
}
