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
    private val phone: PhoneStore,
    private val feed: GuardianFeed,
    private val bell: Bell,
    private val clock: () -> Long = System::currentTimeMillis,
    private val desk: SettingsDesk? = null,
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

    /** The person was signed out without asking for it. This phone goes on with its own key, but changes need them. */
    val signedOut: StateFlow<Boolean> get() = away
    private val away = MutableStateFlow(false)

    /** What the server says counts, also when somebody else in the family changed it. */
    suspend fun refresh(): Family? = refresh(byKey = false)

    private suspend fun refresh(byKey: Boolean): Family? {
        val turn = turns.incrementAndGet()
        val (seen, signedIn) = see(byKey)
        val now = seen.family
        if (!know(now, turn)) return current()   // somebody tapped something in the meantime, and this is how things were before
        if (now?.guarding == true) {   // the database tells nobody else who raised what
            past.value = seen.alerts
            seen.invites?.let { codes.value = it }
            feed.known(seen.alerts)
        }
        if (now != null) tell(now, signedIn, turn)
        settle(now, signedIn, turn)
        return now
    }

    /** What the server has, and whether it was a person who asked. In the background the key comes first, which saves asking who is signed in. */
    private suspend fun see(byKey: Boolean): Pair<Seen, Boolean> {
        val key = key()
        if (byKey && key != null) try {
            return backend.see(key) to false
        } catch (e: FamilyException) {
            if (e.trouble != Trouble.SIGNED_OUT) throw e
        }
        return try {
            backend.see().also { away.value = false } to true
        } catch (e: FamilyException) {
            if (e.trouble != Trouble.SIGNED_OUT) throw e
            away.value = true
            if (byKey || key == null) throw e
            backend.see(key) to false
        }
    }

    /** The key of this phone, once the server knows it. */
    private suspend fun key(): String? = phone.loaded().firstOrNull()?.takeIf { it.told != null }?.key

    private val telling = Mutex()

    /** Tells the server which phone this is, and how to ring at a guardian. Not worth a word if it fails: the next look tries again. */
    private suspend fun tell(family: Family, signedIn: Boolean, turn: Int) {
        val number = if (family.guarding) bell.number() else null
        telling.withLock {
            if (turn != turns.get()) return
            val mine = phone.loaded().firstOrNull() ?: PhoneKey.new().also { phone.keep(it) }
            val told = mine.told
            val now = PhoneKey.Told(number ?: told?.number.takeIf { family.guarding }, if (family.guarding) feed.address.value else null, clock())
            if (told == null && !signedIn || told != null && told == now.copy(at = told.at) && now.at - told.at in 0..TELL_AGAIN_MS) return
            try {
                backend.setPhone(mine.key, signedIn, now.number, now.address)
            } catch (_: FamilyException) {
                return
            }
            phone.keep(mine.copy(told = now))
            feed.bellTold(now.number)
        }
    }

    private val settling = Mutex()

    /**
     * Brings the settings of this phone and those on the server together, if its owner lets guardians change them. What a guardian
     * changed counts here, and the owner hears about it. What the owner changed goes to the server. If that fails, the next look does it.
     */
    private suspend fun settle(family: Family?, signedIn: Boolean, turn: Int) = settling.withLock {
        if (desk == null || turn != turns.get()) return@withLock
        val me = family?.mine?.takeIf { it.role == Role.MEMBER }
        val theirs = me?.settings
        if (theirs == null) {
            if (desk.agreed != null) desk.agreed = null
            return@withLock
        }
        val before = desk.agreed?.takeIf { it.member == me.id }
        val mine = desk.now
        if (before == null || before.revision != me.revision) {
            val next = theirs.keeping(mine, before?.settings ?: mine)
            desk.now = next
            desk.agreed = SettingsDesk.Agreed(me.id, me.revision, theirs)
            val changes = next.since(mine)
            if (me.changedBy != null && changes.isNotEmpty()) desk.tell(me.changedBy, changes)
        }
        val agreed = desk.agreed ?: return@withLock
        val now = desk.now
        if (now == agreed.settings) return@withLock
        try {
            val revision = backend.reportSettings(now, agreed.revision, if (signedIn) null else key() ?: return@withLock) ?: return@withLock
            desk.agreed = SettingsDesk.Agreed(me.id, revision, now)
        } catch (_: FamilyException) {
        }
    }

    /** The owner of this phone says whether guardians may change its settings. */
    suspend fun openSettings(on: Boolean) {
        val desk = desk ?: return
        try {
            backend.openSettings(if (on) desk.now else null)
        } catch (e: FamilyException) {
            val key = key()
            if (on || e.trouble != Trouble.SIGNED_OUT || key == null) throw e
            backend.openSettings(null, key)
        }
        refresh()
    }

    /** A guardian changes one of them for [member], who may have changed another one just now. */
    suspend fun set(member: Member, change: (SharedSettings) -> SharedSettings) {
        val now = refresh()?.members?.firstOrNull { it.id == member.id }?.settings ?: throw FamilyException(Trouble.NOT_ALLOWED)
        try {
            backend.setSettings(member, change(now))
        } finally {
            refresh()   // also after a no: they may have changed their mind
        }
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
        if (family == null) {
            away.value = false
            phone.keep(null)   // the server forgot the key together with the place in the family
        }
        onKnown(family)
        true
    }

    suspend fun create(family: String, me: String) = entering { backend.create(family, me) }

    /**
     * Getting into a family. The answer can get lost although it worked, and then a second try says that there is a family
     * already, or that the code is used up. So before anybody reads that, we look whether they are in.
     */
    private suspend fun entering(act: suspend () -> Unit) {
        val before = current()
        try {
            act()
        } catch (e: FamilyException) {
            val now = try {
                refresh()
            } catch (_: FamilyException) {
                null
            }
            if (before != null || now == null) throw e
            return
        }
        refresh()
    }

    suspend fun look(code: String): Invitation = backend.look(code)

    /** [share] is the answer to the question whether guardians may be told. */
    suspend fun join(code: String, me: String, share: Boolean) = entering { backend.join(code, me, share) }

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
        try {
            backend.share(on)
        } catch (e: FamilyException) {
            val key = key()
            if (on || e.trouble != Trouble.SIGNED_OUT || key == null) throw e
            backend.share(false, key)   // a no does not have to wait until they have signed in again
        }
        refresh()
    }

    suspend fun leave() {
        backendLeave()
        know(null)
    }

    /** Waits for a phone that is just telling the server about itself, and lets none do so afterwards. */
    private suspend fun backendLeave() = telling.withLock {
        turns.incrementAndGet()
        backend.leave()
    }

    /** The place in the family stays. But this phone tells nobody any more, and nobody tells this phone. */
    suspend fun signOut() {
        telling.withLock {
            turns.incrementAndGet()   // a look that is still under way must not bring the key back
            phone.loaded().firstOrNull()?.let { backend.forgetPhone(it.key) }
        }
        try {
            account.signOut()
        } catch (e: FamilyException) {
            if (e.trouble != Trouble.SIGNED_OUT) throw e   // that is what they wanted
        }
        know(null)
    }

    suspend fun deleteAccount() {
        backendLeave()
        know(null)
        account.delete()
    }

    /** In the background, for a guardian: what came in since the last time. Returns what went wrong, or null. */
    suspend fun lookForAlerts(): Trouble? = try {
        refresh(byKey = true)
        null
    } catch (e: FamilyException) {
        // The second way. The topic that we know is nearly always still the right one.
        current()?.takeIf { it.guarding }?.let { feed.look(it.topic) }
        e.trouble
    }

    /** A member tries out whether alerts arrive. It goes the same way as a real one. */
    suspend fun test() = send(RiskKind.TEST, GuardianAlerts.time(System.currentTimeMillis(), ZoneId.systemDefault()))

    /** In the background, for a member. A no that came after the message counts too, and so does another person: [me] is who it was about. */
    suspend fun raise(kind: RiskKind, at: String, me: String?) {
        val now = current()
        if (now == null && !store.readable) throw FamilyException(Trouble.OFFLINE)   // the phone could not read who we are, so try again
        if (now?.sharing == true && (me == null || me == now.me)) send(kind, at)
    }

    private suspend fun send(kind: RiskKind, at: String) {
        key()?.let {
            try {
                return backend.raise(kind, at, it)
            } catch (e: FamilyException) {
                if (e.trouble != Trouble.SIGNED_OUT) throw e
            }
        }
        backend.raise(kind, at)
    }

    private companion object {
        /** Now and then, in case the server lost it. */
        val TELL_AGAIN_MS = TimeUnit.DAYS.toMillis(3)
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
    private val send: (RiskKind, at: String, me: String) -> Unit,
) {
    private val last = EnumMap<RiskKind, Long>(RiskKind::class.java)

    suspend fun about(verdict: Verdict) {
        val kind = RiskKind.of(verdict) ?: return
        val mine = family()?.takeIf { it.sharing } ?: return
        val now = clock()
        synchronized(last) {
            // The server counts as well. This saves it the trouble when one message comes in five pieces.
            if (now - (last[kind] ?: 0) < PAUSE_MS) return
            last[kind] = now
        }
        send(kind, time(now, zone()), mine.me)
    }

    companion object {
        val PAUSE_MS = TimeUnit.MINUTES.toMillis(10)
        internal fun time(at: Long, zone: ZoneId): String = OffsetDateTime.ofInstant(Instant.ofEpochMilli(at).truncatedTo(ChronoUnit.SECONDS), zone).format(shape)
        private val shape = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX")
    }
}
