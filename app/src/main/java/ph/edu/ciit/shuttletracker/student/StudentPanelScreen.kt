package ph.edu.ciit.shuttletracker.student

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.data.Tower
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaScreen
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.theme.Brand

internal enum class PanelMode { Normal, Hint, Skipped }

/**
 * Frame "Student Panel" ("Where to?"). Also drawn for "Already here hint" and "Location skipped"
 * through [mode]. Long-press on the heading = sign out; long-press on the Glitch card = demo "not running".
 */
@Composable
internal fun StudentPanelContent(
    mode: PanelMode,
    onInterweave: () -> Unit,
    onGlitch: () -> Unit,
    onGlitchLong: () -> Unit,
    onSignOut: () -> Unit,
) {
    val e = rememberEnter(560)
    val sheet = Modifier.slideY(e, 461f)
    val b = rememberEnter(420, 350)
    val bannerMod = Modifier.slideY(b, -14f, fade = true)
    val hintPulse = rememberPulse(0.85f, 1f, 900)

    FigmaScreen(background = Brand.MapBg) {
        StudentMap(0f, 0.3f)
        TowerLabels(0f)
        RecenterButton(0f)
        if (mode == PanelMode.Hint) {
            NearPill("You're near Interweave", bannerMod)
            Banner(
                "You're already here, pick the other tower", 24f, 332f, 342f, 42f, SC.Yellow, Brand.Navy,
                modifier = bannerMod.then(Modifier.slideY(hintPulse, 0f, fade = true)),
            )
        }
        if (mode == PanelMode.Skipped) {
            NearPill("Pickup: Interweave", bannerMod)
            Banner(
                "Location off · Automatic arrival alerts unavailable", 24f, 96f, 342f, 34f, SC.Peach, SC.Brown,
                size = 11f, modifier = bannerMod,
            )
        }

        FigmaBox(0f, 383f, 390f, 461f, Brand.White, radius = 24f, shadow = 12f, modifier = sheet)
        FigmaBox(171f, 394f, 48f, 5f, Brand.SheetHandle, radius = 3f, modifier = sheet)
        FigmaText(
            "Where to?", 24f, 422f, 28f, Brand.Navy, FontWeight.Bold, w = 342f, h = 34f, align = TextAlign.Center,
            modifier = sheet.pointerInput(Unit) { detectTapGestures(onLongPress = { onSignOut() }) },
        )
        TowerCard(Tower.INTERWEAVE, 480f, sheet, onInterweave)
        TowerCard(Tower.GLITCH, 660f, sheet, onGlitch, onGlitchLong)
    }
}

@Composable
fun StudentPanelScreen(
    onInterweave: () -> Unit,
    onGlitch: () -> Unit,
    onGlitchLong: () -> Unit,
    onSignOut: () -> Unit,
) = StudentPanelContent(PanelMode.Normal, onInterweave, onGlitch, onGlitchLong, onSignOut)
