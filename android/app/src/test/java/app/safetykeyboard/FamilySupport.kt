package app.safetykeyboard

import app.safetykeyboard.family.Account
import app.safetykeyboard.family.Bell
import app.safetykeyboard.family.Family
import app.safetykeyboard.family.FamilyAlert
import app.safetykeyboard.family.FamilyBackend
import app.safetykeyboard.family.FamilyException
import app.safetykeyboard.family.Invitation
import app.safetykeyboard.family.Invite
import app.safetykeyboard.family.Member
import app.safetykeyboard.family.RiskKind
import app.safetykeyboard.family.Role
import app.safetykeyboard.family.SharedSettings
import app.safetykeyboard.family.Seen
import app.safetykeyboard.family.Trouble
import app.safetykeyboard.family.User
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

/** The family from the design of these pages. */
object Shahs {
    val priya = Member("1", "Priya", Role.GUARDIAN)
    val dev = Member("2", "Dev", Role.GUARDIAN)
    val sam = Member("3", "Sam", Role.MEMBER, shares = true)
    val joe = Member("4", "Grandad Joe", Role.MEMBER)
    val topic = "T".repeat(43)

    fun seenBy(me: Member, vararg members: Member = arrayOf(priya, dev, sam, joe)) = Family("The Shahs", topic, me.id, members.toList())

    val alerts = listOf(
        FamilyAlert(RiskKind.SCAM, "Sam", Sample.NOW - 12 * 60_000), FamilyAlert(RiskKind.SECRECY, "Sam", Sample.NOW - 27 * 3_600_000),
        FamilyAlert(RiskKind.DISTRESS, "Grandad Joe", Sample.NOW - 75 * 3_600_000),
    )
    /** Four weeks of a family that has something to talk about. */
    val month = listOf(0 to "08:50", 1 to "19:10", 1 to "20:30", 2 to "21:15", 5 to "18:05").map { (days, clock) -> past(RiskKind.SCAM, joe.copy(shares = true), days, clock) } +
        past(RiskKind.THREAT, sam, 3, "22:40") + past(RiskKind.SCAM, joe, 9, "11:20") + past(RiskKind.SECRECY, sam, 12, "20:05") + past(RiskKind.SCAM, joe, 17, "15:30") +
        past(RiskKind.THREAT, sam, 18, "19:45") + past(RiskKind.SCAM, joe, 24, "10:15")
    private fun past(kind: RiskKind, who: Member, days: Int, clock: String) = FamilyAlert(kind, who.name, Sample.NOW - days * 86_400_000L, clock = clock, member = who.id)
    val invite = Invite("K7M4XQ2P", Role.MEMBER, Sample.NOW + 7 * 86_400_000L)
}

/** Signs anybody in who types 424242. */
class FakeAccount : Account {
    override val user = MutableStateFlow<User?>(null)
    override var known = false
    val calls = mutableListOf<String>()
    private var email = ""

    override suspend fun sendCode(email: String) {
        calls += "code to $email"
        if ('@' !in email) throw FamilyException(Trouble.EMAIL)
        this.email = email
    }

    override suspend fun enterCode(code: String) = if (code == "424242") arrive() else throw FamilyException(Trouble.CODE)

    /** What the next try with Google runs into. */
    var trouble: Trouble? = null

    override suspend fun withGoogle(): Boolean {
        calls += "google"
        trouble?.let {
            trouble = null
            throw FamilyException(it)
        }
        email = "sam@example.com"
        arrive("Sam")
        return true
    }

    fun arrive(name: String? = null) {
        known = true
        user.value = User("user_1", email, name)
    }

    override suspend fun token(fresh: Boolean) = if (user.value == null) throw FamilyException(Trouble.SIGNED_OUT) else "token"

    override suspend fun signOut() {
        calls += "sign out"
        known = false
        user.value = null
    }

    override suspend fun delete() {
        calls += "delete"
        known = false
        user.value = null
    }
}

/** A phone without Google Play, until a test gives it a number. */
class FakeBell : Bell {
    var number: String? = null
    var forgotten = 0
    override suspend fun number() = number
    override fun forget() {
        forgotten++
    }
}

/** A server for one person. It does what the database does, in as far as the app can tell. */
class FakeBackend : FamilyBackend {
    var family: Family? = null
    val calls = mutableListOf<String>()

    /** What the next call runs into. */
    var trouble: Trouble? = null

    /** The next call does its work, but the answer gets lost on the way. */
    var lost = false

    /** The person was signed out in the meantime. Phones with a key go on. */
    var signedOut = false
    val phones = mutableSetOf<String>()

    private fun let(phone: String?) {
        if (if (phone == null) signedOut else phone !in phones) throw FamilyException(Trouble.SIGNED_OUT)
    }

    private fun answer() {
        if (lost) {
            lost = false
            throw FamilyException(Trouble.OFFLINE)
        }
    }
    var invited: Invitation? = null
    var past = emptyList<FamilyAlert>()

    /** As on a slow connection: the next look at the family is answered when this is done, with how things were when it was asked. */
    var slow: CompletableDeferred<Unit>? = null

    /** Telling the server about a phone only gets there when this is done. */
    var slowPhone: CompletableDeferred<Unit>? = null
    val phoneOnItsWay = CompletableDeferred<Unit>()

    private fun asked(what: String) {
        calls += what
        trouble?.let {
            trouble = null
            throw FamilyException(it)
        }
    }

    override suspend fun see(phone: String?): Seen {
        asked(if (phone == null) "see" else "see by key")
        let(phone)
        val then = Seen(family, if (family?.guarding == true) past else emptyList(), if (phone == null) open else null)
        slow?.let {
            slow = null
            it.await()
        }
        return then
    }

    override suspend fun create(family: String, me: String) {
        asked("create $family as $me")
        if (this.family != null) throw FamilyException(Trouble.IN_A_FAMILY)
        this.family = Family(family, Shahs.topic, "me", listOf(Member("me", me, Role.GUARDIAN)))
        answer()
    }

    override suspend fun invite(role: Role): Invite = asked("invite ${role.id}").let { Shahs.invite.copy(role = role, until = System.currentTimeMillis() + 7 * 86_400_000L) }.also { open = listOf(it) + open }
    override suspend fun look(code: String): Invitation = asked("look $code").let { invited ?: throw FamilyException(Trouble.INVITE) }

    override suspend fun join(code: String, me: String, share: Boolean) {
        asked("join $code as $me" + if (share) ", sharing" else "")
        val to = invited ?: throw FamilyException(Trouble.INVITE)
        invited = null
        family = Family(to.family, Shahs.topic, "me", to.guardians.mapIndexed { i, name -> Member("g$i", name, Role.GUARDIAN) } + Member("me", me, to.role, share))
        answer()
    }

    override suspend fun leave() {
        asked("leave")
        family = null
        phones.clear()
    }

    override suspend fun remove(member: Member) {
        asked("remove ${member.name}")
        family = family!!.copy(members = family!!.members - member)
    }

    override suspend fun share(on: Boolean, phone: String?) {
        asked("share $on")
        let(phone)
        family = family!!.let { f -> f.copy(members = f.members.map { if (it.id == f.me) it.copy(shares = on) else it }) }
    }

    var open = emptyList<Invite>()
    private fun change(id: String, how: (Member) -> Member) {
        family = family!!.let { f -> f.copy(members = f.members.map { if (it.id == id) how(it) else it }) }
    }

    override suspend fun openSettings(mine: SharedSettings?, phone: String?) {
        asked(if (mine == null) "close settings" else "open settings")
        let(phone)
        change(family!!.me) { it.copy(settings = mine, revision = it.revision + 1, changedBy = null) }
    }

    override suspend fun reportSettings(mine: SharedSettings, seen: Int, phone: String?): Int? {
        asked("report settings")
        let(phone)
        val me = family!!.mine!!
        if (me.settings == null || me.revision != seen) return null
        change(me.id) { it.copy(settings = mine, revision = seen + 1, changedBy = null) }
        return seen + 1
    }

    override suspend fun setSettings(member: Member, wanted: SharedSettings) {
        asked("set settings of ${member.name}")
        byGuardian(member.id, wanted, family!!.mine!!.name)
    }

    /** As if another phone had done it. */
    fun byGuardian(id: String, wanted: SharedSettings, who: String) = change(id) { it.copy(settings = wanted, revision = it.revision + 1, changedBy = who) }

    override suspend fun cancel(invite: Invite) {
        asked("cancel ${invite.code}")
        open = open - invite
    }
    override suspend fun raise(kind: RiskKind, at: String, phone: String?) {
        asked("raise ${kind.id} $at")
        let(phone)
    }

    override suspend fun setPhone(phone: String, signedIn: Boolean, number: String?, address: String?) {
        phoneOnItsWay.complete(Unit)
        slowPhone?.await()
        asked("ring at $number, push to $address")
        let(phone.takeUnless { signedIn })
        phones += phone
    }

    override suspend fun forgetPhone(phone: String) {
        asked("forget the phone")
        phones -= phone
    }
}
