package com.vknxworks.binctrl.data

import com.vknxworks.binctrl.data.addresses.Address
import com.vknxworks.binctrl.data.addresses.Addresses
import com.vknxworks.binctrl.data.guide.Guide
import com.vknxworks.binctrl.data.model.AddressData
import com.vknxworks.binctrl.data.model.Collection
import com.vknxworks.binctrl.data.model.Event
import com.vknxworks.binctrl.data.model.Fraction
import com.vknxworks.binctrl.data.model.GuideFraction
import com.vknxworks.binctrl.data.model.GuideNode
import com.vknxworks.binctrl.data.model.Names
import com.vknxworks.binctrl.data.remind.Kind
import com.vknxworks.binctrl.data.remind.Remind
import com.vknxworks.binctrl.data.remind.RemindTexts
import com.vknxworks.binctrl.data.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** Plain English words for the logic tests. */
object En : RemindTexts {
    override fun tomorrow(fractions: String) = "Tomorrow: $fractions"
    override fun today(fractions: String) = "Today: $fractions"
    override fun putOut() = "Put it out this evening."
    override fun collectedToday() = "It's collected today."
    override fun insteadOf(fraction: String, day: LocalDate, reason: String) =
        if (reason.isEmpty()) "$fraction comes instead of on ${dateLabel(day)}." else "$fraction comes instead of on ${dateLabel(day)} ($reason)."
    override fun and(list: String, last: String) = "$list and $last"
    override fun dateLabel(day: LocalDate) = day.toString()
}

val ICS_EN = Ics.Texts({ "Waste collection · $it" }, { "Instead of $it" }, "Waste collection", { it.toString() })

fun names(nl: String) = Names(mapOf("nl" to nl))

/** BinCtrl-Linux's remind.rs, ics.rs and guide.rs tests, and more. */
class LogicTest {
    @Test
    fun windows() {
        var p = AppSettings(remindEvening = true, remindMorning = true)
        assertEquals(Kind.EVENING, Remind.dueNow(p, 19 * 60))
        assertEquals(Kind.EVENING, Remind.dueNow(p, 23 * 60 + 59))
        assertNull(Remind.dueNow(p, 18 * 60))
        assertEquals(Kind.MORNING, Remind.dueNow(p, 6 * 60 + 30))
        assertNull(Remind.dueNow(p, 13 * 60))
        p = p.copy(remindMorning = false)
        assertNull(Remind.dueNow(p, 7 * 60))
        assertEquals("A, B and C", Remind.joinNames(listOf("A", "B", "C"), En))
        // A morning time after noon: four hours.
        val late = AppSettings(remindMorning = true, morningTime = "13:00")
        assertEquals(Kind.MORNING, Remind.dueNow(late, 16 * 60 + 59))
        assertNull(Remind.dueNow(late, 17 * 60))
    }

    private fun data(): AddressData = AddressData(
        fractions = mapOf(
            "pmd" to Fraction("pmd", names("PMD")),
            "pk" to Fraction("pk", names("Papier-karton")),
            "rest" to Fraction("rest", names("Restafval")),
        ),
        collections = listOf(
            Collection("1", "2026-12-15", "pmd"),
            Collection("2", "2026-12-15", "pk", movedFrom = "2026-12-14", reason = names("Feestdag")),
            Collection("3", "2026-12-15", "rest"),
            Collection("4", "2026-12-15", "rest", movedTo = "2026-12-16"),
            Collection("e", "2026-12-15", event = Event(title = names("Kerstbomen"))),
            Collection("5", "2026-12-22", "pmd"),
        ),
    )

    @Test
    fun compose() {
        val a = Address(id = "a", zipcode = "9000", street = names("Veldstraat"), houseNumber = "1")
        val d = data()
        val day = LocalDate.of(2026, 12, 15)
        val (title, body) = Remind.compose(Kind.EVENING, a, d, day, AppSettings(), false, En)!!
        assertEquals("Tomorrow: PMD, Papier-karton and Restafval", title)
        assertEquals("Put it out this evening.\nPapier-karton comes instead of on 2026-12-14 (Feestdag).", body)
        // Muted fractions, events, several addresses, a name of your own.
        val p = AppSettings(mutedFractions = listOf("pmd", "rest"), remindEvents = true)
        val (t2, b2) = Remind.compose(Kind.MORNING, a.copy(nickname = "Home"), d, day, p, false, En)!!
        assertEquals("Today: Papier-karton and Kerstbomen", t2)
        assertTrue(b2.startsWith("Home · It's collected today."))
        assertNull(Remind.compose(Kind.EVENING, a, d, LocalDate.of(2026, 12, 16), AppSettings(), true, En))
        assertEquals(LocalDate.of(2026, 12, 15), Remind.testDay(d, LocalDate.of(2026, 12, 15)))
        assertEquals(LocalDate.of(2026, 12, 22), Remind.testDay(d, LocalDate.of(2026, 12, 16)))
        assertEquals(LocalDate.of(2026, 12, 16), Remind.dayFor(Kind.EVENING, day))
    }

    @Test
    fun pruneSent() {
        val today = LocalDate.of(2026, 12, 15)
        val kept = Remind.prune(listOf(Remind.key(Kind.EVENING, "a", LocalDate.of(2026, 12, 1)), Remind.key(Kind.MORNING, "a", LocalDate.of(2026, 12, 13))), today)
        assertEquals(listOf("morning:a:2026-12-13"), kept)
    }

    @Test
    fun ics() {
        val a = Address(id = "x", zipcode = "9000", street = names("Veldstraat"), houseNumber = "1")
        val d = AddressData(
            fractions = mapOf("f" to Fraction("f", names("PMD, blauw"))),
            collections = listOf(
                Collection("c1", "2026-12-21", "f"),
                Collection("c2", "2026-12-28", "f", movedTo = "2026-12-29"),
                Collection("c0", "2026-12-01", "f"),
                Collection("c3", "2026-12-30", "f", movedFrom = "2026-12-29", reason = names("Feestdag")),
                Collection("e1", "2026-12-24", event = Event(title = names("Kerstbomen; ophaling"), description = names("Zet ze buiten " + "lang ".repeat(40)))),
            ),
        )
        val s = Ics.build(a, d, LocalDate.of(2026, 12, 14), true, "20261214T120000Z", ICS_EN)
        assertTrue(s.contains("DTSTART;VALUE=DATE:20261221\r\n"))
        assertTrue(s.contains("DTEND;VALUE=DATE:20261222\r\n"))
        assertTrue(s.contains("SUMMARY:PMD\\, blauw\r\n"))
        assertTrue(s.contains("SUMMARY:Kerstbomen\\; ophaling\r\n"))
        assertTrue(s.contains("UID:c1-x@binctrl\r\n"))
        assertTrue(s.contains("Instead of 2026-12-29 (Feestdag)"))
        assertEquals(3, Regex("BEGIN:VEVENT").findAll(s).count())
        assertTrue(s.split("\r\n").all { it.toByteArray().size <= 75 })
        assertEquals(2, Regex("BEGIN:VEVENT").findAll(Ics.build(a, d, LocalDate.of(2026, 12, 14), false, "x", ICS_EN)).count())
        assertTrue(Ics.stamp(Instant.ofEpochSecond(0)) == "19700101T000000Z")
        assertEquals("binctrl-veldstraat-1.ics", Ics.fileName(a))
        // Folding never splits a character.
        val folded = Ics.fold("X:" + "é".repeat(100))
        assertTrue(folded.split("\r\n").all { it.toByteArray().size <= 75 })
        assertEquals("X:" + "é".repeat(100), folded.replace("\r\n ", "").removeSuffix("\r\n"))
    }

    @Test
    fun htmlToText() {
        assertEquals("• Bottles & flasks\n• Cans", Guide.plain("<ul><li>Bottles &amp; flasks</li><li>Cans<br>&nbsp;</li></ul>"))
        assertEquals("Glas\n\nPorselein", Guide.plain("Glas\n\n\nPorselein"))
        assertEquals("hittebestendig glas e", Guide.fold("Hittebestendig GLÄS é"))
        assertEquals("a é A &foo; &", Guide.decodeEntities("a &#233; &#x41; &foo; &"))
        assertEquals("&#xD800;", Guide.decodeEntities("&#xD800;"))
    }

    @Test
    fun guideSearch() {
        val leaf = GuideNode(title = names("Flessen"), includes = names("<ul><li>Glazen flessen</li><li>Bokalen</li></ul>"), excludes = names("Vuurvast glas"))
        val other = GuideNode(title = names("Batterijen"), includes = names("Alle batterijen"), excludes = names("<li>Glas</li>"))
        val d = AddressData(
            guide = listOf(
                GuideFraction(Fraction("g", names("Glas")), listOf(GuideNode(title = names("Soorten"), children = listOf(leaf)))),
                GuideFraction(Fraction("b", names("Batterijen")), listOf(other)),
            ),
        )
        val (yes, no) = Guide.search(d, "bokalen")
        assertEquals(1, yes.size)
        assertEquals("0/0", yes[0].route)
        assertEquals("Bokalen", yes[0].snippet)
        assertEquals("Glas › Soorten › Flessen", yes[0].line())
        assertTrue(no.isEmpty())
        val (y2, n2) = Guide.search(d, "VUURVAST")
        assertTrue(y2.isEmpty())
        assertEquals(1, n2.size)
        assertEquals(leaf, Guide.nodeAt(d.guide[0].nodes, "0/0"))
        assertNull(Guide.nodeAt(d.guide[0].nodes, "0/5"))
        assertEquals(1, Guide.countLeaves(d.guide[0]))
    }

    @Test
    fun addresses() {
        val a = Address(zipcodeId = "9000-44021", streetId = "s", houseNumber = "1A")
        var list = Addresses()
        var ids = 0
        val (l1, id1) = list.add(a) { "id${ids++}" }
        list = l1
        assertEquals("id0", id1)
        // The same place again (other case and spaces): the one already there.
        val (l2, id2) = list.add(a.copy(houseNumber = " 1a ")) { "id${ids++}" }
        assertEquals(id1, id2)
        assertEquals(1, l2.list.size)
        list = list.add(a.copy(houseNumber = "2")) { "id${ids++}" }.first
        assertEquals("id1", list.selected)
        list = list.shift("id1", -1)
        assertEquals(listOf("id1", "id0"), list.list.map { it.id })
        assertEquals(list, list.shift("id1", -1))
        list = list.remove("id1")
        assertEquals("id0", list.selected)
        repeat(20) { list = list.add(a.copy(houseNumber = "$it x")) { "n$it" }.first }
        assertEquals(12, list.list.size)
        assertEquals(12, Addresses.newId().length)
        val named = Address(nickname = "Home", street = names("Veldstraat"), houseNumber = "1", zipcode = "9000", city = names("Gent"))
        assertEquals("Home", named.title)
        assertEquals("Veldstraat 1, 9000 Gent", named.subtitle)
        assertEquals("Veldstraat 1", named.copy(nickname = " ").title)
    }

    @Test
    fun stale() {
        val today = LocalDate.of(2026, 12, 14)
        val fresh = AddressData(fetched = 1000, from = "2026-10-01", until = "2027-12-31")
        val store = CalendarStore(java.io.File("build/tmp-none"), com.vknxworks.binctrl.data.crypto.DataKeyStore(java.io.File("build/tmp-none"), object : com.vknxworks.binctrl.data.crypto.KeyWrapper {
            override fun wrap(plain: ByteArray) = plain
            override fun unwrap(wrapped: ByteArray) = wrapped
        }), com.vknxworks.binctrl.data.api.RecycleApi("test"), kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined))
        assertFalse(store.isStale(fresh, 1000 + 3600, today))
        assertTrue(store.isStale(fresh, 1000 + 13 * 3600, today))
        assertTrue(store.isStale(fresh.copy(until = "2027-01-10"), 1000, today))
        assertTrue(store.isStale(null, 0, today))
    }

    @Test fun aLevelWithOneEntryIsSkipped() {
        val leaf = GuideNode(title = names("Batterijen < 3 kg"), includes = names("AA"))
        val two = GuideNode(title = names("Batterijen"), children = listOf(leaf, leaf.copy(title = names("Batterijen ≥ 3 kg"))))
        assertEquals("0", Guide.landing(listOf(two)))
        assertEquals("0/0", Guide.landing(listOf(GuideNode(title = names("Batterijen"), children = listOf(leaf)))))
        assertEquals("", Guide.landing(listOf(leaf, leaf)))
        assertEquals("1/0", Guide.landing(listOf(leaf), "1"))
    }

    @Test fun aFractionListedTwice() {
        fun bulky(id: String, title: String, inc: String) = GuideFraction(Fraction(id = id, name = names("Grofvuil")), listOf(GuideNode(title = names(title), includes = names(inc))))
        val glass = GuideFraction(Fraction(id = "g", name = names("Glas")), listOf(GuideNode(title = names("Glas"), includes = names("Flessen"))))
        // The same rules under another id and logo: once.
        val same = Guide.entries(listOf(bulky("a", "Grofvuil", "Zetels"), glass, bulky("b", "Grofvuil", "Zetels")))
        assertEquals(listOf(0, 1), same.map { it.index })
        assertTrue(same.all { it.apart == null })
        // Other rules: both, each with what sets it apart.
        val both = Guide.entries(listOf(bulky("a", "Grofvuil", "Zetels"), bulky("b", "Grofvuil op afroep", "Zetels"), glass))
        assertEquals(listOf(0, 1, 2), both.map { it.index })
        assertEquals("Grofvuil op afroep", both[1].apart)
        assertNull(both[2].apart)
        // The search finds a doubled fraction once.
        val d = AddressData(guide = listOf(bulky("a", "Grofvuil", "Zetels"), bulky("b", "Grofvuil", "Zetels")))
        assertEquals(1, Guide.search(d, "zetels").first.size)
    }

    private fun big(id: String, name: Map<String, String>, inc: String, exc: String = "", logo: String = "") =
        GuideFraction(Fraction(id = id, name = Names(name), logoName = if (logo.isEmpty()) Names() else names(logo)), listOf(GuideNode(title = names("Grofvuil"), includes = names(inc), excludes = names(exc))))

    /** The reported case: two fractions whose translated names are the same, so both rows read "Bulky waste". */
    @Test fun aNameTheTranslationMadeTheSame() {
        val a = big("a", mapOf("nl" to "Grof vuil", "en" to "Bulky waste"), "Zetels")
        val b = big("b", mapOf("nl" to "Grof vuil op aanvraag", "en" to "Bulky waste"), "Zetels, kasten")
        val en = listOf(a, b).map { it.copy(fraction = it.fraction.copy(name = Names(mapOf("nl" to "Bulky waste", "fr" to it.fraction.name.getIn("nl"))))) }
        assertEquals(listOf("Grof vuil", "Grof vuil op aanvraag"), Guide.entries(en).map { it.apart })
        // The logo's name goes first, and one that only repeats the name adds nothing.
        val logos = listOf(big("a", mapOf("nl" to "Bulky waste"), "Zetels", logo = "Bulky waste"), big("b", mapOf("nl" to "Bulky waste"), "Kasten", logo = "Bulky waste (request)"))
        assertEquals(listOf(null, "Bulky waste (request)"), Guide.entries(logos).map { it.apart })
        assertEquals(listOf("Bulky waste › Bulky waste (request) › Grofvuil"), Guide.search(AddressData(guide = logos), "kasten").first.map { it.line() })
    }

    @Test fun doublesNeverLookTheSame() {
        val name = mapOf("nl" to "Grofvuil")
        // Only what doesn't go in differs: that line tells them apart.
        assertEquals(listOf("Matrassen", "Banden"), Guide.entries(listOf(big("a", name, "Zetels", "Matrassen"), big("b", name, "Zetels", "Banden"))).map { e -> e.apart.takeIf { e.not } })
        // Without any rules next to one that has them, and with a difference nobody can see: once.
        val empty = GuideFraction(Fraction(id = "e", name = Names(name)), emptyList())
        assertEquals(listOf(1), Guide.entries(listOf(empty, big("b", name, "Zetels"))).map { it.index })
        assertEquals(1, Guide.entries(listOf(big("a", name, "Zetels\nKasten"), big("b", name, "Kasten\nZetels"))).size)
    }

    @Test fun remindersAboutDoubles() {
        fun f(id: String, nl: String, logo: String = "") = Fraction(id = id, name = names(nl), logoName = if (logo.isEmpty()) Names() else names(logo))
        val homes = mapOf("a" to "Home", "b" to "Work", "c" to "Home", "d" to "Home")
        fun of(vararg l: Fraction) = Guide.choices(l.toList()) { homes[it].orEmpty() }.map { it.ids to it.apart }
        assertEquals(listOf(listOf("a") to "Zak", listOf("b") to "Bak", listOf("c") to null), of(f("a", "Restafval", "Zak"), f("b", "Restafval", "Bak"), f("c", "PMD")))
        assertEquals(listOf(listOf("a") to "Home", listOf("b") to "Work"), of(f("a", "Restafval"), f("b", "Restafval")))
        assertEquals(listOf(listOf("c", "d") to null), of(f("c", "Grofvuil"), f("d", "Grofvuil")))
    }
}
