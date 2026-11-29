package ph.edu.ciit.shuttletracker.student

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.domain.EtaCalculator
import ph.edu.ciit.shuttletracker.domain.Shuttle
import ph.edu.ciit.shuttletracker.domain.ShuttleStatus
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaIcon
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Frame "09 · On board": real ride progress and the real ETA to the destination (no scaling). */
@Composable
internal fun OnBoardScreen(u: StudentUi, onBack: () -> Unit, onProfile: () -> Unit, onNotOnBoard: () -> Unit) {
    val pickup = u.st.pickup ?: return
    val dest = pickup.other
    val sh = u.shuttle
    val moving = u.online && sh?.status == ShuttleStatus.EN_ROUTE && sh.toTower == dest
    val p = if (moving) sh!!.progress.toFloat().coerceIn(0f, 1f) else 0f
    val eta = if (moving) sh!!.etaToDestSec else null
    val (from, prog) = mapProgress(u)

    LiveFrame(
        slideIn = true, onBack = onBack, onProfile = onProfile, chipText = "Going to ${dest.label}",
        mapFrom = from, shuttleProgress = prog, shuttlePos = shuttlePos(u), you = null,
        title = "You're on board", sub = if (moving) "Heading to ${dest.label}" else "Waiting for the shuttle to leave ${pickup.short}",
        facts = "${Shuttle.ID} · Trip ${u.tripNumber} today · ${u.freshLabel}", live = u.online,
        height = 844f, sheetTop = 470f,
    ) { sheet ->
        FigmaText("ARRIVING AT ${dest.label.uppercase()} IN", 24f, 500f, 12f, SC.Muted, FontWeight.SemiBold, w = 300f, modifier = sheet)
        FigmaText(if (moving) EtaCalculator.etaText(eta) else "—", 24f, 518f, 48f, Brand.Navy, FontWeight.Bold, w = 220f, modifier = sheet)
        FigmaText(eta?.let { "ETA ${clockAt(u.now + it * 1000L)}" } ?: "Leaves soon", 24f, 580f, 14f, Brand.Navy, FontWeight.SemiBold, modifier = sheet)

        val done = 318f * p
        FigmaBox(36f, 632f, 318f, 6f, SC.Hairline, radius = 3f, modifier = sheet)
        FigmaBox(36f, 632f, done.coerceAtLeast(6f), 6f, Brand.Cyan, radius = 3f, modifier = sheet)
        FigmaBox(36f + done - 14f, 621f, 28f, 28f, Brand.White, radius = 14f, modifier = sheet)
        FigmaIcon(Icons.Outlined.DirectionsBus, 36f + done - 10f, 625f, 20f, Brand.Navy, modifier = sheet, contentDescription = "Shuttle")
        FigmaText(pickup.short, 24f, 656f, 13f, Brand.Navy, FontWeight.Bold, w = 150f, modifier = sheet)
        FigmaText(dest.short, 216f, 656f, 13f, Brand.Navy, FontWeight.Bold, w = 150f, align = TextAlign.End, modifier = sheet)
        FigmaBox(24f, 700f, 342f, 58f, SC.LiveChip, radius = 20f, modifier = sheet)
        FigmaText("I'll let you know when you arrive.", 38f, 719f, 14f, Brand.Navy, FontWeight.Medium, w = 314f, modifier = sheet)
        STextButton("Not on the shuttle? Undo", 60f, 776f, 270f, 44f, SC.Red, 14f, onNotOnBoard, modifier = sheet)
    }
}
