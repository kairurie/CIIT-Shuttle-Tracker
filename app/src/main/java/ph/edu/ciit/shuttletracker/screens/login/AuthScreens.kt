package ph.edu.ciit.shuttletracker.screens.login

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import ph.edu.ciit.shuttletracker.auth.AuthUi
import ph.edu.ciit.shuttletracker.domain.CodeInput
import ph.edu.ciit.shuttletracker.ui.components.GlitchTexture
import ph.edu.ciit.shuttletracker.ui.components.InterweaveBand
import ph.edu.ciit.shuttletracker.ui.components.PinLogo
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaButton
import ph.edu.ciit.shuttletracker.ui.figma.FigmaScreen
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.figma.figma
import ph.edu.ciit.shuttletracker.ui.figma.fsp
import ph.edu.ciit.shuttletracker.ui.theme.AppFont
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Shared navy header for the auth steps (same look as the login screen). */
@Composable
private fun AuthHeader(title: String, sub: String) {
    FigmaBox(0f, 0f, 390f, 220f, Brand.Navy)
    GlitchTexture(0f, 0f, 390f, 40f)
    PinLogo(x = 170f, y = 52f, w = 50f)
    FigmaText(title, 24f, 136f, 22f, Brand.White, FontWeight.Bold, w = 342f, align = TextAlign.Center)
    FigmaText(sub, 24f, 172f, 13f, Brand.MutedOnNavy, FontWeight.Medium, w = 342f, align = TextAlign.Center, lineHeight = 17f)
}

@Composable
private fun Message(ui: AuthUi, y: Float) {
    val msg = ui.error ?: ui.info ?: return
    FigmaText(msg, 40f, y, 13f, if (ui.error != null) Brand.Pink else Brand.Blue, FontWeight.Medium, w = 310f, lineHeight = 17f, align = TextAlign.Center)
}

@Composable
private fun BackLink(y: Float, text: String = "‹  Back to log in", onBack: () -> Unit) {
    FigmaBox(95f, y, 200f, 44f, onClick = onBack, label = text) {}
    FigmaText(text, 95f, y + 12f, 14f, Brand.Navy, FontWeight.Bold, w = 200f, align = TextAlign.Center)
}

// --------------------------------------------------------------------------------- not configured

/** Shown instead of fake data when the app was built without app/google-services.json. */
@Composable
fun NotConfiguredScreen() {
    FigmaScreen(background = Brand.PageBg, topInsetColor = Brand.Navy) {
        AuthHeader("App not configured", "This build has no Firebase project")
        FigmaBox(24f, 250f, 342f, 330f, Brand.White, 24f, shadow = 8f)
        FigmaText("What's missing", 44f, 272f, 16f, Brand.Navy, FontWeight.Bold)
        FigmaText(
            "• app/google-services.json (Firebase Android app)\n" +
                "• Authentication: Email/Password + Identity Platform with TOTP enabled\n" +
                "• Realtime Database with firebase/database.rules.json published\n\n" +
                "Follow SETUP_FIREBASE_AND_MAPS.md, then rebuild the app. There is no demo mode: the app only shows real data.",
            44f, 304f, 13f, Brand.Navy, w = 302f, lineHeight = 19f,
        )
        InterweaveBand(0f, 790f, 390f, 54f, alpha = 0.9f)
    }
}

// ------------------------------------------------------------------------------------ verify email

@Composable
fun VerifyEmailScreen(email: String, ui: AuthUi, onResend: () -> Unit, onVerified: () -> Unit, onBack: () -> Unit) {
    FigmaScreen(background = Brand.PageBg, topInsetColor = Brand.Navy) {
        AuthHeader("Verify your school email", "We sent a link to\n$email")
        FigmaBox(24f, 250f, 342f, 300f, Brand.White, 24f, shadow = 8f)
        FigmaText("1.  Open your school inbox (check spam).", 48f, 276f, 14f, Brand.Navy, FontWeight.Medium, w = 294f)
        FigmaText("2.  Tap the verification link.", 48f, 304f, 14f, Brand.Navy, FontWeight.Medium, w = 294f)
        FigmaText("3.  Come back and tap \"I've verified\".", 48f, 332f, 14f, Brand.Navy, FontWeight.Medium, w = 294f)
        FigmaButton(if (ui.busy) "Checking…" else "I've verified", 48f, 380f, 294f, 56f, onClick = onVerified, enabled = !ui.busy, radius = 18f)
        FigmaButton("Resend email", 48f, 450f, 294f, 52f, onClick = onResend, enabled = !ui.busy, radius = 18f,
            background = Brand.PageBg, contentColor = Brand.Navy)
        Message(ui, 566f)
        BackLink(640f, onBack = onBack)
        InterweaveBand(0f, 790f, 390f, 54f, alpha = 0.9f)
    }
}

// -------------------------------------------------------------------------- enroll authenticator

/** Blocks screenshots / screen recording while a secret or code is visible. */
@Composable
fun SecureWindow() {
    val ctx = LocalContext.current
    DisposableEffect(Unit) {
        val w = ctx.findActivity()?.window
        w?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { w?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun EnrollScreen(
    ui: AuthUi,
    mandatory: Boolean,
    onConfirm: (String) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onLost: () -> Unit,
) {
    SecureWindow()
    val ctx = LocalContext.current
    var code by remember { mutableStateOf("") }
    var copied by remember { mutableStateOf(false) }
    var noApp by remember { mutableStateOf(false) }
    val en = ui.enrollment
    LaunchedEffect(ui.error) { if (ui.error != null) code = "" }

    FigmaScreen(background = Brand.PageBg, topInsetColor = Brand.Navy, height = 1040f) {
        AuthHeader("Set up Google Authenticator", if (mandatory) "Required for every account. It takes a minute." else "Two-step verification")
        FigmaText("1. Scan this QR code in Google Authenticator", 24f, 240f, 14f, Brand.Navy, FontWeight.Bold, w = 342f)
        FigmaBox(85f, 270f, 220f, 220f, Brand.White, 24f, shadow = 6f)
        if (en != null) QrCode(en.qrUri, 103f, 288f, 184f)
        else FigmaText(if (ui.error != null) "Couldn't create a key" else "Creating your key…", 85f, 370f, 13f, Brand.MapLabel, w = 220f, align = TextAlign.Center)

        FigmaText("Or enter this setup key manually", 24f, 508f, 13f, Brand.Navy, FontWeight.SemiBold, w = 342f)
        FigmaBox(24f, 532f, 342f, 60f, Brand.White, 16f, borderColor = Brand.SheetHandle)
        FigmaText(en?.let { CodeInput.groupKey(it.manualKey) } ?: "…", 40f, 542f, 15f, Brand.Navy, FontWeight.Bold, w = 230f, lineHeight = 20f)
        FigmaButton(if (copied) "Copied" else "Copy", 280f, 544f, 74f, 36f, onClick = {
            en ?: return@FigmaButton
            val cm = ctx.getSystemService(ClipboardManager::class.java)
            cm?.setPrimaryClip(ClipData.newPlainText("Setup key", en.manualKey).apply {
                description.extras = android.os.PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
            })
            copied = true
        }, radius = 12f, textSize = 12f, background = Brand.Cyan, contentColor = Brand.Navy)
        FigmaButton("Open in authenticator app", 24f, 604f, 342f, 52f, onClick = {
            noApp = en?.openInAuthenticator() == false
        }, enabled = en != null, radius = 18f, background = Brand.PageBg, contentColor = Brand.Navy, borderColor = Brand.Navy)
        if (noApp) FigmaText("No authenticator app found. Install Google Authenticator, then scan the QR code.", 24f, 662f, 12f, Brand.Pink, w = 342f, align = TextAlign.Center)

        FigmaText("2. Type the 6-digit code it shows", 24f, 690f, 14f, Brand.Navy, FontWeight.Bold, w = 342f)
        CodeBoxes(code, 720f, enabled = en != null && !ui.busy, onChange = { code = it }, onComplete = onConfirm)
        Message(ui, 800f)
        if (ui.showClockHint) ClockHint(842f)
        FigmaButton(if (ui.busy) "Checking…" else "Confirm", 24f, 880f, 342f, 52f, onClick = { if (CodeInput.isComplete(code)) onConfirm(code) },
            enabled = CodeInput.isComplete(code) && !ui.busy, radius = 18f)
        if (en == null && ui.error != null) {
            FigmaBox(24f, 940f, 160f, 44f, onClick = onRetry, label = "Try again") {}
            FigmaText("Try again", 24f, 952f, 14f, Brand.Blue, FontWeight.Bold, w = 160f, align = TextAlign.Center)
        }
        FigmaBox(206f, 940f, 160f, 44f, onClick = onLost, label = "Help") {}
        FigmaText("Need help?", 206f, 952f, 14f, Brand.Blue, FontWeight.Bold, w = 160f, align = TextAlign.Center)
        BackLink(990f, if (mandatory) "‹  Sign out" else "‹  Cancel", onBack)
    }
}

/** QR drawn with plain rectangles (ZXing core, no bitmap, never saved). */
@Composable
private fun QrCode(content: String, x: Float, y: Float, size: Float) {
    val matrix = remember(content) {
        runCatching { QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 0)) }.getOrNull()
    } ?: return
    Canvas(Modifier.figma(x, y, size, size).semantics { contentDescription = "QR code for Google Authenticator" }) {
        val n = matrix.width
        val cell = this.size.width / n
        for (i in 0 until n) for (j in 0 until n) {
            if (matrix.get(i, j)) drawRect(Brand.Navy, Offset(i * cell, j * cell), Size(cell + 0.5f, cell + 0.5f))
        }
    }
}

@Composable
private fun ClockHint(y: Float) {
    FigmaText("Codes keep failing? Your phone's clock must be set to automatic date & time.", 24f, y, 12f, Brand.Orange,
        FontWeight.SemiBold, w = 342f, align = TextAlign.Center, lineHeight = 15f)
}

// ------------------------------------------------------------------------------------- code entry

@Composable
fun CodeScreen(ui: AuthUi, onSubmit: (String) -> Unit, onBack: () -> Unit, onLost: () -> Unit) {
    SecureWindow()
    var code by remember { mutableStateOf("") }
    LaunchedEffect(ui.error) { if (ui.error != null) code = "" }
    FigmaScreen(background = Brand.PageBg, topInsetColor = Brand.Navy) {
        AuthHeader("Enter your 6-digit code", "Open Google Authenticator and type the code for CIIT Shuttle Tracker")
        FigmaBox(24f, 250f, 342f, 330f, Brand.White, 24f, shadow = 8f)
        CodeBoxes(code, 290f, enabled = !ui.busy, onChange = { code = it }, onComplete = onSubmit)
        Message(ui, 372f)
        if (ui.showClockHint) ClockHint(420f)
        FigmaButton(if (ui.busy) "Checking…" else "Verify", 48f, 488f, 294f, 56f, onClick = { if (CodeInput.isComplete(code)) onSubmit(code) },
            enabled = CodeInput.isComplete(code) && !ui.busy, radius = 18f)
        FigmaBox(95f, 600f, 200f, 44f, onClick = onLost, label = "Lost your authenticator") {}
        FigmaText("Lost your authenticator?", 95f, 612f, 14f, Brand.Blue, FontWeight.Bold, w = 200f, align = TextAlign.Center)
        BackLink(660f, onBack = onBack)
        InterweaveBand(0f, 790f, 390f, 54f, alpha = 0.9f)
    }
}

/**
 * Six rounded boxes (Cyan focus ring) over one invisible numeric text field: numeric keypad, paste support
 * (long-press the boxes), auto-submit on the 6th digit.
 */
@Composable
fun CodeBoxes(code: String, y: Float, enabled: Boolean, onChange: (String) -> Unit, onComplete: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(enabled) { if (enabled) runCatching { focus.requestFocus() } }
    val boxW = 46f; val gap = 10f
    val x0 = (390f - (boxW * 6 + gap * 5)) / 2f
    for (i in 0 until CodeInput.LENGTH) {
        val x = x0 + i * (boxW + gap)
        val focused = enabled && i == code.length.coerceAtMost(CodeInput.LENGTH - 1)
        FigmaBox(x, y, boxW, 58f, Brand.PageBg, 14f, borderColor = if (focused) Brand.Cyan else Brand.SheetHandle, borderWidth = if (focused) 2.5f else 1f)
        FigmaText(code.getOrNull(i)?.toString() ?: "", x, y + 12f, 26f, Brand.Navy, FontWeight.Bold, w = boxW, align = TextAlign.Center)
    }
    BasicTextField(
        value = code,
        onValueChange = { raw ->
            val c = CodeInput.sanitize(raw)
            onChange(c)
            if (CodeInput.isComplete(c) && c != code) onComplete(c)
        },
        enabled = enabled,
        singleLine = true,
        textStyle = TextStyle(color = Color.Transparent, fontSize = fsp(1f), fontFamily = AppFont),
        cursorBrush = SolidColor(Color.Transparent),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.figma(x0, y, boxW * 6 + gap * 5, 58f).focusRequester(focus)
            .semantics { contentDescription = "6-digit code, ${code.length} of 6 entered" },
    )
}

// -------------------------------------------------------------------------- lost authenticator

/** Help sheet: no insecure bypass, only the admin recovery path. */
@Composable
fun LostAuthenticatorSheet(visible: Boolean, onClose: () -> Unit) {
    if (!visible) return
    Box(Modifier.fillMaxSize().background(Color(0xCC16242B)).pointerInput(Unit) { detectTapGestures { onClose() } })
    FigmaScreen(background = Color.Transparent, bottomFill = Color.Transparent) {
        FigmaBox(24f, 220f, 342f, 400f, Brand.White, 24f, shadow = 12f, modifier = Modifier.pointerInput(Unit) { detectTapGestures { } })
        FigmaText("Lost your authenticator?", 48f, 248f, 20f, Brand.Navy, FontWeight.Bold, w = 294f)
        FigmaText(
            "For your security there are no backup codes and no way to skip this step.\n\n" +
                "1. Contact the shuttle app admin (CIIT IT / the student team that runs the app) from your school email.\n" +
                "2. The admin removes the old authenticator from your account.\n" +
                "3. Log in again: you'll be asked to set up Google Authenticator on your new phone.\n\n" +
                "Tip: Google Authenticator can back up codes to your Google account.",
            48f, 286f, 13f, Brand.Navy, w = 294f, lineHeight = 18f,
        )
        FigmaButton("Got it", 48f, 548f, 294f, 52f, onClick = onClose, radius = 18f)
    }
}
