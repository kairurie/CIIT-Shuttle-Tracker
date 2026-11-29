package ph.edu.ciit.shuttletracker.student

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.R
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.domain.TowerGeo
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaImage
import ph.edu.ciit.shuttletracker.ui.figma.FigmaScreen
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.figma.MIN_TEXT
import ph.edu.ciit.shuttletracker.ui.figma.fsp
import ph.edu.ciit.shuttletracker.ui.theme.AppFont
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Filled button layer with press feedback. */
@Composable
internal fun SButton(
    text: String,
    x: Float, y: Float, w: Float, h: Float,
    onClick: () -> Unit,
    bg: Color = Brand.Navy,
    fg: Color = Color.White,
    size: Float = 15f,
    radius: Float = 20f,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    FigmaBox(
        x, y, w, h, bg, radius = radius, alpha = if (enabled) 1f else 0.5f,
        modifier = modifier.pressable(x, y, w, h, enabled = enabled, onClick = onClick)
            .semantics { role = Role.Button; contentDescription = text },
    ) {
        Text(
            text = text, color = fg, fontSize = fsp(maxOf(size, MIN_TEXT)), fontWeight = FontWeight.Bold,
            fontFamily = AppFont, maxLines = 1, textAlign = TextAlign.Center,
        )
    }
}

/** Text-only tappable layer with press feedback (48-unit tall hit area by default). */
@Composable
internal fun STextButton(
    text: String,
    x: Float, y: Float, w: Float, h: Float,
    color: Color = Brand.Navy,
    size: Float = 14f,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FigmaBox(x, y, w, h, modifier = modifier.pressable(x, y, w, h, onClick = onClick).semantics { role = Role.Button; contentDescription = text }) {
        Text(
            text = text, color = color, fontSize = fsp(maxOf(size, MIN_TEXT)), fontWeight = FontWeight.Bold,
            fontFamily = AppFont, maxLines = 1, textAlign = TextAlign.Center,
        )
    }
}

/** Coloured banner (box layer + its own text layer). */
@Composable
internal fun Banner(
    text: String,
    x: Float, y: Float, w: Float, h: Float,
    bg: Color, fg: Color,
    size: Float = 13f,
    radius: Float = 16f,
    modifier: Modifier = Modifier,
) {
    FigmaBox(x, y, w, h, bg, radius = radius, modifier = modifier)
    FigmaText(
        text, x + 10f, y + (h - size * 1.3f) / 2f, size, fg, FontWeight.SemiBold,
        w = w - 20f, align = TextAlign.Center, modifier = modifier, maxLines = 2,
    )
}

/** Big navy tower card ("Where are you now?" chooser). */
@Composable
internal fun TowerCard(tower: Tower, y: Float, modifier: Modifier, onClick: () -> Unit, badge: String? = null) {
    val st = rememberPress()
    val res = if (tower == Tower.INTERWEAVE) R.drawable.tower_interweave else R.drawable.tower_glitch
    val cx = 195f
    val cy = y + 75.5f
    FigmaBox(
        43f, y, 304f, 151f, Brand.Navy, radius = 32f,
        modifier = modifier.pressScale(st, 43f, y, 304f, 151f, cx, cy).pressTap(st, onClick = onClick)
            .semantics { role = Role.Button; contentDescription = "Pick up from ${tower.label}" },
    )
    FigmaImage(res, 55f, y + 19f, 116f, 111f, radius = 24f, modifier = modifier.pressScale(st, 55f, y + 19f, 116f, 111f, cx, cy))
    FigmaText(
        if (tower == Tower.INTERWEAVE) "Interweave\nTower" else "Glitch\nTower",
        187f, y + 36f, 26f, Color.White, FontWeight.Bold, w = 144f, h = 62f, lineHeight = 31f,
        modifier = modifier.pressScale(st, 187f, y + 36f, 144f, 62f, cx, cy),
    )
    if (badge != null) {
        FigmaBox(187f, y + 106f, 140f, 26f, SC.LiveChip, radius = 13f, modifier = modifier)
        FigmaText(badge, 187f, y + 111f, 12f, Brand.Navy, FontWeight.SemiBold, w = 140f, align = TextAlign.Center, modifier = modifier, maxLines = 1)
    }
}

/** Small white pill used for "You're near ..." / "Pickup: ...". */
@Composable
internal fun NearPill(text: String, modifier: Modifier = Modifier) {
    FigmaBox(76f, 30f, 238f, 30f, Color.White, radius = 15f, modifier = modifier)
    FigmaText(text, 76f, 36f, 13f, Brand.Navy, FontWeight.SemiBold, w = 238f, align = TextAlign.Center, modifier = modifier, maxLines = 1)
}

/**
 * Shared live layout (map + top bar + status card + white bottom sheet), used by the live ETA screen and the
 * on-board screen. Every layer is still positioned separately. The canvas is [height] tall and scrolls.
 */
@Composable
internal fun LiveFrame(
    slideIn: Boolean,
    onBack: () -> Unit,
    onProfile: () -> Unit,
    chipText: String,
    mapFrom: Tower,
    shuttleProgress: Float?,
    shuttlePos: TowerGeo.P?,
    you: Offset?,
    title: String,
    sub: String,
    facts: String,
    live: Boolean,
    belowBanner: String? = null,
    belowBg: Color = SC.PinkBg,
    belowFg: Color = SC.Red,
    sheetTop: Float = 430f,
    height: Float = 930f,
    overlay: @Composable () -> Unit = {},
    sheetContent: @Composable (Modifier) -> Unit,
) {
    val e = rememberEnter(520)
    val p = if (slideIn) e else 1f
    val sheet = Modifier.slideY(p, 360f)
    val b = rememberEnter(420, 250)
    val bannerMod = Modifier.slideY(b, -16f, fade = true)

    FigmaScreen(background = Brand.PageBg, height = height) {
        StudentMap(LIVE_MAP_DY, shuttleProgress, you, mapFrom, shuttlePos)
        FigmaBox(0f, 0f, 390f, 88f, Brand.PageBg)
        TowerLabels(LIVE_MAP_DY)
        if (you != null) YouLabel(you, LIVE_MAP_DY)
        StudentTopBar(36f, onBack, chipText, onProfile)
        StatusCard(92f, title, sub, facts, live)
        if (belowBanner != null) Banner(belowBanner, 24f, 188f, 342f, 46f, belowBg, belowFg, modifier = bannerMod)

        FigmaBox(0f, sheetTop, 390f, height - sheetTop, Color.White, radius = 24f, shadow = 12f, modifier = sheet)
        FigmaBox(171f, sheetTop + 11f, 48f, 5f, Brand.SheetHandle, radius = 3f, modifier = sheet)
        sheetContent(sheet)
        overlay()
    }
}
