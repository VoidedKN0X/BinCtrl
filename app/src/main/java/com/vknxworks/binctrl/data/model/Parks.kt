package com.vknxworks.binctrl.data.model

import com.vknxworks.binctrl.data.minutesOf
import java.time.LocalDate

/** Whether a park is open now, or when it opens next. */
sealed interface ParkStatus {
    /** No opening hours known. */
    data object Unknown : ParkStatus
    data class OpenUntil(val until: String) : ParkStatus
    /** Opens at [from] on [day] ([inDays] from today; 0 = later today). */
    data class OpensAt(val day: LocalDate, val inDays: Int, val from: String) : ParkStatus
    /** Not in the next two weeks. */
    data object Closed : ParkStatus

    val isOpen: Boolean get() = this is OpenUntil

    companion object {
        /** [p]'s status at [nowMin] minutes after midnight on [today]. */
        fun of(p: Point, today: LocalDate, nowMin: Int): ParkStatus {
            if (!p.hasHours) return Unknown
            for (h in p.hoursOn(today)) {
                if (nowMin >= minutesOf(h.from, 0) && nowMin < minutesOf(h.until, 0)) return OpenUntil(h.until)
            }
            for (i in 0 until 14) {
                val day = today.plusDays(i.toLong())
                for (h in p.hoursOn(day)) {
                    if (i > 0 || minutesOf(h.from, 0) > nowMin) return OpensAt(day, i, h.from)
                }
            }
            return Closed
        }
    }
}

/** The search box around your recycling parks for other collection points: (south, west, north, east). */
fun pointsArea(parks: List<Point>): DoubleArray? {
    val located = parks.filter { it.lat != 0.0 }
    if (located.isEmpty()) return null
    val s = located.minOf { it.lat }
    val n = located.maxOf { it.lat }
    val w = located.minOf { it.lon }
    val e = located.maxOf { it.lon }
    return doubleArrayOf(s - 0.02, w - 0.03, n + 0.02, e + 0.03)
}
