package com.vknxworks.binctrl.ui.common

import android.content.Context
import com.vknxworks.binctrl.R
import com.vknxworks.binctrl.data.api.ApiProblem
import com.vknxworks.binctrl.data.parseHm
import com.vknxworks.binctrl.data.settings.ClockFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Dates, times and failures in words, in the phone's language. */
object Format {
    private fun locale(context: Context): Locale = context.resources.configuration.locales[0] ?: Locale.getDefault()

    /** "Mon 14 Dec". */
    fun dateLabel(context: Context, d: LocalDate): String {
        val l = locale(context)
        return "${d.dayOfWeek.getDisplayName(TextStyle.SHORT, l).trimEnd('.').replaceFirstChar { it.titlecase(l) }} ${d.dayOfMonth} ${d.month.getDisplayName(TextStyle.SHORT, l).trimEnd('.')}"
    }

    /** "Monday 14 December". */
    fun dateLong(context: Context, d: LocalDate): String {
        val l = locale(context)
        return "${weekday(context, d)} ${d.dayOfMonth} ${d.month.getDisplayName(TextStyle.FULL, l)}"
    }

    /** "Monday". */
    fun weekday(context: Context, d: LocalDate): String {
        val l = locale(context)
        return d.dayOfWeek.getDisplayName(TextStyle.FULL, l).replaceFirstChar { it.titlecase(l) }
    }

    /** "Mo" style weekday heads for the calendar, Monday first. */
    fun weekdayShort(context: Context, dow: java.time.DayOfWeek): String {
        val l = locale(context)
        return dow.getDisplayName(TextStyle.SHORT, l).trimEnd('.').replaceFirstChar { it.titlecase(l) }
    }

    /** "December 2026". */
    fun monthTitle(context: Context, d: LocalDate): String {
        val l = locale(context)
        return "${d.month.getDisplayName(TextStyle.FULL_STANDALONE, l).replaceFirstChar { it.titlecase(l) }} ${d.year}"
    }

    /** "Today", "Tomorrow", "Yesterday", the weekday within a week, else "Mon 14 Dec". */
    fun relativeDay(context: Context, d: LocalDate, today: LocalDate): String = when (d.toEpochDay() - today.toEpochDay()) {
        0L -> context.getString(R.string.today)
        1L -> context.getString(R.string.tomorrow)
        -1L -> context.getString(R.string.yesterday)
        in 2..6 -> weekday(context, d)
        else -> dateLabel(context, d)
    }

    /** [relativeDay] in the middle of a sentence: "tomorrow", "Tuesday", in Dutch "dinsdag". */
    fun relativeDayInline(context: Context, d: LocalDate, today: LocalDate): String =
        inSentence(relativeDay(context, d, today), d.toEpochDay() - today.toEpochDay(), locale(context).language)

    /** A weekday keeps its capital in English and German; Dutch and French write all of them small. */
    internal fun inSentence(day: String, inDays: Long, language: String): String =
        if (inDays in 0..1 || language == "nl" || language == "fr") day.lowercase() else day

    /** "in 3 days", "in 2 weeks". */
    fun inDays(context: Context, n: Long): String = when (n) {
        0L -> context.getString(R.string.today_lower)
        1L -> context.getString(R.string.tomorrow_lower)
        in 2..13 -> context.getString(R.string.in_days, n.toInt())
        else -> context.getString(R.string.in_weeks, (n / 7).toInt())
    }

    fun use24h(context: Context, clock: ClockFormat): Boolean = when (clock) {
        ClockFormat.H24 -> true
        ClockFormat.H12 -> false
        ClockFormat.SYSTEM -> android.text.format.DateFormat.is24HourFormat(context)
    }

    /** "07:30" or "7:30 AM" for a stored "07:30". */
    fun hm(context: Context, s: String, clock: ClockFormat): String {
        val (h, m) = parseHm(s) ?: return s
        return time(context, h, m, clock)
    }

    fun time(context: Context, h: Int, m: Int, clock: ClockFormat): String =
        if (use24h(context, clock)) "%02d:%02d".format(h, m)
        else LocalTime.of(h, m).format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))

    /** "Just now", "5 min ago", "2 h ago", or the date and time. */
    fun ago(context: Context, at: Long, clock: ClockFormat, nowSec: Long = System.currentTimeMillis() / 1000): String {
        val d = (nowSec - at).coerceAtLeast(0)
        return when {
            d < 60 -> context.getString(R.string.just_now)
            d < 3600 -> context.getString(R.string.min_ago, (d / 60).toInt())
            d < 86400 -> context.getString(R.string.h_ago, (d / 3600).toInt())
            else -> {
                val t = java.time.Instant.ofEpochSecond(at).atZone(java.time.ZoneId.systemDefault())
                "${dateLabel(context, t.toLocalDate())}, ${time(context, t.hour, t.minute, clock)}"
            }
        }
    }

    /** A failure in plain words. */
    fun problem(context: Context, p: ApiProblem?): String = context.getString(
        when (p) {
            ApiProblem.NOT_FOUND -> R.string.err_not_found
            ApiProblem.BUSY -> R.string.err_busy
            ApiProblem.SERVER -> R.string.err_server
            ApiProblem.TOO_BIG -> R.string.err_too_big
            ApiProblem.TIMEOUT -> R.string.err_timeout
            ApiProblem.OFFLINE -> R.string.err_offline
            ApiProblem.NETWORK -> R.string.err_network
            ApiProblem.BAD_DATA -> R.string.err_bad_data
            null -> R.string.err_other
        },
    )
}
