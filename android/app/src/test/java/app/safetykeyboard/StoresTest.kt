package app.safetykeyboard

import androidx.test.core.app.ApplicationProvider
import app.safetykeyboard.data.AlertState
import app.safetykeyboard.data.AlertStore
import app.safetykeyboard.data.OwnWords
import app.safetykeyboard.data.PeopleStore
import app.safetykeyboard.data.Sealer
import app.safetykeyboard.data.StatsStore
import app.safetykeyboard.data.Vault
import app.safetykeyboard.detect.Action
import app.safetykeyboard.detect.Label
import app.safetykeyboard.detect.RiskStore
import app.safetykeyboard.detect.Source
import app.safetykeyboard.detect.Verdict
import java.io.File
import java.security.ProviderException
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StoresTest {
    @get:Rule val folder = TemporaryFolder()
    private val vault by lazy { Vault(folder.root, MemorySealer()) }

    @Test
    fun theVaultKeepsWordsUnreadable() {
        assertTrue(vault.write("a", Sample.BANK))
        assertEquals(Sample.BANK, vault.read("a"))
        val onDisk = File(folder.root, "a").readBytes().decodeToString()
        assertFalse("bank" in onDisk)
    }

    @Test
    fun theVaultNoticesTampering() {
        vault.write("a", "secret")
        val file = File(folder.root, "a")
        file.writeBytes(file.readBytes().also { it[it.lastIndex]++ })
        assertNull(vault.read("a"))
        assertFalse(file.exists())
        vault.write("b", "secret")
        assertNull("another phone has another key", Vault(folder.root, MemorySealer()).read("b"))
    }

    /** A Keystore that can stop answering, as real ones sometimes do. */
    private class Moody(private val inner: MemorySealer = MemorySealer()) : Sealer {
        var broken: RuntimeException? = null
        override fun seal(plain: ByteArray) = broken?.let { throw it } ?: inner.seal(plain)
        override fun open(sealed: ByteArray) = broken?.let { throw it } ?: inner.open(sealed)
    }

    @Test
    fun aKeystoreThatStopsAnsweringLosesNothing() = runTest {
        val sealer = Moody()
        val moody = Vault(folder.root, sealer)
        PeopleStore(moody, this).save(Sample.people[0])
        testScheduler.advanceUntilIdle()

        sealer.broken = ProviderException("Keystore is not available")
        val store = PeopleStore(moody, this)
        assertTrue(store.loaded().isEmpty())
        store.save(Sample.people[1])
        testScheduler.advanceUntilIdle()
        assertEquals("shown for now", 1, store.items.value.size)

        sealer.broken = null
        store.save(Sample.people[2])
        testScheduler.advanceUntilIdle()
        assertEquals(Sample.people.take(3).map { it.name }, PeopleStore(moody, this).loaded().map { it.name })
    }

    @Test
    fun historyCanBeClearedEvenWhenItCannotBeRead() = runTest {
        val sealer = Moody()
        val moody = Vault(folder.root, sealer)
        AlertStore(moody, this) { Sample.NOW }.add(Sample.bank)
        testScheduler.advanceUntilIdle()
        sealer.broken = ProviderException("Keystore is not available")
        AlertStore(moody, this) { Sample.NOW }.clear()
        testScheduler.advanceUntilIdle()
        assertFalse(File(folder.root, "alerts").exists())
    }

    @Test
    fun alertsSurviveARestart() = runTest {
        val store = AlertStore(vault, this) { Sample.NOW }
        Sample.alerts.reversed().forEach(store::add)
        store.mark("parcel", AlertState.BLOCKED)
        testScheduler.advanceUntilIdle()
        val again = AlertStore(vault, this) { Sample.NOW }.loaded()
        assertEquals(listOf("bank", "parcel", "chat"), again.map { it.id })
        assertEquals(Sample.bank, again.first())
        assertEquals(AlertState.BLOCKED, again[1].state)
    }

    @Test
    fun alertsAreForgottenAfterThirtyDays() = runTest {
        var now = Sample.NOW
        AlertStore(vault, this) { now }.add(Sample.bank)
        testScheduler.advanceUntilIdle()
        now += 29 * 86_400_000L
        assertEquals(1, AlertStore(vault, this) { now }.loaded().size)
        now += 2 * 86_400_000L
        assertEquals(0, AlertStore(vault, this) { now }.loaded().size)
    }

    @Test
    fun clearingLeavesNoFile() = runTest {
        val store = AlertStore(vault, this) { Sample.NOW }
        store.add(Sample.bank)
        testScheduler.advanceUntilIdle()
        assertTrue(File(folder.root, "alerts").exists())
        store.clear()
        testScheduler.advanceUntilIdle()
        assertFalse(File(folder.root, "alerts").exists())
    }

    @Test
    fun peopleCanBeChangedAndRemoved() = runTest {
        val store = PeopleStore(vault, this)
        Sample.people.forEach(store::save)
        store.save(Sample.people[1].copy(name = "Grandpa"))
        store.remove("3")
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("Mum", "Grandpa", "Auntie Sarah"), PeopleStore(vault, this).loaded().map { it.name })
    }

    @Test
    fun aNewWordIsKeptTheSecondTime() = runTest {
        val store = OwnWords(vault, this)
        store.used("florbina", exact = false)
        testScheduler.advanceUntilIdle()
        assertFalse("nothing is written for a word that was typed once", File(folder.root, "words").exists())
        store.used("Florbina")
        store.used("teh", sure = true)
        testScheduler.advanceUntilIdle()
        assertFalse("Florbina" in File(folder.root, "words").readText())
        assertEquals(listOf("teh", "Florbina"), OwnWords(vault, this).loaded().map { it.word })
        repeat(20) { store.used("florbina", exact = false) }
        testScheduler.advanceUntilIdle()
        assertEquals("written as it was in the middle of a sentence", OwnWords.Word("Florbina", 6), store.byKey["florbina"])
        repeat(600) { store.used("word" + "abcdefghij"[it / 100] + "abcdefghij"[it / 10 % 10] + "abcdefghij"[it % 10], sure = true) }
        testScheduler.advanceUntilIdle()
        assertEquals("the oldest make room", 500, store.items.value.size)
        store.clear()
        testScheduler.advanceUntilIdle()
        assertFalse(File(folder.root, "words").exists())
        assertEquals(emptyMap<String, OwnWords.Word>(), store.byKey)
    }

    @Test
    fun countsGoByDay() {
        var today = LocalDate.of(2025, 5, 14)
        val stats = StatsStore(ApplicationProvider.getApplicationContext()) { today }
        repeat(3) { stats.addChecked() }
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 3), stats.week.value.map { it.checked })
        today = today.plusDays(1)
        stats.refresh()
        assertEquals(listOf(0, 0, 0, 0, 0, 3, 0), stats.week.value.map { it.checked })
        today = today.plusDays(8)
        stats.addChecked()
        assertEquals(1, stats.week.value.sumOf { it.checked })
    }

    @Test
    fun theKeyboardForgetsARiskAfterHalfAnHour() {
        val verdict = Verdict(Label.FINANCIAL, .9, listOf("asks for money"), Action.WARN, Source.RULES)
        RiskStore.put("chat", RiskStore.Risk(verdict, "x", "id", 1_000))
        assertNotNull(RiskStore.get("chat", 1_000 + 29 * 60_000))
        assertNull(RiskStore.get("other", 1_000))
        assertNull(RiskStore.get("chat", 1_000 + 31 * 60_000))
    }
}
