package ph.edu.ciit.shuttletracker.driver

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.data.Tower
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaCircle
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Pulsing green "live" dot used in the status card. */
@Composable
internal fun LiveDot(x: Float, y: Float) {
    val inf = rememberInfiniteTransition(label = "live")
    val k by inf.animateFloat(1f, 2.2f, infiniteRepeatable(tween(1000, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "k")
    val a by inf.animateFloat(0.5f, 0f, infiniteRepeatable(tween(1000, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "a")
    FigmaCircle(x - 5f * (k - 1f), y - 5f * (k - 1f), 10f * k, DC.Green, alpha = a)
    FigmaCircle(x, y, 10f, DC.Green)
}

/** Frame 02 - trip active, driving. */
@Composable
internal fun DriverActiveScreen(
    to: Tower,
    from: Tower,
    etaSeconds: Int,
    waitInterweave: Int,
    waitGlitch: Int,
    seatsLeft: Int,
    notifyLabel: String,
    notifyEnabled: Boolean,
    onNotify: () -> Unit,
    onPower: () -> Unit,
    onEdit: () -> Unit,
    onSchedule: () -> Unit,
    onProfile: () -> Unit,
) {
    Layer {
        MapOverlay()
        FigmaBox(24f, 148f, 342f, 86f, Brand.Navy, 20f, shadow = 8f)
        LiveDot(40f, 167f)
        FigmaText("Trip active, sharing location", 56f, 161f, 16f, Color.White, FontWeight.SemiBold)
        FigmaText("Location updates every 5 seconds", 40f, 189f, 11f, Color(0xFFB8D9E7), FontWeight.Medium)
        FigmaText("16 people  ·  100% electric", 40f, 211f, 10f, Color(0xFFB8D9E7), FontWeight.Medium)

        FigmaBox(214f, 246f, 176f, 24f, DC.LateBg, 12f)
        FigmaText("Running 4 min late", 214f, 252f, 11f, DC.LateText, FontWeight.SemiBold, w = 176f, align = TextAlign.Center)
        FigmaText("Scheduled 11:45 · left 11:49", 210f, 274f, 9f, DC.LateText, FontWeight.SemiBold)
        FigmaBox(24f, 378f, 104f, 28f, Color.White, 12f, shadow = 4f)
        FigmaText("Arrived at stop", 24f, 385f, 11f, Brand.Navy, FontWeight.Bold, w = 104f, align = TextAlign.Center)

        DriverHeader("Driver Panel", 30f, onProfile)
        DriverSheet()
        FigmaText("NEXT STOP", 24f, 485f, 10f, DC.Muted, FontWeight.SemiBold, letterSpacing = 0.5f)
        SwapText(to.short(), 24f, 502f, 22f, Brand.Navy, FontWeight.Bold)
        FigmaText("ETA 11:54 AM", 24f, 537f, 11f, DC.Muted, FontWeight.Medium)
        val eta = if (etaSeconds >= 60) "${(etaSeconds + 59) / 60} min" else "$etaSeconds sec"
        SwapText(eta, 216f, 502f, 22f, Brand.Navy, FontWeight.Bold, w = 150f, align = TextAlign.End)
        FigmaBox(215f, 533f, 151f, 24f, DC.Light, 12f)
        FigmaText("Students see this live", 215f, 539f, 10f, Brand.Navy, FontWeight.SemiBold, w = 151f, align = TextAlign.Center)

        StatTiles(waitInterweave, waitGlitch, seatsLeft, seatsLeft <= 0)
        DriverControls(
            active = true, statusTitle = "Active: driving", statusSub = "${from.short()} to ${to.short()}",
            notifyLabel = notifyLabel, notifyEnabled = notifyEnabled, onNotify = onNotify, onPower = onPower,
            onEdit = onEdit, onSchedule = onSchedule,
        )
    }
}
