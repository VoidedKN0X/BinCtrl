package com.vknxworks.binctrl.data.addresses

import com.vknxworks.binctrl.data.crypto.DataKeyStore
import com.vknxworks.binctrl.data.crypto.Kept
import com.vknxworks.binctrl.data.crypto.KeptFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Your addresses, in `addresses.json` in BinCtrl's private storage, encrypted at rest with the app's data key and never
 * written unencrypted ([Kept]).
 */
class AddressStore(dir: File, keys: DataKeyStore, scope: CoroutineScope, onNotSaved: () -> Unit = {}, retries: List<Long>? = null) {
    private val _all = MutableStateFlow(Addresses())
    private val kept = file(dir, keys).let { f ->
        if (retries == null) Kept(f, Addresses(), keys, scope, onChange = { _all.value = it }, onNotSaved = onNotSaved)
        else Kept(f, Addresses(), keys, scope, onChange = { _all.value = it }, onNotSaved = onNotSaved, retries = retries)
    }

    val all: StateFlow<Addresses> = _all.asStateFlow()
    /** They have been read, or can't be opened ([unreadable]). */
    val loaded: StateFlow<Boolean> = kept.ready
    /** The file can't be opened. It stays as it is and nothing is saved while this is true. */
    val unreadable: StateFlow<Boolean> = kept.unreadable
    val mayStartEmpty: StateFlow<Boolean> = kept.mayStartEmpty
    /** Addresses that can't be opened are kept aside: they aren't in [all], nor in a backup. */
    val aside: StateFlow<Boolean> = kept.aside

    init {
        kept.start()
    }

    /** The addresses, once they've been read (for background work); null when they can't be opened. */
    suspend fun current(): Addresses? {
        kept.ready.first { it }
        return if (unreadable.value) null else _all.value
    }

    /** Changes the addresses with [f] and saves them. Null, and nothing changed, while they aren't there. */
    fun update(f: (Addresses) -> Addresses): Addresses? {
        if (!loaded.value || unreadable.value) return null
        var next: Addresses? = null
        kept.post { now -> f(now).normalized().also { next = it } }
        return next
    }

    /** Adds [a] (or selects the one already there for the same place); its id, or null when it couldn't be added. */
    fun add(a: Address): String? {
        var id: String? = null
        return if (update { cur -> cur.add(a).also { id = it.second }.first }?.find(id.orEmpty()) != null) id else null
    }

    /** "Try again". */
    fun retry() = kept.retry()

    /** Keeps what can't be opened aside and starts empty. False: that didn't work, nothing changed. */
    suspend fun startEmpty(): Boolean = kept.startEmpty()

    /** Forgets every address (Forgot PIN). */
    suspend fun wipe() = kept.wipe()

    companion object {
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }

        fun file(dir: File, keys: DataKeyStore) = KeptFile(
            dir, "addresses.json", keys, Addresses(),
            decode = { json.decodeFromString(Addresses.serializer(), it).normalized() },
            encode = { json.encodeToString(Addresses.serializer(), it) },
            // Today's own, then what only the older copy has. More than the usual number may be there: none is dropped.
            merge = { now, older -> Addresses(now.list + older.list.filter { o -> now.list.none { it.id == o.id || it.samePlace(o) } }, now.selected.ifEmpty { older.selected }).normalized() },
        )
    }
}
