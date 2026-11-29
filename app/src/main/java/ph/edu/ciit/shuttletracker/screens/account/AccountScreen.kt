package ph.edu.ciit.shuttletracker.screens.account

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.launch
import ph.edu.ciit.shuttletracker.ShuttleApp
import ph.edu.ciit.shuttletracker.data.AuthException
import ph.edu.ciit.shuttletracker.domain.Account
import ph.edu.ciit.shuttletracker.domain.Role
import ph.edu.ciit.shuttletracker.screens.login.LostAuthenticatorSheet
import ph.edu.ciit.shuttletracker.ui.components.DimmedGlitchHeader
import ph.edu.ciit.shuttletracker.ui.figma.FigmaBox
import ph.edu.ciit.shuttletracker.ui.figma.FigmaButton
import ph.edu.ciit.shuttletracker.ui.figma.FigmaCircle
import ph.edu.ciit.shuttletracker.ui.figma.FigmaScreen
import ph.edu.ciit.shuttletracker.ui.figma.FigmaText
import ph.edu.ciit.shuttletracker.ui.theme.Brand

/**
 * Account: email, role, "Two-step verification: On (Google Authenticator)", change password, set up a new
 * authenticator (old one removed only after the new one works, so a driver is never left without 2FA),
 * lost-authenticator help, sign out.
 */
@Composable
fun AccountScreen(account: Account, onBack: () -> Unit, onReEnroll: () -> Unit, onSignOut: () -> Unit, extra: (@Composable () -> Unit)? = null) {
    val ctx = LocalContext.current
    val graph = (ctx.applicationContext as ShuttleApp).graph
    val scope = rememberCoroutineScope()
    var msg by remember { mutableStateOf<String?>(null) }
    var lost by remember { mutableStateOf(false) }
    val factors = graph.auth?.enrolledFactorCount() ?: 0
    val muted = Color(0xFF617985)

    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
        FigmaScreen(background = Brand.PageBg, topInsetColor = Brand.Navy) {
            DimmedGlitchHeader()
            FigmaCircle(16f, 32f, 48f, Brand.White, shadow = 6f, onClick = onBack) {}
            FigmaText("‹", 16f, 35f, 30f, Brand.Navy, w = 48f, h = 36f, align = TextAlign.Center)
            FigmaText("Account", 24f, 100f, 28f, Brand.White, FontWeight.Bold)
            FigmaText(if (account.role == Role.DRIVER) "Driver" else "Student", 24f, 140f, 14f, Brand.MutedOnNavy, FontWeight.Medium)

            FigmaBox(24f, 196f, 342f, 200f, Brand.White, 24f, shadow = 4f)
            FigmaText("EMAIL", 44f, 214f, 12f, muted, FontWeight.SemiBold)
            FigmaText(account.email, 44f, 232f, 15f, Brand.Navy, FontWeight.Bold, w = 302f, maxLines = 1)
            FigmaText("ROLE", 44f, 266f, 12f, muted, FontWeight.SemiBold)
            FigmaText(if (account.role == Role.DRIVER) "Driver (set by admin)" else "Student", 44f, 284f, 15f, Brand.Navy, FontWeight.Bold)
            FigmaText("TWO-STEP VERIFICATION", 44f, 318f, 12f, muted, FontWeight.SemiBold)
            FigmaText(if (factors > 0) "On (Google Authenticator)" else "Off", 44f, 336f, 15f,
                if (factors > 0) Color(0xFF126B50) else Brand.Pink, FontWeight.Bold)

            FigmaButton("Change password", 24f, 416f, 342f, 52f, onClick = {
                scope.launch {
                    msg = try { graph.auth?.sendPasswordReset(account.email); "Password reset link sent to ${account.email}." }
                    catch (e: AuthException) { e.error.message }
                }
            }, radius = 18f, background = Brand.White, contentColor = Brand.Navy, borderColor = Brand.SheetHandle)
            FigmaButton("Set up a new authenticator", 24f, 480f, 342f, 52f, onClick = onReEnroll, radius = 18f,
                background = Brand.White, contentColor = Brand.Navy, borderColor = Brand.SheetHandle)
            FigmaText("Your current authenticator keeps working until the new one is confirmed.", 24f, 540f, 12f, muted, w = 342f, align = TextAlign.Center)
            FigmaBox(95f, 562f, 200f, 44f, onClick = { lost = true }, label = "Lost your authenticator") {}
            FigmaText("Lost your authenticator?", 95f, 574f, 14f, Brand.Blue, FontWeight.Bold, w = 200f, align = TextAlign.Center)
            msg?.let { FigmaText(it, 24f, 614f, 13f, Brand.Blue, FontWeight.Medium, w = 342f, align = TextAlign.Center) }
            extra?.invoke()
            FigmaButton("Sign out", 24f, 744f, 342f, 52f, onClick = onSignOut, radius = 18f, background = Color(0xFFFFE4EA), contentColor = Color(0xFFE0245E))
        }
        LostAuthenticatorSheet(lost) { lost = false }
    }
}
