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
import ph.edu.ciit.shuttletracker.domain.DispatchRules
import ph.edu.ciit.shuttletracker.domain.Shuttle
import ph.edu.ciit.shuttletracker.domain.Tower
import ph.edu.ciit.shuttletracker.domain.TowerQueue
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

internal fun Tower.short(): String = short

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
    gpsChip: String = "",
    netChip: String = "",
    netOk: Boolean = true,
) {
    FigmaBox(0f, 0f, 390f, 132f, Brand.Navy)
    SlatTexture(234f, 12f, 156f, 49f)
    FigmaImage(R.drawable.logo_pin, 20f, 16f, 30f, 36f, contentScale = ContentScale.Fit, contentDescription = "CIIT Shuttle Tracker logo")
    FigmaText("SHUTTLE TRACKER", 58f, 28f, 11f, Color.White, FontWeight.SemiBold)
    SwapText(title, 24f, 65f, titleSize, Color.White, FontWeight.Bold)
    FigmaText("${Shuttle.ROUTE_NAME} · ${Shuttle.ID}", 24f, 104f, 12f, Color(0xFFB8D9E7), FontWeight.SemiBold)
    if (showChips) {
        // real connection status: GPS accuracy / age and database connection
        FigmaBox(196f, 98f, 82f, 26f, DC.Chip, 13f)
        FigmaText(gpsChip, 196f, 103f, 12f, Color.White, FontWeight.SemiBold, w = 82f, align = TextAlign.Center, maxLines = 1)
        FigmaBox(284f, 98f, 82f, 26f, if (netOk) DC.Chip else DC.Danger, 13f)
        FigmaText(netChip, 284f, 103f, 12f, Color.White, FontWeight.SemiBold, w = 82f, align = TextAlign.Center, maxLines = 1)
    }
    // profile menu button (sign out, account, today's trips); 48-unit touch target
    FigmaBox(
        322f, 10f, 48f, 48f, DC.Chip, shape = androidx.compose.foundation.shape.CircleShape,
        modifier = Modifier.pressScale(onClick = onProfile), label = "Profile menu",
    ) {
        Icon(Icons.Filled.Person, contentDescription = "Profile menu", tint = Color.White, modifier = Modifier.size(fdp(22f)))
    }
}

/** White control sheet with drag handle (452..844). */
@Composable
internal fun DriverSheet() {
    val r = fdp(24f)
    FigmaBox(0f, 452f, 390f, 392f, Color.White, shape = RoundedCornerShape(topStart = r, topEnd = r), modifier = Modifier.consumeTaps())
    FigmaBox(173f, 462f, 44f, 4f, DC.Handle, 2f)
}

/**
 * The three stat tiles: waiting at each tower (with "coming" count) and seats left. The OTHER tower's tile
 * pulses yellow when someone waits there, so the driver can't miss it.
 */
@Composable
internal fun StatTiles(qInterweave: TowerQueue, qGlitch: TowerQueue, seatsLeft: Int, full: Boolean, here: Tower? = null) {
    val pulse by androidx.compose.animation.core.rememberInfiniteTransition(label = "otherPulse").animateFloat(
        0.6f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(tween(700), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "p",
    )
    StatTile(24f, Tower.INTERWEAVE, qInterweave, navy = true, alert = here != null && here != Tower.INTERWEAVE && qInterweave.total > 0, pulse = pulse)
    StatTile(142f, Tower.GLITCH, qGlitch, navy = false, alert = here != null && here != Tower.GLITCH && qGlitch.total > 0, pulse = pulse)

    val bg by animateColorAsState(if (full) DC.DangerBg else DC.AmberBg, tween(300), label = "seatBg")
    val fg by animateColorAsState(if (full) DC.Danger else DC.AmberText, tween(300), label = "seatFg")
    FigmaBox(260f, 578f, 106f, 82f, bg, 16f)
    SwapText(seatsLeft.toString(), 272f, 582f, 30f, fg, FontWeight.Bold)
    FigmaText("Seats left", 272f, 618f, 13f, fg, FontWeight.Bold)
    FigmaText("of ${Shuttle.CAPACITY}", 272f, 637f, 12f, fg, FontWeight.Medium)
}

@Composable
private fun StatTile(x: Float, t: Tower, q: TowerQueue, navy: Boolean, alert: Boolean, pulse: Float) {
    val bg = when { alert -> Brand.Yellow; navy -> Brand.Navy; else -> Color.White }
    val fg = if (navy && !alert) Color.White else Brand.Navy
    FigmaBox(x, 578f, 106f, 82f, bg, 16f, borderColor = if (!navy && !alert) DC.Border else null, alpha = if (alert) pulse else 1f)
    SwapText(q.waiting.toString(), x + 12f, 582f, 30f, fg, FontWeight.Bold)
    FigmaText(t.short, x + 12f, 618f, 13f, fg, FontWeight.Bold, w = 90f, maxLines = 1)
    FigmaText(if (q.coming > 0) "waiting +${q.coming} coming" else "waiting", x + 12f, 637f, 12f,
        if (navy && !alert) Color(0xFFB8D9E7) else DC.Muted, FontWeight.Medium, w = 92f, maxLines = 1)
}

/** Small "Trips today" stat tile (map area, bottom right). Tap = today's trips list. */
@Composable
internal fun TripsTile(count: Int, onClick: () -> Unit) {
    FigmaBox(270f, 360f, 96f, 76f, Color.White, 16f, shadow = 6f, modifier = Modifier.pressScale(scaleTo = 0.95f, onClick = onClick),
        label = "Trips today: $count. Open today's trips") {}
    FigmaText("TRIPS TODAY", 282f, 370f, 12f, DC.Muted, FontWeight.SemiBold, w = 80f, maxLines = 1)
    SwapText(count.toString(), 282f, 388f, 30f, Brand.Navy, FontWeight.Bold)
}

/** Dispatch advisor card: verdict, plain-language reason, countdown in the title. Advice only. */
@Composable
internal fun AdvisorCard(advice: DispatchRules.Advice, y: Float = 244f, compact: Boolean = false) {
    val (bg, fg) = when (advice.verdict) {
        DispatchRules.Verdict.LEAVE_NOW -> Color(0xFFE1F5EC) to Color(0xFF126B50)
        DispatchRules.Verdict.LEAVE_FULL -> DC.DangerBg to DC.Danger
        DispatchRules.Verdict.WAIT -> DC.AmberBg to DC.AmberText
        DispatchRules.Verdict.HOLD_SCHEDULE -> Color.White to Brand.Navy
    }
    val h = if (compact) 64f else 104f
    FigmaBox(24f, y, 238f, h, bg, 20f, shadow = 6f, borderColor = if (bg == Color.White) DC.Border else null)
    FigmaText("ADVICE · YOU DECIDE", 40f, y + 10f, 12f, fg.copy(alpha = 0.8f), FontWeight.SemiBold, maxLines = 1)
    FigmaText(advice.title, 40f, y + 28f, if (compact) 16f else 20f, fg, FontWeight.Bold, w = 214f, maxLines = 1)
    if (!compact) FigmaText(advice.reason, 40f, y + 58f, 13f, fg, FontWeight.Medium, w = 214f, maxLines = 2, lineHeight = 17f)
}

/** Unmissable, non-modal banner under the header (new student waiting at the other tower, info, errors). */
@Composable
internal fun TopBanner(visible: Boolean, text: String, bg: Color = Brand.Yellow, fg: Color = Brand.Navy) {
    val t = rememberShow(visible, 260)
    if (t <= 0.01f) return
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = t; translationY = (1f - t) * -20f * density }) {
        FigmaBox(16f, 136f, 358f, 52f, bg, 18f, shadow = 10f)
        FigmaText(text, 28f, 152f, 15f, fg, FontWeight.Bold, w = 334f, align = TextAlign.Center, maxLines = 1)
    }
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
            androidx.compose.material.icons.Icons.Filled.PowerSettingsNew, contentDescription = if (active) "Go offline" else "Go online",
            tint = if (active) Color.White else Color(0xFFF7FAFB), modifier = Modifier.size(fdp(24f)),
        )
    }

    if (active) {
        FigmaText(statusTitle, 84f, 738f, 16f, Brand.Navy, FontWeight.Bold, w = 180f, maxLines = 1)
        FigmaText(statusSub, 84f, 762f, 12f, DC.Muted, FontWeight.Medium, w = 180f, maxLines = 1)
    } else {
        FigmaBox(84f, 736f, 112f, 26f, Brand.PageBg, 13f)
        FigmaText("Offline", 84f, 741f, 12f, DC.Muted, FontWeight.SemiBold, w = 112f, align = TextAlign.Center)
        FigmaText(statusSub, 84f, 768f, 12f, Brand.Navy, FontWeight.SemiBold, w = 180f, maxLines = 1)
    }

    FigmaText("Edit departure", 266f, 752f, 13f, Brand.Navy, FontWeight.Bold, w = 106f, align = TextAlign.Center)
    FigmaBox(266f, 736f, 106f, 52f, Color.Transparent, 12f, modifier = Modifier.pressScale(scaleTo = 0.94f, onClick = onEdit), label = "Edit departure")
    FigmaText("Today's schedule ›", 24f, 808f, 13f, Brand.Navy, FontWeight.SemiBold)
    FigmaBox(16f, 794f, 180f, 48f, Color.Transparent, 12f, modifier = Modifier.pressScale(scaleTo = 0.95f, onClick = onSchedule), label = "Today's schedule")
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

/** One row of the profile menu. */
internal data class MenuItem(val text: String, val onClick: () -> Unit)

/** Profile menu: driver info, last sync, actions (today's trips, account, toggles, ...), sign out. */
@Composable
internal fun ProfileMenu(
    visible: Boolean,
    email: String,
    lastSync: String,
    items: List<MenuItem>,
    onDismiss: () -> Unit,
    onSignOut: () -> Unit,
) {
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
            val h = 92f + items.size * 50f + 60f
            FigmaBox(118f, 62f, 256f, h, Color.White, 16f, shadow = 12f, modifier = Modifier.consumeTaps())
            FigmaText("Driver ${Shuttle.ID}", 134f, 76f, 14f, Brand.Navy, FontWeight.Bold)
            FigmaText(email, 134f, 96f, 12f, DC.Muted, FontWeight.Medium, w = 228f, maxLines = 1)
            FigmaText(lastSync, 134f, 114f, 12f, DC.Muted, FontWeight.Medium, w = 228f, maxLines = 1)
            FigmaBox(134f, 138f, 224f, 1f, DC.Border)
            items.forEachIndexed { i, item ->
                val y = 146f + i * 50f
                FigmaBox(126f, y, 240f, 46f, Color.Transparent, 10f,
                    modifier = Modifier.pressScale(scaleTo = 0.97f, onClick = item.onClick), label = item.text) {}
                FigmaText(item.text, 138f, y + 13f, 14f, Brand.Navy, FontWeight.SemiBold, w = 220f, maxLines = 1)
            }
            PressButton("Sign out", 134f, 146f + items.size * 50f + 6f, 224f, 46f, onSignOut, DC.DangerBg, DC.Danger,
                radius = 12f, size = 14f, weight = FontWeight.Bold)
        }
    }
}
