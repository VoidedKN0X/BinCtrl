package com.vknxworks.binctrl.data.settings

import com.vknxworks.binctrl.data.addresses.Address
import com.vknxworks.binctrl.data.addresses.Addresses
import com.vknxworks.binctrl.data.addresses.MAX_ADDRESSES
import com.vknxworks.binctrl.data.hm
import com.vknxworks.binctrl.data.parseHm
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * The settings part of a backup. The same fields as BinCtrl for Linux (data/backup.rs), so a file from either
 * restores on the other; Android adds its privacy switches (Linux ignores them). Every field is optional:
 * anything missing or unknown keeps its value. Never the PIN or keys.
 */
@Serializable
data class ExportedSettings(
    /** Linux only (Android follows the phone's theme): kept as it was in the file, never applied here. */
    val theme: String? = null,
    val wallpaperColour: Boolean? = null,
    val reduceTransparency: Boolean? = null,
    val remindEvening: Boolean? = null,
    val eveningTime: String? = null,
    val remindMorning: Boolean? = null,
    val morningTime: String? = null,
    val mutedFractions: List<String>? = null,
    val remindEvents: Boolean? = null,
    val showEvents: Boolean? = null,
    val upcomingWeeks: Int? = null,
    val clock: String? = null,
    /** Android: restoring can only make it sooner. */
    val lockTimeout: String? = null,
    /** Android: restoring can only turn these on, never off. */
    val hideScreenshots: Boolean? = null,
    val hideRecents: Boolean? = null,
)

/** A BinCtrl backup: your addresses and the plain settings ("app": "BinCtrl", "format": 1). */
@Serializable
data class SettingsExport(
    val app: String = APP,
    val format: Int = FORMAT,
    val created: String? = null,
    val appVersion: String? = null,
    val addresses: List<Address> = emptyList(),
    val settings: ExportedSettings = ExportedSettings(),
) {
    companion object {
        const val APP = "BinCtrl"
        const val FORMAT = 1
    }
}

class BackupFormatException(val newer: Boolean) : Exception()

object SettingsBackups {
    const val MAX_BYTES = 512 * 1024

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
        explicitNulls = false
        coerceInputValues = true
    }

    fun from(addresses: Addresses, s: AppSettings, wallpaperColour: Boolean, reduceTransparency: Boolean, appVersion: String, now: String) = SettingsExport(
        created = now,
        appVersion = appVersion,
        addresses = addresses.list,
        settings = ExportedSettings(
            wallpaperColour = wallpaperColour,
            reduceTransparency = reduceTransparency,
            remindEvening = s.remindEvening,
            eveningTime = s.eveningTime,
            remindMorning = s.remindMorning,
            morningTime = s.morningTime,
            mutedFractions = s.mutedFractions,
            remindEvents = s.remindEvents,
            showEvents = s.showEvents,
            upcomingWeeks = s.upcomingWeeks,
            clock = s.clock.key,
            lockTimeout = s.lockTimeout.name,
            hideScreenshots = s.hideScreenshots,
            hideRecents = s.hideRecents,
        ),
    )

    fun export(e: SettingsExport): String = json.encodeToString(SettingsExport.serializer(), e)

    private fun short(s: String, max: Int) = s.codePointCount(0, s.length) <= max && s.none { it.isISOControl() }

    private fun plausible(a: Address): Boolean =
        a.id.isNotEmpty() && a.id.length <= 40 && a.id.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' || it == '_' } &&
            a.zipcodeId.isNotBlank() && short(a.zipcodeId, 40) &&
            a.streetId.isNotBlank() && short(a.streetId, 200) &&
            a.houseNumber.isNotBlank() && short(a.houseNumber, 20) &&
            short(a.zipcode, 10) &&
            (a.nickname == null || short(a.nickname, 60)) &&
            (a.street.map.values + a.city.map.values).all { short(it, 200) }

    /** Reads and checks a backup. Nothing changes here. */
    fun parse(text: String): SettingsExport {
        // The app has to be in the file itself, not just the default of a missing field.
        val raw = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: throw BackupFormatException(newer = false)
        if ((raw["app"] as? JsonPrimitive)?.contentOrNull != SettingsExport.APP) throw BackupFormatException(newer = false)
        val e = runCatching { json.decodeFromString(SettingsExport.serializer(), text) }.getOrNull() ?: throw BackupFormatException(newer = false)
        if (e.format > SettingsExport.FORMAT) throw BackupFormatException(newer = true)
        if (e.addresses.size > MAX_ADDRESSES || !e.addresses.all(::plausible)) throw BackupFormatException(newer = false)
        return e
    }

    /**
     * Your addresses become the backup's (the same place or id once). A backup without any leaves yours: up to 0.1.10 one
     * could be made while the addresses hadn't been read.
     */
    fun applyAddresses(cur: Addresses, e: SettingsExport): Addresses {
        if (e.addresses.isEmpty()) return cur
        val list = mutableListOf<Address>()
        for (a in e.addresses) if (list.none { it.id == a.id || it.samePlace(a) }) list += a
        return cur.copy(list = list.take(MAX_ADDRESSES)).normalized()
    }

    /** "7:30" or "07:30" as "07:30"; null when it isn't a time. */
    private fun time(t: String?): String? = parseHm(t)?.let { hm(it.first, it.second) }

    /**
     * [s] applied to [cur]: anything missing or unknown keeps its value; privacy only gets stricter ("Lock again"
     * sooner, the hide switches on, never the other way round).
     */
    fun apply(s: ExportedSettings, cur: AppSettings): AppSettings {
        val lock = LockTimeout.entries.firstOrNull { it.name == s.lockTimeout }
        return cur.copy(
            clock = ClockFormat.entries.firstOrNull { it.key == s.clock } ?: cur.clock,
            eveningTime = time(s.eveningTime) ?: cur.eveningTime,
            morningTime = time(s.morningTime) ?: cur.morningTime,
            upcomingWeeks = s.upcomingWeeks?.takeIf { it in 2..52 } ?: cur.upcomingWeeks,
            mutedFractions = s.mutedFractions?.filter { short(it, 64) }?.take(64) ?: cur.mutedFractions,
            remindEvening = s.remindEvening ?: cur.remindEvening,
            remindMorning = s.remindMorning ?: cur.remindMorning,
            remindEvents = s.remindEvents ?: cur.remindEvents,
            showEvents = s.showEvents ?: cur.showEvents,
            lockTimeout = if (lock != null && lock.ordinal <= cur.lockTimeout.ordinal) lock else cur.lockTimeout,
            hideScreenshots = cur.hideScreenshots || s.hideScreenshots == true,
            hideRecents = cur.hideRecents || s.hideRecents == true,
        )
    }
}
