package com.vknxworks.binctrl.data

import com.vknxworks.binctrl.data.addresses.Address
import com.vknxworks.binctrl.data.api.ApiException
import com.vknxworks.binctrl.data.api.RecycleApi
import com.vknxworks.binctrl.data.guide.Guide
import com.vknxworks.binctrl.data.model.AddressData
import com.vknxworks.binctrl.data.model.ParkStatus
import com.vknxworks.binctrl.data.remind.Kind
import com.vknxworks.binctrl.data.remind.Remind
import com.vknxworks.binctrl.data.settings.AppSettings
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import java.time.LocalDate

/**
 * Hostile server data (BinCtrl-Linux's fuzz_tests.rs): every Recycle! answer replaced by errors, rate limits,
 * broken bodies and recorded answers with fields made null, of the wrong type, huge or very long. Fetching,
 * parsing, the reminders, the parks and the calendar export must fail gracefully: an [ApiException] at most.
 */
class HostileTest {
    private class Rng(seed: Long) {
        private var s = (seed * -0x61c8864680b583ebL) or 1L
        fun next(): Long {
            s = s xor (s shl 13)
            s = s xor (s ushr 7)
            s = s xor (s shl 17)
            return s
        }
        fun below(n: Int): Int = if (n == 0) 0 else Math.floorMod(next(), n.toLong()).toInt()
    }

    private fun hostile(r: Rng, old: JsonElement): JsonElement = when (r.below(14)) {
        0 -> JsonNull
        1 -> JsonPrimitive("")
        2 -> JsonPrimitive("ﺍﻟﻄﻘﺲ 🌧️ ".repeat(200))
        3 -> JsonPrimitive(-1)
        4 -> JsonPrimitive(Long.MAX_VALUE)
        5 -> JsonPrimitive(Long.MIN_VALUE)
        6 -> JsonPrimitive(1e300)
        7 -> JsonPrimitive(-0.0)
        8 -> JsonArray(emptyList())
        9 -> JsonObject(emptyMap())
        10 -> JsonPrimitive(true)
        11 -> if (old is JsonArray && old.isNotEmpty()) JsonArray(List(3000) { old[0] }) else JsonPrimitive("x")
        12 -> when (old) {
            is JsonArray -> JsonArray(old.take(old.size / 3))
            is JsonPrimitive -> if (old.isString) JsonPrimitive(old.content.reversed()) else JsonPrimitive(-1L)
            else -> JsonPrimitive(Long.MAX_VALUE)
        }
        else -> JsonPrimitive("2026-13-45T25:61:61Z")
    }

    /** [v] with one value somewhere replaced (or removed). */
    private fun mutateOnce(v: JsonElement, r: Rng): JsonElement {
        val paths = mutableListOf<List<Any>>()
        fun collect(x: JsonElement, cur: List<Any>) {
            paths += cur
            when (x) {
                is JsonObject -> x.forEach { (k, c) -> collect(c, cur + k) }
                is JsonArray -> x.take(4).forEachIndexed { i, c -> collect(c, cur + i) }
                else -> {}
            }
        }
        collect(v, emptyList())
        val p = paths[r.below(paths.size)]
        val nullIt = r.below(6) == 0 && p.isNotEmpty()
        val drop = r.below(4) == 0
        fun rebuild(x: JsonElement, rest: List<Any>): JsonElement {
            if (rest.isEmpty()) return if (nullIt) JsonNull else hostile(r, x)
            val head = rest[0]
            return when {
                x is JsonObject && head is String -> {
                    val m = x.toMutableMap()
                    if (rest.size == 1 && drop) m.remove(head) else m[head] = rebuild(x[head] ?: JsonNull, rest.drop(1))
                    JsonObject(m)
                }
                x is JsonArray && head is Int -> JsonArray(x.mapIndexed { i, c -> if (i == head) rebuild(c, rest.drop(1)) else c })
                else -> x
            }
        }
        return rebuild(v, p)
    }

    private val plain: List<Pair<Int, ByteArray>> = buildList {
        for (st in listOf(500, 502, 503, 401, 403, 404, 429, 204)) {
            add(st to "{\"reason\":\"x\",\"error\":true}".toByteArray())
            add(st to "<html>oops</html>".toByteArray())
        }
        for (b in listOf("", "{", "[", "null", "true", "0", "-1", "\"s\"", "{}", "[]", "[{}]", "[null]", "{\"a\":1e999}", "﻿{}", "<?xml version=\"1.0\"?><x/>", "<feed></feed>")) {
            add(200 to b.toByteArray())
        }
        add(200 to byteArrayOf(0xff.toByte(), 0xfe.toByte(), 0, 0x80.toByte()))
        add(200 to "[".repeat(5000).toByteArray())
    }

    private fun exercise(d: AddressData) {
        val a = Address(id = "x", zipcode = "9000", houseNumber = "1")
        val p = AppSettings(remindEvents = true)
        val today = LocalDate.of(2026, 12, 14)
        for (i in 0L until 30) {
            val day = today.plusDays(i)
            d.on(day)
            for (k in Kind.entries) Remind.compose(k, a, d, day, p, i % 2 == 0L, En)
            d.parks.forEach { ParkStatus.of(it, day, (i * 47 % 1440).toInt()) }
        }
        Ics.build(a, d, today, true, "20261214T000000Z", ICS_EN)
        Guide.search(d, "glas")
        d.guide.forEach { Guide.countLeaves(it) }
        d.parks.forEach { it.address() }
        Json.encodeToString(AddressData.serializer(), d)
    }

    @Test
    fun hostileAnswersNeverCrash() = MockServer().use { m ->
        val api = RecycleApi("BinCtrl/test", m.base)
        val calls: List<Pair<String, () -> AddressData?>> = listOf(
            "zipcodes" to { api.zipcodes("9000"); null },
            "streets" to { api.streets("Veldstraat", "9000-44021"); null },
            "collections" to {
                val (c, f) = api.collections("9000-44021", "street", "1", LocalDate.of(2026, 12, 1), LocalDate.of(2027, 2, 1))
                AddressData(collections = c, fractions = f)
            },
            "fractions" to { AddressData(guide = api.guide("9000-44021", "street", "1")) },
            "collection_points_recycling_parks" to { AddressData(parks = api.parks("9000-44021", "nl")) },
            "organisations_9000_44021" to { AddressData(organisation = api.organisation("9000-44021")) },
        )
        val r = Rng(11)
        fun run(call: () -> AddressData?) {
            try {
                call()?.let(::exercise)
            } catch (_: ApiException) {
            }
        }
        for ((name, call) in calls) {
            for ((st, body) in plain) {
                m.answer.set { st to body }
                run(call)
            }
            val text = Fixtures.text(name)
            val base = Json.parseToJsonElement(text)
            m.answer.set { 200 to text.toByteArray() }
            run(call)
            for (i in 0 until 250) {
                var v = base
                repeat(1 + i % 6) { v = mutateOnce(v, r) }
                val bytes = v.toString().toByteArray()
                m.answer.set { 200 to bytes }
                run(call)
            }
        }
    }
}
