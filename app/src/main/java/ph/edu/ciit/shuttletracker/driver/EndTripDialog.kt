package ph.edu.ciit.shuttletracker.driver

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.launch
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Frame 10 - End trip confirmation. Hold the "End trip" button for 1.2 s to confirm. */
@Composable
internal fun EndTripDialog(
    visible: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    title: String = "End trip?",
    body: String = "Location sharing will stop. You can start the next trip when you're ready.",
) {
    val t = rememberShow(visible, 240)
    val prog = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(visible) { if (!visible) prog.snapTo(0f) }
    if (t <= 0.001f) return

    Box(
        Modifier.fillMaxSize().background(Color(0xFF182830).copy(alpha = 0.94f * t))
            .pointerInput(Unit) { detectTapGestures { onCancel() } },
    )
    Box(
        Modifier.fillMaxSize().graphicsLayer {
            alpha = t
            scaleX = 0.92f + 0.08f * t
            scaleY = 0.92f + 0.08f * t
        },
    ) {
        FigmaBox(24f, 266f, 342f, 302f, Color.White, 28f, modifier = Modifier.consumeTaps())
        FigmaText(title, 48f, 294f, 24f, Brand.Navy, FontWeight.Bold)
        FigmaText(
            body,
            48f, 334f, 13f, DC.Muted, FontWeight.Normal, w = 294f, lineHeight = 17f,
        )
        FigmaBox(48f, 407f, 294f, 52f, Brand.Navy, 20f)
        FigmaBox(48f, 407f, (294f * prog.value).coerceAtLeast(1f), 52f, Brand.Cyan, 20f, alpha = if (prog.value > 0.001f) 0.45f else 0f)
        FigmaText(title.removeSuffix("?"), 48f, 424f, 15f, Color.White, FontWeight.Bold, w = 294f, align = TextAlign.Center)
        FigmaBox(
            48f, 407f, 294f, 52f, Color.Transparent, 20f,
            modifier = Modifier.pointerInput(Unit) {
                detectTapGestures(onPress = {
                    val job = scope.launch {
                        prog.animateTo(1f, tween(1200, easing = LinearEasing))
                        onConfirm()
                    }
                    tryAwaitRelease()
                    if (!job.isCompleted) {
                        job.cancel()
                        scope.launch { prog.animateTo(0f, tween(180)) }
                    }
                })
            },
        ) {}
        FigmaText("Hold for 1.2 seconds to confirm", 48f, 469f, 12f, DC.Muted, FontWeight.Normal, w = 294f, align = TextAlign.Center)
        PressButton("Cancel", 48f, 503f, 294f, 52f, onCancel, color = Brand.PageBg, textColor = Brand.Navy, radius = 20f, size = 14f, weight = FontWeight.Bold)
    }
}
