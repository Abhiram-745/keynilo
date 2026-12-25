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

    override suspend fun withGoogle(): Boolean {
        calls += "google"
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
    var invited: Invitation? = null
    var past = emptyList<FamilyAlert>()

    /** As on a slow connection: the next look at the family is answered when this is done, with how things were when it was asked. */
    var slow: CompletableDeferred<Unit>? = null

    private fun asked(what: String) {
        calls += what
        trouble?.let {
            trouble = null
            throw FamilyException(it)
        }
    }

    override suspend fun family(): Family? {
        asked("family")
        val then = family
        slow?.let {
            slow = null
            it.await()
        }
        return then
    }

    override suspend fun create(family: String, me: String) {
        asked("create $family as $me")
        this.family = Family(family, Shahs.topic, "me", listOf(Member("me", me, Role.GUARDIAN)))
    }

    override suspend fun invite(role: Role): Invite = asked("invite ${role.id}").let { Shahs.invite.copy(role = role) }.also { open = listOf(it) + open }
    override suspend fun look(code: String): Invitation = asked("look $code").let { invited ?: throw FamilyException(Trouble.INVITE) }

    override suspend fun join(code: String, me: String) {
        asked("join $code as $me")
        val to = invited!!
        family = Family(to.family, Shahs.topic, "me", to.guardians.mapIndexed { i, name -> Member("g$i", name, Role.GUARDIAN) } + Member("me", me, to.role))
    }

    override suspend fun leave() {
        asked("leave")
        family = null
    }

    override suspend fun remove(member: Member) {
        asked("remove ${member.name}")
        family = family!!.copy(members = family!!.members - member)
    }

    override suspend fun share(on: Boolean) {
        asked("share $on")
        family = family!!.let { f -> f.copy(members = f.members.map { if (it.id == f.me) it.copy(shares = on) else it }) }
    }

    override suspend fun alerts(): List<FamilyAlert> = asked("alerts").let { past }
    var open = emptyList<Invite>()
    override suspend fun invites(): List<Invite> = asked("invites").let { open }
    override suspend fun cancel(invite: Invite) {
        asked("cancel ${invite.code}")
        open = open - invite
    }
    override suspend fun raise(kind: RiskKind, at: String) = asked("raise ${kind.id} $at")
    override suspend fun pushTo(address: String?) = asked("push to $address")
    override suspend fun ringAt(number: String?) = asked("ring at $number")
}
