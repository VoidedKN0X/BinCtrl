package com.vknxworks.binctrl.data.addresses

import com.vknxworks.binctrl.data.SealedJson
import com.vknxworks.binctrl.data.crypto.DataKeyStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Your addresses, in `addresses.json` in BinCtrl's private storage, encrypted at rest with the app's data key.
 */
class AddressStore(dir: File, keys: DataKeyStore, private val scope: CoroutineScope) {
    private val file = SealedJson(File(dir, "addresses.json"), keys)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }
    private val lock = Mutex()
    private val _all = MutableStateFlow(Addresses())
    private val _loaded = MutableStateFlow(false)

    val all: StateFlow<Addresses> = _all.asStateFlow()
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) {
            lock.withLock {
                val read = file.read()?.let { runCatching { json.decodeFromString(Addresses.serializer(), it) }.getOrNull() }
                if (read != null) _all.value = read.normalized()
                _loaded.value = true
            }
        }
    }

    /** The addresses, once they've been read (for background work). */
    suspend fun current(): Addresses {
        _loaded.first { it }
        return _all.value
    }

    /** Changes the addresses with [f] and saves them. */
    fun update(f: (Addresses) -> Addresses): Addresses {
        val next = f(_all.value).normalized()
        _all.value = next
        scope.launch(Dispatchers.IO) {
            lock.withLock {
                _loaded.first { it }
                file.write(if (_all.value.list.isEmpty()) null else json.encodeToString(Addresses.serializer(), _all.value))
            }
        }
        return next
    }

    /** Adds [a] (or selects the one already there for the same place); its id. */
    fun add(a: Address): String {
        var id = ""
        update { cur -> cur.add(a).also { id = it.second }.first }
        return id
    }

    /** Forgets every address (Forgot PIN). */
    fun clear() {
        _all.value = Addresses()
        scope.launch(Dispatchers.IO) { lock.withLock { file.delete() } }
    }
}
