package com.vknxworks.binctrl.data

import com.vknxworks.binctrl.data.model.Fraction
import com.vknxworks.binctrl.data.model.Hours
import com.vknxworks.binctrl.data.model.Names
import com.vknxworks.binctrl.data.model.ParkStatus
import com.vknxworks.binctrl.data.model.Point
import com.vknxworks.binctrl.data.model.collectionsFrom
import com.vknxworks.binctrl.data.model.parseDay
import com.vknxworks.binctrl.data.model.titleCase
import com.vknxworks.binctrl.data.model.validHex
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDate

/** BinCtrl-Linux's src/model.rs tests, and more. */
class ModelTest {
    @Test
    fun movedCollection() {
        val items = Json.parseToJsonElement(
            """[
            {"exception":{"replacedBy":{"exception":{"reason":{"name":{"nl":"Feestdag","en":"Public holiday"}},"replaces":"a"},"timestamp":"2026-04-08T00:00:00.000Z","fraction":"f1","id":"b"}},
             "type":"collection","timestamp":"2026-04-06T00:00:00.000Z",
             "fraction":{"id":"f1","name":{"nl":"PMD","fr":"PMC"},"colors":{"base":"#66C3FA","accent":"#5CB0E1","text":"#01506F"},"logo":{"regular":{"2x":"public/pmd@2x.png"}}},"id":"a"},
            {"exception":{"reason":{"name":{"nl":"Feestdag","en":"Public holiday"}},"replaces":{"timestamp":"2026-04-06T00:00:00.000Z","id":"a"}},
             "type":"collection","timestamp":"2026-04-08T00:00:00.000Z","fraction":{"id":"f1","name":{"nl":"PMD"}},"id":"b"},
            {"type":"event","timestamp":"2026-04-10T00:00:00.000Z","id":"e","event":{"title":{"nl":"Kerstbomen"}}}
        ]""",
        ).jsonArray
        val fr = mutableMapOf<String, Fraction>()
        val c = collectionsFrom(items, fr)
        assertEquals(3, c.size)
        assertEquals("2026-04-08", c[0].movedTo)
        assertTrue(c[0].isCancelled)
        assertEquals("Public holiday", c[0].reason.getIn("en"))
        assertEquals("2026-04-06", c[1].movedFrom)
        assertFalse(c[1].isCancelled)
        assertTrue(c[2].isEvent)
        assertEquals("#66C3FA", fr["f1"]!!.color)
        assertEquals("PMC", fr["f1"]!!.name.getIn("fr"))
        assertEquals("public/pmd@2x.png", fr["f1"]!!.logo)
    }

    @Test
    fun cancelledWithoutReplacement() {
        val items = Json.parseToJsonElement(
            """[{"type":"collection","timestamp":"2026-05-01T00:00:00.000Z","fraction":"f","id":"x","exception":{"isCancelled":true}},
                {"type":"collection","timestamp":"bad","fraction":"f","id":"y"},
                {"type":"collection","timestamp":"2026-05-02T00:00:00.000Z","id":"z"}]""",
        ).jsonArray
        val c = collectionsFrom(items, mutableMapOf())
        assertEquals(1, c.size)
        assertEquals("", c[0].movedTo)
        assertTrue(c[0].isCancelled)
    }

    @Test
    fun parkHours() {
        val v = Json.parseToJsonElement(
            """{"id":"p","type":{"key":"recycling-park"},"name":{"nl":"GENT"},"street":"STAPSTEENWEG","city":"DESTELBERGEN","zipcode":"9070","latitude":51.0,"longitude":3.8,
            "openingPeriods":[{"name":"2026","from":"2020-01-01T00:00:00.000Z","until":"2099-12-31T00:00:00.000Z","openingDays":[{"day":2,"openingHours":[{"from":"09:30","until":"17:10"}]}]}],
            "exceptionDays":[{"date":"2026-12-22T00:00:00.000Z","open":false,"openingHours":[]}]}""",
        )
        val p = Point.from(v)!!
        assertEquals("Stapsteenweg", p.street)
        assertEquals("Gent", p.name.get())
        // 15 December 2026 is a Tuesday (day 2).
        assertEquals(listOf(Hours("09:30", "17:10")), p.hoursOn(LocalDate.of(2026, 12, 15)))
        assertTrue(p.hoursOn(LocalDate.of(2026, 12, 22)).isEmpty())
        assertTrue(p.hoursOn(LocalDate.of(2026, 12, 16)).isEmpty())
        // Open now, closed, opens next.
        val tue = LocalDate.of(2026, 12, 15)
        assertEquals(ParkStatus.OpenUntil("17:10"), ParkStatus.of(p, tue, 10 * 60))
        assertEquals(ParkStatus.OpensAt(tue, 0, "09:30"), ParkStatus.of(p, tue, 8 * 60))
        // After closing on Tuesday the 8th: the next Tuesday, a week on.
        val tue8 = LocalDate.of(2026, 12, 8)
        assertEquals(ParkStatus.OpensAt(tue, 7, "09:30"), ParkStatus.of(p, tue8, 18 * 60))
        // After closing on the 15th: the 22nd is a holiday and the 29th is two weeks away (as on Linux: closed).
        assertEquals(ParkStatus.Closed, ParkStatus.of(p, tue, 18 * 60))
        assertEquals(ParkStatus.Unknown, ParkStatus.of(p.copy(periods = emptyList()), tue, 600))
    }

    @Test
    fun parksFixture() {
        val v = Json.parseToJsonElement(Fixtures.text("collection_points_recycling_parks"))
        val parks = (v as kotlinx.serialization.json.JsonObject)["items"]!!.jsonArray.mapNotNull { Point.from(it) }
        assertTrue(parks.isNotEmpty())
        assertTrue(parks.all { it.name.get().isNotEmpty() && it.lat != 0.0 })
        assertTrue(parks.any { it.hasHours })
    }

    @Test
    fun namesAndHelpers() {
        val n = Names(mapOf("nl" to "Glas", "fr" to " - ", "de" to "Glas DE"))
        assertEquals("Glas", n.getIn("fr"))
        assertEquals("Glas DE", n.getIn("de"))
        assertEquals("", Names(mapOf("nl" to "/")).getIn("nl"))
        assertEquals("#ABCDEF", validHex(" #abcdef "))
        assertNull(validHex("red"))
        assertNull(validHex("#12345G"))
        assertEquals("Sint-Pieters O'brien", titleCase("SINT-PIETERS O'BRIEN"))
        assertEquals("already Mixed", titleCase("already Mixed"))
        assertEquals(LocalDate.of(2026, 12, 14), parseDay("2026-12-14T00:00:00.000Z"))
        assertNull(parseDay("2026-02-30"))
        assertNull(parseDay("2026"))
        assertEquals(7 * 60 + 30, minutesOf("7:30", 0))
        assertNull(parseHm("24:00"))
        assertEquals(19 to 5, parseHm("19:05"))
    }

    @Test
    fun fetchRange() {
        val (a, b) = CalendarStore.range(LocalDate.of(2026, 12, 14))
        assertEquals(LocalDate.of(2026, 10, 1), a)
        assertEquals(LocalDate.of(2027, 12, 31), b)
    }
}
