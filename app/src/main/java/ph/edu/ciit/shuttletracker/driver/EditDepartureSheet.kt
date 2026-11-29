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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.data.Tower
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaCircle
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.figma.LocalFigmaScale
import ph.edu.ciit.shuttletracker.ui.figma.fdp
import ph.edu.ciit.shuttletracker.ui.theme.Brand

internal fun parseDeparture(label: String): Triple<Int, Int, Boolean> {
    return try {
        val parts = label.trim().split(" ")
        val hm = parts[0].split(":")
        Triple(hm[0].toInt().coerceIn(1, 12), hm[1].toInt().coerceIn(0, 59), parts.getOrElse(1) { "AM" }.uppercase() == "PM")
    } catch (e: Exception) {
        Triple(11, 45, false)
    }
}

/** Frame 06 - Edit departure bottom sheet. Tap hour / minute to step them. */
@Composable
internal fun EditDepartureSheet(
    visible: Boolean,
    label: String,
    direction: Tower,
    onClose: () -> Unit,
    onSave: (String, Tower) -> Unit,
) {
    val t = rememberShow(visible, 340)
    var hour by remember(label, visible) { mutableStateOf(parseDeparture(label).first) }
    var minute by remember(label, visible) { mutableStateOf(parseDeparture(label).second) }
    var pm by remember(label, visible) { mutableStateOf(parseDeparture(label).third) }
    var dir by remember(direction, visible) { mutableStateOf(direction) }
    val k = LocalFigmaScale.current
    if (t <= 0.001f) return

    Box(
        Modifier.fillMaxSize()
            .background(Color(0xFF16242B).copy(alpha = 0.96f * t))
            .pointerInput(Unit) { detectTapGestures { onClose() } },
    )
    Box(
        Modifier.fillMaxSize().graphicsLayer { translationY = (1f - t) * 700f * k * density },
    ) {
        val r = fdp(24f)
        FigmaBox(0f, 150f, 390f, 694f, Brand.PageBg, shape = RoundedCornerShape(topStart = r, topEnd = r), modifier = Modifier.consumeTaps())
        FigmaBox(173f, 160f, 44f, 4f, DC.Handle, 2f)
        FigmaText("Edit departure", 24f, 189f, 26f, Brand.Navy, FontWeight.Bold)
        FigmaBox(330f, 188f, 36f, 36f, Color.Transparent, shape = CircleShape, modifier = Modifier.pressScale(onClick = onClose)) {
            Icon(Icons.Filled.Close, contentDescription = "Close", tint = Brand.Navy, modifier = Modifier.size(fdp(20f)))
        }
        FigmaText("Campus Loop · Today's schedule", 24f, 236f, 11f, DC.Muted, FontWeight.Normal)
        FigmaText("Departure time", 24f, 273f, 13f, Brand.Navy, FontWeight.Bold)

        FigmaBox(24f, 300f, 342f, 180f, Brand.Navy, 24f)
        FigmaText("SET DEPARTURE", 44f, 318f, 8f, Brand.MutedOnNavy, FontWeight.Medium, letterSpacing = 0.6f)
        FigmaBox(44f, 347f, 88f, 78f, DC.PickerBox, 18f, modifier = Modifier.pressScale(onClick = { hour = hour % 12 + 1 })) {}
        SwapText("%d".format(hour), 44f, 361f, 44f, Color.White, FontWeight.Bold, w = 88f, align = TextAlign.Center)
        FigmaText(":", 142f, 354f, 40f, Brand.Cyan, FontWeight.Bold)
        FigmaBox(168f, 347f, 90f, 78f, DC.PickerBox, 18f, modifier = Modifier.pressScale(onClick = { minute = (minute + 5) % 60 })) {}
        SwapText("%02d".format(minute), 168f, 361f, 44f, Brand.Cyan, FontWeight.Bold, w = 90f, align = TextAlign.Center)
        FigmaText("HOUR", 44f, 441f, 8f, Brand.MutedOnNavy, FontWeight.Medium, w = 88f, align = TextAlign.Center, letterSpacing = 0.5f)
        FigmaText("MINUTE", 168f, 441f, 8f, Brand.MutedOnNavy, FontWeight.Medium, w = 90f, align = TextAlign.Center, letterSpacing = 0.5f)
        PressButton("AM", 279f, 341f, 64f, 48f, { pm = false }, color = if (!pm) Brand.Cyan else DC.PickerBox,
            textColor = if (!pm) Brand.Navy else Brand.MutedOnNavy, radius = 14f, size = 13f)
        PressButton("PM", 279f, 398f, 64f, 48f, { pm = true }, color = if (pm) Brand.Cyan else DC.PickerBox,
            textColor = if (pm) Brand.Navy else Brand.MutedOnNavy, radius = 14f, size = 13f)

        FigmaText("Official schedule time: 11:30 AM", 24f, 493f, 11f, DC.Muted, FontWeight.Normal)
        FigmaText("Direction", 24f, 531f, 13f, Brand.Navy, FontWeight.Bold)
        val opts = listOf(Tower.INTERWEAVE to 556f, Tower.GLITCH to 618f)
        opts.forEach { (tw, y) ->
            val sel = dir == tw
            FigmaBox(24f, y, 342f, 52f, if (sel) DC.Selected else Color.White, 16f, modifier = Modifier.pressScale(scaleTo = 0.98f, onClick = { dir = tw })) {}
            FigmaCircle(41f, y + 17f, 18f, Color.Transparent, borderColor = Brand.Navy, borderWidth = 2f)
            if (sel) FigmaCircle(45f, y + 21f, 10f, Brand.Navy)
            FigmaText("${tw.short()} to ${tw.other.short()}", 72f, y + 19f, 11f, Brand.Navy, FontWeight.Bold)
        }
        PressButton("Save", 24f, 702f, 342f, 52f, {
            onSave("%d:%02d %s".format(hour, minute, if (pm) "PM" else "AM"), dir)
        }, size = 13f, weight = FontWeight.Bold)
        PressButton("Delete", 24f, 770f, 342f, 52f, onClose, color = DC.DangerBg, textColor = DC.Danger, size = 13f, weight = FontWeight.Bold)
    }
}
