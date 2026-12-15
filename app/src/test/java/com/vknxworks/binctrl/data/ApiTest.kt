package com.vknxworks.binctrl.data

import com.vknxworks.binctrl.data.api.ApiException
import com.vknxworks.binctrl.data.api.ApiProblem
import com.vknxworks.binctrl.data.api.RecycleApi
import com.vknxworks.binctrl.data.guide.Guide
import com.vknxworks.binctrl.data.model.AddressData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.LocalDate

/** The API against a local server with recorded answers (BinCtrl-Linux's fuzz fixtures). */
class ApiTest {
    private fun <T> with(f: (MockServer, RecycleApi) -> T): T = MockServer().use { m -> f(m, RecycleApi("BinCtrl/test", m.base)) }

    @Test
    fun recordedAnswers() = with { m, api ->
        val z = api.zipcodes("9000")
        assertEquals(1, z.size)
        assertEquals("9000-44021", z[0].id)
        assertEquals("Gand", z[0].city.getIn("fr"))
        val s = api.streets("Veldstraat", "9000-44021")
        assertEquals("https://data.vlaanderen.be/id/straatnaam-71854", s.single().id)
        val (cols, fractions) = api.collections("9000-44021", s[0].id, "1", LocalDate.of(2026, 12, 1), LocalDate.of(2027, 2, 1))
        assertEquals(29, cols.size)
        assertTrue(cols.all { it.fraction in fractions })
        assertTrue(cols.zipWithNext().all { (a, b) -> a.date <= b.date })
        val guide = api.guide("9000-44021", s[0].id, "1")
        assertTrue(guide.isNotEmpty())
        assertTrue(guide.any { Guide.countLeaves(it) > 1 })
        val parks = api.parks("9000-44021", "nl")
        assertTrue(parks.isNotEmpty())
        val org = api.organisation("9000-44021")!!
        assertEquals("IVAGO", org.name)
        assertEquals("09 240 81 11", org.phone)
        // The requests: the web app's consumer header, the right paths and queries.
        val seen = m.seen.toList()
        assertTrue(seen.all { it.consumer == "recycleapp.be" })
        assertTrue(seen.all { it.path.startsWith("/api.fostplus.be/recyclecms/public/v1/") })
        assertEquals("POST", seen.first { it.path.endsWith("/streets") }.method)
        val q = seen.first { it.path.endsWith("/collections") }.query
        assertTrue(q, q.contains("zipcodeId=9000-44021&streetId=https%3A%2F%2Fdata.vlaanderen.be%2Fid%2Fstraatnaam-71854&houseNumber=1&fromDate=2026-12-01&untilDate=2027-02-01&size=100&page=1"))
        // A search finds something in the real guide.
        val (yes, _) = Guide.search(AddressData(guide = guide), "glas")
        assertTrue(yes.isNotEmpty())
    }

    @Test
    fun pages() = with { m, api ->
        m.answer.set { s ->
            val page = Regex("page=(\\d+)").find(s.query)!!.groupValues[1].toInt()
            200 to """{"pages":3,"items":[{"id":"c$page","type":"collection","timestamp":"2026-12-0${page}T00:00:00.000Z","fraction":{"id":"f","name":{"nl":"PMD"}}}]}""".toByteArray()
        }
        val (cols, _) = api.collections("z", "s", "1", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))
        assertEquals(listOf("c1", "c2", "c3"), cols.map { it.id })
        // A server that claims endless pages: at most 20.
        m.answer.set { 200 to """{"pages":1000,"items":[]}""".toByteArray() }
        m.seen.clear()
        api.collections("z", "s", "1", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))
        assertEquals(20, m.seen.size)
    }

    @Test
    fun failures() = with { m, api ->
        fun expect(status: Int, body: String, problem: ApiProblem) {
            m.answer.set { status to body.toByteArray() }
            try {
                api.zipcodes("9000")
                fail("no failure for $status $body")
            } catch (e: ApiException) {
                assertEquals("$status $body", problem, e.problem)
            }
        }
        expect(404, "{}", ApiProblem.NOT_FOUND)
        expect(429, "{}", ApiProblem.BUSY)
        expect(500, "<html>", ApiProblem.SERVER)
        expect(200, "<html>oops</html>", ApiProblem.BAD_DATA)
        expect(200, "{", ApiProblem.BAD_DATA)
        m.answer.set { 200 to ByteArray(RecycleApi.MAX_BYTES + 10) { ' '.code.toByte() } }
        try {
            api.zipcodes("9000")
            fail("too big accepted")
        } catch (e: ApiException) {
            assertEquals(ApiProblem.TOO_BIG, e.problem)
        }
        // Nothing listening.
        val dead = RecycleApi("t", "http://127.0.0.1:9")
        try {
            dead.zipcodes("9000")
            fail()
        } catch (e: ApiException) {
            assertEquals(ApiProblem.OFFLINE, e.problem)
        }
    }

    @Test
    fun assetsAndEncoding() = with { m, api ->
        m.answer.set { s -> (if (s.path == "/assets.recycleapp.be/public/x@2x.png") 200 else 404) to byteArrayOf(1, 2, 3) }
        assertEquals(3, api.asset("public/x@2x.png").size)
        for (bad in listOf("", "../etc/passwd", "public/a b.png", "http://x/y.png")) {
            try {
                api.asset(bad)
                fail("asset $bad")
            } catch (e: ApiException) {
                assertEquals(ApiProblem.BAD_DATA, e.problem)
            }
        }
        assertEquals("a%20b%2Fc%C3%A9~", RecycleApi.enc("a b/cé~"))
    }

    @Test
    fun onlyLocalTestBase() {
        try {
            RecycleApi("t", "http://example.com")
            fail()
        } catch (_: IllegalArgumentException) {
        }
    }
}
