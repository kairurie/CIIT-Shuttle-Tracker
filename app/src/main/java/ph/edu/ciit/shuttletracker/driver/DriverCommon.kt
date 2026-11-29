package ph.edu.ciit.shuttletracker.driver

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.R
import ph.edu.ciit.shuttletracker.data.Tower
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaCircle
import ph.edu.ciit.shuttletracker.ui.figma.FigmaImage
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.figma.LocalFigmaScale
import ph.edu.ciit.shuttletracker.ui.figma.fdp
import ph.edu.ciit.shuttletracker.ui.figma.fsp
import ph.edu.ciit.shuttletracker.ui.figma.figma
import ph.edu.ciit.shuttletracker.ui.theme.AppFont
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Driver-panel colours that are not in [Brand] (taken from the Figma frames). */
internal object DC {
    val Muted = Color(0xFF617985)
    val Chip = Color(0xFF194F66)
    val Border = Color(0xFFE5EDF2)
    val Handle = Color(0xFFD8E4EB)
    val Yellow = Color(0xFFF2E9A6)
    val YellowSoft = Color(0xFFFFFADE)
    val Light = Color(0xFFE4F7FF)
    val Selected = Color(0xFFDFF5FF)
    val AmberBg = Color(0xFFFFF1D6)
    val AmberText = Color(0xFF8A5300)
    val Danger = Color(0xFFE0245E)
    val DangerBg = Color(0xFFFFE4EA)
    val Green = Color(0xFF3DDC97)
    val LateBg = Color(0xFFFFF0DF)
    val LateText = Color(0xFF9E4F16)
    val PickerBox = Color(0xFF1B5470)
    val Past = Color(0xFF8AA0AB)
    val Disabled = Color(0xFFE3EBF0)
    val DisabledText = Color(0xFF7D939E)
    val PowerOff = Color(0xFFE1E8EC)
}

internal fun Tower.short(): String = if (this == Tower.INTERWEAVE) "Interweave" else "Glitch Tower"

/** Full-canvas container so children (placed with x/y/w/h) are always inside their parent's bounds. */
@Composable
internal fun Layer(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().then(modifier), content = content)
}

/** Swallows taps so they do not fall through to a dimmer behind. */
internal fun Modifier.consumeTaps(): Modifier = this.pointerInput(Unit) { detectTapGestures { } }

/** Tap + a quick scale-down while the finger is pressed. */
@Composable
internal fun Modifier.pressScale(enabled: Boolean = true, scaleTo: Float = 0.96f, onClick: () -> Unit): Modifier {
    var pressed by remember { mutableStateOf(false) }
    val s by animateFloatAsState(if (pressed && enabled) scaleTo else 1f, tween(90), label = "press")
    val cb by rememberUpdatedState(onClick)
    return this
        .graphicsLayer { scaleX = s; scaleY = s }
        .pointerInput(enabled) {
            detectTapGestures(
                onPress = {
                    pressed = true
                    tryAwaitRelease()
                    pressed = false
                },
                onTap = { if (enabled) cb() },
            )
        }
}

/** Filled button with centred label and press feedback. */
@Composable
internal fun PressButton(
    text: String,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    onClick: () -> Unit,
    color: Color = Brand.Navy,
    textColor: Color = Color.White,
    radius: Float = 16f,
    size: Float = 13f,
    weight: FontWeight = FontWeight.SemiBold,
    enabled: Boolean = true,
    shadow: Float = 0f,
    borderColor: Color? = null,
) {
    val bg by animateColorAsState(color, tween(220), label = "btnBg")
    val fg by animateColorAsState(textColor, tween(220), label = "btnFg")
    FigmaBox(
        x = x, y = y, w = w, h = h, color = bg, radius = radius, shadow = shadow, borderColor = borderColor,
        modifier = Modifier.pressScale(enabled = enabled, onClick = onClick),
    ) {
        Text(
            text = text, color = fg, fontSize = fsp(size), fontWeight = weight, fontFamily = AppFont,
            maxLines = 1, textAlign = TextAlign.Center,
        )
    }
}

/** Fades + slides its layers in on first composition. */
@Composable
internal fun EnterLayer(delayMs: Int = 0, slide: Float = 48f, content: @Composable BoxScope.() -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val t by animateFloatAsState(if (shown) 1f else 0f, tween(420, delayMs, FastOutSlowInEasing), label = "enter")
    val k = LocalFigmaScale.current
    Box(
        Modifier.fillMaxSize().graphicsLayer {
            translationY = (1f - t) * slide * k * density
            alpha = t
        },
        content = content,
    )
}

/** 0..1 animated visibility value used by sheets / dialogs / toasts. */
@Composable
internal fun rememberShow(visible: Boolean, ms: Int = 320): Float {
    val t by animateFloatAsState(if (visible) 1f else 0f, tween(ms, easing = FastOutSlowInEasing), label = "show")
    return t
}

/** Animated number / text that cross-fades when its value changes. Same arguments as [FigmaText]. */
@Composable
internal fun SwapText(
    text: String,
    x: Float,
    y: Float,
    size: Float,
    color: Color,
    weight: FontWeight,
    w: Float? = null,
    align: TextAlign = TextAlign.Start,
) {
    Crossfade(targetState = text, animationSpec = tween(180), label = "swap") { t ->
        FigmaText(t, x, y, size, color, weight, w = w, align = align)
    }
}

/** Sparse vertical dashes in the top right of the header (stand-in for the slat texture vector). */
@Composable
private fun SlatTexture(x: Float, y: Float, w: Float, h: Float) {
    Canvas(Modifier.figma(x, y, w, h)) {
        val k = size.width / w
        val cols = listOf(Color(0xFF2B7FA6), Color(0xFF1C6A8C), Color(0xFF45C8F4), Color(0xFF194F66))
        val accents = listOf(Brand.Pink, Brand.Yellow, Brand.Orange, Brand.Teal)
        var i = 0
        var xx = 0f
        while (xx < size.width) {
            val fade = (0.25f + 0.75f * (xx / size.width)).coerceIn(0f, 1f)
            val len = (8 + (i * 37) % 22) * k
            val top = ((i * 53) % 26) * k
            drawRect(cols[i % 4].copy(alpha = 0.8f * fade), Offset(xx, top), Size(2.2f * k, len))
            val top2 = top + len + 4f * k
            if (top2 < size.height) {
                drawRect(cols[(i + 1) % 4].copy(alpha = 0.7f * fade), Offset(xx, top2), Size(2.2f * k, (6 + (i * 11) % 12) * k))
            }
            if (i % 9 == 0) drawRect(accents[(i / 9) % 4].copy(alpha = fade), Offset(xx - k, top + len * 0.5f), Size(4f * k, 2f * k))
            xx += 5f * k
            i++
        }
    }
}

/** Navy brand header (0..132). [onProfile] opens the sign-out menu. */
@Composable
internal fun DriverHeader(
    title: String,
    titleSize: Float,
    onProfile: () -> Unit,
    showChips: Boolean = true,
) {
    FigmaBox(0f, 0f, 390f, 132f, Brand.Navy)
    SlatTexture(234f, 12f, 156f, 49f)
    FigmaImage(R.drawable.logo_pin, 20f, 16f, 30f, 36f, contentScale = ContentScale.Fit, contentDescription = "CIIT Shuttle Tracker logo")
    FigmaText("SHUTTLE TRACKER", 58f, 28f, 11f, Color.White, FontWeight.SemiBold)
    SwapText(title, 24f, 65f, titleSize, Color.White, FontWeight.Bold)
    FigmaText("Campus Loop - ST-01", 24f, 105f, 10f, Brand.MutedOnNavy.copy(red = 0xB8 / 255f, green = 0xD9 / 255f, blue = 0xE7 / 255f), FontWeight.SemiBold)
    if (showChips) {
        FigmaBox(230f, 100f, 76f, 24f, DC.Chip, 12f)
        FigmaText("GPS strong", 230f, 105f, 10f, Color.White, FontWeight.SemiBold, w = 76f, align = TextAlign.Center)
        FigmaBox(314f, 100f, 52f, 24f, DC.Chip, 12f)
        FigmaText("84%", 314f, 105f, 10f, Color.White, FontWeight.SemiBold, w = 52f, align = TextAlign.Center)
    }
    // profile / sign-out button (not in Figma; sign-out needed)
    FigmaBox(
        334f, 18f, 32f, 32f, DC.Chip, shape = androidx.compose.foundation.shape.CircleShape,
        modifier = Modifier.pressScale(onClick = onProfile),
    ) {
        Icon(Icons.Filled.Person, contentDescription = "Profile", tint = Color.White, modifier = Modifier.size(fdp(18f)))
    }
}

/** White control sheet with drag handle (452..844). */
@Composable
internal fun DriverSheet() {
    val r = fdp(24f)
    FigmaBox(0f, 452f, 390f, 392f, Color.White, shape = RoundedCornerShape(topStart = r, topEnd = r), modifier = Modifier.consumeTaps())
    FigmaBox(173f, 462f, 44f, 4f, DC.Handle, 2f)
}

/** The three stat tiles: waiting at each tower and seats left. */
@Composable
internal fun StatTiles(waitingInterweave: Int, waitingGlitch: Int, seatsLeft: Int, full: Boolean) {
    FigmaBox(24f, 578f, 106f, 82f, Brand.Navy, 16f)
    SwapText(waitingInterweave.toString(), 36f, 586f, 28f, Color.White, FontWeight.Bold)
    FigmaText("Interweave", 36f, 622f, 13f, Color.White, FontWeight.Bold)
    FigmaText("waiting", 36f, 639f, 9f, Color(0xFFB8D9E7), FontWeight.Medium)

    FigmaBox(142f, 578f, 106f, 82f, Color.White, 16f, borderColor = DC.Border)
    SwapText(waitingGlitch.toString(), 154f, 586f, 28f, Brand.Navy, FontWeight.Bold)
    FigmaText("Glitch Tower", 154f, 622f, 13f, Brand.Navy, FontWeight.Bold)
    FigmaText("waiting", 154f, 639f, 9f, DC.Muted, FontWeight.Medium)

    val bg by animateColorAsState(if (full) DC.DangerBg else DC.AmberBg, tween(300), label = "seatBg")
    val fg by animateColorAsState(if (full) DC.Danger else DC.AmberText, tween(300), label = "seatFg")
    FigmaBox(260f, 578f, 106f, 82f, bg, 16f)
    SwapText(seatsLeft.toString(), 272f, 586f, 28f, fg, FontWeight.Bold)
    FigmaText("Seats left", 272f, 622f, 13f, fg, FontWeight.Bold)
}

/**
 * Bottom of the sheet: notify button, power control + status, "Edit Departure", "Today's schedule".
 * [active] switches between the grey offline power button and the glowing cyan one.
 */
@Composable
internal fun DriverControls(
    active: Boolean,
    statusTitle: String,
    statusSub: String,
    notifyLabel: String,
    notifyEnabled: Boolean,
    onNotify: () -> Unit,
    onPower: () -> Unit,
    onEdit: () -> Unit,
    onSchedule: () -> Unit,
) {
    PressButton(
        text = notifyLabel, x = 24f, y = 676f, w = 342f, h = 52f, onClick = onNotify,
        color = if (notifyEnabled) Brand.Navy else DC.Disabled,
        textColor = if (notifyEnabled) Color.White else DC.DisabledText,
        enabled = notifyEnabled, size = 13f,
        weight = if (notifyEnabled) FontWeight.SemiBold else FontWeight.Bold,
    )

    val glow by androidx.compose.animation.core.rememberInfiniteTransition(label = "powerGlow").animateFloat(
        0.18f, 0.42f,
        androidx.compose.animation.core.infiniteRepeatable(
            tween(1000, easing = FastOutSlowInEasing), androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "glowA",
    )
    val on by animateFloatAsState(if (active) 1f else 0f, tween(300), label = "powerOn")
    if (on > 0.01f) FigmaCircle(10f, 728f, 76f, Brand.Cyan, alpha = glow * on)
    FigmaCircle(
        24f, 742f, 48f, if (active) Brand.Cyan else DC.PowerOff,
        borderColor = if (active) Color.White else null, borderWidth = 2f,
        modifier = Modifier.pressScale(onClick = onPower),
    ) {
        Icon(
            androidx.compose.material.icons.Icons.Filled.PowerSettingsNew, contentDescription = "Power",
            tint = if (active) Color.White else Color(0xFFF7FAFB), modifier = Modifier.size(fdp(24f)),
        )
    }

    if (active) {
        FigmaText(statusTitle, 84f, 741f, 12f, Brand.Navy, FontWeight.Bold)
        FigmaText(statusSub, 84f, 762f, 10f, DC.Muted, FontWeight.Medium)
    } else {
        FigmaBox(84f, 736f, 93f, 24f, Brand.PageBg, 12f)
        FigmaText("Offline - Off", 84f, 741f, 10f, DC.Muted, FontWeight.SemiBold, w = 93f, align = TextAlign.Center)
        FigmaText("Tap to start the next trip", 84f, 769f, 11f, Brand.Navy, FontWeight.SemiBold)
    }

    FigmaText("Edit Departure", 276f, 752f, 11f, Brand.Navy, FontWeight.Bold)
    FigmaBox(270f, 736f, 102f, 52f, Color.Transparent, 12f, modifier = Modifier.pressScale(scaleTo = 0.94f, onClick = onEdit))
    FigmaText("Today's schedule", 24f, 810f, 11f, Brand.Navy, FontWeight.SemiBold)
    FigmaBox(16f, 792f, 148f, 48f, Color.Transparent, 12f, modifier = Modifier.pressScale(scaleTo = 0.95f, onClick = onSchedule))
    FigmaText("Sample data · counts only", 222f, 813f, 9f, DC.Muted, FontWeight.Normal)
}

/** "Sent to N students" toast that slides up above the sheet. */
@Composable
internal fun SentToast(visible: Boolean, text: String) {
    val t = rememberShow(visible, 280)
    if (t > 0.001f) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = t
                translationY = (1f - t) * 24f * density
            },
        ) {
            FigmaBox(64f, 398f, 262f, 44f, Brand.Navy, 16f, shadow = 8f)
            FigmaText(text, 64f, 413f, 13f, Color.White, FontWeight.SemiBold, w = 262f, align = TextAlign.Center)
        }
    }
}

/** Profile menu with Sign out. */
@Composable
internal fun ProfileMenu(visible: Boolean, onDismiss: () -> Unit, onSignOut: () -> Unit) {
    val t = rememberShow(visible, 200)
    if (t > 0.001f) {
        Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onDismiss() } })
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = t
                scaleX = 0.9f + 0.1f * t
                scaleY = 0.9f + 0.1f * t
                transformOrigin = TransformOrigin(0.94f, 0.07f)
            },
        ) {
            FigmaBox(206f, 58f, 160f, 108f, Color.White, 16f, shadow = 12f, modifier = Modifier.consumeTaps())
            FigmaText("Driver ST-01", 222f, 72f, 12f, Brand.Navy, FontWeight.Bold)
            FigmaText("Campus Loop", 222f, 89f, 10f, DC.Muted, FontWeight.Medium)
            FigmaBox(222f, 108f, 128f, 1f, DC.Border)
            PressButton("Sign out", 214f, 118f, 144f, 38f, onSignOut, DC.DangerBg, DC.Danger, radius = 12f, size = 12f, weight = FontWeight.Bold)
        }
    }
}
