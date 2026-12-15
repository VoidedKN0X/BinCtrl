package com.vknxworks.binctrl.data.api

import com.vknxworks.binctrl.data.model.Fraction
import com.vknxworks.binctrl.data.model.GuideFraction
import com.vknxworks.binctrl.data.model.GuideNode
import com.vknxworks.binctrl.data.model.Names
import com.vknxworks.binctrl.data.model.Organisation
import com.vknxworks.binctrl.data.model.Point
import com.vknxworks.binctrl.data.model.arr
import com.vknxworks.binctrl.data.model.bool
import com.vknxworks.binctrl.data.model.collectionsFrom
import com.vknxworks.binctrl.data.model.get
import com.vknxworks.binctrl.data.model.long
import com.vknxworks.binctrl.data.model.obj
import com.vknxworks.binctrl.data.model.str
import com.vknxworks.binctrl.data.model.at
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.time.LocalDate
import java.util.Locale

/** Why a request failed, in a form the screens turn into words. */
enum class ApiProblem { NOT_FOUND, BUSY, SERVER, TOO_BIG, TIMEOUT, OFFLINE, NETWORK, BAD_DATA }

class ApiException(val problem: ApiProblem, val code: Int = 0) : IOException(problem.name)

/**
 * A postcode with one of its places ("8800 Rumbeke"): the API keeps one id per postcode, so every place of a
 * postcode shares it; the place you pick is what the address shows.
 */
data class Zipcode(
    /** The API's id ("8800-36015"). */
    val id: String,
    val code: String,
    /** The place ("Rumbeke"). */
    val city: Names,
    /** The municipality it belongs to ("Roeselare"). */
    val municipality: Names = Names(),
) {
    /** The municipality, when it isn't the place itself ("Roeselare" under "8800 Rumbeke"). */
    val municipalityLine: String
        get() {
            val c = city.get()
            val m = municipality.get()
            return if (m.isEmpty() || Places.fold(c) == Places.fold(m)) "" else m
        }
}

/** A street in a postcode. */
data class Street(val id: String, val name: Names)

/**
 * The Recycle! API of Fost Plus, as the recycleapp.be web app uses it: public, read only, no account and no key
 * (only the `x-consumer` header the web app sends). Postcodes, streets, the collections of an address, its
 * fractions and sorting guide, recycling parks and other collection points, and the waste company. Logos and
 * pictures come from assets.recycleapp.be. HTTPS only, answers capped in size, the same requests as BinCtrl
 * for Linux (src/api.rs).
 *
 * [testBase] (unit tests only): "http://127.0.0.1:PORT" sends every request there instead, the path starting
 * with the real host's name.
 */
class RecycleApi(private val userAgent: String, private val testBase: String? = null) {
    init {
        require(testBase == null || testBase.startsWith("http://127.0.0.1") || testBase.startsWith("http://localhost"))
    }

    private val json = Json { ignoreUnknownKeys = true }

    private fun url(host: String, pathAndQuery: String): String =
        if (testBase != null) "$testBase/$host$pathAndQuery" else "https://$host$pathAndQuery"

    /** Status and body of one request, the body cut off (as an error) past [max] bytes. */
    private fun request(u: String, post: Boolean, max: Int, jsonAccept: Boolean): Pair<Int, ByteArray> {
        val conn = try {
            URL(u).openConnection() as HttpURLConnection
        } catch (e: Exception) {
            throw ApiException(ApiProblem.NETWORK)
        }
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 40_000
            conn.instanceFollowRedirects = true
            conn.useCaches = false
            conn.setRequestProperty("User-Agent", userAgent)
            if (jsonAccept) {
                conn.setRequestProperty("Accept", "application/json")
                conn.setRequestProperty("x-consumer", CONSUMER)
            }
            if (post) {
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setFixedLengthStreamingMode(0)
                conn.outputStream.close()
            }
            val status = conn.responseCode
            if (conn.contentLengthLong > max) throw ApiException(ApiProblem.TOO_BIG)
            val stream = (if (status >= 400) conn.errorStream else conn.inputStream) ?: return status to ByteArray(0)
            val out = java.io.ByteArrayOutputStream()
            stream.use { input ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > max) throw ApiException(ApiProblem.TOO_BIG)
                }
            }
            return status to out.toByteArray()
        } catch (e: ApiException) {
            throw e
        } catch (e: SocketTimeoutException) {
            throw ApiException(ApiProblem.TIMEOUT)
        } catch (e: UnknownHostException) {
            throw ApiException(ApiProblem.OFFLINE)
        } catch (e: ConnectException) {
            throw ApiException(ApiProblem.OFFLINE)
        } catch (e: Exception) {
            throw ApiException(ApiProblem.NETWORK)
        } finally {
            conn.disconnect()
        }
    }

    private fun call(post: Boolean, pathAndQuery: String): JsonElement {
        val (status, body) = request(url(HOST, "$BASE$pathAndQuery"), post, MAX_BYTES, jsonAccept = true)
        if (status !in 200..299) {
            throw ApiException(
                when (status) {
                    404 -> ApiProblem.NOT_FOUND
                    429 -> ApiProblem.BUSY
                    else -> ApiProblem.SERVER
                },
                status,
            )
        }
        val text = String(body, Charsets.UTF_8)
        // The parser takes a bare word as a value; an HTML error page is not JSON.
        val first = text.trimStart('\uFEFF', ' ', '\n', '\r', '\t').firstOrNull()
        if (first == null || first !in "{[\"-0123456789tfn") throw ApiException(ApiProblem.BAD_DATA)
        return try {
            json.parseToJsonElement(text)
        } catch (e: Exception) {
            throw ApiException(ApiProblem.BAD_DATA)
        }
    }

    private fun items(v: JsonElement): List<JsonElement> = v["items"].arr

    private fun zipcodeAnswer(code: String): JsonElement = call(false, "/zipcodes?q=${enc(code)}")

    /**
     * The postcode step's search: a postcode ("8800", "88"), a postcode with a place ("8800 Rumbeke") or a place's
     * name ("Rumbeke", "Liège"). The API only searches by number: names are looked up in the bundled list of
     * places ([Places]) first, then their postcodes (at most a few, at the same time) asked of Recycle!.
     */
    fun zipcodes(q: String): List<Zipcode> = when (val query = Places.parse(q)) {
        is Places.Query.Number -> zipcodeRows(zipcodeAnswer(query.digits))
        is Places.Query.CodeAndName -> {
            val rows = zipcodeRows(zipcodeAnswer(query.code), query.code)
            if (Places.fold(query.name).isEmpty()) rows else rowsNamed(rows, query.name)
        }
        is Places.Query.Name -> {
            val codes = Places.lookup(query.name)
            val answers = runBlocking(Dispatchers.IO) {
                codes.map { code -> async { code to runCatching { zipcodeAnswer(code) } } }.awaitAll()
            }
            val hits = answers.mapNotNull { (code, r) -> r.getOrNull()?.let { code to it } }
            if (hits.isEmpty()) answers.firstNotNullOfOrNull { it.second.exceptionOrNull() }?.let { throw it }
            nameRows(hits, query.name)
        }
    }

    /** Streets in postcode [zipcodeId] matching [q]. */
    fun streets(q: String, zipcodeId: String): List<Street> {
        val v = call(true, "/streets?q=${enc(q.trim())}&zipcodes=${enc(zipcodeId)}")
        val out = items(v)
            .filter { it["deleted"].bool != true }
            .mapNotNull { s ->
                val id = s["id"].str ?: return@mapNotNull null
                Street(id, Names.from(s["names"] ?: s["name"]))
            }
        // Neighbours with the same id once.
        val res = mutableListOf<Street>()
        for (s in out) if (res.lastOrNull()?.id != s.id) res += s
        return res
    }

    private fun addressQuery(zipcodeId: String, streetId: String, house: String) =
        "zipcodeId=${enc(zipcodeId)}&streetId=${enc(streetId)}&houseNumber=${enc(house.trim())}"

    /** The collections (and events) of an address from [from] to [until], every page, and their fractions. */
    fun collections(zipcodeId: String, streetId: String, house: String, from: LocalDate, until: LocalDate): Pair<List<com.vknxworks.binctrl.data.model.Collection>, Map<String, Fraction>> {
        val all = mutableListOf<JsonElement>()
        var page = 1
        while (true) {
            val v = call(false, "/collections?${addressQuery(zipcodeId, streetId, house)}&fromDate=$from&untilDate=$until&size=100&page=$page")
            all += items(v)
            val pages = v["pages"].long ?: 1
            if (page >= pages || page >= 20) break
            page++
        }
        val fractions = sortedMapOf<String, Fraction>()
        val c = collectionsFrom(all, fractions)
        return c to fractions
    }

    /** The address's fractions with the sorting guide. */
    fun guide(zipcodeId: String, streetId: String, house: String): List<GuideFraction> {
        val v = call(false, "/fractions?${addressQuery(zipcodeId, streetId, house)}&size=100")
        return items(v)
            .mapNotNull { f -> Fraction.from(f)?.let { GuideFraction(it, f["variations"].arr.map { n -> GuideNode.from(n) }) } }
            .sortedBy { it.fraction.name.get().lowercase() }
    }

    private fun points(v: JsonElement): List<Point> =
        items(v).filter { it["active"].bool != false && it["deleted"].bool != true }.mapNotNull { Point.from(it) }

    /** The recycling parks for a postcode. */
    fun parks(zipcodeId: String, lang: String): List<Point> =
        points(call(false, "/collection-points/recycling-parks?zipcode=${enc(zipcodeId)}&size=100&language=$lang"))

    /** Other collection points of [typeId] in a box (south-west, north-east corners as lat, lon). */
    fun points(typeId: String, swLat: Double, swLon: Double, neLat: Double, neLon: Double): List<Point> {
        fun f(d: Double) = String.format(Locale.ROOT, "%.5f", d)
        return points(call(false, "/collection-points?bottomLeftLongitude=${f(swLon)}&bottomLeftLatitude=${f(swLat)}&topRightLongitude=${f(neLon)}&topRightLatitude=${f(neLat)}&size=200&types=$typeId"))
    }

    /** The waste company that collects at a postcode. */
    fun organisation(zipcodeId: String): Organisation? = Organisation.from(call(false, "/organisations/${enc(zipcodeId)}").obj)

    /** A logo or picture from assets.recycleapp.be ("public/…png"): PNG or JPEG bytes. */
    fun asset(path: String): ByteArray {
        if (!validAssetPath(path)) throw ApiException(ApiProblem.BAD_DATA)
        val (status, body) = request(url(ASSETS, "/$path"), post = false, max = MAX_IMAGE, jsonAccept = false)
        if (status !in 200..299) throw ApiException(ApiProblem.SERVER, status)
        return body
    }

    companion object {
        const val HOST = "api.fostplus.be"
        const val BASE = "/recyclecms/public/v1"
        const val ASSETS = "assets.recycleapp.be"
        const val CONSUMER = "recycleapp.be"
        const val MAX_BYTES = 16 * 1024 * 1024
        const val MAX_IMAGE = 2 * 1024 * 1024

        /** The types of other collection points (the API knows them by these ids). */
        const val GLASS = "5d610b87162c063cc0400102"
        const val BATTERIES = "5d610b87162c063cc0400103"
        const val THRIFT = "5d610b87162c063cc0400104"

        fun validAssetPath(path: String): Boolean =
            path.isNotEmpty() && path.length < 300 && !path.contains("..") && path.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it in "/-_.@" }

        /** Percent-encodes a query value. */
        fun enc(s: String): String {
            val o = StringBuilder()
            for (b in s.toByteArray(Charsets.UTF_8)) {
                val c = b.toInt() and 0xFF
                val ch = c.toChar()
                if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '-' || ch == '_' || ch == '.' || ch == '~') o.append(ch)
                else o.append("%%%02X".format(c))
            }
            return o.toString()
        }
    }
}

/**
 * One row per place of every postcode in a /zipcodes answer (8800: Roeselare, then Beveren, Oekene, Rumbeke), only
 * postcode [code] if given; postcodes Recycle! doesn't serve are left out.
 */
fun zipcodeRows(v: JsonElement, code: String? = null): List<Zipcode> {
    val out = mutableListOf<Zipcode>()
    for (z in v["items"].arr) {
        if (z["available"].bool == false) continue
        val id = z["id"].str ?: continue
        val c = z["code"].str ?: continue
        if (code != null && code != c) continue
        val municipality = Names.from(z["city"]["names"])
        val names = z["names"].arr.map { Names.from(it) }.filter { !it.isEmpty() }.ifEmpty { listOf(municipality) }
        fun main(n: Names) = !municipality.isEmpty() && n == municipality
        names.sortedWith(compareBy({ !main(it) }, { Places.fold(it.get()) }))
            .distinctBy { Places.fold(it.get()) }
            .forEach { out += Zipcode(id, c, it, municipality) }
    }
    // Sorted by postcode; a postcode's places stay together, its municipality first.
    return out.sortedBy { it.code }
}

/** How well a row's place matches the name [q] (folded), in any of its languages. */
private fun rowRank(z: Zipcode, q: String): Int? = z.city.map.values.mapNotNull { Places.rank(Places.fold(it), q) }.minOrNull()

/**
 * The rows of [rows] whose place matches the name [q], best first; if none does (a hamlet Recycle! doesn't list, a
 * name in another language), the municipality's rows.
 */
fun rowsNamed(rows: List<Zipcode>, q: String): List<Zipcode> {
    val f = Places.fold(q)
    val hit = rows.withIndex().mapNotNull { (i, z) -> rowRank(z, f)?.let { Triple(it, i, z) } }
    if (hit.isEmpty()) return rows.filter { it.municipalityLine.isEmpty() }
    return hit.sortedWith(compareBy({ it.first }, { it.second })).map { it.third }
}

/** The rows for a name from the answers for its postcodes (in the order [Places.lookup] ranked them): the places that match it, the best matches first. */
fun nameRows(answers: List<Pair<String, JsonElement>>, name: String): List<Zipcode> {
    val f = Places.fold(name)
    return answers.withIndex()
        .flatMap { (i, a) -> rowsNamed(zipcodeRows(a.second, a.first), name).map { Triple(rowRank(it, f) ?: 4, i, it) } }
        .sortedWith(compareBy({ it.first }, { it.second }))
        .map { it.third }
}
