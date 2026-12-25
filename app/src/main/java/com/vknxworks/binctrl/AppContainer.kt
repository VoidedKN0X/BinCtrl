package com.vknxworks.binctrl

import com.vknxworks.binctrl.data.forgetSealed
import java.io.IOException
import android.content.Context
import com.vknxworks.binctrl.data.Assets
import com.vknxworks.binctrl.data.CalendarStore
import com.vknxworks.binctrl.data.addresses.AddressStore
import com.vknxworks.binctrl.data.api.RecycleApi
import com.vknxworks.binctrl.data.crypto.DataKeyStore
import com.vknxworks.binctrl.data.crypto.KeystoreWrapper
import com.vknxworks.binctrl.data.lock.LockVault
import com.vknxworks.binctrl.data.settings.AppSettings
import com.vknxworks.binctrl.data.settings.SettingsRepository
import com.vknxworks.binctrl.remind.Reminders
import com.vknxworks.binctrl.ui.lock.AppLock
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * How soon the phone's secure storage is asked again while it gives no key: soon at first, then every five minutes for a
 * day.
 */
private val KEEP_TRYING: List<Long> = listOf(300L, 1_000L, 4_000L, 15_000L, 60_000L) + List(288) { 300_000L }

/** Manual dependency container; one per process (also when an alarm or a restart starts BinCtrl without a screen). */
class AppContainer(val context: Context) {
    /**
     * Background work that outlives a screen (saving addresses and settings, refreshing). A failure there (for
     * example a full disk) must never close the app, so it's dropped here instead of crashing.
     */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ -> })

    val settings = SettingsRepository(context, appScope)

    /**
     * The key your addresses and their calendars are encrypted with at rest. Nothing is asked of the phone's
     * secure hardware here: that happens on a background thread, the first time they're read or saved.
     */
    private val dataKeys = DataKeyStore(context.filesDir, KeystoreWrapper("binctrl_data_at_rest"))

    val api = RecycleApi("BinCtrl/${BuildConfig.VERSION_NAME} (Android waste calendar)")

    /** Your addresses. Every change puts the reminders' alarms in line. */
    val addresses = AddressStore(context.filesDir, dataKeys, appScope, onNotSaved = {
        android.os.Handler(android.os.Looper.getMainLooper()).post { android.widget.Toast.makeText(context, R.string.not_saved, android.widget.Toast.LENGTH_LONG).show() }
    }, retries = KEEP_TRYING)

    /** Each address's calendar, guide, parks and waste company. */
    val calendar = CalendarStore(File(context.noBackupFilesDir, "calendars"), dataKeys, api, appScope)

    /** Logos and the guide's pictures. */
    val assets = Assets(File(context.cacheDir, "assets"), api, appScope)

    /** The app lock's PIN and fingerprint key (the shared Ctrl series lock). */
    val vault = LockVault(context, "binctrl")

    init {
        AppLock.onLocked = { onLocked() }
        // The alarms follow the settings and the addresses (once both have been read).
        appScope.launch {
            // While the addresses or the settings can't be read the alarms stay as they are, and go on once it works.
            combine(settings.settings, settings.loaded, addresses.all, addresses.loaded, addresses.unreadable) { s, a, list, b, shut -> if (a && b && !shut) s to list else null }
                .combine(settings.known) { pair, known -> if (known) pair else null }
                .filter { it != null }
                .distinctUntilChanged()
                .collect { pair ->
                    pair?.let { (s, list) ->
                        Reminders.schedule(context, s, list)
                        Reminders.readable(context)
                    }
                }
        }
    }

    /** Turns the app lock on with [pin]. */
    suspend fun enableLock(pin: String) {
        // Unlocked first, so the lock screen doesn't flash up while the PIN is being saved.
        AppLock.markUnlocked()
        withContext(Dispatchers.Default) { vault.setUp(pin) }
    }

    /** Turns the app lock off (after the PIN was confirmed). */
    fun disableLock() {
        vault.disable()
    }

    /**
     * The key behind the PIN can't be used any more and the fingerprint doesn't open the lock either. Unlike "Forgot
     * PIN?" everything stays: nothing is encrypted with that key. The old lock stays until [pin] is saved, so cut off
     * before that, this can be done again.
     */
    suspend fun replaceLostLock(pin: String): Unit = withContext(Dispatchers.Default) { vault.setUp(pin) }

    /**
     * "Forgot PIN?": the PIN can't be recovered, and skipping it would make the lock pointless, so what the lock
     * protects (your addresses, their calendars and reminders) and every setting are deleted and the lock turned
     * off.
     */
    suspend fun forgetEverything(): Boolean = withContext(NonCancellable) { erase() }

    private suspend fun erase(): Boolean {
        val calendars: suspend () -> Unit = { if (!calendar.clearAll()) throw IOException("a calendar stayed") }
        // All of it gone from the phone, or the lock stays on. The settings first: when that fails, nothing else has gone.
        try {
            settings.safe.wipe()
            addresses.wipe()
            calendars()
        } catch (_: IOException) {
            return false
        }
        val rest = withContext(Dispatchers.IO) {
            // The .ics made for a calendar app holds your collections too.
            val shared = File(context.cacheDir, "export").deleteRecursively()
            assets.clear() && shared && Reminders.forget(context)
        }
        // Then the key: nothing else is encrypted with it.
        if (!rest || !forgetSealed(dataKeys, addresses::wipe, calendars)) return false
        // The lock last; when that can't be saved it stays on.
        try {
            vault.disable()
        } catch (_: java.io.IOException) {
            return false
        }
        AppLock.markUnlocked()
        return true
    }

    fun onLocked() {
        vault.close()
    }

    fun onUnlocked() {
        AppLock.markUnlocked()
    }
}

val Context.container: AppContainer
    get() = (applicationContext as BinCtrlApp).container
