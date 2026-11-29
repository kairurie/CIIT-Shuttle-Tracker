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
import ph.edu.ciit.shuttletracker.BuildConfig
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.domain.TowerGeo
import ph.edu.ciit.shuttletracker.ui.components.MapGeometry
import androidx.compose.material.icons.outlined.AccountCircle
import ph.edu.ciit.shuttletracker.ui.components.CampusMap
import ph.edu.ciit.shuttletracker.ui.components.GlitchTexture
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaCircle
import ph.edu.ciit.shuttletracker.ui.figma.FigmaIcon
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.figma.LocalFigmaScale
import ph.edu.ciit.shuttletracker.ui.figma.figma
import ph.edu.ciit.shuttletracker.ui.theme.Brand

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

/** 12-hour Manila clock time ("11:54 AM"). */
internal fun clockAt(millis: Long): String = ph.edu.ciit.shuttletracker.domain.ScheduleEngine.formatTime(millis)

// ---------------------------------------------------------------------------------------------
// Shared map pieces
// ---------------------------------------------------------------------------------------------

/** Map offset used by the live layout so both towers sit between the status card and the sheet. */
internal const val LIVE_MAP_DY = -60f

/** The campus map layer, shifted vertically by [offsetY] design units. */
@Composable
internal fun StudentMap(
    offsetY: Float,
    shuttleProgress: Float?,
    youAt: Offset? = null,
    from: Tower = Tower.INTERWEAVE,
    shuttlePos: TowerGeo.P? = null,
) {
    CampusMap(
        modifier = Modifier.figma(0f, offsetY),
        from = from,
        shuttleProgress = shuttleProgress,
        youAt = youAt,
        shuttlePos = shuttlePos,
    )
}

/** Where the "You" dot sits next to a tower pin on the drawn map (map coordinates). */
internal fun youNear(t: Tower): Offset = MapGeometry.towerPos(t) + if (t == Tower.INTERWEAVE) Offset(-39f, 44f) else Offset(-64f, -30f)

/** White pill labels next to the two towers on the drawn map ([offsetY] = same as the map). */
@Composable
internal fun TowerLabels(offsetY: Float) {
    if (BuildConfig.USE_GOOGLE_MAPS || BuildConfig.USE_OSM_MAPS) return // real map markers carry the names
    val i = MapGeometry.interweave; val g = MapGeometry.glitch
    FigmaBox(i.x + 16f, i.y + offsetY - 30f, 128f, 26f, Color.White, radius = 8f)
    FigmaText("Interweave Tower", i.x + 18f, i.y + offsetY - 25f, 12f, Brand.Navy, FontWeight.SemiBold, w = 124f, align = TextAlign.Center)
    FigmaBox(g.x - 140f, g.y + offsetY - 30f, 112f, 26f, Color.White, radius = 8f)
    FigmaText("Glitch Tower", g.x - 140f, g.y + offsetY - 25f, 12f, Brand.Navy, FontWeight.SemiBold, w = 112f, align = TextAlign.Center)
}

/** "You" dot is drawn by the map ([youAt]); this is its white label pill. */
@Composable
internal fun YouLabel(youAt: Offset, offsetY: Float = 0f, alpha: Float = 1f) {
    if (BuildConfig.USE_GOOGLE_MAPS || BuildConfig.USE_OSM_MAPS) return
    val x = youAt.x + 19f
    val y = youAt.y + offsetY - 14f
    FigmaBox(x, y, 48f, 26f, Color.White, radius = 13f, alpha = alpha)
    FigmaText("You", x, y + 5f, 12f, Brand.Navy.copy(alpha = alpha), FontWeight.Bold, w = 48f, align = TextAlign.Center)
}

/** Round white back button + "Going to ..." chip + profile button. */
@Composable
internal fun StudentTopBar(y: Float, onBack: () -> Unit, chipText: String, onProfile: () -> Unit) {
    FigmaCircle(20f, y - 4f, 48f, Color.White, shadow = 6f, modifier = Modifier.pressable(20f, y - 4f, 48f, 48f, onClick = onBack))
    FigmaText("‹", 20f, y - 2f, 30f, Brand.Navy, FontWeight.Normal, w = 48f, h = 36f, align = TextAlign.Center)
    FigmaBox(76f, y + 3f, 238f, 34f, Color.White, radius = 17f)
    FigmaText(chipText, 84f, y + 11f, 13f, Brand.Navy, FontWeight.SemiBold, w = 222f, align = TextAlign.Center, maxLines = 1)
    ProfileButton(322f, y - 4f, onProfile)
}

/** Round profile / account button (visible sign-out lives on the Account screen). */
@Composable
internal fun ProfileButton(x: Float, y: Float, onClick: () -> Unit) {
    FigmaCircle(x, y, 48f, Color.White, shadow = 6f, modifier = Modifier.pressable(x, y, 48f, 48f, onClick = onClick))
    FigmaIcon(Icons.Outlined.AccountCircle, x + 12f, y + 12f, 24f, Brand.Navy, contentDescription = "Account")
}

/** The navy status card under the top bar. */
@Composable
internal fun StatusCard(
    y: Float,
    title: String,
    sub: String,
    facts: String,
    live: Boolean = true,
    subSize: Float = 12f,
    subWeight: FontWeight = FontWeight.Normal,
    subColor: Color = SC.OnNavy,
) {
    FigmaBox(24f, y, 342f, 88f, Brand.Navy, radius = 20f, shadow = 8f)
    FigmaCircle(40f, y + 19f, 8f, if (live) SC.Green else SC.Muted, alpha = if (live) rememberPulse(0.55f, 1f, 800) else 1f)
    FigmaText(title, 56f, y + 12f, 16f, Color.White, FontWeight.SemiBold, w = 300f, maxLines = 1)
    FigmaText(sub, 40f, y + 38f, subSize, subColor, subWeight, w = 316f, maxLines = 1)
    FigmaText(facts, 40f, y + 60f, 12f, SC.OnNavy, FontWeight.Medium, w = 316f, maxLines = 1)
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
