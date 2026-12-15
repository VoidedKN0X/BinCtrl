package com.vknxworks.binctrl.data.remind

import com.vknxworks.binctrl.data.addresses.Address
import com.vknxworks.binctrl.data.minutesOf
import com.vknxworks.binctrl.data.model.AddressData
import com.vknxworks.binctrl.data.model.parseDay
import com.vknxworks.binctrl.data.settings.AppSettings
import java.time.LocalDate

/** The evening before a collection, or the morning of it. */
enum class Kind(val key: String) {
    EVENING("evening"),
    MORNING("morning"),
}

/** The words of a reminder, in the phone's language (resources in the app, plain English in tests). */
interface RemindTexts {
    fun tomorrow(fractions: String): String
    fun today(fractions: String): String
    fun putOut(): String
    fun collectedToday(): String
    fun insteadOf(fraction: String, day: LocalDate, reason: String): String
    fun and(list: String, last: String): String
    fun dateLabel(day: LocalDate): String
}

/**
 * Reminders: when they're due and what they say. The same rules as BinCtrl for Linux (src/remind.rs): a reminder
 * is only sent within its window (evening: from its time to midnight; morning: from its time to noon, or four
 * hours when it's set after noon), once per address and day.
 */
object Remind {
    const val EVENING_DEFAULT = 19 * 60
    const val MORNING_DEFAULT = 6 * 60 + 30

    fun eveningMinutes(p: AppSettings) = minutesOf(p.eveningTime, EVENING_DEFAULT)
    fun morningMinutes(p: AppSettings) = minutesOf(p.morningTime, MORNING_DEFAULT)

    /** The kind of reminder due at [nowMin] minutes after midnight, if any. */
    fun dueNow(p: AppSettings, nowMin: Int): Kind? {
        val ev = eveningMinutes(p)
        val mo = morningMinutes(p)
        val moEnd = if (mo < 12 * 60) 12 * 60 else minOf(mo + 240, 24 * 60)
        if (p.remindMorning && nowMin >= mo && nowMin < moEnd) return Kind.MORNING
        if (p.remindEvening && nowMin >= ev) return Kind.EVENING
        return null
    }

    /** The day a reminder of [kind] is about. */
    fun dayFor(kind: Kind, today: LocalDate): LocalDate = if (kind == Kind.EVENING) today.plusDays(1) else today

    /** "PMD, Paper-cardboard and Residual waste". */
    fun joinNames(names: List<String>, t: RemindTexts): String = when (names.size) {
        0 -> ""
        1 -> names[0]
        else -> t.and(names.dropLast(1).joinToString(", "), names.last())
    }

    /** What one reminder says: title and body, or null when nothing is due for [day]. */
    fun compose(kind: Kind, a: Address, d: AddressData, day: LocalDate, p: AppSettings, several: Boolean, t: RemindTexts): Pair<String, String>? {
        val names = mutableListOf<String>()
        val notes = mutableListOf<String>()
        for (c in d.on(day)) {
            if (c.isCancelled) continue
            val e = c.event
            if (e != null) {
                if (p.remindEvents && p.showEvents && !e.title.isEmpty()) names += e.title.get()
                continue
            }
            if (c.fraction in p.mutedFractions) continue
            val fr = d.fraction(c.fraction) ?: continue
            val name = fr.name.get()
            parseDay(c.movedFrom)?.let { from -> notes += t.insteadOf(name, from, c.reason.get()) }
            if (name !in names) names += name
        }
        if (names.isEmpty()) return null
        val list = joinNames(names, t)
        val title = if (kind == Kind.EVENING) t.tomorrow(list) else t.today(list)
        var body = if (kind == Kind.EVENING) t.putOut() else t.collectedToday()
        if (several || !a.nickname.isNullOrEmpty()) body = "${a.title} · $body"
        for (n in notes) body += "\n$n"
        return title to body
    }

    /** "evening:<address>:<date>": a reminder that was sent. */
    fun key(kind: Kind, addressId: String, day: LocalDate) = "${kind.key}:$addressId:$day"

    /** [sent] without what's older than a few days. */
    fun prune(sent: List<String>, today: LocalDate): List<String> {
        val cutoff = today.minusDays(3).toString()
        return sent.filter { it.substringAfterLast(':') >= cutoff }
    }

    /** "Send a test reminder": the next day with a collection from [today] on, the kind that fits it. */
    fun testDay(d: AddressData, today: LocalDate): LocalDate? =
        d.daysFrom(today).firstOrNull { day -> d.on(day).any { !it.isCancelled && !it.isEvent } }
}
