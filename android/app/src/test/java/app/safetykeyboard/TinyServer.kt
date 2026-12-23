package app.safetykeyboard

import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/** Just enough of a web server to test a download. One request per connection. */
class TinyServer(private val answer: (Exchange) -> Unit) : AutoCloseable {
    class Exchange(private val socket: Socket) {
        private val lines = generateSequence(socket.getInputStream().bufferedReader()::readLine).takeWhile { it.isNotEmpty() }.toList()
        val path = lines.firstOrNull()?.split(' ')?.getOrNull(1).orEmpty()

        /** Names in lower case. */
        val headers = lines.drop(1).associate { it.substringBefore(':').lowercase() to it.substringAfter(':').trim() }
        private val reply = StringBuilder()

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

    init {
        thread(isDaemon = true) {
            while (!listener.isClosed) runCatching { listener.accept().use { answer(Exchange(it)) } }   // the client may hang up
        }
    }

    override fun close() = listener.close()
}
