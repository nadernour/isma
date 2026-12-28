package app.isma

import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import mockwebserver3.SocketEffect
import okio.Buffer

enum class Trouble {
    CONNECTION_LOST_HALFWAY,
    SERVER_ERROR,
    MISSING_FILE,
    RANGES_NOT_SUPPORTED,
    LARGER_THAN_THE_PHONE,
    SLOW,
}

/** A server on the phone. It has the same short recitation of tones for every surah. */
class RecitationServer {
    val archive: ByteArray by lazy {
        val testContext = InstrumentationRegistry.getInstrumentation().context
        testContext.assets.open("recitation.zip").readBytes()
    }

    val url: String by lazy {
        val server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = respond(request)
        }
        runBlocking(Dispatchers.IO) { server.start() }
        "http://127.0.0.1:${server.port}/"
    }

    /** What goes wrong with the next requests. After that the server works normally. */
    val troubles = ConcurrentLinkedQueue<Trouble>()

    /** The first byte that each request asked for. */
    val requestedStarts = CopyOnWriteArrayList<Int>()

    val requestedPaths = CopyOnWriteArrayList<String>()

    private fun respond(request: RecordedRequest): MockResponse {
        requestedPaths += request.url.encodedPath
        val start = request.headers["Range"].orEmpty().removeSurrounding("bytes=", "-").toInt()
        requestedStarts += start
        val trouble = troubles.poll()
        return when {
            trouble == Trouble.SERVER_ERROR -> MockResponse.Builder().code(500).build()
            trouble == Trouble.MISSING_FILE -> MockResponse.Builder().code(404).build()
            trouble == Trouble.RANGES_NOT_SUPPORTED -> content(status = 200, start = 0).build()
            trouble == Trouble.LARGER_THAN_THE_PHONE -> content(status = 200, start = 0)
                .setHeader("Content-Length", Long.MAX_VALUE / 2)
                .build()
            trouble == Trouble.SLOW -> content(status = 206, start).headersDelay(4, TimeUnit.SECONDS).build()
            start >= archive.size -> MockResponse.Builder().code(416).build()
            trouble == Trouble.CONNECTION_LOST_HALFWAY ->
                content(status = 206, start).onResponseBody(SocketEffect.CloseSocket()).build()
            else -> content(status = 206, start).build()
        }
    }

    private fun content(status: Int, start: Int): MockResponse.Builder {
        val body = Buffer().write(archive, start, archive.size - start)
        return MockResponse.Builder().code(status).body(body)
    }
}
