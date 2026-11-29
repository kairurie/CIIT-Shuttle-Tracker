package ph.edu.ciit.shuttletracker.driver

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.domain.DailyCounters
import ph.edu.ciit.shuttletracker.domain.EtaCalculator
import ph.edu.ciit.shuttletracker.domain.ScheduleEngine
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.domain.TripLog
import ph.edu.ciit.shuttletracker.domain.TripRecord
import ph.edu.ciit.shuttletracker.domain.TripStatus
import ph.edu.ciit.shuttletracker.domain.directionKey
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.figma.LocalFigmaScale
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** "Today's trips": totals on top, then one schedule-row style card per trip (completed + incomplete). */
@Composable
internal fun TripsScreen(visible: Boolean, counters: DailyCounters, trips: List<TripRecord>, onBack: () -> Unit, onProfile: () -> Unit) {
    val t = rememberShow(visible, 320)
    val k = LocalFigmaScale.current
    if (t <= 0.001f) return
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = t; translationY = (1f - t) * 60f * k * density }) {
        FigmaBox(0f, 0f, 390f, 844f, Brand.PageBg, modifier = Modifier.consumeTaps())
        DriverHeader("Today's trips", 30f, onProfile, showChips = false)

        // totals (stat-tile style: small label, big navy number)
        @Composable fun stat(x: Float, label: String, value: String) {
            FigmaBox(x, 148f, 106f, 76f, Color.White, 16f, borderColor = DC.Border)
            FigmaText(label, x + 12f, 158f, 12f, DC.Muted, FontWeight.SemiBold, w = 90f, maxLines = 1)
            FigmaText(value, x + 12f, 178f, 26f, Brand.Navy, FontWeight.Bold, w = 90f, maxLines = 1)
        }
        stat(24f, "TRIPS", counters.completed.toString())
        stat(142f, "PASSENGERS", counters.passengers.toString())
        stat(260f, "ON TIME", counters.onTimePct?.let { "$it%" } ?: "—")
        val i2g = counters.perDirection[directionKey(Tower.INTERWEAVE, Tower.GLITCH)] ?: 0
        val g2i = counters.perDirection[directionKey(Tower.GLITCH, Tower.INTERWEAVE)] ?: 0
        FigmaText("Avg ride ${EtaCalculator.etaText(counters.avgRideSec)} · avg dwell ${EtaCalculator.etaText(counters.avgDwellSec)} · " +
            "I→G $i2g · G→I $g2i · incomplete ${counters.incomplete}", 24f, 234f, 12f, DC.Muted, FontWeight.Medium, w = 342f, maxLines = 2)

        val list = trips.sortedByDescending { it.departedMs }.take(9)
        if (list.isEmpty()) FigmaText("No trips yet today. Trips are counted when the shuttle arrives at the other tower.",
            24f, 280f, 14f, Brand.Navy, w = 342f, lineHeight = 19f)
        list.forEachIndexed { i, tr ->
            val y = 270f + i * 58f
            FigmaBox(24f, y, 342f, 50f, Color.White, 16f, shadow = 2f)
            val num = tr.number?.let { "#$it" } ?: if (tr.status == TripStatus.IN_PROGRESS) "now" else "—"
            FigmaText(num, 36f, y + 15f, 15f, Brand.Navy, FontWeight.Bold, w = 40f)
            FigmaText("${tr.from.short} → ${tr.to.short}", 80f, y + 6f, 13f, Brand.Navy, FontWeight.SemiBold, w = 180f, maxLines = 1)
            val times = ScheduleEngine.formatTime(tr.departedMs) + (tr.arrivedMs?.let { " → " + ScheduleEngine.formatTime(it) } ?: "")
            FigmaText("$times · ${tr.passengers} pax", 80f, y + 26f, 12f, DC.Muted, FontWeight.Medium, w = 190f, maxLines = 1)
            val (chip, bg, fg) = when {
                tr.status == TripStatus.INCOMPLETE -> Triple("Incomplete", DC.DangerBg, DC.Danger)
                tr.status == TripStatus.IN_PROGRESS -> Triple("Driving", DC.Light, Brand.Navy)
                TripLog.isOnTime(tr) -> Triple("On time", Color(0xFFE1F5EC), Color(0xFF126B50))
                else -> Triple("${tr.lateMin} min late", DC.LateBg, DC.LateText)
            }
            FigmaBox(272f, y + 13f, 86f, 24f, bg, 12f)
            FigmaText(chip, 272f, y + 17f, 12f, fg, FontWeight.Bold, w = 86f, align = TextAlign.Center, maxLines = 1)
        }
        FigmaText("Counts reset at midnight (Manila time).", 24f, 788f, 12f, DC.Muted, w = 342f)
        FigmaText("‹  Driver Panel", 24f, 812f, 14f, Brand.Navy, FontWeight.Bold)
        FigmaBox(16f, 800f, 170f, 44f, Color.Transparent, 10f, modifier = Modifier.pressScale(scaleTo = 0.95f, onClick = onBack), label = "Back to driver panel") {}
    }
}
