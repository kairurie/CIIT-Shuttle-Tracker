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
import ph.edu.ciit.shuttletracker.domain.EtaCalculator
import ph.edu.ciit.shuttletracker.domain.ScheduleEngine
import ph.edu.ciit.shuttletracker.domain.Shuttle
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.domain.TripLog
import ph.edu.ciit.shuttletracker.service.DriverLocationService
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaCircle
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Callbacks shared by the three driver screens. */
internal class DriverActions(
    val onPower: () -> Unit,
    val onNotify: () -> Unit,
    val onEdit: () -> Unit,
    val onSchedule: () -> Unit,
    val onProfile: () -> Unit,
    val onTrips: () -> Unit,
    val onStartTrip: () -> Unit,
    val onArrivedManual: () -> Unit,
    val onSeats: (Int) -> Unit,
    val onUndoSeats: () -> Unit,
    val onPickTower: (Tower) -> Unit,
)

private val OnNavy = Color(0xFFB8D9E7)

/** Pulsing green "live" dot used in the status card. */
@Composable
internal fun LiveDot(x: Float, y: Float) {
    val inf = rememberInfiniteTransition(label = "live")
    val k by inf.animateFloat(1f, 2.2f, infiniteRepeatable(tween(1000, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "k")
    val a by inf.animateFloat(0.5f, 0f, infiniteRepeatable(tween(1000, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "a")
    FigmaCircle(x - 5f * (k - 1f), y - 5f * (k - 1f), 10f * k, DC.Green, alpha = a)
    FigmaCircle(x, y, 10f, DC.Green)
}

private fun mmss(sec: Int): String { val s = kotlin.math.abs(sec); return "%d:%02d".format(s / 60, s % 60) }

@Composable
private fun Header(u: DriverUi, title: String, a: DriverActions) {
    val age = u.gpsAgeSec
    val acc = u.s.lastFix?.accuracy
    val gps = when {
        age == null || acc == null -> "No GPS"
        age > 20 -> "GPS lost"
        acc <= 25 -> "GPS OK"
        else -> "GPS weak"
    }
    val net = when {
        !u.s.connected -> "Offline"
        u.s.pendingWrites -> "Syncing"
        else -> "Online"
    }
    DriverHeader(title, 30f, a.onProfile, gpsChip = gps, netChip = net, netOk = u.s.connected)
}

// ------------------------------------------------------------------------------------- READY (offline)

@Composable
internal fun DriverReadyScreen(u: DriverUi, selected: Tower, a: DriverActions) {
    val nextDep = ScheduleEngine.nextDeparture(u.schedule, selected, u.now)
    Layer {
        FigmaBox(24f, 148f, 342f, 100f, DC.Yellow, 20f, shadow = 8f)
        FigmaText("Next departure", 40f, 160f, 16f, Brand.Navy, FontWeight.Bold)
        SwapText(nextDep?.let(ScheduleEngine::formatTime) ?: "No more trips", 40f, 182f, 28f, Brand.Navy, FontWeight.Bold)
        SwapText("${selected.short} to ${selected.other.short}", 40f, 218f, 13f, Brand.Navy, FontWeight.SemiBold)
        if (nextDep != null) {
            val inMin = ((nextDep - u.now) / 60_000L).toInt()
            FigmaBox(246f, 162f, 106f, 26f, DC.YellowSoft, 13f)
            FigmaText(if (inMin <= 0) "now" else "in $inMin min", 246f, 167f, 12f, Brand.Navy, FontWeight.SemiBold, w = 106f, align = TextAlign.Center, maxLines = 1)
        }

        // where am I starting? GPS-detected tower is preselected; driver can override
        FigmaText("GO ONLINE AT", 24f, 262f, 12f, DC.Muted, FontWeight.SemiBold, letterSpacing = 0.5f)
        Tower.entries.forEachIndexed { i, t ->
            val sel = t == selected
            val x = 24f + i * 124f
            PressButton(t.short + if (u.s.detectedTower == t) " · GPS" else "", x, 282f, 116f, 46f, { a.onPickTower(t) },
                color = if (sel) Brand.Navy else Color.White, textColor = if (sel) Color.White else Brand.Navy,
                radius = 14f, size = 13f, borderColor = if (sel) null else DC.Border)
        }
        // compact advisor: who is waiting right now
        val q = u.queue
        FigmaBox(24f, 340f, 238f, 64f, Color.White, 20f, shadow = 6f, borderColor = DC.Border)
        FigmaText("WAITING NOW", 40f, 350f, 12f, DC.Muted, FontWeight.SemiBold)
        FigmaText(if (q.total == 0) "Nobody yet" else "${q.interweave.total} at Interweave · ${q.glitch.total} at Glitch",
            40f, 370f, 15f, Brand.Navy, FontWeight.Bold, w = 214f, maxLines = 1)
        TripsTile(u.counters.completed, a.onTrips)

        Header(u, "Hi, Driver!", a)
        DriverSheet()
        FigmaText("NEXT 3 DEPARTURES", 24f, 478f, 12f, DC.Muted, FontWeight.SemiBold, letterSpacing = 0.5f)
        if (u.next3.isEmpty()) FigmaText(if (ScheduleEngine.isServiceDay(u.schedule, u.now)) "No more trips today" else "No service today",
            24f, 502f, 14f, Brand.Navy, FontWeight.Bold)
        u.next3.forEachIndexed { i, r ->
            val y = 500f + i * 24f
            FigmaText(ScheduleEngine.formatTime(r.ms), 24f, y, 13f, Brand.Navy, FontWeight.Bold)
            FigmaText("${r.from.short} → ${r.to.short}", 104f, y, 13f, DC.Muted, FontWeight.Normal, w = 200f, maxLines = 1)
            if (r.peak) {
                FigmaBox(316f, y - 2f, 50f, 22f, DC.Yellow, 11f)
                FigmaText("Peak", 316f, y + 1f, 12f, DC.AmberText, FontWeight.Bold, w = 50f, align = TextAlign.Center)
            }
        }

        StatTiles(u.queue.interweave, u.queue.glitch, u.s.seatsLeft, u.s.seatsLeft <= 0)
        DriverControls(
            active = false, statusTitle = "", statusSub = "Tap to go online at ${selected.short}",
            notifyLabel = "Notify students", notifyEnabled = true, onNotify = a.onNotify,
            onPower = a.onPower, onEdit = a.onEdit, onSchedule = a.onSchedule,
        )
    }
}

// ------------------------------------------------------------------------------------ EN_ROUTE (driving)

@Composable
internal fun DriverActiveScreen(u: DriverUi, a: DriverActions) {
    val s = u.s
    val to = s.toTower ?: return
    val from = s.tower ?: to.other
    val trip = s.trip
    Layer {
        FigmaBox(24f, 148f, 342f, 86f, Brand.Navy, 20f, shadow = 8f)
        LiveDot(40f, 167f)
        FigmaText("Trip active, sharing location", 56f, 159f, 16f, Color.White, FontWeight.SemiBold)
        FigmaText("Location updates every ${DriverLocationService.INTERVAL_MS / 1000} seconds", 40f, 186f, 12f, OnNavy, FontWeight.Medium)
        FigmaText("${s.seatsTaken} on board · ${Shuttle.CAPACITY} seats · 100% electric", 40f, 206f, 12f, OnNavy, FontWeight.Medium)

        val late = trip?.lateMin
        val onTime = trip == null || TripLog.isOnTime(trip)
        FigmaBox(176f, 244f, 190f, 28f, if (onTime) Color(0xFFE1F5EC) else DC.LateBg, 14f)
        FigmaText(if (onTime) "On time" else "Running $late min late", 176f, 250f, 13f,
            if (onTime) Color(0xFF126B50) else DC.LateText, FontWeight.SemiBold, w = 190f, align = TextAlign.Center)
        val left = s.departedAtMs?.let(ScheduleEngine::formatTime) ?: ""
        FigmaText(trip?.scheduledMs?.let { "Scheduled ${ScheduleEngine.formatTime(it)} · left $left" } ?: "Left $left",
            150f, 278f, 12f, DC.LateText, FontWeight.SemiBold, w = 216f, align = TextAlign.End, maxLines = 1)

        // manual fallback if GPS can't confirm arrival (not required while driving)
        PressButton("I've arrived", 24f, 372f, 130f, 46f, a.onArrivedManual, color = Color.White, textColor = Brand.Navy,
            radius = 14f, size = 13f, shadow = 4f)
        TripsTile(u.counters.completed, a.onTrips)

        Header(u, "Driver Panel", a)
        DriverSheet()
        FigmaText("NEXT STOP", 24f, 478f, 12f, DC.Muted, FontWeight.SemiBold, letterSpacing = 0.5f)
        SwapText(to.short, 24f, 496f, 26f, Brand.Navy, FontWeight.Bold)
        val eta = s.etaSec
        FigmaText(eta?.let { "ETA ${ScheduleEngine.formatTime(u.now + it * 1000L)}" } ?: "ETA —", 24f, 534f, 14f, DC.Muted, FontWeight.SemiBold)
        SwapText(EtaCalculator.etaText(eta), 196f, 492f, 34f, Brand.Navy, FontWeight.Bold, w = 170f, align = TextAlign.End)
        FigmaBox(205f, 534f, 161f, 28f, DC.Light, 14f)
        FigmaText("Students see this live", 205f, 540f, 12f, Brand.Navy, FontWeight.SemiBold, w = 161f, align = TextAlign.Center)

        StatTiles(u.queue.interweave, u.queue.glitch, s.seatsLeft, s.seatsLeft <= 0, here = to)
        DriverControls(
            active = true, statusTitle = "Driving", statusSub = "${from.short} to ${to.short}",
            notifyLabel = "Notify students", notifyEnabled = true, onNotify = a.onNotify, onPower = a.onPower,
            onEdit = a.onEdit, onSchedule = a.onSchedule,
        )
    }
}

// ------------------------------------------------------------------------------- AT_TOWER (dwell)

@Composable
internal fun DriverArrivedScreen(u: DriverUi, a: DriverActions) {
    val s = u.s
    val at = s.tower ?: return
    val next = at.other
    val full = s.seatsLeft == 0
    Layer {
        FigmaBox(24f, 148f, 342f, 86f, Brand.Navy, 20f, shadow = 8f)
        LiveDot(40f, 167f)
        FigmaText("At ${at.short}", 56f, 159f, 16f, Color.White, FontWeight.SemiBold)
        FigmaText("Boarding now · location sharing is live", 40f, 186f, 12f, OnNavy, FontWeight.Medium)
        val dep = u.departureMs
        FigmaText(
            "Here ${mmss(u.dwellSec)}" + (dep?.let { " · departs ${ScheduleEngine.formatTime(it)}" } ?: " · no more scheduled trips") +
                (s.delayMin?.takeIf { it > 0 }?.let { " (+$it min)" } ?: ""),
            40f, 206f, 12f, OnNavy, FontWeight.Medium, w = 316f, maxLines = 1,
        )
        u.advice?.let { AdvisorCard(it, 244f) }
        PressButton("Message students", 24f, 372f, 160f, 46f, a.onNotify, color = Color.White, textColor = Brand.Navy,
            radius = 14f, size = 13f, shadow = 4f)
        TripsTile(u.counters.completed, a.onTrips)

        Header(u, "Driver Panel", a)
        DriverSheet()
        FigmaText("BOARDING", 24f, 478f, 12f, DC.Muted, FontWeight.SemiBold, letterSpacing = 0.5f)
        SwapText(s.seatsTaken.toString(), 24f, 496f, 30f, Brand.Navy, FontWeight.Bold)
        FigmaText("/ ${s.capacity}", 66f, 510f, 14f, Brand.Navy, FontWeight.SemiBold)
        PressButton("−", 120f, 490f, 52f, 52f, { a.onSeats(-1) }, color = Brand.PageBg, textColor = Brand.Navy, radius = 14f, size = 26f)
        PressButton("+", 182f, 490f, 52f, 52f, { a.onSeats(1) }, color = DC.Light, textColor = Brand.Navy, radius = 14f, size = 26f)
        val until = dep?.let { ((it - u.now) / 1000).toInt() }
        SwapText(until?.let { (if (it < 0) "+" else "") + mmss(it) } ?: "--:--", 250f, 488f, 28f,
            if (until != null && until < 0) DC.LateText else Brand.Navy, FontWeight.Bold, w = 116f, align = TextAlign.Center)
        FigmaText(if (until != null && until < 0) "past schedule" else "to departure", 250f, 522f, 12f, DC.Muted, FontWeight.Medium, w = 116f, align = TextAlign.Center)
        if (s.undoSeats != null) {
            PressButton("Seats reset to 0 · Undo", 24f, 546f, 210f, 26f, a.onUndoSeats, color = DC.Light, textColor = Brand.Navy, radius = 13f, size = 12f)
        } else if (full) {
            FigmaBox(24f, 546f, 90f, 26f, DC.DangerBg, 13f)
            FigmaText("Van full", 24f, 551f, 12f, DC.Danger, FontWeight.Bold, w = 90f, align = TextAlign.Center)
        }

        StatTiles(u.queue.interweave, u.queue.glitch, s.seatsLeft, full, here = at)
        DriverControls(
            active = true, statusTitle = "Online · boarding", statusSub = "${at.short} to ${next.short}",
            notifyLabel = "Start trip to ${next.short}", notifyEnabled = true, onNotify = a.onStartTrip,
            onPower = a.onPower, onEdit = a.onEdit, onSchedule = a.onSchedule,
        )
    }
}
