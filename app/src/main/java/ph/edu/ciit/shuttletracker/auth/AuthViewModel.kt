package ph.edu.ciit.shuttletracker.auth

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ph.edu.ciit.shuttletracker.ShuttleApp
import ph.edu.ciit.shuttletracker.data.AuthException
import ph.edu.ciit.shuttletracker.data.Enrollment
import ph.edu.ciit.shuttletracker.domain.AuthError
import ph.edu.ciit.shuttletracker.domain.CodeInput
import ph.edu.ciit.shuttletracker.domain.LoginStep

data class AuthUi(
    /** null = still restoring the saved session. */
    val step: LoginStep? = null,
    val notConfigured: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
    val info: String? = null,
    val codeFailures: Int = 0,
    val enrollment: Enrollment? = null,
    /** Re-enrolling from the account screen while signed in. */
    val reenrolling: Boolean = false,
) {
    val showClockHint: Boolean get() = codeFailures >= CodeInput.CLOCK_HINT_AFTER_FAILURES
}

/**
 * Drives the login state machine (see [ph.edu.ciit.shuttletracker.domain.LoginFlow]). The password is kept in
 * memory only for this login attempt (to sign in again after enrollment) and cleared afterwards.
 */
class AuthViewModel(app: Application) : AndroidViewModel(app) {
    private val graph = (app as ShuttleApp).graph
    private val auth = graph.auth
    private val _ui = MutableStateFlow(AuthUi(notConfigured = !graph.configured))
    val ui: StateFlow<AuthUi> = _ui.asStateFlow()

    private var email = ""
    private var password: String? = null

    init {
        if (auth != null) viewModelScope.launch { setStep(auth.restore()) }
    }

    private fun setStep(s: LoginStep) {
        if (s is LoginStep.SignedIn) { password = null; graph.onSignedIn(s.account) }
        _ui.update { it.copy(step = s, busy = false, enrollment = if (s is LoginStep.NeedsEnrollment) it.enrollment else null) }
        if (s is LoginStep.NeedsEnrollment && _ui.value.enrollment == null) startEnrollment()
    }

    private fun run(block: suspend () -> Unit) {
        if (_ui.value.busy) return
        _ui.update { it.copy(busy = true, error = null, info = null) }
        viewModelScope.launch {
            try { block() } catch (e: AuthException) {
                _ui.update { it.copy(busy = false, error = e.error.message) }
            } finally { _ui.update { it.copy(busy = false) } }
        }
    }

    fun clearMessages() = _ui.update { it.copy(error = null, info = null) }

    fun signIn(e: String, pw: String) = run {
        val a = auth ?: return@run
        email = e.trim().lowercase(); password = pw
        setStep(a.signIn(e, pw))
    }

    fun signUp(e: String, pw: String) = run {
        val a = auth ?: return@run
        email = e.trim().lowercase(); password = pw
        setStep(a.signUp(e, pw))
        _ui.update { it.copy(info = "We sent a verification link to ${email}.") }
    }

    fun forgotPassword(e: String) = run {
        auth?.sendPasswordReset(e)
        _ui.update { it.copy(info = "Password reset link sent to ${e.trim()}.") }
    }

    fun resendVerification() = run {
        auth?.sendVerification()
        _ui.update { it.copy(info = "Verification email sent again. Check your inbox and spam folder.") }
    }

    fun checkVerified() = run { auth?.let { setStep(it.refreshVerification()) } }

    /** Asks Firebase for a new TOTP secret (independent of the busy flag so it can follow another step). */
    fun startEnrollment() {
        val a = auth ?: return
        _ui.update { it.copy(enrollment = null, error = null) }
        viewModelScope.launch {
            try {
                val en = a.startEnrollment()
                _ui.update { it.copy(enrollment = en) }
            } catch (e: AuthException) {
                _ui.update { it.copy(error = e.error.message) }
            }
        }
    }

    /** From the account screen: add a new authenticator (the old one is removed after the new one works). */
    fun reEnroll() {
        _ui.update { it.copy(reenrolling = true, enrollment = null, error = null) }
        startEnrollment()
    }

    fun cancelReEnroll() = _ui.update { it.copy(reenrolling = false, enrollment = null, error = null) }

    fun confirmEnrollment(code: String) = run {
        val a = auth ?: return@run
        val en = _ui.value.enrollment ?: throw AuthException(AuthError.SESSION_EXPIRED)
        try {
            a.confirmEnrollment(en, code, replaceOthers = _ui.value.reenrolling)
        } catch (e: AuthException) {
            if (e.error == AuthError.WRONG_CODE) _ui.update { it.copy(codeFailures = it.codeFailures + 1) }
            throw e
        }
        _ui.update { it.copy(enrollment = null, codeFailures = 0) }
        if (_ui.value.reenrolling) {
            _ui.update { it.copy(reenrolling = false, info = "New authenticator is set up.") }
            return@run
        }
        // A fresh sign-in gives a token that carries the second factor (required by the database rules).
        val pw = password
        a.signOut()
        if (pw != null) setStep(a.signIn(email, pw))
        else { setStep(LoginStep.SignedOut); _ui.update { it.copy(info = "Authenticator added. Log in and enter your 6-digit code.") } }
    }

    fun submitCode(code: String) = run {
        val a = auth ?: return@run
        if (!a.hasPendingCodeChallenge()) {
            // process death on the code screen: restart the login cleanly
            a.signOut(); setStep(LoginStep.SignedOut); throw AuthException(AuthError.SESSION_EXPIRED)
        }
        try {
            setStep(a.submitCode(code))
            _ui.update { it.copy(codeFailures = 0) }
        } catch (e: AuthException) {
            if (e.error == AuthError.WRONG_CODE || e.error == AuthError.EXPIRED_CODE) _ui.update { it.copy(codeFailures = it.codeFailures + 1) }
            throw e
        }
    }

    /** Back from verification / enrollment / code: signs out the half-finished session. */
    fun backToLogin() {
        password = null
        auth?.signOut()
        _ui.value = AuthUi(step = LoginStep.SignedOut)
    }

    fun signOut() {
        viewModelScope.launch {
            graph.signOut()
            password = null
            _ui.value = AuthUi(step = LoginStep.SignedOut)
        }
    }
}
