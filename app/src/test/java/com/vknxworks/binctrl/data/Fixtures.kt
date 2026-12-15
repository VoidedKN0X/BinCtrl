package com.vknxworks.binctrl.data

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicReference

/** The recorded Recycle! answers (BinCtrl-Linux's src/fuzz-fixtures). */
object Fixtures {
    fun text(name: String): String =
        requireNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/$name.json")) { "no fixture $name" }.readBytes().toString(Charsets.UTF_8)
}

/** One request the mock server saw. */
data class Seen(val method: String, val path: String, val query: String, val consumer: String?)

/**
 * A tiny HTTP server on 127.0.0.1 for the API tests: answers with [answer] (status, body), or the fixture whose
 * name matches the path, and remembers the requests.
 */
class MockServer : AutoCloseable {
    val seen = mutableListOf<Seen>()
    val answer = AtomicReference<((Seen) -> Pair<Int, ByteArray>)?>(null)
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)

    val base: String get() = "http://127.0.0.1:${server.address.port}"

    init {
        server.createContext("/") { ex ->
            val s = Seen(ex.requestMethod, ex.requestURI.rawPath, ex.requestURI.rawQuery.orEmpty(), ex.requestHeaders.getFirst("x-consumer"))
            synchronized(seen) { seen += s }
            val (status, body) = answer.get()?.invoke(s) ?: byPath(s.path)
            if (status == 204) {
                ex.sendResponseHeaders(204, -1)
            } else {
                ex.sendResponseHeaders(status, if (body.isEmpty()) -1 else body.size.toLong())
                if (body.isNotEmpty()) ex.responseBody.use { it.write(body) }
            }
            ex.close()
        }
        server.start()
    }

    private fun byPath(path: String): Pair<Int, ByteArray> {
        val name = when {
            path.endsWith("/zipcodes") -> "zipcodes"
            path.endsWith("/streets") -> "streets"
            path.endsWith("/collections") -> "collections"
            path.endsWith("/fractions") -> "fractions"
            path.endsWith("/recycling-parks") -> "collection_points_recycling_parks"
            path.contains("/organisations/") -> "organisations_9000_44021"
            else -> return 404 to "{}".toByteArray()
        }
        return 200 to Fixtures.text(name).toByteArray()
    }

    override fun close() = server.stop(0)
}
