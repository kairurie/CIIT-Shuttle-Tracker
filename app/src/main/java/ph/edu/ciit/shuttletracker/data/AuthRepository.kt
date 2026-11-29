package ph.edu.ciit.shuttletracker.data

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthMultiFactorException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.MultiFactorResolver
import com.google.firebase.auth.TotpMultiFactorGenerator
import com.google.firebase.auth.TotpSecret
import kotlinx.coroutines.tasks.await
import ph.edu.ciit.shuttletracker.domain.Account
import ph.edu.ciit.shuttletracker.domain.AuthError
import ph.edu.ciit.shuttletracker.domain.Role
import ph.edu.ciit.shuttletracker.domain.AuthFacts
import ph.edu.ciit.shuttletracker.domain.LoginFlow
import ph.edu.ciit.shuttletracker.domain.LoginStep

class AuthException(val error: AuthError) : Exception(error.message)

/** What the "Set up Google Authenticator" screen shows. Never logged, never uploaded. */
class Enrollment internal constructor(internal val secret: TotpSecret, val qrUri: String, val manualKey: String) {
    fun openInAuthenticator(): Boolean = runCatching { secret.openInOtpApp(qrUri) }.isSuccess
}

/**
 * Firebase Authentication with TOTP multi-factor (Google Authenticator). The TOTP secret is generated and
 * verified by Firebase (Identity Platform); the app never computes codes itself.
 */
class AuthRepository(private val auth: FirebaseAuth, private val repo: ShuttleRepository) {
    companion object {
        const val ISSUER = "CIIT Shuttle Tracker"
        fun accountName(email: String) = "CIIT Shuttle ($email)"
    }

    private var resolver: MultiFactorResolver? = null

    val email: String? get() = auth.currentUser?.email
    val uid: String? get() = auth.currentUser?.uid

    /** App start: keep a saved session only if it is complete (verified + second factor); else sign out. */
    suspend fun restore(): LoginStep {
        val u = auth.currentUser ?: return LoginStep.SignedOut
        return try {
            u.reload().await()
            val step = decide(u, mfaChallenge = false)
            if (step is LoginStep.SignedIn) step else { signOut(); LoginStep.SignedOut }
        } catch (e: Exception) {
            // offline at start: trust the cached token if it already carries the second factor
            val token = runCatching { u.getIdToken(false).await() }.getOrNull()
            if (token?.signInSecondFactor != null && u.isEmailVerified) {
                val role = runCatching { repo.readRole(u.uid) }.getOrNull() ?: Role.STUDENT // cached on disk
                LoginStep.SignedIn(Account(u.uid, u.email ?: "", role, if (role == Role.DRIVER) "Driver" else "Student"))
            } else { signOut(); LoginStep.SignedOut }
        }
    }

    suspend fun signIn(email: String, password: String): LoginStep {
        val e = email.trim().lowercase()
        if (e.isEmpty() || password.isEmpty()) throw AuthException(AuthError.EMPTY)
        return wrap {
            try {
                auth.signInWithEmailAndPassword(e, password).await()
                decide(auth.currentUser ?: throw AuthException(AuthError.UNKNOWN), mfaChallenge = false)
            } catch (mfa: FirebaseAuthMultiFactorException) {
                resolver = mfa.resolver
                LoginStep.NeedsCode
            }
        }
    }

    /** Student self sign-up: school email only, then a verification email. */
    suspend fun signUp(email: String, password: String): LoginStep {
        val e = email.trim().lowercase()
        if (e.isEmpty() || password.isEmpty()) throw AuthException(AuthError.EMPTY)
        if (!LoginFlow.isSchoolEmail(e)) throw AuthException(AuthError.NOT_SCHOOL)
        if (password.length < 8) throw AuthException(AuthError.WEAK_PASSWORD)
        return wrap {
            auth.createUserWithEmailAndPassword(e, password).await()
            auth.currentUser?.sendEmailVerification()?.await()
            LoginStep.NeedsVerification(e)
        }
    }

    suspend fun sendVerification() = wrap { auth.currentUser?.sendEmailVerification()?.await(); Unit }

    /** "I've verified": reload the user and move on if the link was opened. */
    suspend fun refreshVerification(): LoginStep = wrap {
        val u = auth.currentUser ?: throw AuthException(AuthError.SESSION_EXPIRED)
        u.reload().await()
        if (!u.isEmailVerified) throw AuthException(AuthError.NOT_VERIFIED)
        u.getIdToken(true).await() // refresh email_verified in the token for the database rules
        decide(u, mfaChallenge = false)
    }

    suspend fun sendPasswordReset(email: String) = wrap {
        val e = email.trim().lowercase()
        if (e.isEmpty()) throw AuthException(AuthError.EMPTY)
        auth.sendPasswordResetEmail(e).await(); Unit
    }

    /** Generates a new TOTP secret on Firebase's side. */
    suspend fun startEnrollment(): Enrollment = wrap {
        val u = auth.currentUser ?: throw AuthException(AuthError.SESSION_EXPIRED)
        val session = u.multiFactor.session.await()
        val secret = TotpMultiFactorGenerator.generateSecret(session).await()
        val uri = secret.generateQrCodeUrl(accountName(u.email ?: ""), ISSUER)
        Enrollment(secret, uri, secret.sharedSecretKey)
    }

    /**
     * Confirms the 6-digit code and enrolls. If [replaceOthers], older factors are removed only AFTER the new one
     * is enrolled, so an account is never left without a second factor.
     * Returns true when this session must now sign in again with the code (fresh token with the factor).
     */
    suspend fun confirmEnrollment(enrollment: Enrollment, code: String, replaceOthers: Boolean) = wrap {
        val u = auth.currentUser ?: throw AuthException(AuthError.SESSION_EXPIRED)
        val before = u.multiFactor.enrolledFactors.toList()
        val assertion = TotpMultiFactorGenerator.getAssertionForEnrollment(enrollment.secret, code)
        u.multiFactor.enroll(assertion, "Google Authenticator").await()
        if (replaceOthers) before.forEach { runCatching { u.multiFactor.unenroll(it).await() } }
        Unit
    }

    /** Finishes sign-in with the authenticator code. */
    suspend fun submitCode(code: String): LoginStep = wrap {
        val r = resolver ?: throw AuthException(AuthError.SESSION_EXPIRED)
        val hint = r.hints.firstOrNull { it.factorId == TotpMultiFactorGenerator.FACTOR_ID }
            ?: throw AuthException(AuthError.UNKNOWN)
        val assertion = TotpMultiFactorGenerator.getAssertionForSignIn(hint.uid, code)
        r.resolveSignIn(assertion).await()
        resolver = null
        decide(auth.currentUser ?: throw AuthException(AuthError.UNKNOWN), mfaChallenge = false)
    }

    fun hasPendingCodeChallenge() = resolver != null

    fun enrolledFactorCount(): Int = auth.currentUser?.multiFactor?.enrolledFactors?.size ?: 0

    fun signOut() {
        resolver = null
        auth.signOut()
    }

    private suspend fun decide(u: FirebaseUser, mfaChallenge: Boolean): LoginStep {
        val token = u.getIdToken(true).await()
        val role = repo.readRole(u.uid)
        val facts = AuthFacts(
            uid = u.uid, email = u.email ?: "", emailVerified = u.isEmailVerified, mfaChallenge = mfaChallenge,
            enrolledFactors = u.multiFactor.enrolledFactors.size,
            secondFactorInToken = token.signInSecondFactor != null, role = role,
        )
        if (!LoginFlow.allowed(facts)) { signOut(); throw AuthException(AuthError.NOT_ALLOWED) }
        return LoginFlow.decide(facts)
    }

    private suspend fun <T> wrap(block: suspend () -> T): T = try {
        block()
    } catch (e: AuthException) {
        throw e
    } catch (e: FirebaseAuthMultiFactorException) {
        resolver = e.resolver; throw AuthException(AuthError.UNKNOWN)
    } catch (e: Exception) {
        throw AuthException(map(e))
    }

    private fun map(e: Exception): AuthError = when (e) {
        is FirebaseNetworkException -> AuthError.NETWORK
        is FirebaseTooManyRequestsException -> AuthError.TOO_MANY
        is FirebaseAuthRecentLoginRequiredException -> AuthError.RECENT_LOGIN
        is FirebaseAuthUserCollisionException -> AuthError.EMAIL_IN_USE
        is FirebaseAuthWeakPasswordException -> AuthError.WEAK_PASSWORD
        is FirebaseAuthInvalidUserException -> AuthError.WRONG_PASSWORD
        is FirebaseAuthInvalidCredentialsException -> when (e.errorCode) {
            "ERROR_INVALID_VERIFICATION_CODE", "ERROR_INVALID_MFA_PENDING_CREDENTIAL" -> AuthError.WRONG_CODE
            "ERROR_SESSION_EXPIRED", "ERROR_CODE_EXPIRED" -> AuthError.EXPIRED_CODE
            else -> AuthError.WRONG_PASSWORD
        }
        is FirebaseAuthException -> when (e.errorCode) {
            "ERROR_SESSION_EXPIRED", "ERROR_MISSING_MULTI_FACTOR_SESSION" -> AuthError.SESSION_EXPIRED
            "ERROR_TOO_MANY_REQUESTS" -> AuthError.TOO_MANY
            else -> AuthError.UNKNOWN
        }
        else -> if (e.cause is FirebaseNetworkException) AuthError.NETWORK else AuthError.UNKNOWN
    }
}
