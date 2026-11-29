package ph.edu.ciit.shuttletracker.student

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.domain.ScheduleEngine
import ph.edu.ciit.shuttletracker.domain.Shuttle
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaCircle
import ph.edu.ciit.shuttletracker.ui.figma.FigmaScreen
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/**
 * Frame "12 · Shuttle not running": the driver is offline. Shows the next REAL scheduled trip from my pickup
 * (or "No more trips today" / "Not running today"). Students can still say "I'm waiting": the driver sees it
 * the moment they go online.
 */
@Composable
internal fun NotRunningScreen(u: StudentUi, onBack: () -> Unit, onProfile: () -> Unit, onViewSchedule: () -> Unit, onNotify: () -> Unit) {
    val pickup = u.st.pickup ?: return
    val e = rememberEnter(520)
    val sheet = Modifier.slideY(e, 461f)
    val service = ScheduleEngine.isServiceDay(u.schedule, u.now)
    val next = ScheduleEngine.nextDeparture(u.schedule, pickup, u.now)
    val (label, big) = when {
        !service -> "No service today. First trip next service day" to
            (ScheduleEngine.firstDepartureAfterToday(u.schedule, pickup, u.now)?.let { ScheduleEngine.formatTime(it) } ?: "—")
        next == null -> "No more trips today. First trip tomorrow" to
            (ScheduleEngine.firstDepartureAfterToday(u.schedule, pickup, u.now)?.let { ScheduleEngine.formatTime(it) } ?: "—")
        else -> "Next trip from ${pickup.short} at" to ScheduleEngine.formatTime(next)
    }

    FigmaScreen(background = Brand.MapBg) {
        StudentMap(0f, null, youNear(pickup))
        FigmaBox(0f, 0f, 390f, 383f, Brand.PageBg, alpha = 0.4f)
        TowerLabels(0f)
        FigmaCircle(16f, 32f, 48f, Brand.White, shadow = 6f, modifier = Modifier.pressable(16f, 32f, 48f, 48f, onClick = onBack))
        FigmaText("‹", 16f, 35f, 30f, Brand.Navy, w = 48f, h = 36f, align = TextAlign.Center)
        ProfileButton(326f, 32f, onProfile)
        if (u.st.waiting != null) Banner("✓ Driver will see you're waiting as soon as they go online", 24f, 96f, 342f, 46f, SC.NotifiedBg, SC.NotifiedText)

        FigmaBox(0f, 383f, 390f, 461f, Brand.White, radius = 24f, shadow = 12f, modifier = sheet)
        FigmaBox(171f, 394f, 48f, 5f, Brand.SheetHandle, radius = 3f, modifier = sheet)
        FigmaText(
            if (service) "No shuttle running\nright now" else "Not running today", 24f, 420f, 26f, Brand.Navy, FontWeight.Bold,
            w = 342f, h = 62f, align = TextAlign.Center, lineHeight = 31f, modifier = sheet,
        )
        FigmaText(u.freshLabel, 24f, 488f, 12f, SC.Muted, FontWeight.Medium, w = 342f, align = TextAlign.Center, modifier = sheet)
        FigmaBox(40f, 516f, 310f, 116f, SC.Yellow, radius = 28f, modifier = sheet)
        FigmaText(label, 60f, 536f, 13f, Brand.Navy, FontWeight.Medium, w = 270f, maxLines = 1, modifier = sheet)
        FigmaText(big, 60f, 562f, 34f, Brand.Navy, FontWeight.Bold, w = 270f, modifier = sheet)
        FigmaText("${Shuttle.ID} · ${Shuttle.ROUTE_NAME} · ${Shuttle.CAPACITY} seats · Trip ${u.tripNumber} today", 24f, 646f, 12f, SC.Muted,
            FontWeight.Medium, w = 342f, align = TextAlign.Center, modifier = sheet)
        if (u.st.waiting == null) SButton("Notify Driver: I'm waiting", 24f, 680f, 342f, 52f, onNotify, modifier = sheet)
        SButton("View schedule", 24f, 744f, 342f, 52f, onViewSchedule, bg = Brand.PageBg, fg = Brand.Navy, modifier = sheet)
    }
}
