package ph.edu.ciit.shuttletracker.driver

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.domain.ScheduleEngine
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.figma.LocalFigmaScale
import ph.edu.ciit.shuttletracker.ui.figma.fdp
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/**
 * Frame 06 - Edit departure. Saves a real expected-departure override (students see it, delay is computed
 * vs schedule). "Delete" removes the override, or skips the scheduled trip, after a confirmation that says
 * exactly what will happen.
 */
@Composable
internal fun EditDepartureSheet(
    visible: Boolean,
    tower: Tower?,
    scheduledMs: Long?,
    expectedMs: Long?,
    nextAfterScheduledMs: Long?,
    now: Long,
    onClose: () -> Unit,
    onSave: (Long) -> Unit,
    onClearOverride: () -> Unit,
    onSkip: () -> Unit,
) {
    val t = rememberShow(visible, 340)
    val base = expectedMs ?: scheduledMs ?: now
    val baseMin = ScheduleEngine.minuteOfDay(base)
    var hour by remember(visible, base) { mutableIntStateOf((baseMin / 60).let { if (it % 12 == 0) 12 else it % 12 }) }
    var minute by remember(visible, base) { mutableIntStateOf(baseMin % 60) }
    var pm by remember(visible, base) { mutableStateOf(baseMin >= 12 * 60) }
    var confirm by remember(visible) { mutableStateOf(false) }
    val k = LocalFigmaScale.current
    if (t <= 0.001f) return

    Box(
        Modifier.fillMaxSize()
            .background(Color(0xFF16242B).copy(alpha = 0.96f * t))
            .pointerInput(Unit) { detectTapGestures { onClose() } },
    )
    Box(Modifier.fillMaxSize().graphicsLayer { translationY = (1f - t) * 700f * k * density }) {
        val r = fdp(24f)
        FigmaBox(0f, 150f, 390f, 694f, Brand.PageBg, shape = RoundedCornerShape(topStart = r, topEnd = r), modifier = Modifier.consumeTaps())
        FigmaBox(173f, 160f, 44f, 4f, DC.Handle, 2f)
        FigmaText("Edit departure", 24f, 184f, 26f, Brand.Navy, FontWeight.Bold)
        FigmaBox(318f, 180f, 48f, 48f, Color.Transparent, shape = CircleShape, modifier = Modifier.pressScale(onClick = onClose), label = "Close") {
            Icon(Icons.Filled.Close, contentDescription = "Close", tint = Brand.Navy, modifier = Modifier.size(fdp(22f)))
        }
        if (tower == null) {
            FigmaText("Go online at a tower first. The departure you set is shown to students waiting there.",
                24f, 240f, 14f, Brand.Navy, w = 342f, lineHeight = 19f)
            PressButton("OK", 24f, 320f, 342f, 52f, onClose, size = 14f, weight = FontWeight.Bold)
            return@Box
        }
        FigmaText("From ${tower.short} to ${tower.other.short}", 24f, 226f, 13f, DC.Muted, FontWeight.Normal)
        FigmaText("Departure time (tap to change)", 24f, 264f, 13f, Brand.Navy, FontWeight.Bold)

        FigmaBox(24f, 290f, 342f, 180f, Brand.Navy, 24f)
        FigmaText("SET DEPARTURE", 44f, 306f, 12f, Brand.MutedOnNavy, FontWeight.Medium, letterSpacing = 0.6f)
        FigmaBox(44f, 334f, 88f, 78f, DC.PickerBox, 18f, modifier = Modifier.pressScale(onClick = { hour = hour % 12 + 1 }), label = "Hour") {}
        SwapText("%d".format(hour), 44f, 348f, 44f, Color.White, FontWeight.Bold, w = 88f, align = TextAlign.Center)
        FigmaText(":", 142f, 342f, 40f, Brand.Cyan, FontWeight.Bold)
        FigmaBox(168f, 334f, 90f, 78f, DC.PickerBox, 18f, modifier = Modifier.pressScale(onClick = { minute = (minute + 5) % 60 }), label = "Minute") {}
        SwapText("%02d".format(minute), 168f, 348f, 44f, Brand.Cyan, FontWeight.Bold, w = 90f, align = TextAlign.Center)
        FigmaText("HOUR", 44f, 426f, 12f, Brand.MutedOnNavy, FontWeight.Medium, w = 88f, align = TextAlign.Center)
        FigmaText("MIN +5", 168f, 426f, 12f, Brand.MutedOnNavy, FontWeight.Medium, w = 90f, align = TextAlign.Center)
        PressButton("AM", 279f, 330f, 64f, 48f, { pm = false }, color = if (!pm) Brand.Cyan else DC.PickerBox,
            textColor = if (!pm) Brand.Navy else Brand.MutedOnNavy, radius = 14f, size = 13f)
        PressButton("PM", 279f, 388f, 64f, 48f, { pm = true }, color = if (pm) Brand.Cyan else DC.PickerBox,
            textColor = if (pm) Brand.Navy else Brand.MutedOnNavy, radius = 14f, size = 13f)

        FigmaText("Official schedule: " + (scheduledMs?.let(ScheduleEngine::formatTime) ?: "no scheduled trip"),
            24f, 484f, 13f, DC.Muted, FontWeight.Normal)
        if (expectedMs != null) FigmaText("Students now see: ${ScheduleEngine.formatTime(expectedMs)}", 24f, 506f, 13f, Brand.Navy, FontWeight.SemiBold)

        val h24 = (hour % 12) + if (pm) 12 else 0
        val chosen = ScheduleEngine.atMinute(now, h24 * 60 + minute)
        val delay = ScheduleEngine.lateMin(scheduledMs, chosen)
        FigmaText(if (delay != null && delay > 0) "Students will see: delayed $delay min" else "Students will see the new time",
            24f, 540f, 13f, Brand.Navy, FontWeight.Medium)

        PressButton("Save", 24f, 690f, 342f, 52f, { onSave(chosen) }, size = 14f, weight = FontWeight.Bold)
        val deleteText = when {
            expectedMs != null -> "Remove edited time"
            scheduledMs != null -> "Skip the ${ScheduleEngine.formatTime(scheduledMs)} trip"
            else -> "Nothing to delete"
        }
        PressButton(deleteText, 24f, 756f, 342f, 52f, { if (expectedMs != null || scheduledMs != null) confirm = true },
            color = DC.DangerBg, textColor = DC.Danger, size = 14f, weight = FontWeight.Bold)

        if (confirm) {
            FigmaBox(24f, 560f, 342f, 120f, Color.White, 20f, shadow = 10f, borderColor = DC.Danger)
            val what = if (expectedMs != null) "Students will see the scheduled time " + (scheduledMs?.let(ScheduleEngine::formatTime) ?: "") + " again."
            else "This dwell will serve the next trip at " + (nextAfterScheduledMs?.let(ScheduleEngine::formatTime) ?: "— (none left today)") + "."
            FigmaText(what, 40f, 574f, 13f, Brand.Navy, FontWeight.Medium, w = 310f, lineHeight = 17f)
            PressButton("Cancel", 40f, 622f, 146f, 44f, { confirm = false }, color = Brand.PageBg, textColor = Brand.Navy, radius = 14f)
            PressButton("Yes, do it", 204f, 622f, 146f, 44f, {
                confirm = false
                if (expectedMs != null) onClearOverride() else onSkip()
            }, color = DC.Danger, textColor = Color.White, radius = 14f)
        }
    }
}
