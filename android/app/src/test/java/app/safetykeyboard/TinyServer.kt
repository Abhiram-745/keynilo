package app.safetykeyboard

import java.io.DataInputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/** Just enough of a web server to test a download or a question to the family server. One request per connection. */
class TinyServer(private val answer: (Exchange) -> Unit) : AutoCloseable {
    class Exchange(private val socket: Socket) {
        private val input = socket.getInputStream()
        private val lines = generateSequence(::line).takeWhile { it.isNotEmpty() }.toList()
        val method = lines.firstOrNull()?.substringBefore(' ').orEmpty()
        val path = lines.firstOrNull()?.split(' ')?.getOrNull(1).orEmpty()

        /** Names in lower case. */
        val headers = lines.drop(1).associate { it.substringBefore(':').lowercase() to it.substringAfter(':').trim() }
        val body = String(ByteArray(headers["content-length"]?.toInt() ?: 0).also { DataInputStream(input).readFully(it) })
        private val reply = StringBuilder()

        /** Not with a reader: that would swallow the start of the body as well. */
        private fun line() = generateSequence { input.read().takeIf { it >= 0 && it != '\n'.code }?.toChar() }.joinToString("").trimEnd('\r')

        fun reply(code: Int, text: String) = text.toByteArray().let {
            start(code, it.size.toLong())
            write(it)
        }

        fun header(name: String, value: String) {
            reply.append("$name: $value\r\n")
        }

        fun start(code: Int, length: Long = 0) = write("HTTP/1.1 $code x\r\nContent-Length: $length\r\nConnection: close\r\n$reply\r\n".toByteArray())

        fun write(bytes: ByteArray, from: Int = 0, count: Int = bytes.size) = socket.getOutputStream().run {
            write(bytes, from, count)
            flush()
        }
    }

    private val listener = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
    val port: Int get() = listener.localPort

    private val worker = thread(isDaemon = true) {
        while (!listener.isClosed) runCatching { listener.accept().use { answer(Exchange(it)) } }   // the client may hang up
    }

    /** Waits for the thread as well. Until it has let go, a closed server can still let one more guest in. */
    override fun close() {
        listener.close()
        worker.join(5_000)
    }
}
