package ph.edu.ciit.shuttletracker.screens.login

import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.composed
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.data.Account
import ph.edu.ciit.shuttletracker.data.AuthRepository
import ph.edu.ciit.shuttletracker.data.LoginResult
import ph.edu.ciit.shuttletracker.ui.components.*
import ph.edu.ciit.shuttletracker.ui.figma.*
import ph.edu.ciit.shuttletracker.ui.theme.AppFont
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/** Login. AuthRepository decides if the account is a driver or student; [onLoggedIn] gets the account with its role. */
@Composable
fun LoginScreen(onLoggedIn: (Account) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPw by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val intro = remember { Animatable(0f) }
    LaunchedEffect(Unit) { intro.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(error) {
        if (error != null) { for (v in listOf(-10f, 10f, -6f, 6f, 0f)) shake.animateTo(v, tween(50)) }
    }
    LaunchedEffect(busy) {
        if (busy) {
            kotlinx.coroutines.delay(700)
            when (val r = AuthRepository.login(ctx, email, password)) {
                is LoginResult.Success -> onLoggedIn(r.account)
                is LoginResult.Error -> { error = r.message; busy = false }
            }
        }
    }

    val a = intro.value
    FigmaScreen(background = Brand.PageBg, scrollable = true) {
        FigmaBox(0f, 0f, 390f, 330f, Brand.Navy)
        GlitchTexture(0f, 0f, 390f, 40f)
        PinLogo(x = 150f, y = 70f, w = 90f, offsetY = (1f - a) * 24f, alpha = a)
        FigmaText("CIIT Shuttle Tracker", 0f, 232f, 24f, Brand.White, FontWeight.Bold, w = 390f, align = TextAlign.Center)
        FigmaText("Sign in with your school account", 0f, 268f, 14f, Brand.MutedOnNavy, FontWeight.Medium, w = 390f, align = TextAlign.Center)

        // card + fields (each its own layer)
        FigmaBox(24f, 300f + (1f - a) * 40f, 342f, 330f, Brand.White, 24f, shadow = 12f)
        FigmaText("Email", 48f, 328f + (1f - a) * 40f, 13f, Brand.Navy, FontWeight.SemiBold)
        FigmaBox(48f + shake.value, 350f, 294f, 52f, Brand.PageBg, 14f, borderColor = if (error != null) Brand.Pink else Brand.SheetHandle) {
            Field(email, { email = it; error = null }, "student@ciit.edu.ph", false, KeyboardType.Email)
        }
        FigmaText("Password", 48f, 418f, 13f, Brand.Navy, FontWeight.SemiBold)
        FigmaBox(48f + shake.value, 440f, 294f, 52f, Brand.PageBg, 14f, borderColor = if (error != null) Brand.Pink else Brand.SheetHandle) {
            Field(password, { password = it; error = null }, "Password", !showPw, KeyboardType.Password)
        }
        FigmaText(if (showPw) "Hide" else "Show", 290f, 418f, 13f, Brand.Blue, FontWeight.SemiBold,
            modifier = Modifier.clickableNoRipple { showPw = !showPw })
        if (error != null) FigmaText(error!!, 48f, 502f, 12f, Brand.Pink, FontWeight.Medium, w = 294f)
        FigmaButton(if (busy) "Signing in…" else "Log in", 48f, 540f, 294f, 56f,
            onClick = { if (!busy) busy = true }, enabled = !busy, radius = 18f)

        FigmaText("Drivers and students use the same login.", 0f, 660f, 12f, Brand.MapLabel, w = 390f, align = TextAlign.Center)
        FigmaText("The app opens the right panel for your account.", 0f, 680f, 12f, Brand.MapLabel, w = 390f, align = TextAlign.Center)
        InterweaveBand(0f, 790f, 390f, 54f, alpha = 0.9f)
    }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, hint: String, hide: Boolean, type: KeyboardType) {
    Box(Modifier.figma(16f, 0f, 262f, 52f)) {
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = TextStyle(color = Brand.Navy, fontSize = fsp(15f), fontFamily = AppFont),
            cursorBrush = SolidColor(Brand.Cyan),
            keyboardOptions = KeyboardOptions(keyboardType = type),
            visualTransformation = if (hide) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier.figma(0f, 16f, 262f, 22f),
        )
        if (value.isEmpty()) FigmaText(hint, 0f, 16f, 15f, Brand.MapLabel)
    }
}

private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier = composed {
    clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
}
