package com.vknxworks.binctrl.data

import com.vknxworks.binctrl.data.addresses.Address
import com.vknxworks.binctrl.data.addresses.Addresses
import com.vknxworks.binctrl.data.api.Places
import com.vknxworks.binctrl.data.api.RecycleApi
import com.vknxworks.binctrl.data.api.Street
import com.vknxworks.binctrl.data.api.Zipcode
import com.vknxworks.binctrl.data.api.nameRows
import com.vknxworks.binctrl.data.api.rowsNamed
import com.vknxworks.binctrl.data.api.zipcodeRows
import com.vknxworks.binctrl.data.model.Names
import com.vknxworks.binctrl.data.model.NamesSerializer
import com.vknxworks.binctrl.data.settings.AppSettings
import com.vknxworks.binctrl.data.settings.SettingsBackups
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Finding a town by name and the places of a postcode (BinCtrl-Linux's src/places.rs and api.rs tests). */
class PlacesTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val v8800 get() = json.parseToJsonElement(Fixtures.text("zipcodes_8800"))
    private fun places(rows: List<Zipcode>) = rows.map { "${it.code} ${it.city.getIn("nl")}" }

    @Test
    fun queries() {
        assertEquals(Places.Query.Number("8800"), Places.parse(" 8800 "))
        assertEquals(Places.Query.Number("88"), Places.parse("88"))
        assertEquals(Places.Query.CodeAndName("8800", "Rumbeke"), Places.parse("8800 Rumbeke"))
        assertEquals(Places.Query.CodeAndName("8800", "Rumbeke"), Places.parse("Rumbeke  8800"))
        assertEquals(Places.Query.Name("Sint Niklaas"), Places.parse("Sint Niklaas"))
        assertEquals(Places.Query.Name("Rumbeke"), Places.parse("Rumbeke"))
    }

    @Test
    fun folding() {
        assertEquals("liege", Places.fold("Liège"))
        assertEquals(Places.fold("Sint-Niklaas"), Places.fold("sint  niklaas"))
        assertEquals("s herenelderen", Places.fold("'s Herenelderen"))
        assertEquals("luttich", Places.fold("Lüttich"))
        assertEquals("rumbeke", Places.fold("RUMBEKE"))
    }

    @Test
    fun namesToPostcodes() {
        assertEquals(listOf("8800"), Places.lookup("Rumbeke"))
        assertEquals(listOf("8800"), Places.lookup("rumbe"))
        assertEquals(listOf("8800"), Places.lookup("Roeselare"))
        assertEquals("9100", Places.lookup("Sint-Niklaas")[0])
        assertEquals("9100", Places.lookup("sint niklaas")[0])
        for (q in listOf("Liège", "liege", "Luik", "Lüttich", "luttich")) assertEquals(q, "4000", Places.lookup(q)[0])
        // Ronse (Renaix in GeoNames) before Ronsele.
        assertEquals(listOf("9600", "9932"), Places.lookup("Ronse"))
        // Aalst the city and Aalst the village of Sint-Truiden.
        val aalst = Places.lookup("Aalst")
        assertTrue(aalst.toString(), "9300" in aalst && "3800" in aalst)
        // A short name: capped.
        assertEquals(Places.MAX_CODES, Places.lookup("an").size)
        assertTrue(Places.lookup("Atlantis").isEmpty())
        assertTrue(Places.lookup("").isEmpty())
    }

    @Test
    fun everyPlaceOfAPostcode() {
        // The real answer for /zipcodes?q=8800: one postcode, four places.
        val rows = zipcodeRows(v8800)
        assertEquals(listOf("8800 Roeselare", "8800 Beveren", "8800 Oekene", "8800 Rumbeke"), places(rows))
        assertTrue(rows.all { it.id == "8800-36015" })
        assertEquals("", rows[0].municipalityLine)
        assertEquals("Roeselare", rows[3].municipality.getIn("nl"))
        assertEquals("Roulers", rows[0].city.getIn("fr"))
        assertEquals(listOf("9000 Gent"), places(zipcodeRows(json.parseToJsonElement(Fixtures.text("zipcodes")))))
        // A postcode Recycle! doesn't serve is left out; another postcode in the answer too when asked.
        val v = json.parseToJsonElement("""{"items":[{"id":"1000-21004","code":"1000","available":false,"names":[{"nl":"Brussel"}]},{"id":"8800-36015","code":"8800","names":[{"nl":"Rumbeke"}]}]}""")
        assertEquals(listOf("8800 Rumbeke"), places(zipcodeRows(v)))
        assertTrue(zipcodeRows(v, "8000").isEmpty())
    }

    @Test
    fun placesByName() {
        val a = listOf("8800" to v8800)
        val rumbeke = nameRows(a, "rumbe")
        assertEquals(listOf("8800 Rumbeke"), places(rumbeke))
        assertEquals("Roeselare", rumbeke[0].municipality.getIn("nl"))
        assertEquals(listOf("8800 Rumbeke"), places(nameRows(a, "RUMBEKE")))
        // In another language: Roulers is Roeselare.
        assertEquals(listOf("8800 Roeselare"), places(nameRows(a, "Roulers")))
        assertEquals(2, nameRows(a, "oe").size)
        // A name Recycle! doesn't list for the postcode: the municipality.
        assertEquals(listOf("8800 Roeselare"), places(rowsNamed(zipcodeRows(v8800), "Atlantis")))
    }

    @Test
    fun searchAgainstTheApi() = MockServer().use { m ->
        val api = RecycleApi("BinCtrl/test", m.base)
        m.answer.set { s -> if (s.query == "q=8800") 200 to Fixtures.text("zipcodes_8800").toByteArray() else 200 to """{"items":[]}""".toByteArray() }
        assertEquals(listOf("8800 Rumbeke"), places(api.zipcodes("Rumbeke")))
        assertEquals(listOf("q=8800"), m.seen.map { it.query })
        assertEquals(listOf("8800 Rumbeke"), places(api.zipcodes("8800 Rumbeke")))
        assertEquals(4, api.zipcodes("8800").size)
        // A name nobody knows asks Recycle! nothing; a short one at most MAX_CODES postcodes.
        m.seen.clear()
        assertTrue(api.zipcodes("Atlantis").isEmpty())
        assertTrue(m.seen.isEmpty())
        api.zipcodes("an")
        assertEquals(Places.MAX_CODES, m.seen.size)
    }

    @Test
    fun thePickedPlaceSticks() {
        val rumbeke = zipcodeRows(v8800).first { it.city.getIn("nl") == "Rumbeke" }
        // Through the add-address route as text, as the screens pass it.
        val city = json.decodeFromString(NamesSerializer, json.encodeToString(NamesSerializer, rumbeke.city))
        val street = Street("https://data.vlaanderen.be/id/straatnaam-1", Names(mapOf("nl" to "Meensesteenweg")))
        val a = Address(id = "abc", zipcodeId = rumbeke.id, zipcode = rumbeke.code, city = city, streetId = street.id, street = street.name, houseNumber = "1")
        assertEquals("8800 Rumbeke", "${a.zipcode} ${a.city.getIn("nl")}")
        val d = Addresses(listOf(a), "abc")
        assertEquals(d, json.decodeFromString(Addresses.serializer(), json.encodeToString(Addresses.serializer(), d)))
        val text = SettingsBackups.export(SettingsBackups.from(d, AppSettings(), wallpaperColour = false, reduceTransparency = false, appVersion = "0.1.1", now = "2026-12-15T12:00:00+01:00"))
        assertEquals("Rumbeke", SettingsBackups.parse(text).addresses[0].city.getIn("nl"))
        assertTrue(text.contains("\"Rumbeke\""))
    }
}
