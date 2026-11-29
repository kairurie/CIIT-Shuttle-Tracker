package ph.edu.ciit.shuttletracker.student

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.domain.Schedule
import ph.edu.ciit.shuttletracker.domain.ScheduleEngine
import ph.edu.ciit.shuttletracker.domain.Shuttle
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaCircle
import ph.edu.ciit.shuttletracker.ui.figma.FigmaScreen
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/**
 * Frame "19 · Today's schedule" from the single schedule source: departures from my pickup tower, past times
 * greyed and struck, next trip highlighted, peak windows marked, "Not running today" on no-service days.
 */
@Composable
internal fun ScheduleScreen(schedule: Schedule, pickup: Tower, now: Long, onBack: () -> Unit) {
    val head = rememberEnter(450)
    val guide = Modifier.slideY(rememberEnter(450, 100), 24f, fade = true)
    val rows = ScheduleEngine.rows(schedule, pickup, now)
    val service = ScheduleEngine.isServiceDay(schedule, now)
    val height = maxOf(844f, 360f + rows.size * 48f + 120f)

    FigmaScreen(background = Brand.PageBg, height = height, topInsetColor = Brand.Navy) {
        FigmaBox(0f, 0f, 390f, 216f, Brand.Navy)
        DimmedGlitch(150f, 30f, 240f, 73f)
        FigmaCircle(16f, 32f, 48f, Brand.White, shadow = 6f, modifier = Modifier.pressable(16f, 32f, 48f, 48f, onClick = onBack))
        FigmaText("‹", 16f, 35f, 30f, Brand.Navy, w = 48f, h = 36f, align = TextAlign.Center)
        FigmaText("Today's schedule", 24f, 117f, 28f, Brand.White, FontWeight.Bold, w = 342f, h = 33f, modifier = Modifier.slideY(head, 12f, fade = true))
        FigmaText("From ${pickup.label} → ${pickup.other.short} · ${Shuttle.ID}", 24f, 159f, 13f, SC.OnNavy, w = 342f, maxLines = 1,
            modifier = Modifier.slideY(head, 12f, fade = true))

        FigmaBox(24f, 236f, 342f, 94f, SC.Yellow, radius = 24f, modifier = guide)
        FigmaText("The printed schedule is only a guide.", 40f, 252f, 14f, Brand.Navy, FontWeight.Bold, w = 310f, modifier = guide)
        FigmaText("The live ETA comes from the driver's GPS.\nIt is the same number the driver sees.",
            40f, 278f, 13f, Brand.Navy, w = 310f, h = 40f, lineHeight = 17f, modifier = guide)

        if (!service || rows.isEmpty()) {
            FigmaBox(24f, 352f, 342f, 92f, Brand.White, radius = 24f, shadow = 2f, modifier = guide)
            FigmaText(if (!service) "Not running today" else "No trips scheduled", 40f, 370f, 22f, Brand.Navy, FontWeight.Bold, w = 310f, modifier = guide)
            FigmaText("Service runs Monday to Saturday.", 40f, 406f, 13f, SC.Muted, w = 310f, modifier = guide)
        }
        rows.forEachIndexed { i, r ->
            val y = 352f + i * 48f
            val bg = when { r.next -> SC.LiveChip; r.peak -> SC.SeatsFill; else -> Brand.White }
            FigmaBox(24f, y, 342f, 42f, bg, radius = 14f, shadow = if (r.next) 4f else 0f, modifier = guide)
            val color = if (r.past) SC.Muted else Brand.Navy
            val t = ScheduleEngine.formatTime(r.ms)
            FigmaText(t, 40f, y + 10f, 16f, color, if (r.past) FontWeight.Medium else FontWeight.Bold, w = 100f, modifier = guide)
            if (r.past) FigmaBox(40f, y + 21f, 8.5f * t.length, 1.2f, SC.Muted, modifier = guide)
            val tag = when { r.next -> "Next"; r.peak -> "Peak"; r.past -> "Departed"; else -> "" }
            FigmaText(tag, 270f, y + 12f, 13f, if (r.peak && !r.next) SC.SeatsText else color, FontWeight.Bold, w = 84f, align = TextAlign.End, modifier = guide)
        }
        SButton("Back", 24f, height - 90f, 342f, 52f, onBack)
    }
}
