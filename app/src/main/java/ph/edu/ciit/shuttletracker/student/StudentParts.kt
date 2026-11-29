package ph.edu.ciit.shuttletracker.student

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.R
import ph.edu.ciit.shuttletracker.data.Tower
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaCircle
import ph.edu.ciit.shuttletracker.ui.figma.FigmaImage
import ph.edu.ciit.shuttletracker.ui.figma.FigmaScreen
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.figma.fsp
import ph.edu.ciit.shuttletracker.ui.theme.AppFont
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Where the "You" dot sits in the live-ETA layout (design units). */
internal val YOU_AT = Offset(56f, 294f)

/** Filled button layer with press feedback. */
@Composable
internal fun SButton(
    text: String,
    x: Float, y: Float, w: Float, h: Float,
    onClick: () -> Unit,
    bg: Color = Brand.Navy,
    fg: Color = Color.White,
    size: Float = 14f,
    radius: Float = 20f,
    modifier: Modifier = Modifier,
) {
    FigmaBox(
        x, y, w, h, bg, radius = radius,
        modifier = modifier.pressable(x, y, w, h, onClick = onClick),
    ) {
        Text(
            text = text, color = fg, fontSize = fsp(size), fontWeight = FontWeight.Bold,
            fontFamily = AppFont, maxLines = 1, textAlign = TextAlign.Center,
        )
    }
}

/** Text-only tappable layer with press feedback. */
@Composable
internal fun STextButton(
    text: String,
    x: Float, y: Float, w: Float, h: Float,
    color: Color = Brand.Navy,
    size: Float = 14f,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FigmaBox(x, y, w, h, modifier = modifier.pressable(x, y, w, h, onClick = onClick)) {
        Text(
            text = text, color = color, fontSize = fsp(size), fontWeight = FontWeight.Bold,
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
    size: Float = 12f,
    radius: Float = 16f,
    modifier: Modifier = Modifier,
) {
    FigmaBox(x, y, w, h, bg, radius = radius, modifier = modifier)
    FigmaText(
        text, x + 10f, y + (h - size * 1.25f) / 2f, size, fg, FontWeight.SemiBold,
        w = w - 20f, align = TextAlign.Center, modifier = modifier,
    )
}

/** Big navy destination card (y = 480 for Interweave, 660 for Glitch). Long-press hook is [onLongPress]. */
@Composable
internal fun TowerCard(
    tower: Tower,
    y: Float,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val st = rememberPress()
    val tap by rememberUpdatedState(onClick)
    val long by rememberUpdatedState(onLongClick)
    val res = if (tower == Tower.INTERWEAVE) R.drawable.tower_interweave else R.drawable.tower_glitch
    val cx = 195f
    val cy = y + 75.5f
    FigmaBox(
        43f, y, 304f, 151f, Brand.Navy, radius = 32f,
        modifier = modifier.pressScale(st, 43f, y, 304f, 151f, cx, cy).pointerInput(Unit) {
            detectTapGestures(
                onPress = { st.pressed = true; tryAwaitRelease(); st.pressed = false },
                onTap = { tap() },
                onLongPress = { long?.invoke() },
            )
        },
    )
    FigmaImage(
        res, 55f, y + 19f, 116f, 111f, radius = 24f,
        modifier = modifier.pressScale(st, 55f, y + 19f, 116f, 111f, cx, cy),
    )
    FigmaText(
        if (tower == Tower.INTERWEAVE) "Interweave\nTower" else "Glitch\nTower",
        187f, y + 44f, 26f, Color.White, FontWeight.Bold, w = 144f, h = 62f, lineHeight = 31f,
        modifier = modifier.pressScale(st, 187f, y + 44f, 144f, 62f, cx, cy),
    )
}

/**
 * The live-ETA layout shared by waiting / notified / arriving / delay / van full / on board.
 * Every layer inside is still positioned separately; this only saves repeating the same ~20 layers.
 */
@Composable
internal fun LiveScreen(
    slideIn: Boolean,
    onBack: () -> Unit,
    from: Tower,
    shuttleProgress: Float?,
    title: String,
    sub: String,
    heading: String,
    etaText: String,
    etaColor: Color,
    chip: SheetChip,
    clock: String,
    subSize: Float = 11f,
    subWeight: FontWeight = FontWeight.Normal,
    subColor: Color = SC.OnNavy,
    facts: String = "ST-01  ·  Campus Loop  ·  16 seats",
    topBanner: String? = null,
    belowBanner: String? = null,
    belowBg: Color = SC.PinkBg,
    belowFg: Color = SC.Red,
    showYou: Boolean = true,
    pulseEta: Boolean = false,
    onChip: (() -> Unit)? = null,
    seatsLeft: Int? = null,
    waiting: Int = 10,
    onSeats: (() -> Unit)? = null,
    overlay: @Composable () -> Unit = {},
    sheetContent: @Composable (Modifier) -> Unit,
) {
    val e = rememberEnter(520)
    val p = if (slideIn) e else 1f
    val sheet = Modifier.slideY(p, 360f)
    val b = rememberEnter(420, 250)
    val bannerMod = Modifier.slideY(b, -16f, fade = true)
    val hasTop = topBanner != null
    val topY = if (hasTop) 50f else 36f
    val cardY = if (hasTop) 96f else 92f

    FigmaScreen(background = Brand.PageBg) {
        StudentMap(142f, shuttleProgress, if (showYou) YOU_AT else null, from)
        FigmaBox(0f, 0f, 390f, 142f, Brand.PageBg)
        TowerLabels(
            142f, showInterweave = true, showGlitch = false,
            interweaveX = if (belowBanner != null) 80f else 2f,
            interweaveDy = if (belowBanner != null) 42f else 0f,
        )
        RecenterButton(142f)
        StudentTopBar(topY, onBack)
        StatusCard(cardY, title, sub, facts, subSize, subWeight, subColor)
        if (topBanner != null) Banner(topBanner, 24f, 8f, 342f, 34f, SC.LiveChip, Brand.Navy, modifier = bannerMod)
        if (belowBanner != null) Banner(belowBanner, 24f, 184f, 342f, 46f, belowBg, belowFg, modifier = bannerMod)
        if (showYou) YouLabel(YOU_AT)

        EtaSheetTop(sheet, heading, etaText, etaColor, chip, clock, pulseEta)
        if (onChip != null) {
            val cx = when (chip) { SheetChip.Live -> 304f; SheetChip.GetReady -> 276f; SheetChip.VanFull -> 290f }
            FigmaBox(cx, 535f, 366f - cx, 30f, modifier = sheet, onClick = onChip)
        }
        if (seatsLeft != null) {
            SeatsTiles(sheet, seatsLeft, waiting)
            if (onSeats != null) FigmaBox(24f, 634f, 165f, 72f, modifier = sheet, onClick = onSeats)
        }
        sheetContent(sheet)
        EtaSourceNote(sheet)
        overlay()
    }
}

/** Small white pill used for "You're near ..." / "Pickup: ...". */
@Composable
internal fun NearPill(text: String, modifier: Modifier = Modifier) {
    FigmaBox(24f, 26f, 184f, 26f, Color.White, radius = 13f, modifier = modifier)
    FigmaText(text, 24f, 32f, 11f, Brand.Navy, FontWeight.SemiBold, w = 184f, align = TextAlign.Center, modifier = modifier)
}
