package ph.edu.ciit.shuttletracker.student

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.data.Prefs
import ph.edu.ciit.shuttletracker.domain.DispatchRules
import ph.edu.ciit.shuttletracker.domain.EtaCalculator
import ph.edu.ciit.shuttletracker.domain.ScheduleEngine
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaScreen
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.theme.Brand

@Composable
private fun Dimmer(onClose: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0xCC16242B)).pointerInput(Unit) { detectTapGestures { onClose() } })
}

private val swallow = Modifier.pointerInput(Unit) { detectTapGestures { } }

/** "How long to get downstairs" (2/3/5/7 min) + "My next class starts at" (optional) — stored on the phone. */
@Composable
internal fun StudentSettingsSheet(
    visible: Boolean,
    settings: Prefs.StudentSettings,
    destination: Tower?,
    onWalkDown: (Int) -> Unit,
    onClass: (Int?, Tower?) -> Unit,
    onClose: () -> Unit,
) {
    if (!visible) return
    val initial = settings.classMinute ?: (12 * 60)
    var hour by remember { mutableIntStateOf(initial / 60) }
    var minute by remember { mutableIntStateOf(initial % 60 / 5 * 5) }
    var classTower by remember { mutableStateOf(settings.classTower ?: destination) }
    Dimmer(onClose)
    FigmaScreen(background = Color.Transparent, bottomFill = Color.Transparent) {
        FigmaBox(0f, 150f, 390f, 694f, Brand.White, radius = 24f, shadow = 12f, modifier = swallow)
        FigmaBox(171f, 161f, 48f, 5f, Brand.SheetHandle, radius = 3f)
        FigmaText("Your settings", 24f, 182f, 24f, Brand.Navy, FontWeight.Bold)
        FigmaText("Saved on this phone only", 24f, 214f, 12f, SC.Muted, FontWeight.Medium)

        FigmaText("How long to get downstairs?", 24f, 250f, 15f, Brand.Navy, FontWeight.Bold)
        FigmaText("Tall building + elevator? Pick more. We say \"Head down now\" this long (+1 min) before the shuttle.", 24f, 274f, 12f,
            SC.Muted, w = 342f, lineHeight = 15f)
        listOf(2, 3, 5, 7).forEachIndexed { i, m ->
            val on = settings.walkDownMin == m
            SButton("$m min", 24f + i * 87f, 314f, 80f, 48f, { onWalkDown(m) }, bg = if (on) Brand.Navy else Brand.PageBg,
                fg = if (on) Color.White else Brand.Navy, size = 14f, radius = 14f)
        }

        FigmaText("My next class starts at", 24f, 390f, 15f, Brand.Navy, FontWeight.Bold)
        FigmaBox(24f, 418f, 342f, 92f, Brand.Navy, radius = 22f)
        SButton("−", 40f, 440f, 48f, 48f, { hour = (hour + 23) % 24 }, bg = Color(0xFF1B5470), size = 22f, radius = 14f)
        FigmaText(ScheduleEngine.formatMinutes(hour * 60 + minute), 96f, 444f, 30f, Color.White, FontWeight.Bold, w = 140f, align = TextAlign.Center)
        SButton("+", 244f, 440f, 48f, 48f, { hour = (hour + 1) % 24 }, bg = Color(0xFF1B5470), size = 22f, radius = 14f)
        SButton(":+5", 300f, 440f, 52f, 48f, { minute = (minute + 5) % 60 }, bg = Color(0xFF1B5470), size = 14f, radius = 14f)

        FigmaText("Class is in", 24f, 528f, 15f, Brand.Navy, FontWeight.Bold)
        Tower.entries.forEachIndexed { i, t ->
            val on = classTower == t
            SButton(t.short, 24f + i * 175f, 554f, 167f, 48f, { classTower = t }, bg = if (on) Brand.Navy else Brand.PageBg,
                fg = if (on) Color.White else Brand.Navy, size = 14f, radius = 14f)
        }
        SButton("Save class time", 24f, 630f, 342f, 52f, { onClass(hour * 60 + minute, classTower); onClose() })
        STextButton("Remove class time", 24f, 694f, 342f, 44f, SC.Red, 14f, { onClass(null, null); onClose() })
        STextButton("Close", 24f, 744f, 342f, 44f, Brand.Navy, 14f, onClose)
    }
}

/** "How is this ETA calculated?" in plain words. */
@Composable
internal fun EtaInfoSheet(visible: Boolean, rideSec: Int, onClose: () -> Unit) {
    if (!visible) return
    Dimmer(onClose)
    FigmaScreen(background = Color.Transparent, bottomFill = Color.Transparent) {
        FigmaBox(24f, 170f, 342f, 520f, Brand.White, radius = 24f, shadow = 12f, modifier = swallow)
        FigmaText("How the ETA works", 48f, 196f, 20f, Brand.Navy, FontWeight.Bold)
        FigmaText(
            "• Shuttle coming to you: the driver's live GPS along the road.\n" +
                "• Shuttle at the other tower: until it's expected to leave, plus the ride (about ${EtaCalculator.etaText(rideSec)}).\n" +
                "• Heading to the other tower first: arrive there + boarding time + ride back.\n" +
                "• Shuttle here: board now.\n" +
                "• Driver offline: the next trip on today's timetable.\n\n" +
                "Ride and boarding times are averages of today's real trips. If the data is older than 30 s we mark it as an estimate.\n\n" +
                "The driver also sees how many students wait at each tower. Their advisor never holds the shuttle more than " +
                "${DispatchRules.MAX_DWELL_SEC / 60} min when someone waits at the other tower.",
            48f, 232f, 13f, Brand.Navy, w = 294f, lineHeight = 18f,
        )
        SButton("Got it", 48f, 618f, 294f, 52f, onClose)
    }
}

/** One-time card explaining "Notify driver". */
@Composable
internal fun OnboardingCard(visible: Boolean, onDone: () -> Unit) {
    if (!visible) return
    Dimmer(onDone)
    FigmaScreen(background = Color.Transparent, bottomFill = Color.Transparent) {
        FigmaBox(24f, 250f, 342f, 300f, Brand.White, radius = 28f, shadow = 12f, modifier = swallow)
        FigmaText("Tell the driver you're waiting", 48f, 276f, 20f, Brand.Navy, FontWeight.Bold, w = 294f)
        FigmaText(
            "Tap \"Notify Driver: I'm waiting\" and the driver sees someone is at your tower, even when he's at the other one.\n\n" +
                "Stay cool inside: we tell you when to head down. Cancel any time, as often as you like.",
            48f, 340f, 14f, Brand.Navy, w = 294f, lineHeight = 19f,
        )
        SButton("Got it", 48f, 478f, 294f, 52f, onDone)
    }
}
