package ph.edu.ciit.shuttletracker.driver

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.figma.LocalFigmaScale
import ph.edu.ciit.shuttletracker.ui.theme.Brand

private data class Slot(val time: String, val peak: Boolean = false)

private val leftSlots = listOf(
    "7:00", "7:30", "8:00", "8:30", "9:00", "9:30", "10:00", "10:30*", "10:50*", "11:10*", "11:30",
    "12:00", "12:30*", "12:50*", "1:10*", "1:30", "2:00", "2:30", "3:00*", "3:20*", "3:40*",
    "4:00", "4:30", "5:00", "5:30", "6:00", "6:30", "7:00",
).map { Slot(it.removeSuffix("*"), it.endsWith("*")) }

private val rightSlots = listOf(
    "7:15", "7:45", "8:15", "8:45", "9:15", "9:45", "10:15", "10:40*", "11:00*", "11:20*", "11:45",
    "12:15", "12:40*", "1:00*", "1:20*", "1:45", "2:15", "2:45", "3:10*", "3:30*", "3:50*",
    "4:15", "4:45", "5:15", "5:45", "6:15", "6:45",
).map { Slot(it.removeSuffix("*"), it.endsWith("*")) }

private fun rowY(i: Int): Float = if (i < 7) 254f + 15.5f * i else 380f + 17.7f * (i - 7)

private fun plus4(t: String): String {
    val p = t.split(":")
    var h = p[0].toInt()
    var m = p[1].toInt() + 4
    if (m >= 60) { m -= 60; h += 1 }
    return "$h:%02d".format(m)
}

/** Strike-through label for a past time. */
@Composable
private fun PastTime(text: String, x: Float, y: Float) {
    FigmaText(text, x, y, 11f, DC.Past, FontWeight.Medium)
    FigmaBox(x, y + 7f, 6.2f * text.length, 1f, DC.Past)
}

@Composable
private fun ScheduleColumn(slots: List<Slot>, x: Float, nowIndex: Int, pastCount: Int) {
    slots.forEachIndexed { i, s ->
        val y = rowY(i)
        val past = i < pastCount
        val now = i == nowIndex
        if (s.peak) FigmaBox(x - 4f, y - 2f, 172f, 17f, DC.Yellow, 6f)
        if (now) FigmaBox(x - 4f, y - 2f, 163f, 17f, DC.Selected, 4f)
        if (past) {
            PastTime(s.time, x, y)
            FigmaText("left ${plus4(s.time)}", x + 56f, y + 1f, 9f, DC.Muted, FontWeight.Normal)
        } else {
            FigmaText(s.time, x, y, 11f, Brand.Navy, FontWeight.Bold)
        }
        if (s.peak) FigmaText("Peak", x + 126f, y + 1f, 9f, DC.AmberText, FontWeight.Bold)
        if (now) FigmaText("Now", x + 128f, y + 1f, 9f, Brand.Navy, FontWeight.Bold)
    }
}

/** Frame 09 - Today's schedule, full screen overlay. */
@Composable
internal fun DriverScheduleScreen(visible: Boolean, onBack: () -> Unit, onProfile: () -> Unit) {
    val t = rememberShow(visible, 320)
    val k = LocalFigmaScale.current
    if (t <= 0.001f) return
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = t; translationY = (1f - t) * 60f * k * density }) {
        FigmaBox(0f, 0f, 390f, 844f, Brand.PageBg, modifier = Modifier.consumeTaps())
        DriverHeader("Today's schedule", 30f, onProfile, showChips = false)
        FigmaText("Schedule is a guide · real departures may be late", 24f, 147f, 12f, DC.Muted, FontWeight.Normal)
        FigmaText("Peak: every 10 min · Regular: every 15 min", 24f, 169f, 11f, Brand.Navy, FontWeight.Bold)
        FigmaBox(16f, 196f, 175f, 32f, Brand.Navy, 14f)
        FigmaText("Interweave →", 28f, 205f, 12f, Color.White, FontWeight.Bold)
        FigmaBox(199f, 196f, 175f, 32f, Brand.Cyan, 14f)
        FigmaText("Glitch Tower →", 211f, 205f, 12f, Brand.Navy, FontWeight.Bold)
        FigmaText("Scheduled / actual left", 24f, 238f, 9f, DC.Muted, FontWeight.Normal)
        FigmaText("Scheduled / actual left", 207f, 238f, 9f, DC.Muted, FontWeight.Normal)
        ScheduleColumn(leftSlots, 24f, nowIndex = -1, pastCount = 11)
        ScheduleColumn(rightSlots, 207f, nowIndex = 10, pastCount = 10)
        FigmaText("Morning times AM · 12:00 onward PM", 24f, 762f, 9f, DC.Muted, FontWeight.Normal)
        FigmaText("Last trip 7:00 PM from Interweave", 24f, 787f, 13f, Brand.Navy, FontWeight.Bold)
        FigmaText("‹  Driver Panel", 24f, 821f, 11f, Brand.Navy, FontWeight.Bold)
        FigmaBox(16f, 808f, 150f, 30f, Color.Transparent, 10f, modifier = Modifier.pressScale(scaleTo = 0.95f, onClick = onBack)) {}
    }
}
