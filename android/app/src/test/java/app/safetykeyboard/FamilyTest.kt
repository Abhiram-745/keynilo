package app.safetykeyboard

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.safetykeyboard.advice.Explain
import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.Direction
import app.safetykeyboard.detect.Label
import app.safetykeyboard.detect.SafetyPipeline
import app.safetykeyboard.detect.Source
import app.safetykeyboard.detect.Verdict
import app.safetykeyboard.data.Carefulness
import app.safetykeyboard.detect.Focus
import app.safetykeyboard.family.Family
import app.safetykeyboard.family.FamilyException
import app.safetykeyboard.family.FamilyNotes
import app.safetykeyboard.family.GuardianAlerts
import app.safetykeyboard.family.GuardianFeed
import app.safetykeyboard.family.Invitation
import app.safetykeyboard.family.FamilyAlert
import app.safetykeyboard.family.Invite
import app.safetykeyboard.family.LookWorker
import app.safetykeyboard.family.Notice
import app.safetykeyboard.family.Ntfy
import app.safetykeyboard.family.RiskKind
import app.safetykeyboard.family.Role
import app.safetykeyboard.family.SharedSettings
import app.safetykeyboard.family.Seen
import app.safetykeyboard.family.SupabaseBackend
import app.safetykeyboard.family.Trouble
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** Who is told what, and when. The promise is that a guardian learns three things: the kind of risk, a name and a time. */
@RunWith(RobolectricTestRunner::class)
class FamilyTest {
    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private var now = 1_798_036_327_500L   // 23 December 2026, 14:32:07 in London

    // ── The member's phone ────────────────────────────────────────────────────────────────────────────

    private val sent = mutableListOf<Pair<RiskKind, String>>()
    private var family: Family? = Shahs.seenBy(Shahs.sam)
    private val alerts = GuardianAlerts({ family }, { now }, { ZoneId.of("Europe/London") }) { kind, at, _ -> sent += kind to at }
    private fun verdict(label: Label, vararg reasons: String, action: Action = Action.BLOCK_AND_PAUSE) = Verdict(label, .95, reasons.toList(), action, Source.MODEL)
    private val scam = verdict(Label.FINANCIAL, "asks for password or code")

    @Test
    fun aHighRiskIsPassedOnAsAKindAndATime() = runBlocking {
        alerts.about(scam)
        assertEquals(listOf(RiskKind.SCAM to "2026-12-23T14:32:07Z"), sent)
    }

    @Test
    fun onlyAHighRiskIs() = runBlocking {
        for (mild in Action.entries - Action.BLOCK_AND_PAUSE) alerts.about(scam.copy(action = mild))
        alerts.about(Verdict.SAFE)
        assertTrue(sent.isEmpty())
    }

    @Test
    fun nobodyIsToldAboutSomebodyWhoDidNotAgree() = runBlocking {
        for (other in listOf(null, Shahs.seenBy(Shahs.joe), Shahs.seenBy(Shahs.priya), Shahs.seenBy(Shahs.sam.copy(id = "somebody else")))) {
            family = other
            alerts.about(scam)
        }
        assertTrue(sent.isEmpty())
    }

    @Test
    fun oneOfAKindInTenMinutes() = runBlocking {
        alerts.about(scam)
        now += 9 * 60_000
        alerts.about(scam)
        assertEquals(1, sent.size)
        alerts.about(verdict(Label.HARASSMENT, "threat"))
        assertEquals("another kind does not wait", listOf(RiskKind.SCAM, RiskKind.THREAT), sent.map { it.first })
        now += 60_000
        alerts.about(scam)
        assertEquals(3, sent.size)
    }

    @Test
    fun everyKindIsNamedForWhatIsBehindIt() {
        assertEquals(RiskKind.SCAM, RiskKind.of(scam))
        assertEquals(RiskKind.SCAM, RiskKind.of(verdict(Label.IMPERSONATION, "claims a new number", "asks for money")))
        assertEquals(RiskKind.SECRECY, RiskKind.of(verdict(Label.IMPERSONATION, "asks to keep a secret")))
        assertEquals(RiskKind.THREAT, RiskKind.of(verdict(Label.HARASSMENT, "threat of violence")))
        assertEquals(RiskKind.THREAT, RiskKind.of(verdict(Label.FINANCIAL, "threat to share private things", "asks to keep a secret")))
        assertEquals("somebody who is told to hurt themselves is being bullied", RiskKind.THREAT, RiskKind.of(verdict(Label.HARASSMENT, "encourages self-harm")))
        assertEquals(RiskKind.DISTRESS, RiskKind.of(verdict(Label.HARASSMENT, "may be in crisis")))
    }

    /** The family page says so to whoever has no model yet. If this changes, so must that. */
    @Test
    fun theRulesAloneKnowThreatsAndCriesForHelpButNoScams() {
        val pipeline = SafetyPipeline.get(app)
        fun kind(message: String) = RiskKind.of(runBlocking { pipeline.check(message, Direction.INCOMING) })
        assertEquals(RiskKind.THREAT, kind("send me 200 pounds or i will post your nudes to everyone"))
        assertEquals(RiskKind.DISTRESS, kind("i want to kill myself"))
        assertNull(kind(Sample.BANK))
        assertNull(kind("see you at four, bring snacks"))
    }

    /** What the member reads about a message on their own phone, and what the guardian reads, must be the same story. */
    @Test
    fun aGuardianIsNotToldSomethingElse() {
        assertEquals("Money or password ask", Explain.category(scam).title)
        assertEquals(RiskKind.entries.size, RiskKind.entries.map { it.title }.toSet().size)
        for (kind in RiskKind.entries - RiskKind.TEST) assertTrue(kind.title, kind.title.startsWith("Possible ") && "message" in kind.title)   // we can be wrong, and it is not about the member
    }

    // ── The server ────────────────────────────────────────────────────────────────────────────────────

    private class Asked(val path: String, val headers: Map<String, String>, val body: String)

    private val asked = mutableListOf<Asked>()
    private val answers = ArrayDeque<Pair<Int, String>>()
    private var whenAsked = {}
    private val tiny = TinyServer {
        asked += Asked("${it.method} ${it.path}", it.headers, it.body)
        whenAsked()
        val (code, text) = answers.removeFirst()
        it.reply(code, text)
    }
    private val tokens = mutableListOf<Boolean>()
    private val pauses = mutableListOf<Long>()
    private val server = SupabaseBackend("http://127.0.0.1:${tiny.port}", "sb_publishable_x", { pauses += it }) { fresh -> "token-${tokens.size}".also { tokens += fresh } }

    @After fun stop() = tiny.close()

    private fun trouble(code: Int, text: String, ask: suspend () -> Unit): Trouble? {
        answers += code to text
        return trouble(ask)
    }

    private fun trouble(ask: suspend () -> Unit): Trouble? {
        return try {
            runBlocking { ask() }
            null
        } catch (e: FamilyException) {
            e.trouble
        }
    }

    @Test
    fun anAlertHoldsAKindAndATimeAndNothingElse() = runBlocking {
        answers += 200 to """{"sent":true}"""
        server.raise(RiskKind.SECRECY, "2026-12-23T14:32:07Z")
        val request = asked.single()
        assertEquals("POST /functions/v1/alert", request.path)
        val body = JSONObject(request.body)
        assertEquals(mapOf("kind" to "secrecy", "at" to "2026-12-23T14:32:07Z"), body.keys().asSequence().associateWith { body[it] })
        assertEquals("sb_publishable_x", request.headers["apikey"])
        assertEquals("Bearer token-0", request.headers["authorization"])
        assertEquals("not a word about the phone", "SafetyKeyboard", request.headers["user-agent"])
    }

    @Test
    fun aFamilyComesBackAsItWasSent() = runBlocking {
        val family = Shahs.seenBy(Shahs.sam)
        answers += 200 to """{"family":${family.toJson()},"alerts":[],"invites":[]}"""
        assertEquals(Seen(family), server.see())
        assertEquals("POST /rest/v1/rpc/look", asked.single().path)
        answers += 200 to NOBODY
        assertEquals(Seen(null), server.see())
    }

    @Test
    fun codesAndInvitations() = runBlocking {
        answers += 200 to """{"code": "K7M4XQ2P", "role": "member", "expires_at": "2026-12-30T13:07:22.451046+00:00"}"""
        val invite = server.invite(Role.MEMBER)
        assertEquals("K7M4-XQ2P", invite.spoken)
        assertEquals(1_798_636_042_451L, invite.until)
        assertEquals("""{"invited_as":"member"}""", asked.last().body)
        answers += 200 to """{"family": "The Shahs", "role": "guardian", "guardians": ["Priya"]}"""
        assertEquals(Invitation("The Shahs", Role.GUARDIAN, listOf("Priya")), server.look("k7m4-xq2p"))
        answers += 200 to ""
        server.setPhone("key", signedIn = true, number = null, address = null)
        assertEquals("""{"phone":"key","token":null,"address":null}""", asked.last().body)
    }

    @Test
    fun guardiansCanLookBack() = runBlocking {
        answers += 200 to """{"family":null,"alerts":[{"kind":"scam","at":"2026-12-23T14:32:07+00:00","sent_at":"2026-12-23T14:32:08.5+00:00","clock":"15:32","name":"Sam","member":"3"},
            {"kind":"from a newer app","at":"2026-12-23T14:32:07+00:00","sent_at":"2026-12-23T14:32:07+00:00","clock":null,"name":"Sam"}],
            "invites":[{"code":"K7M4XQ2P","role":"guardian","expires_at":"2026-12-30T13:07:22.451046+00:00"}]}"""
        val seen = server.see()
        assertEquals(FamilyAlert(RiskKind.SCAM, "Sam", 1_798_036_327_000L, 1_798_036_328_500L, "15:32", "3"), seen.alerts.single())
        val invite = seen.invites!!.single()
        assertEquals(Invite("K7M4XQ2P", Role.GUARDIAN, 1_798_636_042_451L), invite)
        answers += 204 to ""
        server.cancel(invite)
        assertEquals("POST /rest/v1/rpc/cancel_invite", asked.last().path)
        assertEquals("""{"invite_code":"K7M4XQ2P"}""", asked.last().body)
    }

    @Test
    fun aPhoneWithItsKeyNeedsNobodyWhoIsSignedIn() = runBlocking {
        answers += 200 to """{"family":null,"alerts":[],"invites":null}"""
        assertNull("codes take a person", server.see("the-key").invites)
        assertEquals("""{"phone":"the-key"}""", asked.last().body)
        answers += 200 to """{"sent":true}"""
        server.raise(RiskKind.SCAM, "2026-12-23T14:32:07Z", "the-key")
        assertEquals("the-key", asked.last().headers["x-phone"])
        assertEquals("still two things", 2, JSONObject(asked.last().body).length())
        assertTrue(asked.none { "authorization" in it.headers } && tokens.isEmpty())
        assertEquals("removed", Trouble.SIGNED_OUT, trouble(401, """{"code":"42501","message":"phone_unknown"}""") { server.see("the-key") })
    }

    @Test
    fun aBusyServerAndABadConnectionAreTriedAgain() = runBlocking {
        answers += listOf(503 to "", 429 to "", 200 to NOBODY)
        assertEquals(Seen(null), server.see())
        assertEquals("with more time in between", listOf(700L, 2_100L), pauses)
        answers += listOf(503 to "", 503 to "", 429 to "")
        assertEquals("but not for ever", Trouble.TOO_OFTEN, trouble { server.see() })
        asked.clear()
        assertEquals("two answers would be two codes", Trouble.OTHER, trouble(503, "") { server.invite(Role.MEMBER) })
        assertEquals("a no is a no", Trouble.FULL, trouble(400, """{"message":"family_full"}""") { server.join("AAAA", "B", false) })
        assertEquals(2, asked.size)
    }

    @Test
    fun aTokenThatIsTooOldIsReplacedOnce() = runBlocking {
        answers += 401 to """{"code":"PGRST301","message":"JWT expired"}"""
        answers += 200 to NOBODY
        assertNull(server.see().family)
        assertEquals(listOf(false, true), tokens)
        answers += 401 to "{}"
        assertEquals(Trouble.SIGNED_OUT, trouble(401, "{}") { server.see() })
    }

    @Test
    fun whatGoesWrongIsSaidInWords() {
        fun refused(message: String, code: String = "P0001") = """{"code":"$code","message":"$message","details":null,"hint":null}"""
        assertEquals(Trouble.INVITE, trouble(400, refused("code_unknown")) { server.look("AAAA") })
        assertEquals(Trouble.IN_A_FAMILY, trouble(400, refused("already_in_a_family")) { server.create("A", "B") })
        assertEquals("two taps at once", Trouble.IN_A_FAMILY, trouble(409, refused("duplicate key", "23505")) { server.create("A", "B") })
        assertEquals(Trouble.FULL, trouble(400, refused("family_full")) { server.join("AAAA", "B", false) })
        assertEquals(Trouble.MANY_CODES, trouble(400, refused("too_many_invites")) { server.invite(Role.MEMBER) })
        assertEquals(Trouble.NAME, trouble(400, refused("violates check constraint", "23514")) { server.join("AAAA", "\n", false) })
        assertEquals(Trouble.OTHER, trouble(500, "<html>") { server.see() })
        assertEquals("half an answer", Trouble.OTHER, trouble(200, """{"name":"A"}""") { server.see() })
        tiny.close()
        assertEquals(Trouble.OFFLINE, trouble(200, "") { server.see() })
        for (trouble in Trouble.entries) assertTrue(trouble.words, trouble.words.endsWith("."))
    }

    // ── The guardian's phone ──────────────────────────────────────────────────────────────────────────

    private val shown = mutableListOf<Notice>()
    private val ntfy = Ntfy("http://127.0.0.1:${tiny.port}")
    private val feed = GuardianFeed(app, ntfy, { now }) { shown += it }

    private fun posted(line: String, time: Long = now / 1000, title: String? = RiskKind.SCAM.title, event: String = "message") =
        JSONObject().put("id", "x$time").put("time", time).put("event", event).put("topic", Shahs.topic).put("message", line).apply { if (title != null) put("title", title) }.toString()

    private fun look(vararg lines: String) = runBlocking {
        answers += 200 to lines.joinToString("\n")
        feed.look(Shahs.topic)
    }

    @Test
    fun whatIsPostedIsShownOnce() {
        feed.open = true
        look(posted("Sam · 14:32"))
        assertEquals("GET /${Shahs.topic}/json?poll=1&since=${now / 1000 - 300}", asked.last().path)
        assertEquals(listOf(Notice(RiskKind.SCAM, "Sam · 14:32")), shown)
        look(posted("Sam · 14:32"))
        assertEquals("the next look starts where this one ended", "since=${now / 1000}", asked.last().path.substringAfterLast('&'))
        feed.pushed("${RiskKind.SCAM.title}\nSam · 14:32")
        assertEquals("the ntfy app brings the same one", 1, shown.size)
        now += 24 * 3_600_000
        feed.pushed("${RiskKind.SCAM.title}\nSam · 14:32")
        assertEquals("tomorrow at the same time it is another one", 2, shown.size)
    }

    @Test
    fun anAnswerThatComesAfterSigningOutIsNotShown() {
        feed.open = true
        val late = Ntfy("http://127.0.0.1:${tiny.port}")
        val other = GuardianFeed(app, late, { now }, mayShow = { true }) { shown += it }
        answers += 200 to posted("Sam · 14:32")
        whenAsked = { other.open = false }
        runBlocking { other.look(Shahs.topic) }
        whenAsked = {}
        assertTrue(shown.isEmpty())
        assertFalse("and it stays closed", other.open)
    }

    @Test
    fun whatAndroidHidWaitsUntilItMayBeShown() {
        var allowed = false
        val quiet = GuardianFeed(app, ntfy, { now }, mayShow = { allowed }) { shown += it }
        quiet.open = true
        val alert = FamilyAlert(RiskKind.DISTRESS, "Sam", now, now, "14:32")
        quiet.known(listOf(alert))
        assertTrue(shown.isEmpty())
        allowed = true
        quiet.known(listOf(alert))
        quiet.known(listOf(alert))
        assertEquals(1, shown.size)
    }

    /** ntfy turns alerts away when it is busy. The family server has every one. */
    @Test
    fun anAlertThatNtfyNeverGotIsFoundOnTheFamilyServer() {
        fun alert(sent: Long, clock: String? = "14:32", kind: RiskKind = RiskKind.SCAM) = FamilyAlert(kind, "Sam", sent, sent, clock)
        feed.known(listOf(alert(now)))
        assertTrue("not for somebody who is no guardian", shown.isEmpty())
        feed.open = true
        feed.known(listOf(alert(now - 3_600_000)))
        assertTrue("a new guardian does not hear about yesterday", shown.isEmpty())
        feed.known(listOf(alert(now)))
        assertEquals(listOf(Notice(RiskKind.SCAM, "Sam · 14:32")), shown)
        feed.known(listOf(alert(now)))
        feed.pushed("${RiskKind.SCAM.title}\nSam · 14:32")
        look(posted("Sam · 14:32"))
        assertEquals("once, whoever brings it", 1, shown.size)
        now += 48 * 3_600_000
        feed.known(listOf(alert(now - 48 * 3_600_000), alert(now - 3_600_000, "13:05"), alert(now, "14:05", RiskKind.THREAT)))
        assertEquals("after two days without a connection, what is new, oldest first", listOf("Sam · 13:05", "Sam · 14:05"), shown.drop(1).map { it.line })
        look(posted("Dev · 09:00"))
        feed.known(listOf(alert(now + 1_000, "14:06")))
        assertEquals("ntfy bringing another one does not hide it", 5, shown.size)
    }

    /** Everybody who is a guardian knows the topic, and could write there. Only words that our own server uses get on the screen. */
    @Test
    fun nobodyCanPutOtherWordsOnTheScreen() {
        feed.open = true
        look(
            posted("Click https://bad.example"), posted("Sam · 14:32", title = "Your bank"), posted("Sam · 14:32", title = null), posted("Sam · 14:32\nCall 0900 1234"),
            posted("S".repeat(31) + " · 14:32"), posted("Sam · 14:32", event = "open"), "not json", "",
        )
        for (words in listOf("", "hello", "Your bank\nSam · 14:32", "${RiskKind.SCAM.title}\nSam at two", "${RiskKind.SCAM.title}\nSam · 14:32\nCall 0900 1234")) feed.pushed(words)
        assertEquals(emptyList<Notice>(), shown)
    }

    @Test
    fun whoIsNoGuardianSeesAndAsksNothing() {
        feed.pushed("${RiskKind.SCAM.title}\nSam · 14:32")
        runBlocking { feed.look(Shahs.topic) }
        assertTrue(asked.isEmpty() && shown.isEmpty())
        feed.open = true
        feed.open = false
        feed.pushed("${RiskKind.SCAM.title}\nSam · 14:32")
        assertTrue(shown.isEmpty())
    }

    @Test
    fun aTopicThatIsOutOfReachIsTriedAgainLater() {
        feed.open = true
        runBlocking {
            answers += 429 to ""
            feed.look(Shahs.topic)
        }
        look(posted("Sam · 14:32"))
        assertEquals(1, shown.size)
    }

    @Test
    fun alertsAreOnlySentToOurOwnNtfyServer() {
        for (foreign in listOf("https://elsewhere.example/upAbc", "http://127.0.0.1:${tiny.port}.evil.example/up", "http://127.0.0.1:${tiny.port}/other", "")) {
            feed.moved(foreign)
            assertNull(foreign, feed.address.value)
        }
        val ours = "http://127.0.0.1:${tiny.port}/upAbc?up=1"
        feed.moved(ours)
        assertEquals("kept for the next start", ours, GuardianFeed(app, ntfy, { now }) {}.address.value)
        feed.moved(null)
        assertNull("the ntfy app was removed", feed.address.value)
    }

    @Test
    fun theNotificationSaysThreeThings() {
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        FamilyNotes.show(app, Notice(RiskKind.THREAT, "Sam · 14:32"))
        val manager = app.getSystemService(NotificationManager::class.java)
        val note = shadowOf(manager).allNotifications.single()
        assertEquals("Sam may have got a threatening or bullying message", note.extras.getCharSequence(Notification.EXTRA_TITLE))
        assertEquals("At 14:32. Tap to see what you can do.", note.extras.getCharSequence(Notification.EXTRA_TEXT))
        assertEquals("the lock screen names nobody", null, note.publicVersion.extras.getCharSequence(Notification.EXTRA_TEXT))
        val tap = shadowOf(note.contentIntent).savedIntent
        assertTrue(tap.getBooleanExtra(MainActivity.EXTRA_FAMILY, false))
        assertEquals("this very alert", "threat" to "Sam · 14:32", tap.getStringExtra(MainActivity.EXTRA_KIND) to tap.getStringExtra(MainActivity.EXTRA_LINE))
        assertNotEquals("its own switch in Android's settings", "warnings", note.channelId)
    }

    /** Silence would look like good news. */
    @Test
    fun whoeverIsSignedOutWithoutAskingIsToldOnce() {
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val manager = shadowOf(app.getSystemService(NotificationManager::class.java))
        app.server.family = Shahs.seenBy(Shahs.priya)
        runBlocking { families.refresh() }
        fun work(trouble: Trouble?) = runBlocking {
            app.server.signedOut = trouble == Trouble.SIGNED_OUT
            if (app.server.signedOut) app.server.phones.clear() else app.server.trouble = trouble   // the key of the phone doesn't help either
            // No topic to fall back on, so that the test stays off the network.
            app.graph.guardianFeed.open = false
            androidx.work.testing.TestListenableWorkerBuilder<LookWorker>(app).build().doWork()
        }
        work(Trouble.OFFLINE)
        assertEquals("a bad connection is not worth a word", 0, manager.size())
        work(Trouble.SIGNED_OUT)
        assertEquals("Family alerts have stopped", manager.allNotifications.single().extras.getCharSequence(Notification.EXTRA_TITLE))
        app.getSystemService(NotificationManager::class.java).cancelAll()
        work(Trouble.SIGNED_OUT)
        assertEquals("once is enough", 0, manager.size())
        work(null)
        work(Trouble.SIGNED_OUT)
        assertEquals("but the next time counts again", 1, manager.size())
    }

    // ── Settings that a guardian may change ──

    private val manager get() = shadowOf(app.getSystemService(NotificationManager::class.java))

    @Test
    fun whatAGuardianChangedCountsAndIsSaid() = runBlocking {
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val settings = app.graph.settings
        app.server.family = Shahs.seenBy(Shahs.sam)
        families.refresh()
        app.server.byGuardian("3", SharedSettings(largerText = true), "Priya")
        app.server.family = Shahs.seenBy(Shahs.sam)
        families.refresh()
        assertFalse("without a yes nothing changes", settings.largerText)

        families.openSettings(true)
        assertEquals(0, manager.size())
        app.server.byGuardian("3", app.server.family!!.mine!!.settings!!.copy(largerText = true, money = true), "Priya")
        families.refresh()
        assertTrue(settings.largerText)
        assertEquals(setOf(Focus.MONEY), settings.closer)
        val note = manager.allNotifications.single()
        assertEquals("Priya changed your settings", note.extras.getCharSequence(Notification.EXTRA_TITLE))
        assertEquals("Larger text is on. Closer look at money scams is on. Tap to see or change back.", note.extras.getCharSequence(Notification.EXTRA_TEXT))
        app.getSystemService(NotificationManager::class.java).cancelAll()
        families.refresh()
        assertEquals("said once", 0, manager.size())

        settings.largerText = false
        families.refresh()
        assertFalse("the owner has the last word", settings.largerText)
        assertEquals("and the guardian sees it", false, app.server.family!!.mine!!.settings!!.largerText)
    }

    /** Both at once, on different switches: neither is lost. */
    @Test
    fun twoChangesAtOnceBothCount() = runBlocking {
        val settings = app.graph.settings
        app.server.family = Shahs.seenBy(Shahs.sam)
        families.refresh()
        families.openSettings(true)
        app.server.byGuardian("3", app.server.family!!.mine!!.settings!!.copy(money = true), "Priya")
        settings.simpleHome = true
        families.refresh()
        val both = SharedSettings(simpleHome = true, money = true)
        assertEquals(both, app.server.family!!.mine!!.settings)
        assertTrue(settings.simpleHome && Focus.MONEY in settings.closer)
        families.openSettings(false)
        assertEquals(null, app.server.family!!.mine!!.settings)
    }

    @Test
    fun settingsSurviveBeingWrittenDown() {
        val all = SharedSettings(true, false, true, false, Carefulness.CAREFUL)
        val family = Shahs.seenBy(Shahs.sam, Shahs.priya, Shahs.sam.copy(settings = all, revision = 4, changedBy = "Priya"), Shahs.joe)
        assertEquals(family, Family.of(org.json.JSONObject(family.toJson().toString())))
    }

    // ── Joining and leaving ───────────────────────────────────────────────────────────────────────────

    private val families get() = app.graph.families
    private fun kept() = runBlocking { app.graph.family.loaded().firstOrNull() }

    @Test
    fun joiningDoesNotShareAnythingByItself() = runBlocking {
        app.server.invited = Invitation("The Shahs", Role.MEMBER, listOf("Priya"))
        families.join("K7M4XQ2P", "Sam", share = false)
        assertEquals(listOf("join K7M4XQ2P as Sam", "see", "ring at null, push to null"), app.server.calls)
        assertFalse(kept()!!.sharing)
        families.share(true)
        assertTrue(kept()!!.sharing)
    }

    @Test
    fun aNoCountsEvenIfAnAlertIsWaitingAlready() = runBlocking {
        app.server.family = Shahs.seenBy(Shahs.sam)
        families.refresh()
        families.share(false)
        app.server.calls.clear()
        families.raise(RiskKind.SCAM, "2026-12-23T14:32:07Z", Shahs.sam.id)
        assertEquals("nothing is sent", emptyList<String>(), app.server.calls)
    }

    @Test
    fun theFamilyIsKeptAndCannotBeReadOnTheDisk() = runBlocking {
        app.server.family = Shahs.seenBy(Shahs.priya)
        families.refresh()
        assertEquals("The Shahs", kept()!!.name)
        val end = System.currentTimeMillis() + 5_000
        fun disk() = java.io.File(app.filesDir, "vault").walk().filter { it.isFile }.joinToString { it.readText(Charsets.ISO_8859_1) }
        while (disk().isEmpty() && System.currentTimeMillis() < end) Thread.sleep(20)
        assertTrue(disk().isNotEmpty())
        assertFalse("the topic is as good as a password", Shahs.topic in disk())
    }

    @Test
    fun aGuardianWhoSignsOutHearsNothingMore() = runBlocking {
        app.server.family = Shahs.seenBy(Shahs.priya)
        app.graph.guardianFeed.moved("https://ntfy.sh/upAbc?up=1")
        families.refresh()
        assertTrue(app.graph.guardianFeed.open)
        assertEquals(listOf("see", "ring at null, push to https://ntfy.sh/upAbc?up=1"), app.server.calls)
        families.signOut()
        assertEquals("forget the phone", app.server.calls.last())
        assertTrue(app.server.phones.isEmpty())
        assertEquals("sign out", app.account.calls.last())
        assertFalse(app.graph.guardianFeed.open)
        assertNull(kept())
    }

    @Test
    fun aPhoneIsNotToldAboutAfterItsOwnerLeft() = runBlocking {
        app.server.family = Shahs.seenBy(Shahs.sam)
        val arrives = CompletableDeferred<Unit>().also { app.server.slowPhone = it }
        val look = launch(Dispatchers.Default) { families.refresh() }
        app.server.phoneOnItsWay.await()
        val leaving = launch(Dispatchers.Default) { families.leave() }
        delay(100)
        arrives.complete(Unit)
        look.join()
        leaving.join()
        assertEquals("leave", app.server.calls.last())
        assertTrue(app.server.phones.isEmpty())
        assertNull(kept())
    }

    @Test
    fun aGuardiansPhoneCanBeRungUntilTheySignOut() = runBlocking {
        app.bell.number = "phone:1"
        app.server.family = Shahs.seenBy(Shahs.sam)
        families.refresh()
        assertFalse("nobody rings at a member", app.server.calls.any { "phone:1" in it })
        app.server.calls.clear()
        app.server.family = Shahs.seenBy(Shahs.priya)
        families.refresh()
        families.refresh()
        assertEquals("told once", listOf("ring at phone:1, push to null"), app.server.calls.filter { it.startsWith("ring") })
        assertTrue(app.graph.guardianFeed.rings.value)
        app.bell.number = "phone:2"
        families.refresh()
        assertEquals("a new number", "ring at phone:2, push to null", app.server.calls.last { it.startsWith("ring") })
        val before = app.bell.forgotten
        families.signOut()
        assertEquals("forget the phone", app.server.calls.last())
        assertFalse(app.graph.guardianFeed.rings.value)
        assertEquals("and Google forgets the number", before + 1, app.bell.forgotten)
    }

    /** Everybody is signed out after a while, and nobody notices. So this must not be the end of the alerts. */
    @Test
    fun alertsGoOnWhenSomebodyWasSignedOut() = runBlocking {
        app.server.family = Shahs.seenBy(Shahs.priya)
        families.refresh()
        app.server.signedOut = true
        app.server.calls.clear()
        app.server.past = Shahs.alerts
        assertNull("a guardian still finds them", families.lookForAlerts())
        assertEquals(Shahs.alerts, families.alerts.value)
        assertEquals("without asking who is signed in", listOf("see by key"), app.server.calls)
        assertFalse(families.signedOut.value)
        assertNotNull("the page still shows the family", families.refresh())
        assertTrue("and asks to sign in again", families.signedOut.value)
        app.server.phones.clear()
        assertEquals("a key that the server forgot is no help", Trouble.SIGNED_OUT, families.lookForAlerts())
        assertNotNull(kept())
        app.server.signedOut = false
        families.refresh()
        assertFalse(families.signedOut.value)
    }

    @Test
    fun anAlertThatWaitedIsNotSentForWhoeverSignedInSince() = runBlocking {
        app.server.family = Shahs.seenBy(Shahs.sam)
        families.refresh()
        app.server.calls.clear()
        families.raise(RiskKind.SCAM, "2026-12-23T14:32:07Z", Shahs.joe.id)
        assertEquals("it was about somebody else", emptyList<String>(), app.server.calls)
    }

    @Test
    fun aMemberWhoWasSignedOutStillRaisesAlertsAndCanSayNo() = runBlocking {
        app.server.family = Shahs.seenBy(Shahs.sam)
        families.refresh()
        app.server.signedOut = true
        families.raise(RiskKind.SCAM, "2026-12-23T14:32:07Z", Shahs.sam.id)
        assertEquals("raise scam 2026-12-23T14:32:07Z", app.server.calls.last())
        assertEquals("a yes takes the person", Trouble.SIGNED_OUT, trouble { families.share(true) })
        families.share(false)
        assertFalse(kept()!!.sharing)
        families.signOut()
        assertNull("signing out works too", kept())
    }

    @Test
    fun anAnswerThatGotLostDoesNotLookLikeAFailure() = runBlocking {
        app.server.lost = true
        families.create("The Shahs", "Priya")
        assertEquals("The Shahs", kept()!!.name)
        assertEquals("but whoever has a family is told so", Trouble.IN_A_FAMILY, trouble { families.create("B", "Priya") })
        families.leave()
        app.server.invited = Invitation("The Shahs", Role.MEMBER, listOf("Priya"))
        app.server.lost = true
        families.join("K7M4XQ2P", "Sam", share = true)
        assertTrue("with the yes to alerts", kept()!!.sharing)
        families.leave()
        assertEquals("and a wrong code stays wrong", Trouble.INVITE, trouble { families.join("K7M4XQ2P", "Sam", share = true) })
    }

    @Test
    fun aRingThatCameToNothingIsFollowedByAnotherLook() = runBlocking {
        app.server.family = Shahs.seenBy(Shahs.priya)
        families.refresh()
        app.graph.guardianFeed.open = false   // no topic to fall back on, so that the test stays off the network
        suspend fun look(now: Boolean) = androidx.work.testing.TestListenableWorkerBuilder<LookWorker>(app).setInputData(androidx.work.workDataOf("now" to now)).build().doWork()
        app.server.trouble = Trouble.OFFLINE
        assertEquals(androidx.work.ListenableWorker.Result.retry(), look(now = true))
        app.server.trouble = Trouble.OFFLINE
        assertEquals("there is one every quarter of an hour anyway", androidx.work.ListenableWorker.Result.success(), look(now = false))
        assertEquals(androidx.work.ListenableWorker.Result.success(), look(now = true))
    }

    /** A look at the server can still be under way when somebody taps something. Its answer is about how things were before. */
    @Test
    fun anOldAnswerDoesNotUndoWhatSomebodyJustDid() = runBlocking {
        suspend fun whileLooking(act: suspend () -> Unit) {
            families.refresh()
            val answer = CompletableDeferred<Unit>()
            app.server.slow = answer
            val look = launch { families.lookForAlerts() }
            while (app.server.slow != null) yield()
            act()
            answer.complete(Unit)
            look.join()
        }
        app.server.family = Shahs.seenBy(Shahs.sam)
        whileLooking { families.share(false) }
        assertFalse(kept()!!.sharing)
        app.server.family = Shahs.seenBy(Shahs.priya)
        whileLooking { families.signOut() }
        assertNull(kept())
        assertFalse("and nobody tells this phone any more", app.graph.guardianFeed.open)
    }

    @Test
    fun deletingTheAccountLeavesTheFamilyFirst() = runBlocking {
        app.server.family = Shahs.seenBy(Shahs.sam)
        families.refresh()
        app.server.trouble = Trouble.OFFLINE
        try {
            families.deleteAccount()
            fail("the server could not be reached")
        } catch (_: FamilyException) {
        }
        assertTrue("so nothing is half done", app.account.calls.isEmpty() && kept() != null)
        families.deleteAccount()
        assertEquals(listOf("leave", "delete"), listOf(app.server.calls.last(), app.account.calls.last()))
        assertNull(kept())
    }

    @Test
    fun somebodyWhoIsRemovedIsOut() = runBlocking {
        app.server.family = Shahs.seenBy(Shahs.priya)
        families.refresh()
        app.server.family = null
        families.lookForAlerts()
        assertNull(kept())
        assertFalse(app.graph.guardianFeed.open)
    }

    @Test
    fun withoutAFamilyNothingStartsByItself() {
        assertTrue(app.server.calls.isEmpty() && app.account.calls.isEmpty())
        assertFalse("no account is asked for", app.account.known)
        assertFalse(app.getSharedPreferences("account", Context.MODE_PRIVATE).contains("known"))
    }

    private companion object {
        /** What the server says to somebody without a family. */
        const val NOBODY = """{"family":null,"alerts":[],"invites":[]}"""
    }
}
