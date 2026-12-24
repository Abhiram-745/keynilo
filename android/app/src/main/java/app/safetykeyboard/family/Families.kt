package app.safetykeyboard.family

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.EnumMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import app.safetykeyboard.detect.Verdict
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The family of this phone, for the screens and for the work in the background. Every change throws a [FamilyException] when it fails. */
class Families(
    val account: Account,
    private val backend: FamilyBackend,
    private val store: FamilyStore,
    private val feed: GuardianFeed,
    private val bell: Bell,
    /** Told after every look at the server, for the work that has to start or to stop. */
    private val onKnown: (Family?) -> Unit,
) {
    /** What the server said last. A list of one or none. */
    val saved: StateFlow<List<Family>> get() = store.items

    private val past = MutableStateFlow<List<FamilyAlert>>(emptyList())

    /** For guardians: the last alerts, newest first. */
    val alerts: StateFlow<List<FamilyAlert>> = past

    private val codes = MutableStateFlow<List<Invite>>(emptyList())

    /** For guardians: the codes that still let somebody in. */
    val invites: StateFlow<List<Invite>> = codes

    suspend fun current(): Family? = store.loaded().firstOrNull()

    /** Counts the looks at the server and the changes. An answer only counts if nothing came after its question. */
    private val turns = AtomicInteger()
    private val writing = Mutex()

    /** What the server says counts, also when somebody else in the family changed it. */
    suspend fun refresh(): Family? {
        val turn = turns.incrementAndGet()
        val now = backend.family()
        if (!know(now, turn)) return current()   // somebody tapped something in the meantime, and this is how things were before
        if (now?.guarding == true) {   // the database tells nobody else where to push, or who raised what
            feed.newAddress()?.let { (address, sent) ->
                backend.pushTo(address)
                sent()
            }
            bell.number()?.takeUnless(feed::knowsBell)?.let {
                backend.ringAt(it)
                feed.bellTold(it)
            }
            val alerts = backend.alerts()
            val open = backend.invites()
            if (turn == turns.get()) {
                past.value = alerts
                codes.value = open
                feed.known(alerts)
            }
        }
        return now
    }

    /** False if the news is old. */
    private suspend fun know(family: Family?, turn: Int = turns.incrementAndGet()): Boolean = writing.withLock {
        if (turn != turns.get()) return false
        val guarding = family?.guarding == true
        store.keep(family)
        feed.open = guarding
        if (!guarding) {
            past.value = emptyList()
            codes.value = emptyList()
            feed.bellTold(null)
            bell.forget()
        }
        onKnown(family)
        true
    }

    suspend fun create(family: String, me: String) {
        backend.create(family, me)
        refresh()
    }

    suspend fun look(code: String): Invitation = backend.look(code)

    /** [share] is the answer to the question whether guardians may be told. */
    suspend fun join(code: String, me: String, share: Boolean) {
        backend.join(code, me)
        if (share) backend.share(true)
        refresh()
    }

    suspend fun invite(role: Role): Invite = backend.invite(role).also { codes.value = listOf(it) + codes.value }

    suspend fun cancel(invite: Invite) {
        backend.cancel(invite)
        refresh()
    }

    suspend fun remove(member: Member) {
        backend.remove(member)
        refresh()
    }

    suspend fun share(on: Boolean) {
        backend.share(on)
        refresh()
    }

    suspend fun leave() {
        backend.leave()
        know(null)
    }

    /** The place in the family stays. But this phone tells nobody any more, and nobody tells this phone. */
    suspend fun signOut() {
        if (current()?.guarding == true) {
            backend.pushTo(null)
            if (feed.rings.value) backend.ringAt(null)
        }
        account.signOut()
        know(null)
    }

    suspend fun deleteAccount() {
        backend.leave()
        know(null)
        account.delete()
    }

    /** In the background, for a guardian: what came in since the last time. Returns what went wrong, or null. */
    suspend fun lookForAlerts(): Trouble? = try {
        refresh()
        null
    } catch (e: FamilyException) {
        // The second way. The topic that we know is nearly always still the right one.
        current()?.takeIf { it.guarding }?.let { feed.look(it.topic) }
        e.trouble
    }

    /** A member tries out whether alerts arrive. It goes the same way as a real one. */
    suspend fun test() = backend.raise(RiskKind.TEST, GuardianAlerts.time(System.currentTimeMillis(), ZoneId.systemDefault()))

    /** In the background, for a member. A no that came after the message counts too. */
    suspend fun raise(kind: RiskKind, at: String) {
        if (current()?.sharing == true) backend.raise(kind, at)
    }
}

/**
 * On the phone of a member who said yes: passes on that a high-risk message came in. This is the only door out, and it is
 * narrow: a [RiskKind] and the time fit through it, and a message does not.
 */
class GuardianAlerts(
    private val family: suspend () -> Family?,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val send: (RiskKind, at: String) -> Unit,
) {
    private val last = EnumMap<RiskKind, Long>(RiskKind::class.java)

    suspend fun about(verdict: Verdict) {
        val kind = RiskKind.of(verdict) ?: return
        if (family()?.sharing != true) return
        val now = clock()
        synchronized(last) {
            // The server counts as well. This saves it the trouble when one message comes in five pieces.
            if (now - (last[kind] ?: 0) < PAUSE_MS) return
            last[kind] = now
        }
        send(kind, time(now, zone()))
    }

    companion object {
        val PAUSE_MS = TimeUnit.MINUTES.toMillis(10)
        internal fun time(at: Long, zone: ZoneId): String = OffsetDateTime.ofInstant(Instant.ofEpochMilli(at).truncatedTo(ChronoUnit.SECONDS), zone).format(shape)
        private val shape = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX")
    }
}
