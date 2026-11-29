package ph.edu.ciit.shuttletracker.driver

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.data.Tower
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Frames 01 (ready - offline) and 08 (notification sent). */
@Composable
internal fun DriverReadyScreen(
    departure: String,
    from: Tower,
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
        FigmaBox(24f, 148f, 342f, 100f, DC.Yellow, 20f, shadow = 8f)
        FigmaText("Next Departure", 40f, 160f, 16f, Brand.Navy, FontWeight.Bold)
        SwapText(departure, 40f, 182f, 28f, Brand.Navy, FontWeight.Bold)
        SwapText("${from.short()} to ${from.other.short()}", 40f, 217f, 12f, Brand.Navy, FontWeight.SemiBold)
        FigmaBox(251f, 162f, 100f, 24f, DC.YellowSoft, 12f)
        FigmaText("Scheduled $departure", 251f, 168f, 10f, Brand.Navy, FontWeight.SemiBold, w = 100f, align = TextAlign.Center, maxLines = 1)

        DriverHeader("Hi, Driver!", 30f, onProfile)
        DriverSheet()
        FigmaText("NEXT 3 DEPARTURES", 24f, 481f, 10f, DC.Muted, FontWeight.SemiBold, letterSpacing = 0.5f)
        val rows = listOf(
            Triple("12:00 PM", "Interweave -> Glitch Tower", 501f),
            Triple("12:15 PM", "Glitch Tower -> Interweave", 524f),
            Triple("12:30 PM", "Interweave -> Glitch Tower", 547f),
        )
        rows.forEach { (t, r, y) ->
            FigmaText(t, 24f, y, 11f, Brand.Navy, FontWeight.Bold)
            FigmaText(r.replace("->", "→"), 104f, y + 1f, 10f, DC.Muted, FontWeight.Normal)
        }
        FigmaBox(320f, 544f, 46f, 24f, DC.Yellow, 12f)
        FigmaText("Peak", 320f, 550f, 10f, DC.AmberText, FontWeight.Bold, w = 46f, align = TextAlign.Center)

        StatTiles(waitInterweave, waitGlitch, seatsLeft, seatsLeft <= 0)
        DriverControls(
            active = false, statusTitle = "", statusSub = "", notifyLabel = notifyLabel,
            notifyEnabled = notifyEnabled, onNotify = onNotify, onPower = onPower, onEdit = onEdit, onSchedule = onSchedule,
        )
    }
}
