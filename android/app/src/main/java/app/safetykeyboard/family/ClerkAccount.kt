package app.safetykeyboard.family

import android.content.Context
import android.util.Base64
import androidx.core.content.edit
import com.clerk.api.Clerk
import com.clerk.api.ClerkConfigurationOptions
import com.clerk.api.auth.types.VerificationType
import com.clerk.api.network.model.client.Client
import com.clerk.api.network.model.error.ClerkErrorResponse
import com.clerk.api.network.serialization.ClerkResult
import com.clerk.api.session.GetTokenOptions
import com.clerk.api.signin.SignIn
import com.clerk.api.signin.verifyCode
import com.clerk.api.signup.SignUp
import com.clerk.api.signup.sendCode
import com.clerk.api.signup.update
import com.clerk.api.signup.verifyCode
import com.clerk.api.sso.OAuthProvider
import com.clerk.api.sso.OAuthResult
import com.clerk.api.sso.SSOCancellationException
import com.clerk.api.user.delete
import java.security.SecureRandom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Accounts at Clerk, https://clerk.com. The only file that knows it. It starts with the first call and not with the app, so for
 * somebody who has no family it never runs. What it would like to measure about the app is switched off.
 */
class ClerkAccount(context: Context, private val key: String) : Account {
    private val app = context.applicationContext
    private val prefs by lazy { app.getSharedPreferences("account", Context.MODE_PRIVATE) }
    private val state = MutableStateFlow<User?>(null)
    override val user: StateFlow<User?> = state
    override val known: Boolean get() = prefs.getBoolean("known", false)

    // Which of the two is waiting for a code.
    private var signIn: SignIn? = null
    private var signUp: SignUp? = null

    /** Starts Clerk if need be, and then does the [work]. */
    private suspend inline fun <T> clerk(work: () -> T): T = try {
        wake()
        work()
    } catch (e: CancellationException) {
        throw e
    } catch (e: RuntimeException) {
        // Whatever is wrong with the library, the keyboard and the checks have to go on.
        throw FamilyException(Trouble.OTHER, e)
    }

    private suspend fun wake() {
        withContext(Dispatchers.Main) {
            when {
                Clerk.isInitialized.value -> Unit
                !started -> {
                    Clerk.initialize(app, key, ClerkConfigurationOptions(telemetryEnabled = false))
                    started = true
                }
                Clerk.initializationError.value != null -> Clerk.reinitialize()
            }
        }
        val ready = withTimeoutOrNull(WAIT_MS) {
            combine(Clerk.isInitialized, Clerk.initializationError) { ready, error -> if (ready) true else if (error != null) false else null }.first { it != null }
        }
        if (ready != true) throw FamilyException(Trouble.OFFLINE, Clerk.initializationError.value)
        look()
    }

    /** Takes over what Clerk knows about who is signed in. */
    private fun look() {
        val now = Clerk.user?.let { User(it.id, it.primaryEmailAddress?.emailAddress, it.firstName?.trim()?.ifEmpty { null }) }
        prefs.edit { putBoolean("known", now != null) }
        state.value = now
    }

    override suspend fun sendCode(email: String) = clerk {
        signIn = null
        signUp = null
        when (val answer = Clerk.auth.signInWithOtp { this.email = email }) {
            is ClerkResult.Success -> signIn = answer.value
            is ClerkResult.Failure -> {
                if (answer.error?.errors?.firstOrNull()?.code != "form_identifier_not_found") throw trouble(answer)
                // Nobody has this address yet, so it becomes a new account.
                // Without a password: Clerk refuses one when passwords are off. If they are on, complete() hands one in.
                val fresh = Clerk.auth.signUp { this.email = email }.orThrow()
                signUp = fresh.sendCode { this.email = email }.orThrow()
            }
        }
    }

    override suspend fun enterCode(code: String) = clerk {
        // Clerk remembers which of the two it was, in case Android closed the app while somebody read their email.
        val new = signUp ?: if (signIn == null) Clerk.auth.currentSignUp else null
        val back = signIn ?: Clerk.auth.currentSignIn
        try {
            when {
                new != null -> complete(new.verifyCode(code, VerificationType.EMAIL).orThrow())
                back != null -> back.verifyCode(code).orThrow()
                else -> throw FamilyException(Trouble.OLD_CODE)
            }
        } catch (e: FamilyException) {
            // The answer can get lost although the code was right. Then the next try is refused, because it was used already.
            if (e.trouble == Trouble.CODE || e.trouble == Trouble.TOO_OFTEN || Client.get() is ClerkResult.Failure || Clerk.user == null) throw e
        }
        arrived()
    }

    override suspend fun withGoogle(): Boolean = clerk {
        val answer = Clerk.auth.signInWithOAuth(OAuthProvider.GOOGLE)
        if (answer is ClerkResult.Failure && answer.throwable is SSOCancellationException) return@clerk false
        val outcome = answer.orThrow().outcome
        if (outcome is OAuthResult.Outcome.SignUp) complete(outcome.signUp)
        arrived()
        true
    }

    override suspend fun token(fresh: Boolean): String = clerk {
        if (Clerk.session == null) throw FamilyException(Trouble.SIGNED_OUT)
        val answer = Clerk.auth.getToken(GetTokenOptions(skipCache = fresh))
        // Being signed in runs out, and Clerk has more than one way to say so.
        if (answer is ClerkResult.Failure && answer.code in 400..499 && answer.code != 429) throw FamilyException(Trouble.SIGNED_OUT, answer.throwable)
        answer.orThrow()
    }

    override suspend fun signOut() = clerk {
        Clerk.auth.signOut().orThrow()
        prefs.edit { putBoolean("known", false) }
        state.value = null
    }

    override suspend fun delete() = clerk {
        (Clerk.user ?: throw FamilyException(Trouble.SIGNED_OUT)).delete().orThrow()
        runCatching { Clerk.auth.signOut() }   // the session went with the account
        prefs.edit { putBoolean("known", false) }
        state.value = null
    }

    /** Clerk can be told to want a password for every account, although nobody here ever signs in with one. Then it gets a long random one. */
    private suspend fun complete(signUp: SignUp) {
        if (signUp.status == SignUp.Status.MISSING_REQUIREMENTS && "password" in signUp.missingFields) signUp.update { password = unusedPassword() }.orThrow()
    }

    private fun arrived() {
        signIn = null
        signUp = null
        look()
        if (state.value == null) throw FamilyException(Trouble.OTHER)
    }

    private fun unusedPassword(): String = Base64.encodeToString(ByteArray(30).also(SecureRandom()::nextBytes), Base64.NO_WRAP or Base64.URL_SAFE)

    private fun <T : Any> ClerkResult<T, ClerkErrorResponse>.orThrow(): T = when (this) {
        is ClerkResult.Success -> value
        is ClerkResult.Failure -> throw trouble(this)
    }

    private fun trouble(failure: ClerkResult.Failure<ClerkErrorResponse>): FamilyException {
        val code = failure.error?.errors?.firstOrNull()?.code.orEmpty()
        val trouble = when {
            // An instance for development may send so many emails, and have so many accounts. docs/BACKEND_SETUP.md, part 5.
            code.startsWith("dev_") && "email" in code -> Trouble.NO_MAIL
            FULL.containsMatchIn("$code ${failure.error?.errors?.firstOrNull()?.message}") -> Trouble.NO_ROOM
            failure.code == 429 || code == "too_many_requests" || code == "verification_failed" -> Trouble.TOO_OFTEN
            code == "form_code_incorrect" -> Trouble.CODE
            code == "verification_expired" -> Trouble.OLD_CODE
            code == "form_param_format_invalid" || code == "form_email_address_blocked" -> Trouble.EMAIL
            code == "session_not_found" || code == "authentication_invalid" || code == "signed_out" || failure.code == 401 -> Trouble.SIGNED_OUT
            failure.errorType == ClerkResult.Failure.ErrorType.UNKNOWN -> Trouble.OFFLINE
            else -> Trouble.OTHER
        }
        return FamilyException(trouble, failure.throwable)
    }

    private companion object {
        const val WAIT_MS = 20_000L

        /** Clerk's list of errors doesn't say which one the hundredth account runs into. */
        val FULL = Regex("quota|(limit|maximum).*users?\\b|users?\\b.*(limit|maximum)", RegexOption.IGNORE_CASE)

        /** Clerk is one for the whole process. */
        @Volatile var started = false
    }
}
