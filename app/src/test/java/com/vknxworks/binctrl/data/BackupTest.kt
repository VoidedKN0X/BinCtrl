package com.vknxworks.binctrl.data

import com.vknxworks.binctrl.data.addresses.Address
import com.vknxworks.binctrl.data.addresses.Addresses
import com.vknxworks.binctrl.data.settings.AppSettings
import com.vknxworks.binctrl.data.settings.BackupFormatException
import com.vknxworks.binctrl.data.settings.ClockFormat
import com.vknxworks.binctrl.data.settings.LockTimeout
import com.vknxworks.binctrl.data.settings.SettingsBackups
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** BinCtrl-Linux's data/backup.rs test, and files from Linux restoring here. */
class BackupTest {
    private fun rejects(text: String, newer: Boolean = false) {
        try {
            SettingsBackups.parse(text)
            fail("accepted: $text")
        } catch (e: BackupFormatException) {
            assertEquals(newer, e.newer)
        }
    }

    @Test
    fun roundTrip() {
        val d = Addresses(listOf(Address(id = "abc", zipcodeId = "9000-44021", zipcode = "9000", streetId = "https://data.vlaanderen.be/id/straatnaam-1", houseNumber = "1", remind = true)))
        val p = AppSettings(remindEvening = true, eveningTime = "20:30", clock = ClockFormat.H12, mutedFractions = listOf("f1"))
        val text = SettingsBackups.export(SettingsBackups.from(d, p, wallpaperColour = false, reduceTransparency = true, appVersion = "0.1.0", now = "2026-12-14T12:00:00+01:00"))
        val e = SettingsBackups.parse(text)
        assertEquals(1, e.addresses.size)
        assertEquals(d.list[0], e.addresses[0])
        val q = SettingsBackups.apply(e.settings, AppSettings())
        assertTrue(q.remindEvening)
        assertEquals("20:30", q.eveningTime)
        assertEquals(ClockFormat.H12, q.clock)
        assertEquals(listOf("f1"), q.mutedFractions)
        assertEquals(false, e.settings.wallpaperColour)
        // Linux's field names.
        assertTrue(text.contains("\"zipcode_id\": \"9000-44021\""))
        assertTrue(text.contains("\"house_number\": \"1\""))
        assertTrue(text.contains("\"eveningTime\": \"20:30\""))
        assertTrue(text.contains("\"app\": \"BinCtrl\""))
        assertTrue(text.contains("\"format\": 1"))
        rejects("{\"app\":\"BinCtrl\",\"format\":2}", newer = true)
        rejects("{\"app\":\"Other\"}")
        rejects("{\"format\":1}")
        rejects("{}")
        rejects("[]")
        rejects("not json")
        rejects(text.replace("\"house_number\": \"1\"", "\"house_number\": \"\""))
    }

    /** A backup as BinCtrl for Linux writes it (data/backup.rs, serde). */
    @Test
    fun fromLinux() {
        val linux = """
            {
              "app": "BinCtrl",
              "format": 1,
              "created": "2026-12-14T19:30:00+01:00",
              "appVersion": "1.0.1",
              "addresses": [
                {
                  "id": "k2j4h5g6f7d8",
                  "zipcode_id": "9000-44021",
                  "zipcode": "9000",
                  "city": {"nl": "Gent", "fr": "Gand"},
                  "street_id": "https://data.vlaanderen.be/id/straatnaam-71854",
                  "street": {"nl": "Veldstraat"},
                  "house_number": "1",
                  "nickname": "Home",
                  "remind": true
                },
                {
                  "id": "second",
                  "zipcode_id": "9000-44021",
                  "zipcode": "9000",
                  "city": {"nl": "Gent"},
                  "street_id": "https://data.vlaanderen.be/id/straatnaam-71854",
                  "street": {"nl": "Veldstraat"},
                  "house_number": "1",
                  "nickname": null,
                  "remind": false
                }
              ],
              "settings": {
                "theme": "black",
                "wallpaperColour": true,
                "reduceTransparency": false,
                "remindEvening": true,
                "eveningTime": "7:30",
                "remindMorning": false,
                "morningTime": "25:00",
                "mutedFractions": ["5d610b86162c063cc0400125"],
                "remindEvents": false,
                "showEvents": true,
                "upcomingWeeks": 99,
                "clock": "24"
              }
            }
        """.trimIndent()
        val e = SettingsBackups.parse(linux)
        assertEquals("Home", e.addresses[0].title)
        assertEquals("Gand", e.addresses[0].city.getIn("fr"))
        assertEquals("black", e.settings.theme)
        // The same place twice: once.
        val a = SettingsBackups.applyAddresses(Addresses(), e)
        assertEquals(listOf("k2j4h5g6f7d8"), a.list.map { it.id })
        assertEquals("k2j4h5g6f7d8", a.selected)
        val p = SettingsBackups.apply(e.settings, AppSettings(upcomingWeeks = 12))
        assertEquals("07:30", p.eveningTime)
        assertEquals("06:30", p.morningTime)
        assertEquals(12, p.upcomingWeeks)
        assertEquals(ClockFormat.H24, p.clock)
        assertTrue(p.remindEvening)
    }

    @Test
    fun aBackupWithoutAddressesLeavesYours() {
        val yours = SettingsBackups.applyAddresses(Addresses(), SettingsBackups.parse("""{"app":"BinCtrl","addresses":[{"id":"a","zipcode_id":"9000-1","street_id":"s","house_number":"1"}]}"""))
        assertEquals(1, yours.list.size)
        assertEquals(yours, SettingsBackups.applyAddresses(yours, SettingsBackups.parse("""{"app":"BinCtrl","settings":{}}""")))
    }

    @Test
    fun privacyOnlyStricter() {
        val cur = AppSettings(lockTimeout = LockTimeout.MINUTES_5, hideScreenshots = true)
        val looser = SettingsBackups.parse("""{"app":"BinCtrl","settings":{"lockTimeout":"RESTART","hideScreenshots":false,"hideRecents":true}}""")
        val p = SettingsBackups.apply(looser.settings, cur)
        assertEquals(LockTimeout.MINUTES_5, p.lockTimeout)
        assertTrue(p.hideScreenshots)
        assertTrue(p.hideRecents)
        val stricter = SettingsBackups.parse("""{"app":"BinCtrl","settings":{"lockTimeout":"IMMEDIATELY"}}""")
        assertEquals(LockTimeout.IMMEDIATELY, SettingsBackups.apply(stricter.settings, cur).lockTimeout)
        assertFalse(SettingsBackups.apply(stricter.settings, AppSettings()).hideScreenshots)
    }

    @Test
    fun implausibleAddresses() {
        fun file(addr: String) = """{"app":"BinCtrl","format":1,"addresses":[$addr]}"""
        rejects(file("""{"id":"a b","zipcode_id":"z","street_id":"s","house_number":"1"}"""))
        rejects(file("""{"id":"a","zipcode_id":"","street_id":"s","house_number":"1"}"""))
        rejects(file("""{"id":"a","zipcode_id":"z","street_id":"s","house_number":"${"1".repeat(21)}"}"""))
        rejects(file("""{"id":"a","zipcode_id":"z","street_id":"s","house_number":"1","nickname":"a\nb"}"""))
        val many = (1..13).joinToString(",") { """{"id":"a$it","zipcode_id":"z","street_id":"s","house_number":"$it"}""" }
        rejects(file(many))
        assertEquals(1, SettingsBackups.parse(file("""{"id":"a","zipcode_id":"z","street_id":"s","house_number":"1"}""")).addresses.size)
    }
}
