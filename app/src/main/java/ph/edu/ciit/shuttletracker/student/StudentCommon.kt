package ph.edu.ciit.shuttletracker.student

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.data.Tower
import ph.edu.ciit.shuttletracker.ui.components.CampusMap
import ph.edu.ciit.shuttletracker.ui.components.GlitchTexture
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaCircle
import ph.edu.ciit.shuttletracker.ui.figma.FigmaIcon
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.figma.LocalFigmaScale
import ph.edu.ciit.shuttletracker.ui.figma.figma
import ph.edu.ciit.shuttletracker.ui.theme.Brand
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Extra colours sampled from the student frames of the Figma file. */
internal object SC {
    val Muted = Color(0xFF617985)
    val Hairline = Color(0xFFE6EDF1)
    val LiveChip = Color(0xFFE4F7FF)
    val SeatsFill = Color(0xFFFFF1D6)
    val SeatsText = Color(0xFF8A5300)
    val NotifiedBg = Color(0xFFE1F5EC)
    val NotifiedText = Color(0xFF126B50)
    val Red = Color(0xFFCC274B)
    val PinkBg = Color(0xFFFCE8ED)
    val Peach = Color(0xFFFFF0D9)
    val Brown = Color(0xFF8A5300)
    val Yellow = Color(0xFFF2E9A6)
    val EtaBlue = Color(0xFF0787AE)
    val EtaOrange = Color(0xFFA6500B)
    val Green = Color(0xFF3DDC97)
    val OnNavy = Color(0xFFB8D9E7)
    val CardOnNavy = Color(0xFF0C4059)
}

// ---------------------------------------------------------------------------------------------
// Motion helpers
// ---------------------------------------------------------------------------------------------

/** 0 -> 1 once when the screen first appears (use for slide-ups). */
@Composable
internal fun rememberEnter(durationMs: Int = 480, delayMs: Int = 0): Float {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val v by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMs, delayMs, FastOutSlowInEasing),
        label = "enter",
    )
    return v
}

/** Animates 0 <-> 1 as [visible] flips (toasts, banners, popups). */
@Composable
internal fun animVis(visible: Boolean, ms: Int = 380): Float {
    val v by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(ms, easing = FastOutSlowInEasing),
        label = "vis",
    )
    return v
}

/** A value that endlessly breathes between [from] and [to]. */
@Composable
internal fun rememberPulse(from: Float, to: Float, ms: Int = 900): Float {
    val t = rememberInfiniteTransition(label = "pulse")
    val v by t.animateFloat(
        from, to,
        infiniteRepeatable(tween(ms, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "p",
    )
    return v
}

/**
 * Slides a layer vertically. progress 1 = at its Figma position, 0 = [distance] design units away.
 * Give every layer of a sheet the same modifier so the sheet moves as one.
 */
@Composable
internal fun Modifier.slideY(progress: Float, distance: Float, fade: Boolean = false): Modifier {
    val k = LocalFigmaScale.current * LocalDensity.current.density
    val p = progress
    return this.graphicsLayer {
        translationY = (1f - p) * distance * k
        if (fade) alpha = p.coerceIn(0f, 1f)
    }
}

// ---------------------------------------------------------------------------------------------
// Press feedback
// ---------------------------------------------------------------------------------------------

internal class PressState {
    var pressed by mutableStateOf(false)
}

@Composable
internal fun rememberPress(): PressState = remember { PressState() }

/** Shrinks the layer a little while pressed, scaling around the point (cx, cy) given in design units. */
@Composable
internal fun Modifier.pressScale(
    state: PressState,
    x: Float, y: Float, w: Float, h: Float,
    cx: Float = x + w / 2f, cy: Float = y + h / 2f,
    amount: Float = 0.96f,
): Modifier {
    val sc by animateFloatAsState(if (state.pressed) amount else 1f, tween(90), label = "press")
    val origin = TransformOrigin((cx - x) / w, (cy - y) / h)
    return this.graphicsLayer {
        scaleX = sc
        scaleY = sc
        transformOrigin = origin
    }
}

@Composable
internal fun Modifier.pressTap(state: PressState, enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val cb by rememberUpdatedState(onClick)
    return this.pointerInput(enabled) {
        if (enabled) {
            detectTapGestures(
                onPress = {
                    state.pressed = true
                    tryAwaitRelease()
                    state.pressed = false
                },
                onTap = { cb() },
            )
        }
    }
}

/** Tap + scale-down press feedback for a single layer. Pass the layer's own x/y/w/h. */
@Composable
internal fun Modifier.pressable(
    x: Float, y: Float, w: Float, h: Float,
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier {
    val st = rememberPress()
    return this.pressScale(st, x, y, w, h).pressTap(st, enabled, onClick)
}

// ---------------------------------------------------------------------------------------------
// Formatting
// ---------------------------------------------------------------------------------------------

internal fun etaMinutesText(sec: Int): String = if (sec <= 0) "Now" else "${(sec + 59) / 60} min"

internal fun clockPlus(sec: Int): String =
    SimpleDateFormat("h:mm a", Locale.US).format(Date(System.currentTimeMillis() + sec * 1000L))

internal fun clockAt(millis: Long): String = SimpleDateFormat("h:mm a", Locale.US).format(Date(millis))

// ---------------------------------------------------------------------------------------------
// Shared map pieces. [dy] = 0 for the "Where to?" layout, 142 for the live-ETA layout.
// ---------------------------------------------------------------------------------------------

/** The campus map layer. In the panel layout it is shifted up 142 so the route sits above the sheet. */
@Composable
internal fun StudentMap(
    dy: Float,
    shuttleProgress: Float?,
    youAt: Offset? = null,
    from: Tower = Tower.INTERWEAVE,
) {
    CampusMap(
        modifier = Modifier.figma(0f, dy - 142f),
        from = from,
        shuttleProgress = shuttleProgress,
        youAt = youAt,
    )
}

/** White pill labels next to the two towers on the map. */
@Composable
internal fun TowerLabels(
    dy: Float,
    showInterweave: Boolean = true,
    showGlitch: Boolean = true,
    interweaveX: Float = 2f,
    interweaveDy: Float = 0f,
) {
    if (ph.edu.ciit.shuttletracker.BuildConfig.USE_GOOGLE_MAPS || ph.edu.ciit.shuttletracker.BuildConfig.USE_OSM_MAPS) return // Google markers carry the names
    if (showInterweave) {
        val y = 53f + dy + interweaveDy
        FigmaBox(interweaveX, y, 120f, 26f, Color.White, radius = 8f)
        FigmaText(
            "Interweave Tower", interweaveX + 6f, y + 6f, 11f, Brand.Navy, FontWeight.SemiBold,
            w = 108f, align = TextAlign.Center,
        )
    }
    if (showGlitch) {
        val y = 345f + dy
        FigmaBox(249f, y, 110f, 26f, Color.White, radius = 8f)
        FigmaText("Glitch Tower", 250f, y + 6f, 11f, Brand.Navy, FontWeight.SemiBold, w = 110f, align = TextAlign.Center)
    }
}

@Composable
internal fun RecenterButton(dy: Float) {
    FigmaCircle(
        316f, 278f + dy, 50f, Color.White, shadow = 8f,
        modifier = Modifier.pressable(316f, 278f + dy, 50f, 50f) { },
    )
    FigmaIcon(Icons.Outlined.MyLocation, 332f, 291f + dy, 18f, Brand.Navy)
}

/** "You" dot is drawn by the map ([youAt]); this is its white label pill. */
@Composable
internal fun YouLabel(youAt: Offset, alpha: Float = 1f) {
    if (ph.edu.ciit.shuttletracker.BuildConfig.USE_GOOGLE_MAPS || ph.edu.ciit.shuttletracker.BuildConfig.USE_OSM_MAPS) return
    val x = youAt.x + 19f
    val y = youAt.y - 14f
    FigmaBox(x, y, 46f, 26f, Color.White, radius = 13f, alpha = alpha)
    FigmaText(
        "You", x, y + 6f, 11f, Brand.Navy.copy(alpha = alpha), FontWeight.Bold,
        w = 46f, align = TextAlign.Center,
    )
}

/** Round white back button + "Going to ..." chip. [y] is the back button's y (36, or 50 under a banner). */
@Composable
internal fun StudentTopBar(y: Float, onBack: () -> Unit, chipText: String = "Going to Glitch Tower") {
    FigmaCircle(
        24f, y, 40f, Color.White, shadow = 6f,
        modifier = Modifier.pressable(24f, y, 40f, 40f, onClick = onBack),
    )
    FigmaText("‹", 24f, y, 28f, Brand.Navy, FontWeight.Normal, w = 40f, h = 34f, align = TextAlign.Center)
    FigmaBox(76f, y + 5f, 208f, 30f, Color.White, radius = 15f)
    FigmaText(chipText, 86f, y + 12f, 11f, Brand.Navy, FontWeight.SemiBold, w = 188f, align = TextAlign.Center)
}

/** The navy status card under the top bar. [y] is 92 (or 96 under the "arriving" banner). */
@Composable
internal fun StatusCard(
    y: Float,
    title: String,
    sub: String,
    facts: String = "ST-01  ·  Campus Loop  ·  16 seats",
    subSize: Float = 11f,
    subWeight: FontWeight = FontWeight.Normal,
    subColor: Color = SC.OnNavy,
) {
    FigmaBox(24f, y, 342f, 84f, Brand.Navy, radius = 20f, shadow = 8f)
    FigmaCircle(40f, y + 19f, 8f, SC.Green, alpha = rememberPulse(0.55f, 1f, 800))
    FigmaText(title, 56f, y + 14f, 16f, Color.White, FontWeight.SemiBold, w = 300f)
    FigmaText(sub, 40f, y + 41f, subSize, subColor, subWeight, w = 310f)
    FigmaText(facts, 40f, y + 61f, 10f, SC.OnNavy, FontWeight.Medium, w = 310f)
}

/** Navy header texture dimmed so it matches the Figma headers. */
@Composable
internal fun DimmedGlitch(x: Float, y: Float, w: Float, h: Float) {
    GlitchTexture(x, y, w, h)
    FigmaBox(
        x, y, w, h,
        modifier = Modifier.background(
            Brush.horizontalGradient(listOf(Brand.Navy, Brand.Navy.copy(alpha = 0.5f))),
        ),
    )
}

// ---------------------------------------------------------------------------------------------
// Live ETA sheet (shared by waiting / arriving / delay / van full / on board)
// ---------------------------------------------------------------------------------------------

internal enum class SheetChip { Live, GetReady, VanFull }

/** Sheet background, handle, heading, big ETA, chip, clock time and shuttle id (y 486 - 618). */
@Composable
internal fun EtaSheetTop(
    sheet: Modifier,
    heading: String,
    etaText: String,
    etaColor: Color,
    chip: SheetChip,
    clock: String,
    pulseEta: Boolean = false,
) {
    FigmaBox(0f, 486f, 390f, 358f, Color.White, radius = 24f, shadow = 12f, modifier = sheet)
    FigmaBox(171f, 497f, 48f, 5f, Brand.SheetHandle, radius = 3f, modifier = sheet)
    FigmaText(heading, 24f, 522f, 11f, SC.Muted, FontWeight.SemiBold, w = 250f, letterSpacing = 0.3f, modifier = sheet)
    if (pulseEta) {
        FigmaBox(18f, 541f, 176f, 58f, Brand.Cyan, radius = 20f, alpha = rememberPulse(0.04f, 0.18f, 700), modifier = sheet)
    }
    val c by animateColorAsState(etaColor, tween(400), label = "etaColor")
    FigmaText(etaText, 24f, 541f, 48f, c, FontWeight.Bold, w = 220f, modifier = sheet)

    when (chip) {
        SheetChip.Live -> {
            FigmaBox(304f, 535f, 62f, 30f, SC.LiveChip, radius = 15f, modifier = sheet)
            FigmaCircle(312f, 546f, 6f, SC.Green, alpha = rememberPulse(0.4f, 1f, 800), modifier = sheet)
            FigmaText("Live", 314f, 542f, 11f, Brand.Navy, FontWeight.SemiBold, w = 42f, align = TextAlign.Center, modifier = sheet)
        }
        SheetChip.GetReady -> {
            FigmaBox(276f, 535f, 90f, 30f, SC.LiveChip, radius = 15f, modifier = sheet)
            FigmaText("Get ready", 282f, 542f, 11f, Brand.Navy, FontWeight.SemiBold, w = 78f, align = TextAlign.Center, modifier = sheet)
        }
        SheetChip.VanFull -> {
            FigmaBox(290f, 535f, 76f, 30f, SC.PinkBg, radius = 15f, modifier = sheet)
            FigmaText("Van full", 295f, 542f, 11f, SC.Red, FontWeight.SemiBold, w = 72f, align = TextAlign.Center, modifier = sheet)
        }
    }

    FigmaText("ETA $clock", 24f, 602f, 13f, Brand.Navy, FontWeight.SemiBold, w = 180f, modifier = sheet)
    FigmaText(
        "ST-01, Campus Loop", 218f, 604f, 11f, SC.Muted, FontWeight.Medium,
        w = 148f, align = TextAlign.End, modifier = sheet,
    )
}

/** "Seats left" and "Waiting" tiles (y 634 - 706). */
@Composable
internal fun SeatsTiles(sheet: Modifier, seatsLeft: Int, waiting: Int) {
    val full = seatsLeft <= 0
    val fill = if (full) SC.PinkBg else SC.SeatsFill
    val text = if (full) SC.Red else SC.SeatsText
    FigmaBox(24f, 634f, 165f, 72f, fill, radius = 16f, modifier = sheet)
    FigmaText("$seatsLeft", 36f, 642f, 28f, text, FontWeight.Bold, modifier = sheet)
    FigmaText("Seats left", 36f, 678f, 13f, text, FontWeight.Bold, modifier = sheet)
    FigmaBox(201f, 634f, 165f, 72f, Color.White, radius = 20f, borderColor = SC.Hairline, borderWidth = 1f, modifier = sheet)
    FigmaText("$waiting", 213f, 642f, 28f, Brand.Navy, FontWeight.Bold, w = 120f, modifier = sheet)
    FigmaText("Waiting", 213f, 678f, 13f, Brand.Navy, FontWeight.Bold, w = 140f, modifier = sheet)
}

@Composable
internal fun EtaSourceNote(sheet: Modifier) {
    FigmaText(
        "Live GPS ETA · Same number as the driver", 24f, 824f, 9f, SC.Muted, FontWeight.Medium,
        w = 342f, align = TextAlign.Center, modifier = sheet,
    )
}
