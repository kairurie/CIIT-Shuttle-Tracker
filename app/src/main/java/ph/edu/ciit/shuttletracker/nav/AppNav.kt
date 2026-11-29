package ph.edu.ciit.shuttletracker.nav

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ph.edu.ciit.shuttletracker.auth.AuthViewModel
import ph.edu.ciit.shuttletracker.domain.LoginStep
import ph.edu.ciit.shuttletracker.domain.Role
import ph.edu.ciit.shuttletracker.driver.DriverRoot
import ph.edu.ciit.shuttletracker.screens.loading.LoadingScreen
import ph.edu.ciit.shuttletracker.screens.login.CodeScreen
import ph.edu.ciit.shuttletracker.screens.login.EnrollScreen
import ph.edu.ciit.shuttletracker.screens.login.LoginScreen
import ph.edu.ciit.shuttletracker.screens.login.LostAuthenticatorSheet
import ph.edu.ciit.shuttletracker.screens.login.NotConfiguredScreen
import ph.edu.ciit.shuttletracker.screens.login.VerifyEmailScreen
import ph.edu.ciit.shuttletracker.student.StudentRoot

/** Loading -> (App not configured | login steps) -> Student or Driver panel (role from the database). */
@Composable
fun AppNav(vm: AuthViewModel = viewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var loadingDone by rememberSaveable { mutableStateOf(false) }
    var showLost by remember { mutableStateOf(false) }

    val step = ui.step
    val key = when {
        !loadingDone -> "loading"
        ui.notConfigured -> "notConfigured"
        step == null -> "loading"
        step is LoginStep.SignedIn && ui.reenrolling -> "reenroll"
        step is LoginStep.SignedIn -> "in_${step.account.role}"
        else -> step::class.simpleName ?: "x"
    }

    Box(Modifier.fillMaxSize()) {
        Crossfade(key, animationSpec = tween(450), label = "nav") { k ->
            when (k) {
                "loading" -> LoadingScreen(onFinished = { loadingDone = true })
                "notConfigured" -> NotConfiguredScreen()
                "reenroll" -> EnrollScreen(ui, mandatory = false, onConfirm = vm::confirmEnrollment, onRetry = vm::startEnrollment,
                    onBack = vm::cancelReEnroll, onLost = { showLost = true })
                "in_${Role.DRIVER}", "in_${Role.STUDENT}" -> {
                    val acc = (step as? LoginStep.SignedIn)?.account
                    if (acc != null) {
                        if (acc.role == Role.DRIVER) DriverRoot(acc, onSignOut = vm::signOut, onReEnroll = vm::reEnroll)
                        else StudentRoot(acc, onSignOut = vm::signOut, onReEnroll = vm::reEnroll)
                    }
                }
                else -> when (val s = step) {
                    is LoginStep.NeedsVerification -> VerifyEmailScreen(s.email, ui, vm::resendVerification, vm::checkVerified, vm::backToLogin)
                    is LoginStep.NeedsEnrollment -> EnrollScreen(ui, s.mandatory, vm::confirmEnrollment, vm::startEnrollment, vm::backToLogin) { showLost = true }
                    LoginStep.NeedsCode -> CodeScreen(ui, vm::submitCode, vm::backToLogin) { showLost = true }
                    else -> LoginScreen(ui, vm::signIn, vm::signUp, vm::forgotPassword, vm::clearMessages)
                }
            }
        }
        LostAuthenticatorSheet(showLost) { showLost = false }
    }
}
