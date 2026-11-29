package ph.edu.ciit.shuttletracker.student

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaScreen
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Location situation shown as a banner on the chooser. */
internal enum class LocState { OK, LOCATING, NOT_AT_TOWER, DENIED, PERMANENTLY_DENIED, SERVICES_OFF }

/**
 * Frame "Student Panel", now "Where are you now?": the student picks their PICKUP tower (destination = the
 * other one). Shown when GPS can't tell which tower they're at, or when they want to change it. Both
 * directions work the same way.
 */
@Composable
internal fun StudentPanelScreen(
    loc: LocState,
    gpsTower: Tower?,
    onPick: (Tower) -> Unit,
    onProfile: () -> Unit,
    onFixLocation: () -> Unit,
) {
    val e = rememberEnter(560)
    val sheet = Modifier.slideY(e, 461f)
    val b = rememberEnter(420, 350)
    val bannerMod = Modifier.slideY(b, -14f, fade = true)

    FigmaScreen(background = Brand.MapBg) {
        StudentMap(0f, null, gpsTower?.let(::youNear))
        TowerLabels(0f)
        gpsTower?.let { YouLabel(youNear(it)) }
        ProfileButton(322f, 24f, onProfile)
        val (text, bg, fg) = when (loc) {
            LocState.LOCATING -> Triple("Finding where you are…", SC.LiveChip, Brand.Navy)
            LocState.NOT_AT_TOWER -> Triple("You're not at a tower yet. Pick where you'll be picked up.", SC.Yellow, Brand.Navy)
            LocState.DENIED -> Triple("Location off · tap to allow, or pick your tower below", SC.Peach, SC.Brown)
            LocState.PERMANENTLY_DENIED -> Triple("Location blocked · tap to open Settings, or pick below", SC.Peach, SC.Brown)
            LocState.SERVICES_OFF -> Triple("Phone location is off · tap to turn it on", SC.Peach, SC.Brown)
            LocState.OK -> Triple(gpsTower?.let { "You're near ${it.label}" } ?: "Pick your pickup tower", SC.LiveChip, Brand.Navy)
        }
        Banner(text, 24f, 312f, 342f, 52f, bg, fg, modifier = bannerMod)
        if (loc == LocState.DENIED || loc == LocState.PERMANENTLY_DENIED || loc == LocState.SERVICES_OFF) {
            FigmaBox(24f, 312f, 342f, 52f, onClick = onFixLocation, label = "Fix location") {}
        }

        FigmaBox(0f, 383f, 390f, 461f, Brand.White, radius = 24f, shadow = 12f, modifier = sheet)
        FigmaBox(171f, 394f, 48f, 5f, Brand.SheetHandle, radius = 3f, modifier = sheet)
        FigmaText("Where are you now?", 24f, 414f, 26f, Brand.Navy, FontWeight.Bold, w = 342f, h = 32f, align = TextAlign.Center, modifier = sheet)
        FigmaText("Pick up from", 24f, 450f, 13f, SC.Muted, FontWeight.Medium, w = 342f, align = TextAlign.Center, modifier = sheet)
        TowerCard(Tower.INTERWEAVE, 480f, sheet, { onPick(Tower.INTERWEAVE) }, badge = "→ to Glitch Tower")
        TowerCard(Tower.GLITCH, 660f, sheet, { onPick(Tower.GLITCH) }, badge = "→ to Interweave")
    }
}
