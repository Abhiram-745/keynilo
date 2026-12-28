package app.safetykeyboard

import app.safetykeyboard.model.DownloadException
import app.safetykeyboard.model.Failure
import app.safetykeyboard.model.ModelDownloader
import app.safetykeyboard.model.ModelSpec
import app.safetykeyboard.TinyServer.Exchange
import java.io.File
import java.util.Random
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The download against a small web server on this computer. */
class ModelDownloaderTest {
    @get:Rule val folder = TemporaryFolder()
    private val model = ByteArray(1_000_000).also { Random(7).nextBytes(it) }
    private lateinit var server: TinyServer
    private val ranges = mutableListOf<String?>()
    private var reply: (Exchange) -> Unit = ::sendModel

    private val target get() = File(folder.root, "model.gguf")
    private val part get() = File(folder.root, "model.gguf.part")

    @Before
    fun start() {
        server = TinyServer { x ->
            ranges += x.headers["range"]
            reply(x)
        }
    }

    @After
    fun stop() = server.close()

    private fun sendModel(x: Exchange) = send(x, model)

    private fun send(x: Exchange, bytes: ByteArray) {
        val from = x.headers["range"]?.removePrefix("bytes=")?.removeSuffix("-")?.toInt() ?: 0
        if (from > 0) x.header("Content-Range", "bytes $from-${bytes.size - 1}/${bytes.size}")
        x.start(if (from > 0) 206 else 200, (bytes.size - from).toLong())
        x.write(bytes, from, bytes.size - from)
    }

    private fun sha(bytes: ByteArray) = ModelDownloader.sha256(folder.newFile().apply { writeBytes(bytes) })!!
    private fun spec() = ModelSpec("http://127.0.0.1:${server.port}/model", sha(model), model.size.toLong())
    private fun downloader(free: Long = Long.MAX_VALUE, https: Boolean = false) = ModelDownloader(spec(), target, { free }, https)
    private fun ModelDownloader.go(keepGoing: () -> Boolean = { true }) = run(keepGoing, {}, {})
    private fun failure(block: () -> Unit) = assertThrows(DownloadException::class.java) { block() }.failure

    @Test
    fun aDiskThatRefusesIsAFailureAndNotACrash() {
        part.mkdirs()   // nothing can be written to a folder
        assertEquals(Failure.DISK, failure { downloader().go() })
    }

    @Test
    fun downloadsChecksAndInstalls() {
        val seen = mutableListOf<Long>()
        assertTrue(downloader().run({ true }, { seen += it }, {}))
        assertArrayEquals(model, target.readBytes())
        assertFalse(part.exists())
        assertEquals(model.size.toLong(), seen.last())
        assertEquals(seen.sorted(), seen)
    }

    @Test
    fun carriesOnWhereItStopped() {
        var pieces = 0
        assertFalse(downloader().go { ++pieces < 5 })
        val kept = part.length()
        assertTrue("kept $kept", kept in 1 until model.size)
        assertFalse(target.exists())
        assertTrue(downloader().go())
        assertEquals(listOf(null, "bytes=$kept-"), ranges)
        assertArrayEquals(model, target.readBytes())
    }

    @Test
    fun carriesOnAfterTheConnectionDrops() {
        reply = { x ->
            x.start(200, model.size.toLong())
            x.write(model, 0, 400_000)
            // and hang up
        }
        assertEquals(Failure.NETWORK, failure { downloader().go() })
        assertTrue(part.length() > 0)
        reply = ::sendModel
        assertTrue(downloader().go())
        assertArrayEquals(model, target.readBytes())
    }

    @Test
    fun startsAgainWhenTheServerIgnoresTheRange() {
        part.writeBytes(ByteArray(300_000))   // zeros: wrong bytes, so keeping them would show
        reply = { x ->
            x.start(200, model.size.toLong())
            x.write(model)
        }
        assertTrue(downloader().go())
        assertArrayEquals(model, target.readBytes())
    }

    @Test
    fun neverInstallsADamagedFile() {
        reply = { x -> send(x, model.copyOf().also { it[500_000]++ }) }
        assertEquals(Failure.WRONG_FILE, failure { downloader().go() })
        assertFalse(target.exists())
        assertFalse(part.exists())
    }

    @Test
    fun throwsAwayAFileThatIsTooLong() {
        reply = { x -> send(x, model + model) }
        assertEquals(Failure.WRONG_FILE, failure { downloader().go() })
        assertFalse(target.exists())
        assertEquals(0L, part.length())
    }

    @Test
    fun recoversWhenTheServerSaysTheRangeIsWrong() {
        part.writeBytes(ByteArray(10))
        reply = { it.start(416) }
        assertEquals(Failure.SERVER, failure { downloader().go() })
        assertFalse(part.exists())
    }

    @Test
    fun followsRedirects() {
        reply = { x ->
            if ('?' !in x.path) {
                x.header("Location", "/model?signed=1")
                x.start(302)
            } else sendModel(x)
        }
        assertTrue(downloader().go())
        assertArrayEquals(model, target.readBytes())
    }

    @Test
    fun refusesPlainHttp() {
        assertEquals(Failure.SERVER, failure { downloader(https = true).go() })
        assertTrue(ranges.isEmpty())
    }

    @Test
    fun saysWhenThePhoneIsFull() {
        assertEquals(Failure.NO_SPACE, failure { downloader(free = 1_000_000).go() })
        assertTrue(ranges.isEmpty())
    }

    @Test
    fun saysWhenTheFileIsNotThere() {
        reply = { it.start(404) }
        assertEquals(Failure.SERVER, failure { downloader().go() })
        reply = { it.start(503) }
        assertEquals(Failure.NETWORK, failure { downloader().go() })
    }

    @Test
    fun tellsTheServerNothingAboutThePhone() {
        var headers = emptyMap<String, String>()
        reply = { x ->
            headers = x.headers
            sendModel(x)
        }
        downloader().go()
        assertEquals("SafetyKeyboard", headers["user-agent"])
        assertNull(headers["cookie"])
    }

    @Test
    fun knowsASha256() = assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", sha("abc".toByteArray()))
}
