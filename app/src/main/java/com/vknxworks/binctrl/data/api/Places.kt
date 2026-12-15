package com.vknxworks.binctrl.data.api

/**
 * Finding a postcode by a town's name. The Recycle! API only searches postcodes by number, so the names come from
 * a bundled list of Belgian postcodes and place names (GeoNames, CC BY 4.0, plus the other languages' names of
 * larger towns; `places-be.tsv`, the same file as BinCtrl for Linux's data/places-be.tsv, made by its
 * scripts/make-places.py): "Rumbeke" → 8800. The same rules as BinCtrl for Linux (src/places.rs).
 */
object Places {
    /** At most this many postcodes are asked of Recycle! for one name, so a short name doesn't fan out. */
    const val MAX_CODES = 8

    /** What was typed in the postcode step. */
    sealed interface Query {
        /** Digits only: "8800", "88". */
        data class Number(val digits: String) : Query
        /** A postcode with a name: "8800 Rumbeke", "Rumbeke 8800". */
        data class CodeAndName(val code: String, val name: String) : Query
        /** A name: "Rumbeke", "sint niklaas". */
        data class Name(val name: String) : Query
    }

    fun parse(q: String): Query {
        val t = q.trim()
        if (t.isNotEmpty() && t.all { it in '0'..'9' }) return Query.Number(t)
        val words = t.split(Regex("\\s+")).filter { it.isNotEmpty() }
        fun isCode(w: String) = w.length == 4 && w.all { it in '0'..'9' }
        if (words.size >= 2) {
            if (isCode(words.first())) return Query.CodeAndName(words.first(), words.drop(1).joinToString(" "))
            if (isCode(words.last())) return Query.CodeAndName(words.last(), words.dropLast(1).joinToString(" "))
        }
        return Query.Name(t)
    }

    private val accents = mapOf(
        "àáâãäåāăą" to "a", "æ" to "ae", "çćč" to "c", "èéêëēėęě" to "e", "ìíîïīį" to "i", "ñńň" to "n",
        "òóôõöøōő" to "o", "œ" to "oe", "ß" to "ss", "ùúûüūůű" to "u", "ýÿ" to "y", "šś" to "s", "žźż" to "z",
    ).flatMap { (chars, rep) -> chars.map { it to rep } }.toMap()

    /**
     * Lower case without accents, every run of other characters one space: "Sint-Niklaas" and "sint niklaas" are
     * both "sint niklaas", "Liège" is "liege".
     */
    fun fold(s: String): String {
        val o = StringBuilder(s.length)
        var space = true
        for (c in s.lowercase()) {
            val rep = accents[c]
            when {
                rep != null -> { o.append(rep); space = false }
                c.isLetterOrDigit() -> { o.append(c); space = false }
                !space -> { o.append(' '); space = true }
            }
        }
        return o.toString().trimEnd()
    }

    /** How well [name] (folded) matches [q] (folded): 0 the same, 1 starts with it, 2 a word starts with it, 3 has it; null no match. */
    fun rank(name: String, q: String): Int? = when {
        q.isEmpty() -> null
        name == q -> 0
        name.startsWith(q) -> 1
        name.split(' ').any { it.startsWith(q) } || name.contains(" $q") -> 2
        name.contains(q) -> 3
        else -> null
    }

    /** Postcode → its place names, each with its folded form. */
    private val places: List<Pair<String, List<String>>> by lazy {
        val text = requireNotNull(Places::class.java.getResourceAsStream("/com/vknxworks/binctrl/places-be.tsv")) { "places-be.tsv" }
            .use { it.readBytes().toString(Charsets.UTF_8) }
        text.lineSequence()
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .mapNotNull { l ->
                val tab = l.indexOf('\t')
                if (tab < 0) null else l.substring(0, tab) to l.substring(tab + 1).split('|').filter { it.isNotEmpty() }.map { fold(it) }
            }
            .toList()
    }

    /** The postcodes whose place names match [q], best match first, at most [max]. */
    fun lookup(q: String, max: Int = MAX_CODES): List<String> {
        val f = fold(q)
        return places
            .mapNotNull { (code, names) -> names.mapNotNull { rank(it, f) }.minOrNull()?.let { it to code } }
            .sortedWith(compareBy({ it.first }, { it.second }))
            .take(max)
            .map { it.second }
    }
}
