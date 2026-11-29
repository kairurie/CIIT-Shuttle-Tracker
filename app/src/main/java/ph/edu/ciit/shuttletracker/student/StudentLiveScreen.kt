package ph.edu.ciit.shuttletracker.student

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.domain.EtaCalculator
import ph.edu.ciit.shuttletracker.domain.EtaCalculator.Situation
import ph.edu.ciit.shuttletracker.domain.EtaCalculator.Verdict
import ph.edu.ciit.shuttletracker.domain.Freshness
import ph.edu.ciit.shuttletracker.domain.QueueStatus
import ph.edu.ciit.shuttletracker.domain.Shuttle
import ph.edu.ciit.shuttletracker.domain.ShuttleStatus
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.domain.TowerGeo
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaCircle
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.theme.Brand

internal class LiveActions(
    val onBack: () -> Unit,
    val onProfile: () -> Unit,
    val onNotify: () -> Unit,
    val onImHere: () -> Unit,
    val onBoarding: () -> Unit,
    val onCancel: () -> Unit,
    val onSchedule: () -> Unit,
    val onSettings: () -> Unit,
    val onEtaInfo: () -> Unit,
)

/** Shuttle position on the drawn map: along the route while moving, at the tower while dwelling. */
internal fun mapProgress(u: StudentUi): Pair<Tower, Float?> {
    val s = u.shuttle
    if (!u.online || s == null) return (u.st.pickup ?: Tower.INTERWEAVE) to null
    return when (s.status) {
        ShuttleStatus.EN_ROUTE -> (s.tower ?: Tower.INTERWEAVE) to s.progress.toFloat()
        ShuttleStatus.AT_TOWER -> (s.tower ?: Tower.INTERWEAVE) to 0f
        ShuttleStatus.OFFLINE -> (u.st.pickup ?: Tower.INTERWEAVE) to null
    }
}

internal fun shuttlePos(u: StudentUi): TowerGeo.P? {
    val s = u.shuttle ?: return null
    if (!u.online) return null
    val lat = s.lat; val lng = s.lng
    return if (lat != null && lng != null) TowerGeo.P(lat, lng) else null
}

/**
 * The live ETA screen (replaces the old waiting / notified / arriving / delay / van-full frames, which were the
 * same layout with fixed texts). Everything shown comes from state: ETA model, verdict, queue, seats, schedule.
 */
@Composable
internal fun StudentLiveScreen(u: StudentUi, slideIn: Boolean, a: LiveActions) {
    val pickup = u.st.pickup ?: return
    val dest = pickup.other
    val eta = u.eta
    val sh = u.shuttle
    val verdict = u.verdict
    val waiting = u.st.waiting
    val full = u.online && sh?.isFull == true
    val delay = sh?.delayMin?.takeIf { it > 0 && u.online }

    val title = when {
        eta == null -> "Checking the shuttle…"
        full && eta.situation != Situation.HERE -> "This shuttle is full"
        delay != null -> "Shuttle is delayed"
        else -> when (eta.situation) {
            Situation.HERE -> "Shuttle is here at ${pickup.short}"
            Situation.COMING_TO_ME -> "Shuttle is on the way"
            Situation.AT_OTHER -> "Shuttle is at ${dest.short}"
            Situation.HEADING_AWAY -> "Shuttle is heading to ${dest.short} first"
            Situation.OFFLINE -> "No shuttle running"
            Situation.NO_SERVICE -> "Not running today"
        }
    }
    val sub = when {
        eta == null -> ""
        u.online && eta.situation != Situation.HERE -> eta.message
        else -> eta.message
    }
    val note = sh?.note?.takeIf { u.online }
    val (bannerText, bannerBg, bannerFg) = when {
        !u.st.connected -> Triple("You're offline · showing the last known data", SC.PinkBg, SC.Red)
        u.st.error != null -> Triple(u.st.error, SC.PinkBg, SC.Red)
        full -> Triple("Van full" + (note?.let { " · $it" } ?: ", wait for the next trip"), SC.PinkBg, SC.Red)
        delay != null -> Triple("Delayed about $delay min" + (note?.let { " · $it" } ?: ""), SC.Peach, SC.Brown)
        note != null -> Triple(note, SC.Peach, SC.Brown)
        u.freshness == Freshness.STALE -> Triple(u.freshLabel, SC.Peach, SC.Brown)
        else -> Triple(null, SC.PinkBg, SC.Red)
    }
    val (from, prog) = mapProgress(u)
    val facts = "${Shuttle.ID} · Trip ${u.tripNumber} today · ${sh?.capacity ?: Shuttle.CAPACITY} seats"

    LiveFrame(
        slideIn = slideIn, onBack = a.onBack, onProfile = a.onProfile, chipText = "${pickup.short} → ${dest.short}",
        mapFrom = from, shuttleProgress = prog, shuttlePos = shuttlePos(u), you = youNear(pickup),
        title = title, sub = sub, facts = facts, live = u.online,
        belowBanner = bannerText, belowBg = bannerBg, belowFg = bannerFg,
    ) { sheet ->
        // heading + chip
        FigmaText(if (eta?.situation == Situation.HERE) "SHUTTLE IS HERE" else "SHUTTLE ARRIVES IN", 24f, 460f, 12f, SC.Muted,
            FontWeight.SemiBold, w = 240f, letterSpacing = 0.3f, modifier = sheet)
        when {
            full -> Chip("Van full", SC.PinkBg, SC.Red, sheet)
            verdict?.verdict == Verdict.HEAD_DOWN -> Chip("Get ready", SC.LiveChip, Brand.Navy, sheet)
            u.freshness == Freshness.LIVE || u.freshness == Freshness.RECENT -> LiveChip(sheet)
            u.freshness == Freshness.STALE -> Chip("Stale", SC.Peach, SC.Brown, sheet)
            else -> Chip("Offline", SC.Hairline, SC.Muted, sheet)
        }
        // big number
        val headDown = verdict?.verdict == Verdict.HEAD_DOWN
        if (headDown) FigmaBox(18f, 476f, 200f, 60f, Brand.Cyan, radius = 20f, alpha = rememberPulse(0.04f, 0.18f, 700), modifier = sheet)
        val etaColor = when {
            !u.online -> SC.Muted
            delay != null -> SC.EtaOrange
            headDown -> SC.EtaBlue
            else -> Brand.Navy
        }
        val c by animateColorAsState(etaColor, tween(400), label = "etaColor")
        val big = when {
            eta?.situation == Situation.HERE -> "Now"
            eta?.situation == Situation.NO_SERVICE -> "—"
            else -> EtaCalculator.etaText(u.etaShown)
        }
        FigmaText(big, 24f, 476f, 48f, c, FontWeight.Bold, w = 260f, maxLines = 1, modifier = sheet)
        // clock time + freshness
        val clock = when {
            eta?.situation == Situation.HERE -> eta.departsInSec?.let { "Leaves about ${clockAt(u.now + it * 1000L)}" } ?: "Boarding now"
            u.etaShown != null -> "ETA ${clockAt(u.now + u.etaShown * 1000L)}"
            else -> ""
        }
        FigmaText(clock, 24f, 538f, 14f, Brand.Navy, FontWeight.SemiBold, w = 200f, maxLines = 1, modifier = sheet)
        if (waiting != null) {
            FigmaBox(210f, 532f, 156f, 30f, SC.NotifiedBg, radius = 15f, modifier = sheet)
            FigmaText(if (waiting == QueueStatus.WAITING) "✓ Driver knows you're here" else "✓ Driver notified", 210f, 538f, 12f,
                SC.NotifiedText, FontWeight.SemiBold, w = 156f, align = TextAlign.Center, maxLines = 1, modifier = sheet)
        } else {
            FigmaText(u.freshLabel + if (eta?.lowConfidence == true && u.online) " · estimate" else "", 200f, 540f, 12f, SC.Muted,
                FontWeight.Medium, w = 166f, align = TextAlign.End, maxLines = 1, modifier = sheet)
        }

        // verdict chip: the headline feature
        if (verdict != null) VerdictBanner(verdict, sheet)

        // seats / waiting tiles (real data)
        val seats = if (u.online && sh != null) sh.seatsLeft.toString() else "—"
        val fullTile = full
        FigmaBox(24f, 632f, 165f, 72f, if (fullTile) SC.PinkBg else SC.SeatsFill, radius = 16f, modifier = sheet)
        FigmaText(seats, 36f, 638f, 28f, if (fullTile) SC.Red else SC.SeatsText, FontWeight.Bold, modifier = sheet)
        FigmaText("Seats left", 36f, 676f, 13f, if (fullTile) SC.Red else SC.SeatsText, FontWeight.Bold, modifier = sheet)
        FigmaBox(201f, 632f, 165f, 72f, Color.White, radius = 20f, borderColor = SC.Hairline, modifier = sheet)
        FigmaText(u.queue.at(pickup).total.toString(), 213f, 638f, 28f, Brand.Navy, FontWeight.Bold, w = 140f, modifier = sheet)
        FigmaText("Waiting at ${pickup.short}", 213f, 676f, 13f, Brand.Navy, FontWeight.Bold, w = 146f, maxLines = 1, modifier = sheet)

        // class planner (collapsed until a class time is set)
        val plan = u.plan
        FigmaBox(24f, 716f, 342f, 58f, SC.LiveChip, radius = 18f, modifier = sheet.pressable(24f, 716f, 342f, 58f, onClick = a.onSettings))
        if (plan == null) {
            FigmaText(if (u.settings.classMinute == null) "+  Add class time: will I make it?" else "Class time passed · tap to change", 40f, 735f, 14f,
                Brand.Navy, FontWeight.SemiBold, w = 310f, maxLines = 1, modifier = sheet)
        } else {
            FigmaText(plan.headline, 40f, 722f, 13f, if (plan.spareMin < 0) SC.Red else Brand.Navy, FontWeight.SemiBold, w = 310f,
                maxLines = 2, lineHeight = 16f, modifier = sheet)
            plan.walkHint?.let { FigmaText(it, 40f, 756f, 12f, SC.Muted, FontWeight.Medium, w = 310f, maxLines = 1, modifier = sheet) }
        }

        // main action (no cooldown anywhere: notify, cancel, notify again as often as needed)
        when {
            waiting == null && !u.st.onBoard -> SButton(if (full) "Notify Driver: I'm waiting for next trip" else "Notify Driver: I'm waiting",
                24f, 786f, 342f, 54f, a.onNotify, modifier = sheet)
            eta?.situation == Situation.HERE || waiting == QueueStatus.WAITING -> SButton("I'm boarding", 24f, 786f, 342f, 54f, a.onBoarding,
                bg = SC.NotifiedText, modifier = sheet)
            else -> SButton(if (headDown) "Are you downstairs? I'm here" else "I'm here (at the pickup)", 24f, 786f, 342f, 54f, a.onImHere,
                bg = if (headDown) Brand.Cyan else Brand.Navy, fg = if (headDown) Brand.Navy else Color.White, modifier = sheet)
        }
        STextButton("Change pickup", 24f, 846f, 160f, 44f, Brand.Navy, 14f, a.onBack, modifier = sheet)
        if (waiting != null) STextButton("Cancel waiting", 206f, 846f, 160f, 44f, SC.Red, 14f, a.onCancel, modifier = sheet)
        else STextButton("Schedule", 206f, 846f, 160f, 44f, Brand.Navy, 14f, a.onSchedule, modifier = sheet)
        STextButton("How is this ETA calculated?", 60f, 888f, 270f, 36f, SC.Muted, 12f, a.onEtaInfo, modifier = sheet)
    }
}

@Composable
private fun Chip(text: String, bg: Color, fg: Color, sheet: Modifier) {
    FigmaBox(270f, 454f, 96f, 30f, bg, radius = 15f, modifier = sheet)
    FigmaText(text, 270f, 460f, 12f, fg, FontWeight.SemiBold, w = 96f, align = TextAlign.Center, maxLines = 1, modifier = sheet)
}

@Composable
private fun LiveChip(sheet: Modifier) {
    FigmaBox(296f, 454f, 70f, 30f, SC.LiveChip, radius = 15f, modifier = sheet)
    FigmaCircle(306f, 466f, 6f, SC.Green, alpha = rememberPulse(0.4f, 1f, 800), modifier = sheet)
    FigmaText("Live", 314f, 460f, 12f, Brand.Navy, FontWeight.SemiBold, w = 46f, align = TextAlign.Center, modifier = sheet)
}

/** "Stay inside" (peach) / "Head down now" (cyan, pulsing) / "Board now" (green) / "Missed it" (pink). */
@Composable
private fun VerdictBanner(v: EtaCalculator.VerdictResult, sheet: Modifier) {
    val (bg, fg) = when (v.verdict) {
        Verdict.STAY_INSIDE -> SC.Peach to SC.Brown
        Verdict.HEAD_DOWN -> Brand.Cyan to Brand.Navy
        Verdict.BOARD_NOW -> SC.NotifiedBg to SC.NotifiedText
        Verdict.MISSED -> SC.PinkBg to SC.Red
        Verdict.NO_SHUTTLE -> SC.Hairline to SC.Muted
    }
    val pulse = if (v.verdict == Verdict.HEAD_DOWN) rememberPulse(0.75f, 1f, 650) else 1f
    FigmaBox(24f, 568f, 342f, 52f, bg, radius = 20f, alpha = pulse, modifier = sheet)
    val text = when (v.verdict) {
        Verdict.STAY_INSIDE -> "${v.text} · stay cool, we'll tell you"
        else -> v.text
    }
    FigmaText(text, 36f, 583f, 15f, fg, FontWeight.Bold, w = 318f, align = TextAlign.Center, maxLines = 1, modifier = sheet)
}
