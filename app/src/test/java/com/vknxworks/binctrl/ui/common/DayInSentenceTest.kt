package com.vknxworks.binctrl.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

/** "Closed · opens tomorrow 09:30", "Closed · opens Tuesday 09:30". */
class DayInSentenceTest {
    @Test
    fun aWeekdayKeepsItsCapitalWhereTheLanguageWritesOne() {
        assertEquals("tomorrow" to "Tuesday", Format.inSentence("Tomorrow", 1, "en") to Format.inSentence("Tuesday", 3, "en"))
        assertEquals("morgen" to "Dienstag", Format.inSentence("Morgen", 1, "de") to Format.inSentence("Dienstag", 3, "de"))
        assertEquals("morgen" to "dinsdag", Format.inSentence("Morgen", 1, "nl") to Format.inSentence("Dinsdag", 3, "nl"))
        assertEquals("demain" to "mardi", Format.inSentence("Demain", 1, "fr") to Format.inSentence("Mardi", 3, "fr"))
    }
}
