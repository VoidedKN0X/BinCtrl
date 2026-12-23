package com.vknxworks.binctrl.data.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonElement
import java.time.LocalDate

/*
 * What BinCtrl keeps from the Recycle! API, in its own small shapes (the API's answers are big and repeat
 * every fraction in full with every collection): the collections of an address, its fractions with their
 * colours and logos, the sorting guide, recycling parks, other collection points and the waste company.
 * Texts come in Dutch, French, German and English; [Names.get] picks the app's language. The same shapes and
 * rules as BinCtrl for Linux (src/model.rs).
 */

/** The language texts are shown in: "en", "nl", "fr" or "de" (set from the phone's language). */
object AppLanguage {
    @Volatile var code: String = "en"

    fun of(tag: String): String = when (tag.lowercase().take(2)) {
        "nl" -> "nl"
        "fr" -> "fr"
        "de" -> "de"
        else -> "en"
    }
}

/** "2026-12-14" (or the date part of "2026-12-14T00:00:00.000Z") as a date. */
fun parseDay(s: String?): LocalDate? {
    if (s == null || s.length < 10) return null
    return runCatching { LocalDate.parse(s.substring(0, 10)) }.getOrNull()
}

/** One text in the API's languages ("nl", "fr", "de", "en"); stored as a plain object, as on Linux. */
@Serializable(with = NamesSerializer::class)
data class Names(val map: Map<String, String> = emptyMap()) {
    /** In the app's language, else the first of Dutch, French, English, German that has it. */
    fun get(): String = getIn(AppLanguage.code)

    /** "-", "/" and blanks count as missing (the API uses them for "nothing here"). */
    fun getIn(lang: String): String {
        fun ok(s: String?) = s != null && s.isNotBlank() && s.trim() != "-" && s.trim() != "/"
        for (l in listOf(lang, "nl", "fr", "en", "de")) {
            val s = map[l]
            if (ok(s)) return s!!.trim()
        }
        return map.toSortedMap().values.firstOrNull { ok(it) }?.trim().orEmpty()
    }

    fun isEmpty(): Boolean = get().isEmpty()

    /** Every name starting with a capital (some organisations write "gft" next to "Restafval" and "PMD"). */
    fun capitalised(): Names = Names(map.mapValues { (_, v) -> v.replaceFirstChar { c -> if (c.isLowerCase()) c.titlecase() else c.toString() } })

    companion object {
        fun from(v: JsonElement?): Names {
            v.obj?.let { o -> return Names(o.mapNotNull { (k, x) -> x.str?.let { k to it } }.toMap()) }
            v.str?.let { return Names(mapOf("nl" to it)) }
            return Names()
        }
    }
}

object NamesSerializer : KSerializer<Names> {
    private val map = MapSerializer(String.serializer(), String.serializer())
    override val descriptor: SerialDescriptor = SerialDescriptor("com.vknxworks.binctrl.Names", map.descriptor)
    override fun serialize(encoder: Encoder, value: Names) = encoder.encodeSerializableValue(map, value.map)
    override fun deserialize(decoder: Decoder): Names = Names(decoder.decodeSerializableValue(map))
}

/** "#66C3FA" when it is one. */
fun validHex(s: String?): String? {
    val t = s?.trim() ?: return null
    val ok = t.length == 7 && t[0] == '#' && t.substring(1).all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }
    return if (ok) t.uppercase() else null
}

const val GREY = "#8A8F98"

/** A kind of waste as the waste company collects it (PMD, paper-cardboard, residual waste, …). */
@Serializable
data class Fraction(
    val id: String = "",
    val name: Names = Names(),
    /** The fraction's own colour (`colors.base`, else `color`). */
    val color: String = GREY,
    val accent: String = "",
    val textColor: String = "",
    /** The logo (asset path, "public/…png"), the regular one and the one for dark fills. */
    val logo: String = "",
    val logoReversed: String = "",
    /** What the logo stands for ("Large household waste (request)"): often says more than the translated name. */
    val logoName: Names = Names(),
) {
    companion object {
        fun from(v: JsonElement?): Fraction? {
            val id = v["id"].str ?: return null
            fun s(vararg path: String): String {
                var cur = v
                for (k in path) cur = cur[k] ?: return ""
                return cur.str.orEmpty()
            }
            val color = s("colors", "base").ifEmpty { s("color") }
            fun logo(kind: String): String {
                for (size in listOf("3x", "2x", "1x")) {
                    val l = s("logo", kind, size)
                    if (l.isNotEmpty()) return l
                }
                return ""
            }
            return Fraction(
                id = id,
                name = Names.from(v["name"]).capitalised(),
                color = validHex(color) ?: GREY,
                accent = validHex(s("colors", "accent")).orEmpty(),
                textColor = validHex(s("colors", "text")).orEmpty(),
                logo = logo("regular"),
                logoReversed = logo("reversed"),
                logoName = Names.from(v["logo"]["name"]),
            )
        }
    }
}

/** An event the waste company announces (a collection day for something special, a campaign). */
@Serializable
data class Event(
    val title: Names = Names(),
    val introduction: Names = Names(),
    val description: Names = Names(),
    val link: Names = Names(),
)

/** One collection (or event) on one day. */
@Serializable
data class Collection(
    val id: String = "",
    /** "2026-12-14". */
    val date: String = "",
    /** The fraction's id (empty for an event). */
    val fraction: String = "",
    /** Not on this day any more: moved to this date (or "" when it was just cancelled). */
    val movedTo: String? = null,
    /** Comes instead of the collection on this date. */
    val movedFrom: String? = null,
    /** Why it changed ("Public holiday"). */
    val reason: Names = Names(),
    val event: Event? = null,
) {
    val day: LocalDate? get() = parseDay(date)
    /** Cancelled or moved away: nothing is collected on this day. */
    val isCancelled: Boolean get() = movedTo != null
    /** Changed in any way (moved here, moved away, cancelled). */
    val isChanged: Boolean get() = movedTo != null || movedFrom != null
    val isEvent: Boolean get() = event != null
}

/** A node of the sorting guide: a fraction has a tree of these, the leaves say what goes in and what doesn't. */
@Serializable
data class GuideNode(
    val title: Names = Names(),
    val subtitle: Names = Names(),
    /** A picture (asset path), per language. */
    val image: Names = Names(),
    val includes: Names = Names(),
    val excludes: Names = Names(),
    val information: Names = Names(),
    /** More about it on the waste company's site. */
    val link: Names = Names(),
    val children: List<GuideNode> = emptyList(),
) {
    val hasRules: Boolean get() = !includes.isEmpty() || !excludes.isEmpty() || !information.isEmpty()

    companion object {
        fun from(v: JsonElement?, depth: Int = 0): GuideNode {
            val rules = v["rules"]
            val img = v["image"]
            val image = img["2x"] ?: img["3x"] ?: img["1x"]
            return GuideNode(
                title = Names.from(v["title"]),
                subtitle = Names.from(v["subtitle"]),
                image = Names.from(image),
                includes = Names.from(rules["includes"]),
                excludes = Names.from(rules["excludes"]),
                information = Names.from(rules["information"]),
                link = Names.from(v["link"]["external"]),
                // A sane depth: the guide is a few levels deep at most.
                children = if (depth > 12) emptyList() else v["variations"].arr.map { from(it, depth + 1) },
            )
        }
    }
}

/** A fraction in the sorting guide. */
@Serializable
data class GuideFraction(val fraction: Fraction = Fraction(), val nodes: List<GuideNode> = emptyList())

/** Opening hours from and until ("09:30", "17:10"). */
@Serializable
data class Hours(val from: String = "", val until: String = "")

/** Opening hours of one weekday (0 = Sunday … 6 = Saturday, as the API counts). */
@Serializable
data class OpeningDay(val day: Int = 0, val hours: List<Hours> = emptyList())

@Serializable
data class OpeningPeriod(val name: String = "", val from: String = "", val until: String = "", val days: List<OpeningDay> = emptyList())

/** A day with other hours (a holiday): closed, or these hours. */
@Serializable
data class ExceptionDay(val date: String = "", val open: Boolean = false, val hours: List<Hours> = emptyList())

/** The API writes many streets in capitals ("STAPSTEENWEG"). */
fun titleCase(s: String): String {
    if (s.any { it.isLowerCase() }) return s
    val out = StringBuilder()
    var start = true
    for (c in s) {
        out.append(if (start) c.uppercase() else c.lowercase())
        start = !c.isLetterOrDigit() && c != '\''
    }
    return out.toString()
}

/** A recycling park or another collection point (glass bin, Bebat point, thrift store). */
@Serializable
data class Point(
    val id: String = "",
    /** "recycling-park", "glassbin", "battery-collection-point", "thrift-store". */
    val kind: String = "",
    val kindName: Names = Names(),
    val name: Names = Names(),
    val street: String = "",
    val houseNumber: String = "",
    val zipcode: String = "",
    val city: String = "",
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val periods: List<OpeningPeriod> = emptyList(),
    val exceptions: List<ExceptionDay> = emptyList(),
    /** What to know before you go (access rules, specific info). */
    val info: Names = Names(),
    val access: Names = Names(),
    val moreLink: Names = Names(),
    val moreTitle: Names = Names(),
) {
    /** "Proeftuinstraat 43, 9000 Gent". */
    fun address(): String {
        val st = listOf(street, houseNumber).filter { it.isNotEmpty() }.joinToString(" ")
        val place = listOf(zipcode, city).filter { it.isNotEmpty() }.joinToString(" ")
        return listOf(st, place).filter { it.isNotEmpty() }.joinToString(", ")
    }

    /** The opening period that holds [day]. */
    fun period(day: LocalDate): OpeningPeriod? {
        val iso = day.toString()
        return periods.firstOrNull { (it.from.isEmpty() || it.from <= iso) && (it.until.isEmpty() || it.until >= iso) }
    }

    /** The regular hours of [day]'s weekday in its period. */
    fun regularHours(day: LocalDate): List<Hours> {
        val wd = day.dayOfWeek.value % 7
        return period(day)?.days?.firstOrNull { it.day == wd }?.hours.orEmpty()
    }

    /** The hours on [day]: an exception day first, else the weekday's hours (empty: closed). */
    fun hoursOn(day: LocalDate): List<Hours> {
        val iso = day.toString()
        exceptions.firstOrNull { it.date == iso }?.let { return if (it.open) it.hours else emptyList() }
        return regularHours(day)
    }

    val hasHours: Boolean get() = periods.any { it.days.isNotEmpty() }

    companion object {
        private fun hoursOf(v: JsonElement?): List<Hours> = v.arr.mapNotNull { h ->
            val a = h["from"].str ?: return@mapNotNull null
            val b = h["until"].str ?: return@mapNotNull null
            Hours(a, b)
        }

        fun from(v: JsonElement?): Point? {
            val id = v["id"].str ?: return null
            fun st(k: String) = v[k].str.orEmpty().trim()
            var lat = v["latitude"].num
            var lon = v["longitude"].num
            if (lat == null || lon == null) {
                val c = v["location"]["coordinates"]
                lat = c.at(1).num ?: 0.0
                lon = c.at(0).num ?: 0.0
            }
            val periods = v["openingPeriods"].arr.map { p ->
                OpeningPeriod(
                    name = p["name"].str.orEmpty(),
                    from = p["from"].str.orEmpty().take(10),
                    until = p["until"].str.orEmpty().take(10),
                    days = p["openingDays"].arr.mapNotNull { d ->
                        val day = d["day"].long ?: return@mapNotNull null
                        if (day < 0) return@mapNotNull null
                        OpeningDay((day % 7).toInt(), hoursOf(d["openingHours"]))
                    },
                )
            }
            val exceptions = v["exceptionDays"].arr.mapNotNull { e ->
                val date = e["date"].str ?: return@mapNotNull null
                ExceptionDay(date.take(10), e["open"].bool ?: false, hoursOf(e["openingHours"]))
            }
            val info = v["info"]
            val rules = info["rules"]
            val more = info["moreInfo"]
            val name = Names.from(v["displayName"]).takeIf { !it.isEmpty() } ?: Names.from(v["name"])
            return Point(
                id = id,
                kind = v["type"]["key"].str.orEmpty(),
                kindName = Names.from(v["type"]["name"]),
                name = Names(name.map.mapValues { titleCase(it.value) }),
                street = titleCase(st("street")),
                houseNumber = listOf(st("houseNumber"), st("busNumber")).filter { it.isNotEmpty() }.joinToString(" "),
                zipcode = st("zipcode"),
                city = titleCase(st("city")),
                lat = lat,
                lon = lon,
                periods = periods,
                exceptions = exceptions,
                info = Names.from(rules["specific"]),
                access = Names.from(rules["access"]["description"]),
                moreLink = Names.from(more["link"]),
                moreTitle = Names.from(more["linkTitle"]),
            )
        }
    }
}

/** The waste company (intercommunale) of an address. */
@Serializable
data class Organisation(
    val name: String = "",
    val description: Names = Names(),
    val url: Names = Names(),
    val phone: String = "",
    val phoneInfo: Names = Names(),
    /** Where to report waste that wasn't collected. */
    val notCollectedUrl: Names = Names(),
) {
    companion object {
        fun from(v: JsonElement?): Organisation? {
            val name = v["name"].str ?: return null
            val c = v["contact"]["wasteNotCollected"]
            return Organisation(
                name = name,
                description = Names.from(v["description"]),
                url = Names.from(v["url"]),
                phone = c["phone"].str.orEmpty(),
                phoneInfo = Names.from(c["info"]),
                notCollectedUrl = Names.from(c["url"]),
            )
        }
    }
}

/** Everything known about one address, kept on the phone so it all shows offline. */
@Serializable
data class AddressData(
    /** When the collections were fetched (unix seconds), and the dates they cover. */
    val fetched: Long = 0,
    val from: String = "",
    val until: String = "",
    val collections: List<Collection> = emptyList(),
    /** Every fraction met in the collections or the guide, by id. */
    val fractions: Map<String, Fraction> = emptyMap(),
    val guide: List<GuideFraction> = emptyList(),
    val guideFetched: Long = 0,
    val parks: List<Point> = emptyList(),
    val parksFetched: Long = 0,
    val organisation: Organisation? = null,
) {
    /** Collections and events on [day] (cancelled ones too, they show struck through). */
    fun on(day: LocalDate): List<Collection> {
        val iso = day.toString()
        return collections.filter { it.date == iso }
    }

    fun fraction(id: String): Fraction? = fractions[id]

    /** The days from [from] on that have something, in order. */
    fun daysFrom(from: LocalDate): List<LocalDate> = collections.mapNotNull { it.day }.filter { it >= from }.distinct().sorted()

    fun covers(day: LocalDate): Boolean {
        val a = parseDay(from) ?: return false
        val b = parseDay(until) ?: return false
        return day >= a && day <= b
    }
}

/** Reads the collections out of the API's `items` (see RecycleApi.collections). */
fun collectionsFrom(items: List<JsonElement>, fractions: MutableMap<String, Fraction>): List<Collection> {
    val out = mutableListOf<Collection>()
    for (v in items) {
        val id = v["id"].str ?: continue
        val ts = v["timestamp"].str ?: continue
        if (parseDay(ts) == null) continue
        val kind = v["type"].str ?: "collection"
        var c = Collection(id = id, date = ts.take(10))
        if (kind == "event") {
            val e = v["event"]
            c = c.copy(event = Event(Names.from(e["title"]), Names.from(e["introduction"]), Names.from(e["description"]), Names.from(e["externalLink"])))
        } else {
            val f = v["fraction"]
            if (f.obj != null) {
                Fraction.from(f)?.let { fr ->
                    c = c.copy(fraction = fr.id)
                    if (fr.id !in fractions) fractions[fr.id] = fr
                }
            } else if (f != null) {
                c = c.copy(fraction = f.str.orEmpty())
            }
            if (c.fraction.isEmpty()) continue
        }
        val ex = v["exception"]
        if (ex.obj != null) {
            fun dateOf(x: JsonElement?) = x["timestamp"].str?.take(10)
            val by = ex["replacedBy"]
            if (by != null) {
                c = c.copy(movedTo = dateOf(by).orEmpty(), reason = Names.from(by["exception"]["reason"]["name"]))
            }
            val replaces = ex["replaces"]
            if (replaces != null) c = c.copy(movedFrom = dateOf(replaces).orEmpty())
            val own = Names.from(ex["reason"]["name"])
            if (!own.isEmpty()) c = c.copy(reason = own)
            val cancelled = (ex["isCancelled"] ?: ex["cancelled"]).bool
            if (c.movedTo == null && c.movedFrom == null && cancelled == true) c = c.copy(movedTo = "")
        }
        out += c
    }
    // In date order, collections before events on a day; the first of each id kept.
    val sorted = out.sortedWith(compareBy<Collection>({ it.date }, { it.isEvent }))
    val res = mutableListOf<Collection>()
    for (c in sorted) if (res.lastOrNull()?.id != c.id) res += c
    return res
}
