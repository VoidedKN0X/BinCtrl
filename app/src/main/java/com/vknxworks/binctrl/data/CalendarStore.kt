package com.vknxworks.binctrl.data

import com.vknxworks.binctrl.data.addresses.Address
import com.vknxworks.binctrl.data.api.ApiException
import com.vknxworks.binctrl.data.api.ApiProblem
import com.vknxworks.binctrl.data.api.RecycleApi
import com.vknxworks.binctrl.data.crypto.DataKeyStore
import com.vknxworks.binctrl.data.model.AddressData
import com.vknxworks.binctrl.data.model.AppLanguage
import com.vknxworks.binctrl.data.model.Fraction
import com.vknxworks.binctrl.data.model.GuideFraction
import com.vknxworks.binctrl.data.model.Organisation
import com.vknxworks.binctrl.data.model.Point
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/** What's known for one address: its data, whether it's being fetched, and why the last refresh failed. */
data class CalendarState(val data: AddressData? = null, val loading: Boolean = false, val error: ApiProblem? = null)

/**
 * What BinCtrl knows about each address: its collections (from two months back to a year ahead), fractions,
 * sorting guide, recycling parks and waste company. Kept in BinCtrl's private storage, encrypted at rest (so it
 * all shows offline and at once on start), and fetched again when it's older than 12 hours (the guide after a
 * week, the parks after a day) or when you ask. The same rules as BinCtrl for Linux (src/store.rs).
 */
class CalendarStore(private val dir: File, private val keys: DataKeyStore, private val api: RecycleApi, private val scope: CoroutineScope) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false; explicitNulls = false }
    private val _states = MutableStateFlow<Map<String, CalendarState>>(emptyMap())
    private val files = ConcurrentHashMap<String, SealedJson>()
    /** One at a time on the disk: deleting waits for a file that is being written, and takes it along. */
    private val disk = Mutex()
    /** Which calendar of an address counts: another one after it was deleted. What was fetched for the earlier one is dropped. */
    private val current = ConcurrentHashMap<String, Any>()
    private val running = ConcurrentHashMap<String, Any>()

    /** Every address's state, by id (only those looked at so far). */
    val states: StateFlow<Map<String, CalendarState>> = _states.asStateFlow()

    private fun file(id: String): SealedJson {
        val safe = id.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.ifEmpty { "x" }
        return files.getOrPut(safe) { SealedJson(File(dir, "$safe.json"), keys) }
    }

    /** Reads the kept copy of [id] the first time it's needed. */
    suspend fun load(id: String): CalendarState {
        _states.value[id]?.let { return it }
        return disk.withLock {
            _states.value[id] ?: run {
                val d = withContext(Dispatchers.IO) { file(id).read()?.let { runCatching { json.decodeFromString(AddressData.serializer(), it) }.getOrNull() } }
                val s = CalendarState(data = d)
                _states.update { it + (id to (it[id] ?: s)) }
                _states.value[id] ?: s
            }
        }
    }

    fun data(id: String): AddressData? = _states.value[id]?.data

    private fun set(id: String, f: (CalendarState) -> CalendarState) = _states.update { it + (id to f(it[id] ?: CalendarState())) }

    fun isStale(d: AddressData?, now: Long = nowSec(), today: LocalDate = LocalDate.now()): Boolean =
        d == null || now - d.fetched > FRESH_SECS || !d.covers(today) || !d.covers(today.plusDays(31))

    /** Refreshes [a] when stale (or always with [force]); true when it's fresh afterwards. */
    suspend fun refresh(a: Address, force: Boolean): Boolean {
        val mine = current.getOrPut(a.id) { Any() }
        val old = load(a.id).data
        if (!force && !isStale(old)) return true
        if (running.putIfAbsent(a.id, mine) != null) return true
        try {
            disk.withLock {
                if (current[a.id] !== mine) return false
                set(a.id) { it.copy(loading = true) }
            }
            val d = withContext(Dispatchers.IO) { fetch(a, old, force) }
            return disk.withLock {
                // Deleted while it was being fetched: it must not come back.
                if (current[a.id] !== mine) return@withLock false
                withContext(Dispatchers.IO) { file(a.id).write(json.encodeToString(AddressData.serializer(), d)) }
                set(a.id) { CalendarState(data = d) }
                true
            }
        } catch (e: Exception) {
            val p = (e as? ApiException)?.problem ?: ApiProblem.NETWORK
            if (current[a.id] === mine) set(a.id) { it.copy(loading = false, error = p) }
            return false
        } finally {
            running.remove(a.id, mine)
        }
    }

    /** [refresh] in the app's scope (the screens don't wait for it). */
    fun refreshLater(a: Address, force: Boolean) {
        scope.launch { refresh(a, force) }
    }

    /** Fetches what's due: always the collections, the guide after a week, the parks and waste company after a day. */
    private suspend fun fetch(a: Address, old: AddressData?, force: Boolean): AddressData = coroutineScope {
        val now = nowSec()
        val (from, until) = range(LocalDate.now())
        val d = old ?: AddressData()
        val wantGuide = force || now - d.guideFetched > GUIDE_SECS || d.guide.isEmpty()
        val wantParks = force || now - d.parksFetched > PARKS_SECS
        val lang = AppLanguage.code
        val cols = async { api.collections(a.zipcodeId, a.streetId, a.houseNumber, from, until) }
        val guide = async { if (wantGuide) runCatching { api.guide(a.zipcodeId, a.streetId, a.houseNumber) }.getOrNull() else null }
        val parks = async { if (wantParks) runCatching { api.parks(a.zipcodeId, lang) }.getOrNull() else null }
        val org = async { if (wantParks) runCatching { api.organisation(a.zipcodeId) } else null }
        val (collections, fr) = cols.await()
        val fractions = d.fractions.toMutableMap().apply { putAll(fr) }
        val g: List<GuideFraction>? = guide.await()
        g?.forEach { gf -> fractions.putIfAbsent(gf.fraction.id, gf.fraction) }
        val p: List<Point>? = parks.await()
        val o: Result<Organisation?>? = org.await()
        d.copy(
            fetched = now,
            from = from.toString(),
            until = until.toString(),
            collections = collections,
            fractions = fractions.toSortedMap(),
            guide = g ?: d.guide,
            guideFetched = if (g != null) now else d.guideFetched,
            parks = p ?: d.parks,
            parksFetched = if (p != null) now else d.parksFetched,
            organisation = o?.getOrNull() ?: d.organisation,
        )
    }

    /** Forgets a removed address's data. */
    fun forget(id: String) {
        drop(id)
        scope.launch(Dispatchers.IO) { disk.withLock { file(id).delete() } }
    }

    /** Clears everything kept (Settings → Clear saved data), logos too. False when a file stayed. */
    suspend fun clearAll(): Boolean = disk.withLock {
        (current.keys + running.keys + _states.value.keys).forEach(::drop)
        withContext(Dispatchers.IO) {
            dir.listFiles()?.forEach { it.delete() }
            files.clear()
            dir.listFiles().isNullOrEmpty()
        }
    }

    /** What is being fetched for [id] now doesn't count any more, and a new fetch may start. */
    private fun drop(id: String) {
        current.remove(id)
        running.remove(id)
        _states.update { it - id }
    }

    /** Every fraction collected at the door at any of [ids], by name (for the reminder settings). */
    fun allFractions(ids: List<String>): List<Fraction> {
        val seen = sortedMapOf<String, Fraction>()
        for (id in ids) {
            val d = data(id) ?: continue
            val collected = d.collections.map { it.fraction }.toSet()
            for ((fid, f) in d.fractions) if (fid in collected) seen.putIfAbsent(fid, f)
        }
        return seen.values.sortedBy { it.name.get().lowercase() }
    }

    companion object {
        /** Fetched again when older than this (when you look at it, or before a reminder). */
        const val FRESH_SECS = 12 * 3600L
        const val GUIDE_SECS = 7 * 86400L
        const val PARKS_SECS = 86400L

        fun nowSec() = System.currentTimeMillis() / 1000

        /** The dates fetched: the first of the month two months back to the end of the month a year ahead. */
        fun range(today: LocalDate): Pair<LocalDate, LocalDate> {
            val first = today.withDayOfMonth(1)
            return first.minusMonths(2) to first.plusMonths(13).minusDays(1)
        }
    }
}
