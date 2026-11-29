package ph.edu.ciit.shuttletracker.student

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.data.Tower
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaIcon
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Frame "09 · On board". [progress] 0..1 and [etaSec] come from ShuttleSim (trip scaled to a 9 min display). */
@Composable
fun OnBoardScreen(progress: Float, etaSec: Int, slideIn: Boolean, onBack: () -> Unit) {
    val min = (etaSec * 9 + 59) / 60
    val p = progress.coerceIn(0f, 1f)
    LiveScreen(
        slideIn = slideIn, onBack = onBack, from = Tower.INTERWEAVE, shuttleProgress = p,
        title = "You're on board,", sub = "heading to Glitch Tower", subSize = 14f,
        subWeight = FontWeight.SemiBold, subColor = Brand.MutedOnNavy,
        facts = "Phone location detected you on the shuttle",
        showYou = false,
        heading = "ARRIVING AT GLITCH TOWER IN", etaText = etaMinutesText(min * 60), etaColor = Brand.Navy,
        chip = SheetChip.Live, clock = clockPlus(min * 60),
    ) { sheet ->
        val done = 318f * p
        FigmaBox(36f, 668f, 318f, 6f, SC.Hairline, radius = 3f, modifier = sheet)
        FigmaBox(36f, 668f, done.coerceAtLeast(6f), 6f, Brand.Cyan, radius = 3f, modifier = sheet)
        FigmaBox(36f + done - 12f, 656f, 24f, 24f, Brand.White, radius = 12f, modifier = sheet)
        FigmaIcon(Icons.Outlined.DirectionsBus, 36f + done - 9f, 659f, 18f, Brand.Navy, modifier = sheet)
        FigmaText("Interweave", 24f, 692f, 11f, Brand.Navy, FontWeight.Bold, w = 150f, modifier = sheet)
        FigmaText("Glitch Tower", 216f, 692f, 11f, Brand.Navy, FontWeight.Bold, w = 150f, align = TextAlign.End, modifier = sheet)
        FigmaBox(24f, 741f, 342f, 58f, SC.LiveChip, radius = 20f, modifier = sheet)
        FigmaText("I'll let you know when you arrive.", 38f, 760f, 14f, Brand.Navy, FontWeight.Medium, w = 314f, modifier = sheet)
    }
}
