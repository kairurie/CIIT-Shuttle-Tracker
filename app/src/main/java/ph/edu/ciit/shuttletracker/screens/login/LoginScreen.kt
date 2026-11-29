package ph.edu.ciit.shuttletracker.screens.login

import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import ph.edu.ciit.shuttletracker.auth.AuthUi
import ph.edu.ciit.shuttletracker.domain.SCHOOL_DOMAIN
import ph.edu.ciit.shuttletracker.ui.components.*
import ph.edu.ciit.shuttletracker.ui.figma.*
import ph.edu.ciit.shuttletracker.ui.theme.AppFont
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/**
 * Login / student sign-up / forgot password. Same navy look as before; drivers and students use the same
 * login and the app opens the right panel after the second factor.
 */
@Composable
fun LoginScreen(
    ui: AuthUi,
    onLogin: (String, String) -> Unit,
    onSignUp: (String, String) -> Unit,
    onForgot: (String) -> Unit,
    onClear: () -> Unit,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") } // never saved to the bundle
    var showPw by remember { mutableStateOf(false) }
    var signUp by rememberSaveable { mutableStateOf(false) }
    val error = ui.error
    val busy = ui.busy

    val intro = remember { Animatable(0f) }
    LaunchedEffect(Unit) { intro.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(error) {
        if (error != null) { for (v in listOf(-10f, 10f, -6f, 6f, 0f)) shake.animateTo(v, tween(50)) }
    }

    val a = intro.value
    val submit = { if (!busy) { if (signUp) onSignUp(email, password) else onLogin(email, password) } }
    FigmaScreen(background = Brand.PageBg, topInsetColor = Brand.Navy) {
        FigmaBox(0f, 0f, 390f, 330f, Brand.Navy)
        GlitchTexture(0f, 0f, 390f, 40f)
        PinLogo(x = 150f, y = 70f, w = 90f, offsetY = (1f - a) * 24f, alpha = a)
        FigmaText("CIIT Shuttle Tracker", 0f, 232f, 24f, Brand.White, FontWeight.Bold, w = 390f, align = TextAlign.Center)
        FigmaText(if (signUp) "Create your student account" else "Sign in with your school account", 0f, 268f, 14f,
            Brand.MutedOnNavy, FontWeight.Medium, w = 390f, align = TextAlign.Center)

        FigmaBox(24f, 300f + (1f - a) * 40f, 342f, 380f, Brand.White, 24f, shadow = 12f)
        FigmaText("School email", 48f, 324f, 13f, Brand.Navy, FontWeight.SemiBold)
        FigmaBox(48f + shake.value, 346f, 294f, 52f, Brand.PageBg, 14f, borderColor = if (error != null) Brand.Pink else Brand.SheetHandle) {
            Field(email, { email = it; onClear() }, "name@$SCHOOL_DOMAIN", false, KeyboardType.Email, ImeAction.Next, "Email")
        }
        FigmaText("Password", 48f, 412f, 13f, Brand.Navy, FontWeight.SemiBold)
        FigmaBox(48f + shake.value, 434f, 294f, 52f, Brand.PageBg, 14f, borderColor = if (error != null) Brand.Pink else Brand.SheetHandle) {
            Field(password, { password = it; onClear() }, if (signUp) "At least 8 characters" else "Password", !showPw,
                KeyboardType.Password, ImeAction.Done, "Password", onDone = submit)
        }
        FigmaBox(270f, 404f, 72f, 30f, onClick = { showPw = !showPw }, label = if (showPw) "Hide password" else "Show password") {}
        FigmaText(if (showPw) "Hide" else "Show", 300f, 412f, 13f, Brand.Blue, FontWeight.SemiBold)

        val msg = error ?: ui.info
        if (msg != null) FigmaText(msg, 48f, 494f, 12f, if (error != null) Brand.Pink else Brand.Blue, FontWeight.Medium, w = 294f, lineHeight = 15f)
        FigmaButton(
            when { busy && signUp -> "Creating account…"; busy -> "Signing in…"; signUp -> "Create account"; else -> "Log in" },
            48f, 534f, 294f, 56f, onClick = submit, enabled = !busy, radius = 18f,
        )
        if (!signUp) {
            FigmaBox(48f, 600f, 140f, 44f, onClick = { onForgot(email) }, label = "Forgot password") {}
            FigmaText("Forgot password?", 48f, 612f, 13f, Brand.Blue, FontWeight.SemiBold)
        }
        FigmaBox(196f, 600f, 146f, 44f, onClick = { signUp = !signUp; onClear() }, label = if (signUp) "Back to log in" else "Create student account") {}
        FigmaText(if (signUp) "‹ Back to log in" else "New student? Sign up", 196f, 612f, 13f, Brand.Navy, FontWeight.Bold, w = 146f, align = TextAlign.End)

        FigmaText("Drivers and students use the same login.", 0f, 700f, 12f, Brand.MapLabel, w = 390f, align = TextAlign.Center)
        FigmaText("Two-step verification with Google Authenticator is required.", 24f, 720f, 12f, Brand.MapLabel, w = 342f, align = TextAlign.Center)
        FigmaText("Driver accounts are created by the admin.", 0f, 740f, 12f, Brand.MapLabel, w = 390f, align = TextAlign.Center)
        InterweaveBand(0f, 790f, 390f, 54f, alpha = 0.9f)
    }
}

@Composable
private fun Field(
    value: String, onChange: (String) -> Unit, hint: String, hide: Boolean, type: KeyboardType, ime: ImeAction,
    label: String, onDone: () -> Unit = {},
) {
    Box(Modifier.figma(16f, 0f, 262f, 52f)) {
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = TextStyle(color = Brand.Navy, fontSize = fsp(15f), fontFamily = AppFont),
            cursorBrush = SolidColor(Brand.Cyan),
            keyboardOptions = KeyboardOptions(keyboardType = type, imeAction = ime, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            visualTransformation = if (hide) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier.figma(0f, 14f, 262f, 26f).semantics { contentDescription = label },
        )
        if (value.isEmpty()) FigmaText(hint, 0f, 16f, 15f, Brand.MapLabel)
    }
}

internal fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier = composed {
    clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
}
