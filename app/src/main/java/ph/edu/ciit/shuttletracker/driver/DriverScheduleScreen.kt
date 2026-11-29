package ph.edu.ciit.shuttletracker.driver

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import ph.edu.ciit.shuttletracker.domain.Schedule
import ph.edu.ciit.shuttletracker.domain.ScheduleEngine
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.domain.TripRecord
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.figma.LocalFigmaScale
import ph.edu.ciit.shuttletracker.ui.theme.Brand

private fun shortTime(ms: Long) = ScheduleEngine.formatTime(ms).removeSuffix(" AM").removeSuffix(" PM")

private fun rowY(i: Int): Float = 258f + 17.6f * i

/** Strike-through label for a past time. */
@Composable
private fun PastTime(text: String, x: Float, y: Float) {
    FigmaText(text, x, y, 12f, DC.Past, FontWeight.Medium)
    FigmaBox(x, y + 8f, 7f * text.length, 1f, DC.Past)
}

@Composable
private fun ScheduleColumn(rows: List<ScheduleEngine.Row>, x: Float, trips: List<TripRecord>) {
    rows.forEachIndexed { i, r ->
        val y = rowY(i)
        if (r.peak) FigmaBox(x - 4f, y - 2f, 172f, 18f, DC.Yellow, 6f)
        if (r.next) FigmaBox(x - 4f, y - 2f, 172f, 18f, DC.Selected, 4f)
        val t = shortTime(r.ms)
        if (r.past) {
            PastTime(t, x, y)
            val actual = trips.firstOrNull { it.scheduledMs == r.ms && it.from == r.from }?.departedMs
            FigmaText(actual?.let { "left ${shortTime(it)}" } ?: "—", x + 52f, y, 12f, DC.Muted, FontWeight.Normal, maxLines = 1)
        } else {
            FigmaText(t, x, y, 12f, Brand.Navy, FontWeight.Bold)
        }
        if (r.next) FigmaText("Next", x + 124f, y, 12f, Brand.Navy, FontWeight.Bold)
        else if (r.peak) FigmaText("Peak", x + 124f, y, 12f, DC.AmberText, FontWeight.Bold)
    }
}

/** Frame 09 - Today's schedule from the single schedule source, with real "left" times from the trip log. */
@Composable
internal fun DriverScheduleScreen(
    visible: Boolean, schedule: Schedule, now: Long, trips: List<TripRecord>, onBack: () -> Unit, onProfile: () -> Unit,
) {
    val t = rememberShow(visible, 320)
    val k = LocalFigmaScale.current
    if (t <= 0.001f) return
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = t; translationY = (1f - t) * 60f * k * density }) {
        FigmaBox(0f, 0f, 390f, 844f, Brand.PageBg, modifier = Modifier.consumeTaps())
        DriverHeader("Today's schedule", 30f, onProfile, showChips = false)
        FigmaText("Schedule is a guide · real departures may be late", 24f, 146f, 12f, DC.Muted, FontWeight.Normal)
        val service = ScheduleEngine.isServiceDay(schedule, now)
        if (!service) {
            FigmaBox(24f, 196f, 342f, 90f, DC.Yellow, 20f)
            FigmaText("Not running today", 40f, 214f, 20f, Brand.Navy, FontWeight.Bold)
            FigmaText("No shuttle service on Sundays and holidays.", 40f, 248f, 13f, Brand.Navy)
        } else {
            FigmaText("Peak windows highlighted · times in Manila", 24f, 168f, 12f, Brand.Navy, FontWeight.Bold)
            FigmaBox(16f, 196f, 175f, 32f, Brand.Navy, 14f)
            FigmaText("Interweave →", 28f, 204f, 13f, Color.White, FontWeight.Bold)
            FigmaBox(199f, 196f, 175f, 32f, Brand.Cyan, 14f)
            FigmaText("Glitch Tower →", 211f, 204f, 13f, Brand.Navy, FontWeight.Bold)
            FigmaText("Scheduled / actual", 24f, 236f, 12f, DC.Muted, FontWeight.Normal)
            FigmaText("Scheduled / actual", 207f, 236f, 12f, DC.Muted, FontWeight.Normal)
            ScheduleColumn(ScheduleEngine.rows(schedule, Tower.INTERWEAVE, now), 24f, trips)
            ScheduleColumn(ScheduleEngine.rows(schedule, Tower.GLITCH, now), 207f, trips)
            val last = Tower.entries.mapNotNull { tw -> ScheduleEngine.departuresToday(schedule, tw, now).lastOrNull()?.let { tw to it } }
                .maxByOrNull { it.second }
            FigmaText("Morning times AM · 12:00 onward PM", 24f, 760f, 12f, DC.Muted, FontWeight.Normal)
            if (last != null) FigmaText("Last trip ${ScheduleEngine.formatTime(last.second)} from ${last.first.short}", 24f, 780f, 14f, Brand.Navy, FontWeight.Bold)
        }
        FigmaText("‹  Driver Panel", 24f, 812f, 14f, Brand.Navy, FontWeight.Bold)
        FigmaBox(16f, 800f, 170f, 44f, Color.Transparent, 10f, modifier = Modifier.pressScale(scaleTo = 0.95f, onClick = onBack), label = "Back to driver panel") {}
    }
}
