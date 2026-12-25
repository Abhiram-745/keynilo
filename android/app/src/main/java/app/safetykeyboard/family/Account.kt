package app.safetykeyboard.family

import kotlinx.coroutines.flow.StateFlow

/** Somebody who has signed in. [name] is their first name, if they came with Google and Google told. */
data class User(val id: String, val email: String?, val name: String? = null)

/**
 * Signing in, which only families need. Nothing in here runs until somebody opens the family pages: the keyboard, the checks
 * and everything else work without an account. Every call throws a [FamilyException] when it fails.
 */
interface Account {
    /** Null while nobody is signed in, and until the first call that needs to know. */
    val user: StateFlow<User?>

    /** Somebody has signed in on this phone, and has not signed out. */
    val known: Boolean

    /** Sends a code to [email]. Whoever has no account yet gets one, once the code is right. */
    suspend fun sendCode(email: String)
    suspend fun enterCode(code: String)

    /** In the browser. False if the person closed it. */
    suspend fun withGoogle(): Boolean

    /** Proves to the server who is asking. Good for a minute. [fresh] after the last one was refused. */
    suspend fun token(fresh: Boolean = false): String
    suspend fun signOut()

    /** For good. The families have to be left before. */
    suspend fun delete()
}
