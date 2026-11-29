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
import ph.edu.ciit.shuttletracker.domain.EventTarget
import ph.edu.ciit.shuttletracker.domain.EventType
import ph.edu.ciit.shuttletracker.domain.QueueSummary
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.figma.LocalFigmaScale
import ph.edu.ciit.shuttletracker.ui.figma.fdp
import ph.edu.ciit.shuttletracker.ui.theme.Brand

internal data class QuickMessage(val type: EventType, val text: String)

/**
 * Frame 07 - Notify students. The SELECTED message is sent as an announcement event to the chosen target.
 * No 60-second lock any more: only a 3-second double-tap guard in [DriverSession.sendMessage].
 */
@Composable
internal fun NotifySheet(
    visible: Boolean,
    queue: QueueSummary,
    defaultTarget: EventTarget,
    messages: List<QuickMessage>,
    onClose: () -> Unit,
    onSend: (QuickMessage, EventTarget) -> Unit,
) {
    val t = rememberShow(visible, 340)
    var sel by remember { mutableIntStateOf(0) }
    var target by remember(visible) { mutableStateOf(defaultTarget) }
    val k = LocalFigmaScale.current
    if (t <= 0.001f) return

    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onClose() } })
    Box(Modifier.fillMaxSize().graphicsLayer { translationY = (1f - t) * 560f * k * density }) {
        val r = fdp(24f)
        FigmaBox(0f, 270f, 390f, 574f, Brand.PageBg, shape = RoundedCornerShape(topStart = r, topEnd = r), shadow = 10f, modifier = Modifier.consumeTaps())
        FigmaBox(173f, 281f, 44f, 4f, DC.Handle, 2f)
        FigmaText("Notify students", 24f, 302f, 26f, Brand.Navy, FontWeight.Bold)
        FigmaBox(318f, 296f, 48f, 48f, Color.Transparent, shape = CircleShape, modifier = Modifier.pressScale(onClick = onClose), label = "Close") {
            Icon(Icons.Filled.Close, contentDescription = "Close", tint = Brand.Navy, modifier = Modifier.size(fdp(22f)))
        }
        val n = when (target) {
            EventTarget.ALL -> queue.total
            EventTarget.INTERWEAVE -> queue.interweave.total
            EventTarget.GLITCH -> queue.glitch.total
        }
        val where = when (target) { EventTarget.ALL -> "at both towers"; EventTarget.INTERWEAVE -> "waiting at ${Tower.INTERWEAVE.label}"; EventTarget.GLITCH -> "waiting at ${Tower.GLITCH.label}" }
        FigmaText("Sends to $n ${if (n == 1) "student" else "students"} $where", 24f, 344f, 13f, DC.Muted, FontWeight.Normal, w = 342f, maxLines = 1)

        FigmaText("SEND TO", 24f, 374f, 12f, DC.Muted, FontWeight.Medium, letterSpacing = 0.5f)
        val targets = listOf(EventTarget.GLITCH to "Glitch", EventTarget.INTERWEAVE to "Interweave", EventTarget.ALL to "Everyone")
        targets.forEachIndexed { i, (tg, label) ->
            val on = tg == target
            PressButton(label, 24f + i * 116f, 394f, 108f, 44f, { target = tg },
                color = if (on) Brand.Navy else Color.White, textColor = if (on) Color.White else Brand.Navy, radius = 14f, size = 13f,
                borderColor = if (on) null else DC.Border)
        }

        FigmaText("QUICK MESSAGE", 24f, 454f, 12f, DC.Muted, FontWeight.Medium, letterSpacing = 0.5f)
        messages.forEachIndexed { i, m ->
            val y = 476f + i * 60f
            FigmaBox(24f, y, 342f, 52f, if (sel == i) DC.Selected else Color.White, 16f,
                borderColor = if (sel == i) Brand.Cyan else null,
                modifier = Modifier.pressScale(scaleTo = 0.98f, onClick = { sel = i }), label = m.text) {}
            FigmaText(m.text, 40f, y + 16f, 14f, Brand.Navy, FontWeight.SemiBold, w = 310f, maxLines = 1)
        }
        PressButton("Send", 24f, 776f, 342f, 52f, { messages.getOrNull(sel)?.let { onSend(it, target) } }, size = 15f, weight = FontWeight.Bold)
        FigmaText("Students in the queue get a phone alert", 24f, 750f, 12f, DC.Muted, w = 342f, align = TextAlign.Center)
    }
}
