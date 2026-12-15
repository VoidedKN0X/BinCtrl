package com.vknxworks.binctrl.data.settings

import android.content.Context
import androidx.annotation.StringRes
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vknxworks.binctrl.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.IOException

val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "binctrl")

/** How long BinCtrl can be in the background before the app lock asks again (-1: only after a restart). */
enum class LockTimeout(@StringRes val label: Int, val millis: Long) {
    IMMEDIATELY(R.string.lock_again_immediately, 0L),
    MINUTE_1(R.string.lock_again_1m, 60_000L),
    MINUTES_5(R.string.lock_again_5m, 5 * 60_000L),
    MINUTES_15(R.string.lock_again_15m, 15 * 60_000L),
    HOUR_1(R.string.lock_again_1h, 60 * 60_000L),
    RESTART(R.string.lock_again_restart, -1L),
}

/** 24 or 12 hours, or like the phone. Keys as in BinCtrl for Linux. */
enum class ClockFormat(val key: String, @StringRes val label: Int) {
    SYSTEM("system", R.string.clock_system),
    H24("24", R.string.clock_24),
    H12("12", R.string.clock_12),
}

/** Weeks Upcoming can show. */
val UPCOMING_WEEKS = listOf(4, 8, 12, 26)

/** The same settings as BinCtrl for Linux (data/prefs.rs), plus Android's privacy switches. */
data class AppSettings(
    /** "Run in the background": reminders may wake BinCtrl while it's closed. Off: no reminders. */
    val background: Boolean = true,
    /** The evening before a collection: a reminder at [eveningTime]. */
    val remindEvening: Boolean = false,
    val eveningTime: String = "19:00",
    /** The morning of a collection: a reminder at [morningTime]. */
    val remindMorning: Boolean = false,
    val morningTime: String = "06:30",
    /** Fractions (by id) you don't want reminders for. */
    val mutedFractions: List<String> = emptyList(),
    /** Remind about the waste company's events too. */
    val remindEvents: Boolean = false,
    /** Show the waste company's events in the lists and the calendar. */
    val showEvents: Boolean = true,
    /** Weeks shown in Upcoming. */
    val upcomingWeeks: Int = 8,
    val clock: ClockFormat = ClockFormat.SYSTEM,
    /** App lock: when it asks again after BinCtrl was in the background. */
    val lockTimeout: LockTimeout = LockTimeout.IMMEDIATELY,
    /** "Hide in screenshots": FLAG_SECURE on the app's windows (screenshots, recordings and the Recents preview). */
    val hideScreenshots: Boolean = false,
    /** "Hide in recent apps": the Recents view shows a blank card. Screenshots still work. */
    val hideRecents: Boolean = false,
)

class SettingsRepository(private val context: Context, scope: CoroutineScope) {
    private object K {
        val background = booleanPreferencesKey("background")
        val remindEvening = booleanPreferencesKey("remind_evening")
        val eveningTime = stringPreferencesKey("evening_time")
        val remindMorning = booleanPreferencesKey("remind_morning")
        val morningTime = stringPreferencesKey("morning_time")
        val muted = stringPreferencesKey("muted_fractions")
        val remindEvents = booleanPreferencesKey("remind_events")
        val showEvents = booleanPreferencesKey("show_events")
        val upcomingWeeks = intPreferencesKey("upcoming_weeks")
        val clock = stringPreferencesKey("clock")
        val lockTimeout = stringPreferencesKey("lock_timeout")
        val hideScreenshots = booleanPreferencesKey("hide_screenshots")
        val hideRecents = booleanPreferencesKey("hide_recents")
    }

    /** The saved settings; if the settings file can't be read, the defaults instead of a crash. */
    private val prefs: Flow<Preferences> = context.appDataStore.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    private val current = MutableStateFlow(AppSettings())
    private val read = MutableStateFlow(false)

    /** The settings; the defaults until the saved ones have been read (see [loaded]). */
    val settings: StateFlow<AppSettings> = current

    /**
     * True once the saved settings have been read from storage. Always set after [settings] got its first
     * saved value, so whoever sees `true` here also sees the saved settings.
     */
    val loaded: StateFlow<Boolean> = read

    init {
        scope.launch {
            prefs.map { it.toSettings() }.collect { s ->
                current.value = s
                read.value = true
            }
        }
    }

    /** The saved settings (for background work, which can't wait for the screen's copy). */
    suspend fun read(): AppSettings = prefs.first().toSettings()

    private fun Preferences.toSettings() = AppSettings(
        background = this[K.background] ?: true,
        remindEvening = this[K.remindEvening] ?: false,
        eveningTime = this[K.eveningTime] ?: "19:00",
        remindMorning = this[K.remindMorning] ?: false,
        morningTime = this[K.morningTime] ?: "06:30",
        mutedFractions = this[K.muted]?.split('\n')?.filter { it.isNotEmpty() } ?: emptyList(),
        remindEvents = this[K.remindEvents] ?: false,
        showEvents = this[K.showEvents] ?: true,
        upcomingWeeks = this[K.upcomingWeeks]?.takeIf { it in 2..52 } ?: 8,
        clock = ClockFormat.entries.firstOrNull { it.key == this[K.clock] } ?: ClockFormat.SYSTEM,
        lockTimeout = enumOr(this[K.lockTimeout], LockTimeout.IMMEDIATELY),
        hideScreenshots = this[K.hideScreenshots] ?: false,
        hideRecents = this[K.hideRecents] ?: false,
    )

    /** Saves a change. If the phone's storage fails, the change is dropped instead of closing the app. */
    suspend fun update(transform: (AppSettings) -> AppSettings) {
        try {
            context.appDataStore.edit { p ->
                val s = transform(p.toSettings())
                p[K.background] = s.background
                p[K.remindEvening] = s.remindEvening
                p[K.eveningTime] = s.eveningTime
                p[K.remindMorning] = s.remindMorning
                p[K.morningTime] = s.morningTime
                p[K.muted] = s.mutedFractions.joinToString("\n")
                p[K.remindEvents] = s.remindEvents
                p[K.showEvents] = s.showEvents
                p[K.upcomingWeeks] = s.upcomingWeeks
                p[K.clock] = s.clock.key
                p[K.lockTimeout] = s.lockTimeout.name
                p[K.hideScreenshots] = s.hideScreenshots
                p[K.hideRecents] = s.hideRecents
            }
        } catch (e: IOException) {
            // Nothing to do: the settings stay as they were.
        }
    }
}

private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
    name?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: default
