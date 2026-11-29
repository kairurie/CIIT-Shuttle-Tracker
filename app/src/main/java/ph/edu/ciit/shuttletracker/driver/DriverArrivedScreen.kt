package ph.edu.ciit.shuttletracker.driver

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.data.ScheduleData
import ph.edu.ciit.shuttletracker.data.Tower
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Frames 03 (boarding), 04 (countdown tick) and 05 (van full). */
@Composable
internal fun DriverArrivedScreen(
    at: Tower,
    next: Tower,
    boarded: Int,
    capacity: Int,
    boardSeconds: Int,
    waitInterweave: Int,
    waitGlitch: Int,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onStartTrip: () -> Unit,
    onPower: () -> Unit,
    onEdit: () -> Unit,
    onSchedule: () -> Unit,
    onProfile: () -> Unit,
) {
    val seatsLeft = (capacity - boarded).coerceAtLeast(0)
    val full = seatsLeft == 0
    Layer {
        MapOverlay()
        FigmaBox(24f, 148f, 342f, 86f, Brand.Navy, 20f, shadow = 8f)
        LiveDot(40f, 167f)
        FigmaText("Arrived at ${at.short()}", 56f, 161f, 16f, Color.White, FontWeight.SemiBold)
        FigmaText("Boarding now · location sharing is live", 40f, 189f, 11f, Color(0xFFB8D9E7), FontWeight.Medium)
        FigmaText("16 people  ·  100% electric", 40f, 211f, 10f, Color(0xFFB8D9E7), FontWeight.Medium)

        DriverHeader("Driver Panel", 30f, onProfile)
        DriverSheet()
        FigmaText("BOARDING", 24f, 485f, 10f, DC.Muted, FontWeight.SemiBold, letterSpacing = 0.5f)
        SwapText(boarded.toString(), 24f, 503f, 28f, Brand.Navy, FontWeight.Bold)
        FigmaText("/ $capacity on board", 64f, 516f, 12f, Brand.Navy, FontWeight.SemiBold)
        PressButton("−", 146f, 492f, 48f, 48f, onMinus, color = Brand.PageBg, textColor = Brand.Navy, radius = 14f, size = 24f)
        PressButton("+", 206f, 492f, 48f, 48f, onPlus, color = DC.Light, textColor = Brand.Navy, radius = 14f, size = 24f)
        SwapText(ScheduleData.formatEta(boardSeconds), 276f, 485f, 28f, Brand.Navy, FontWeight.Bold, w = 100f, align = TextAlign.Center)
        FigmaText("boarding time", 276f, 513f, 10f, DC.Muted, FontWeight.Medium, w = 100f, align = TextAlign.Center)
        if (full) {
            FigmaBox(24f, 545f, 72f, 24f, DC.DangerBg, 12f)
            FigmaText("Van full", 24f, 551f, 11f, DC.Danger, FontWeight.Bold, w = 72f, align = TextAlign.Center)
        }

        StatTiles(waitInterweave, waitGlitch, seatsLeft, full)
        DriverControls(
            active = true, statusTitle = "Active: boarding", statusSub = "${at.short()} to ${next.short()}",
            notifyLabel = "Start trip to ${next.short()}", notifyEnabled = true, onNotify = onStartTrip,
            onPower = onPower, onEdit = onEdit, onSchedule = onSchedule,
        )
    }
}
