package ph.edu.ciit.shuttletracker.data

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.tasks.await

enum class Role { STUDENT, DRIVER }

data class Account(val email: String, val password: String, val role: Role, val displayName: String)

sealed interface LoginResult {
    data class Success(val account: Account) : LoginResult
    data class Error(val message: String) : LoginResult
}

/**
 * Hard-coded school accounts. The role (student / driver) decides which panel opens after login.
 * Later: swap [login] for Firebase Auth + a "role" field in Firestore.
 */
object AuthRepository {
    private val accounts = listOf(
        Account("student@ciit.edu.ph", "stud3NT!", Role.STUDENT, "Student"),
        Account("driver@ciit.edu.ph", "driv3R!", Role.DRIVER, "Driver"),
    )

    var current: Account? = null
        private set

    /**
     * Local mode (no Firebase): checks the hard-coded accounts above.
     * Cloud mode: signs in with Firebase Auth. The two school accounts above are created in Firebase the first
     * time they log in, and the role (driver / student) is stored at users/{uid}/role in the Realtime Database.
     */
    suspend fun login(ctx: Context, email: String, password: String): LoginResult {
        val e = email.trim().lowercase()
        if (e.isEmpty() || password.isEmpty()) return LoginResult.Error("Enter your school email and password.")
        val seed = accounts.firstOrNull { it.email == e }

        if (!CloudSync.available(ctx)) {
            val acc = seed ?: return LoginResult.Error("No account found for that email.")
            if (acc.password != password) return LoginResult.Error("Wrong password. Please try again.")
            current = acc
            return LoginResult.Success(acc)
        }

        val auth = FirebaseAuth.getInstance()
        try {
            try {
                auth.signInWithEmailAndPassword(e, password).await()
            } catch (ex: Exception) {
                // first run: create the pre-made school accounts in Firebase
                if (seed != null && seed.password == password) auth.createUserWithEmailAndPassword(e, password).await()
                else return LoginResult.Error("Wrong email or password.")
            }
            val uid = auth.currentUser?.uid ?: return LoginResult.Error("Sign-in failed.")
            val roleRef = FirebaseDatabase.getInstance().reference.child("users/$uid/role")
            val stored = roleRef.get().await().getValue(String::class.java)
            val role = when (stored) {
                "driver" -> Role.DRIVER
                "student" -> Role.STUDENT
                else -> (seed?.role ?: Role.STUDENT).also { roleRef.setValue(it.name.lowercase()).await() }
            }
            val acc = Account(e, "", role, if (role == Role.DRIVER) "Driver" else "Student")
            current = acc
            return LoginResult.Success(acc)
        } catch (ex: Exception) {
            return LoginResult.Error(ex.localizedMessage ?: "Could not sign in. Check your internet.")
        }
    }

    fun logout() {
        current = null
        runCatching { FirebaseAuth.getInstance().signOut() }
    }
}
