package com.vknxworks.binctrl.data

import com.vknxworks.binctrl.data.addresses.Address
import com.vknxworks.binctrl.data.model.AddressData
import com.vknxworks.binctrl.data.model.parseDay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * The collection calendar as an iCalendar (.ics) file: one all-day event per fraction and day, from today on, for
 * a calendar app (DateCtrl imports it into the calendar you pick, skipping events it already has: the UIDs stay
 * the same from one export to the next). The same file as BinCtrl for Linux (src/ics.rs).
 */
object Ics {
    /** The words in the file, in the phone's language. */
    class Texts(
        val calendarName: (address: String) -> String,
        val insteadOf: (day: String) -> String,
        val category: String,
        val dateLabel: (LocalDate) -> String,
    )

    /** Escapes a TEXT value (RFC 5545 3.3.11). */
    fun esc(s: String): String =
        s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\r", "").replace("\n", "\\n")

    /** Folds a content line at 75 octets (RFC 5545 3.1), on character boundaries. */
    fun fold(line: String): String {
        val out = StringBuilder()
        var len = 0
        var i = 0
        while (i < line.length) {
            val cp = line.codePointAt(i)
            val ch = String(Character.toChars(cp))
            val n = ch.toByteArray(Charsets.UTF_8).size
            if (len + n > 75) {
                out.append("\r\n ")
                len = 1
            }
            out.append(ch)
            len += n
            i += Character.charCount(cp)
        }
        out.append("\r\n")
        return out.toString()
    }

    private val COMPACT: DateTimeFormatter = DateTimeFormatter.BASIC_ISO_DATE

    /** The .ics text for [a] from [from] on (cancelled collections left out, moved ones on their new day). */
    fun build(a: Address, d: AddressData, from: LocalDate, withEvents: Boolean, stamp: String, t: Texts): String {
        val s = StringBuilder()
        for (l in listOf("BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:-//VKNXWorks//BinCtrl//EN", "CALSCALE:GREGORIAN", "METHOD:PUBLISH")) s.append(fold(l))
        s.append(fold("X-WR-CALNAME:${esc(t.calendarName(a.title))}"))
        for (c in d.collections) {
            val day = c.day ?: continue
            if (day < from || c.isCancelled) continue
            val e = c.event
            val summary: String
            val desc: String
            if (e != null) {
                if (!withEvents) continue
                summary = e.title.get()
                desc = listOf(e.introduction.get(), e.description.get(), e.link.get()).filter { it.isNotEmpty() }.joinToString("\n\n")
            } else {
                val fr = d.fraction(c.fraction) ?: continue
                summary = fr.name.get()
                val b = StringBuilder("${a.streetLine}, ${a.cityLine}")
                parseDay(c.movedFrom)?.let { m ->
                    b.append("\n").append(t.insteadOf(t.dateLabel(m)))
                    val why = c.reason.get()
                    if (why.isNotEmpty()) b.append(" ($why)")
                }
                desc = b.toString()
            }
            val uid = "${c.id}-${a.id}@binctrl".filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it in "-@." }
            s.append(fold("BEGIN:VEVENT"))
            s.append(fold("UID:$uid"))
            s.append(fold("DTSTAMP:$stamp"))
            s.append(fold("DTSTART;VALUE=DATE:${day.format(COMPACT)}"))
            s.append(fold("DTEND;VALUE=DATE:${day.plusDays(1).format(COMPACT)}"))
            s.append(fold("SUMMARY:${esc(summary)}"))
            if (desc.isNotEmpty()) s.append(fold("DESCRIPTION:${esc(desc)}"))
            s.append(fold("CATEGORIES:${esc(t.category)}"))
            s.append(fold("TRANSP:TRANSPARENT"))
            s.append(fold("END:VEVENT"))
        }
        s.append(fold("END:VCALENDAR"))
        return s.toString()
    }

    /** "20261214T193000Z" for [now]. */
    fun stamp(now: Instant): String = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC).format(now)

    /** "binctrl-home.ics". */
    fun fileName(a: Address): String {
        val base = a.title.map { if (it.isLetterOrDigit()) it.lowercaseChar() else '-' }.joinToString("").trim('-')
        return "binctrl-${base.ifEmpty { "calendar" }}.ics"
    }
}
