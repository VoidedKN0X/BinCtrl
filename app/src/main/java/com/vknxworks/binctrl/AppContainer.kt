package com.vknxworks.binctrl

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
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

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
    val addresses = AddressStore(context.filesDir, dataKeys, appScope)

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
            combine(settings.settings, settings.loaded, addresses.all, addresses.loaded) { s, a, list, b -> if (a && b) s to list else null }
                .filter { it != null }
                .distinctUntilChanged()
                .collect { pair -> pair?.let { (s, list) -> Reminders.schedule(context, s, list) } }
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
     * "Forgot PIN?": the PIN can't be recovered, and skipping it would make the lock pointless, so what the lock
     * protects (your addresses, their calendars and reminders) and every setting are deleted and the lock turned
     * off.
     */
    suspend fun forgetEverything() {
        addresses.clear()
        calendar.clearAll()
        withContext(Dispatchers.IO) { assets.clear() }
        Reminders.forget(context)
        settings.update { AppSettings() }
        vault.disable()
        AppLock.markUnlocked()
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
