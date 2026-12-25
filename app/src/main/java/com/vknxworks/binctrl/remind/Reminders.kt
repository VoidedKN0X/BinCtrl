package com.vknxworks.binctrl.remind

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.vknxworks.binctrl.MainActivity
import com.vknxworks.binctrl.R
import com.vknxworks.binctrl.container
import com.vknxworks.binctrl.data.addresses.Address
import com.vknxworks.binctrl.data.addresses.Addresses
import com.vknxworks.binctrl.data.model.AddressData
import com.vknxworks.binctrl.data.remind.Kind
import com.vknxworks.binctrl.data.remind.Remind
import com.vknxworks.binctrl.data.remind.RemindTexts
import com.vknxworks.binctrl.data.settings.AppSettings
import com.vknxworks.binctrl.ui.common.Format
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Reminders: the evening before a collection (at the time you choose) and/or the morning of it, per address and
 * per fraction. BinCtrl doesn't keep running for them: Android's alarm clock wakes it at those times (inexact, so
 * Android can save battery; no exact-alarm permission), BinCtrl looks at its kept calendar (refreshed when it's
 * older than 12 hours), notifies and is done. After a restart of the phone the alarms are set again and a time
 * missed while it was off still reminds you if it isn't too late (evening reminders until midnight, morning ones
 * until noon), and never twice. The rules are BinCtrl for Linux's (src/remind.rs, here [Remind]).
 */
object Reminders {
    const val CHANNEL = "reminders"
    const val ACTION_CHECK = "com.vknxworks.binctrl.remind.CHECK"
    const val EXTRA_KIND = "kind"
    const val EXTRA_TARGET = "target"
    private const val STATE = "remind_state"
    private const val KEY_SENT = "sent"
    private const val KEY_LAST = "last_check"
    private const val NOTIFY_BASE = 2000
    private const val UNREADABLE = "unreadable"
    private const val WINDOW_MS = 10 * 60_000L

    internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val checking = Mutex()

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.channel_reminders_body)
            },
        )
    }

    fun allowed(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Reminders are on for at least one address and one time, and BinCtrl may run in the background. */
    fun wanted(p: AppSettings, a: Addresses): Boolean = p.background && (p.remindEvening || p.remindMorning) && a.list.any { it.remind }

    private fun texts(context: Context) = object : RemindTexts {
        override fun tomorrow(fractions: String) = context.getString(R.string.remind_tomorrow, fractions)
        override fun today(fractions: String) = context.getString(R.string.remind_today, fractions)
        override fun putOut() = context.getString(R.string.remind_put_out)
        override fun collectedToday() = context.getString(R.string.remind_collected_today)
        override fun insteadOf(fraction: String, day: LocalDate, reason: String) =
            if (reason.isEmpty()) context.getString(R.string.remind_instead, fraction, Format.dateLabel(context, day))
            else context.getString(R.string.remind_instead_reason, fraction, Format.dateLabel(context, day), reason)
        override fun and(list: String, last: String) = context.getString(R.string.join_and, list, last)
        override fun dateLabel(day: LocalDate) = Format.dateLabel(context, day)
    }

    // ---------------------------------------------------------------- scheduling

    private fun pending(context: Context, kind: Kind, backup: Boolean = false): PendingIntent = PendingIntent.getBroadcast(
        context,
        kind.ordinal + 1 + if (backup) 10 else 0,
        Intent(context, RemindReceiver::class.java).setAction(ACTION_CHECK).putExtra(EXTRA_KIND, kind.key),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** The next time [minutes] after midnight comes, after [now]. */
    fun nextAt(now: LocalDateTime, minutes: Int): LocalDateTime {
        val t = LocalTime.of(minutes / 60, minutes % 60)
        val today = now.toLocalDate().atTime(t)
        return if (today.isAfter(now)) today else today.plusDays(1)
    }

    /** Puts the alarms in line with the settings: one for each time that's on, or none. */
    fun schedule(context: Context, p: AppSettings, a: Addresses?) {
        // They can't be opened now: whether reminders are wanted isn't known, so they stay on.
        val want = if (a == null) p.background && (p.remindEvening || p.remindMorning) else wanted(p, a)
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        context.getSystemService(NotificationManager::class.java)?.cancel(UNREADABLE, 2)
        val now = LocalDateTime.now()
        for ((kind, on, minutes) in listOf(
            Triple(Kind.EVENING, p.remindEvening, Remind.eveningMinutes(p)),
            Triple(Kind.MORNING, p.remindMorning, Remind.morningMinutes(p)),
        )) {
            val pi = pending(context, kind)
            val backup = pending(context, kind, backup = true)
            if (!want || !on) {
                am.cancel(pi)
                am.cancel(backup)
                continue
            }
            val at = nextAt(now, minutes).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            // Neither is exact (no exact-alarm permission): a 10-minute window, which Android keeps while the phone
            // is in use; and one allowed while the phone dozes, which Android may bring up to an hour late. Whichever
            // comes first reminds you; the other finds it already sent.
            runCatching { am.setWindow(AlarmManager.RTC_WAKEUP, at, WINDOW_MS, pi) }
            runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, backup) }
        }
    }

    /** The settings can't be read: the alarm that just came is set again for the same time tomorrow, and nothing else changes. */
    private fun again(context: Context, kind: Kind) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val at = System.currentTimeMillis() + 24 * 60 * 60_000L - WINDOW_MS / 2
        runCatching { am.setWindow(AlarmManager.RTC_WAKEUP, at, WINDOW_MS, pending(context, kind)) }
        runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(context, kind, backup = true)) }
    }

    /** [schedule] with what is saved; [came]: the alarm this follows. After a restart of the phone Android has forgotten the alarms. */
    suspend fun scheduleSaved(context: Context, came: Kind?) {
        val c = context.container
        val p = c.settings.saved()
        if (p != null) schedule(context, p, c.addresses.current()) else if (came != null) again(context, came) else if (Kind.entries.none { isSet(context, it) }) waiting(context)
    }

    private fun isSet(context: Context, kind: Kind): Boolean = PendingIntent.getBroadcast(
        context, kind.ordinal + 1, Intent(context, RemindReceiver::class.java).setAction(ACTION_CHECK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
    ) != null

    /** No alarm is set and the settings that say when can't be read: said, when an address has reminders on. */
    private suspend fun waiting(context: Context) {
        val list = saved(context)
        if (list == null) unreadable(context)
        else if (list.list.any { it.remind }) tell(context, 2, R.string.settings_unreadable, R.string.settings_unreadable_restart)
    }

    // ---------------------------------------------------------------- checking

    private fun state(context: Context) = context.getSharedPreferences(STATE, Context.MODE_PRIVATE)

    /**
     * Checks and sends what's due. [kind] null: whatever is due now; with [force] the time window and "already
     * sent" are ignored. Returns how many reminders went out.
     */
    suspend fun check(context: Context, kind: Kind?, force: Boolean): Int = checking.withLock {
        val c = context.container
        val known = c.settings.saved()
        val p = known ?: c.settings.settings.value
        val now = LocalDateTime.now()
        // The settings can't be read, but this alarm was set when they could: that reminder was wanted.
        val blind = kind != null && known == null
        val due = Remind.dueNow(p, now.hour * 60 + now.minute)
        val k = when {
            blind -> kind!!
            kind != null && force -> kind
            kind != null && kind == due -> kind
            kind == null && due != null -> due
            else -> return@withLock 0
        }
        val today = now.toLocalDate()
        val day = Remind.dayFor(k, today)
        val all = saved(context)
        if (all == null) {
            unreadable(context)
            return@withLock 0
        }
        if (!force && !blind && !wanted(p, all)) return@withLock 0
        val list = all.list.filter { it.remind || force }
        val several = all.list.size > 1
        val st = state(context)
        val sent = st.getString(KEY_SENT, "").orEmpty().split('\n').filter { it.isNotEmpty() }.toMutableList()
        var count = 0
        for (a in list) {
            val key = Remind.key(k, a.id, day)
            if (!force && key in sent) continue
            // A refresh when the kept calendar is old; the kept copy when that fails or takes too long.
            withTimeoutOrNull(25_000) { c.calendar.refresh(a, force = false) }
            val d = c.calendar.data(a.id) ?: continue
            val words = Remind.compose(k, a, d, day, p, several, texts(context))
            if (words != null) {
                post(context, a, words.first, words.second, day)
                count++
            }
            if (!force) sent += key
        }
        st.edit()
            .putString(KEY_SENT, Remind.prune(sent, today).joinToString("\n"))
            .putLong(KEY_LAST, System.currentTimeMillis() / 1000)
            .apply()
        count
    }

    /** The addresses, after a moment for a phone that is busy (a receiver only gets a few seconds); null: they can't be opened. */
    private suspend fun saved(context: Context): Addresses? {
        val c = context.container
        withTimeoutOrNull(6_000) {
            c.addresses.loaded.first { it }
            c.addresses.unreadable.first { !it }
        }
        return if (c.addresses.loaded.value) c.addresses.current() else null
    }

    /** A reminder is due and your addresses can't be opened: said once, not silently skipped. */
    private fun unreadable(context: Context) = tell(context, 1, R.string.unreadable_title, R.string.unreadable_notify)

    private fun tell(context: Context, id: Int, title: Int, text: Int) {
        if (!allowed(context)) return
        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).setAction(Intent.ACTION_MAIN).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val body = context.getString(text)
        val n = NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(title)).setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true).setOnlyAlertOnce(true).setContentIntent(open).build()
        runCatching { context.getSystemService(NotificationManager::class.java)?.notify(UNREADABLE, id, n) }
    }

    /** They are open again: "Your addresses can't be opened" goes. */
    fun readable(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(UNREADABLE, 1)
    }

    /** Settings → "Send a test reminder": the next collection of [a], now. False when there's none. */
    fun sendTest(context: Context, a: Address, d: AddressData?, p: AppSettings): Boolean {
        if (d == null) return false
        val today = LocalDate.now()
        val day = Remind.testDay(d, today) ?: return false
        val kind = if (day == today) Kind.MORNING else Kind.EVENING
        val (title0, body) = Remind.compose(kind, a, d, day, p.copy(mutedFractions = emptyList()), true, texts(context)) ?: return false
        var title = title0
        if (day.toEpochDay() - today.toEpochDay() > 1) {
            val list = title.substringAfter(": ", title)
            title = "${Format.dateLabel(context, day)} · $list"
        }
        post(context, a, title, body, day)
        return true
    }

    private fun post(context: Context, a: Address, title: String, body: String, day: LocalDate) {
        if (!allowed(context)) return
        ensureChannel(context)
        val target = "day/$day/${a.id}"
        val open = PendingIntent.getActivity(
            context,
            a.id.hashCode(),
            Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_MAIN)
                .putExtra(EXTRA_TARGET, target)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body.substringBefore('\n'))
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .build()
        runCatching { context.getSystemService(NotificationManager::class.java)?.notify(NOTIFY_BASE + (a.id.hashCode() and 0xFFFF), n) }
    }

    /** Forgets which reminders were sent, and for which addresses (Forgot PIN). False when that can't be saved. */
    fun forget(context: Context): Boolean {
        context.getSystemService(NotificationManager::class.java)?.cancelAll()
        return state(context).edit().clear().commit()
    }
}

/** Android's alarm for a reminder time: checks and notifies (not exported: only BinCtrl's alarms reach it). */
class RemindReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Reminders.ACTION_CHECK) return
        val kind = Kind.entries.firstOrNull { it.key == intent.getStringExtra(Reminders.EXTRA_KIND) }
        val app = context.applicationContext
        val result = goAsync()
        Reminders.scope.launch {
            try {
                Reminders.check(app, kind, force = false)
            } catch (_: Exception) {
                // Never crash in the background.
            } finally {
                runCatching { Reminders.scheduleSaved(app, kind) }
                result.finish()
            }
        }
    }
}

/**
 * After the phone restarts, BinCtrl is updated or the clock or time zone changes: the alarms are set again (Android
 * forgets them), and what's due now is sent if it wasn't yet. Only Android itself sends these broadcasts.
 */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> Unit
            else -> return
        }
        val app = context.applicationContext
        val result = goAsync()
        Reminders.scope.launch {
            try {
                Reminders.scheduleSaved(app, null)
                Reminders.check(app, null, force = false)
            } catch (_: Exception) {
            } finally {
                result.finish()
            }
        }
    }
}
