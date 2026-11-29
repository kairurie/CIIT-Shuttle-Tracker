package ph.edu.ciit.shuttletracker.domain

/** Students must use Google Authenticator too. Set false to make it optional for students (drivers: always). */
const val REQUIRE_2FA_FOR_STUDENTS = true

/** Only school accounts may sign up as students. */
const val SCHOOL_DOMAIN = "ciit.edu.ph"

/** Login state machine: SignedOut -> NeedsVerification -> NeedsEnrollment -> NeedsCode -> SignedIn. */
sealed interface LoginStep {
    data object SignedOut : LoginStep
    data class NeedsVerification(val email: String) : LoginStep
    /** [mandatory] = no "skip" (always for drivers). */
    data class NeedsEnrollment(val email: String, val mandatory: Boolean) : LoginStep
    data object NeedsCode : LoginStep
    data class SignedIn(val account: Account) : LoginStep
}

/** Facts about the user right after the password step (or on app start with a saved session). */
data class AuthFacts(
    val uid: String,
    val email: String,
    val emailVerified: Boolean,
    /** Firebase threw the multi-factor-required exception: the user is enrolled, ask for the code. */
    val mfaChallenge: Boolean,
    val enrolledFactors: Int,
    /** The ID token says this session completed a second factor. */
    val secondFactorInToken: Boolean,
    /** null = no role node (a student account). */
    val role: Role?,
)

object LoginFlow {
    fun isSchoolEmail(email: String) = email.trim().lowercase().endsWith("@$SCHOOL_DOMAIN")

    fun effectiveRole(f: AuthFacts): Role = f.role ?: Role.STUDENT

    fun needs2fa(role: Role) = role == Role.DRIVER || REQUIRE_2FA_FOR_STUDENTS

    fun decide(f: AuthFacts): LoginStep {
        if (f.mfaChallenge) return LoginStep.NeedsCode
        if (!f.emailVerified) return LoginStep.NeedsVerification(f.email)
        val role = effectiveRole(f)
        if (f.enrolledFactors == 0) {
            if (needs2fa(role)) return LoginStep.NeedsEnrollment(f.email, mandatory = true)
        } else if (!f.secondFactorInToken) {
            // enrolled but this session did not complete the factor (e.g. just enrolled): sign in again with the code
            return LoginStep.NeedsCode
        }
        return LoginStep.SignedIn(Account(f.uid, f.email, role, if (role == Role.DRIVER) "Driver" else "Student"))
    }

    /** Back from any half-finished step signs out the partial session. */
    fun back(@Suppress("UNUSED_PARAMETER") from: LoginStep): LoginStep = LoginStep.SignedOut

    /** Students without the school domain (and without an admin-set role) are not allowed. */
    fun allowed(f: AuthFacts): Boolean = f.role == Role.DRIVER || isSchoolEmail(f.email)
}

/** 6-digit code input helpers (paste support: keep the digits only). */
object CodeInput {
    const val LENGTH = 6
    fun sanitize(raw: String): String = raw.filter { it.isDigit() }.take(LENGTH)
    fun isComplete(code: String) = code.length == LENGTH && code.all { it.isDigit() }
    /** After this many wrong codes, show the "phone clock must be automatic" hint. */
    const val CLOCK_HINT_AFTER_FAILURES = 2
    /** "ABCD EFGH IJKL ..." grouping for the manual setup key. */
    fun groupKey(key: String, size: Int = 4): String = key.replace(" ", "").chunked(size).joinToString(" ")
}

enum class AuthError(val message: String) {
    EMPTY("Enter your school email and password."),
    WRONG_PASSWORD("Wrong email or password."),
    WRONG_CODE("That code is not right. Check the 6 digits and try again."),
    EXPIRED_CODE("That code expired. Enter the new code from your authenticator."),
    TOO_MANY("Too many attempts. Wait a few minutes and try again."),
    NETWORK("No internet connection. Check your connection and try again."),
    RECENT_LOGIN("For security, sign out and sign in again, then retry."),
    EMAIL_IN_USE("An account with that email already exists. Log in instead."),
    WEAK_PASSWORD("Use at least 8 characters for your password."),
    NOT_SCHOOL("Use your @$SCHOOL_DOMAIN school email."),
    NOT_ALLOWED("This account can't use the shuttle app. Ask the admin."),
    NOT_VERIFIED("Your email isn't verified yet. Open the link we sent, then tap \"I've verified\"."),
    SESSION_EXPIRED("Your sign-in took too long. Please log in again."),
    UNKNOWN("Something went wrong. Please try again."),
}
