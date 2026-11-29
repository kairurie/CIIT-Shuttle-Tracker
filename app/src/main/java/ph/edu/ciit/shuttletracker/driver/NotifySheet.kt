package ph.edu.ciit.shuttletracker.driver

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
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.figma.LocalFigmaScale
import ph.edu.ciit.shuttletracker.ui.figma.fdp
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Frame 07 - Notify students bottom sheet. */
@Composable
internal fun NotifySheet(visible: Boolean, queued: Int, onClose: () -> Unit, onSend: () -> Unit) {
    val t = rememberShow(visible, 340)
    var sel by remember { mutableStateOf(0) }
    val k = LocalFigmaScale.current
    if (t <= 0.001f) return

    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onClose() } })
    Box(Modifier.fillMaxSize().graphicsLayer { translationY = (1f - t) * 520f * k * density }) {
        val r = fdp(24f)
        FigmaBox(0f, 326f, 390f, 518f, Brand.PageBg, shape = RoundedCornerShape(topStart = r, topEnd = r), shadow = 10f, modifier = Modifier.consumeTaps())
        FigmaBox(173f, 337f, 44f, 4f, DC.Handle, 2f)
        FigmaText("Notify students", 24f, 365f, 26f, Brand.Navy, FontWeight.Bold)
        FigmaBox(330f, 364f, 36f, 36f, Color.Transparent, shape = CircleShape, modifier = Modifier.pressScale(onClick = onClose)) {
            Icon(Icons.Filled.Close, contentDescription = "Close", tint = Brand.Navy, modifier = Modifier.size(fdp(20f)))
        }
        FigmaText("Sends to $queued ${if (queued == 1) "student" else "students"} waiting", 24f, 412f, 12f, DC.Muted, FontWeight.Normal)
        FigmaText("QUICK MESSAGE", 24f, 452f, 9f, DC.Muted, FontWeight.Medium, letterSpacing = 0.5f)
        val msgs = listOf("I'm on my way", "Arriving in 3 min", "Delayed 5 min", "Van is full, next trip in 10 min")
        msgs.forEachIndexed { i, m ->
            val y = 478f + i * 62.7f
            FigmaBox(24f, y, 342f, 52f, if (sel == i) DC.Selected else Color.White, 16f,
                modifier = Modifier.pressScale(scaleTo = 0.98f, onClick = { sel = i })) {}
            FigmaText(m, 40f, y + 19f, 12f, Brand.Navy, FontWeight.SemiBold)
        }
        PressButton("Send", 24f, 770f, 342f, 52f, onSend, size = 13f, weight = FontWeight.Bold)
    }
}
