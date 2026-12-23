package com.vknxworks.binctrl.data.guide

import com.vknxworks.binctrl.data.model.AddressData
import com.vknxworks.binctrl.data.model.Fraction
import com.vknxworks.binctrl.data.model.GuideFraction
import com.vknxworks.binctrl.data.model.GuideNode
import com.vknxworks.binctrl.data.model.Names

/** The sorting guide's text and search, as in BinCtrl for Linux (src/ui/guide.rs). */
object Guide {
    /** The API's rules are partly HTML (lists, line breaks, entities): plain text with bullets. */
    fun plain(html: String): String {
        var s = html.replace("\r", "")
        for ((from, to) in listOf("<li>" to "• ", "</li>" to "\n", "<br>" to "\n", "<br/>" to "\n", "<br />" to "\n", "</p>" to "\n", "</ul>" to "\n", "</div>" to "\n")) {
            s = s.replace(from, to).replace(from.uppercase(), to)
        }
        // Other tags go.
        val out = StringBuilder()
        var inTag = false
        for (c in s) {
            when {
                c == '<' -> inTag = true
                c == '>' && inTag -> inTag = false
                !inTag -> out.append(c)
            }
        }
        val text = decodeEntities(out.toString())
        // Tidy: trimmed lines, at most one empty line in a row.
        val lines = mutableListOf<String>()
        for (raw in text.lines()) {
            val l = raw.trim().replace(' ', ' ').trim()
            if (l.isEmpty() && (lines.isEmpty() || lines.last().isEmpty())) continue
            lines += l
        }
        while (lines.isNotEmpty() && lines.last().isEmpty()) lines.removeAt(lines.size - 1)
        return lines.joinToString("\n")
    }

    private val ENTITIES = mapOf(
        "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ",
        "eacute" to "é", "egrave" to "è", "ecirc" to "ê", "euml" to "ë", "agrave" to "à", "acirc" to "â",
        "ccedil" to "ç", "ouml" to "ö", "uuml" to "ü", "auml" to "ä", "iuml" to "ï", "icirc" to "î",
        "ocirc" to "ô", "ucirc" to "û", "szlig" to "ß", "hellip" to "…", "rsquo" to "'", "lsquo" to "'",
        "ndash" to "–", "mdash" to "—",
    )

    fun decodeEntities(s: String): String {
        val out = StringBuilder()
        var rest = s
        while (true) {
            val i = rest.indexOf('&')
            if (i < 0) break
            out.append(rest, 0, i)
            val tail = rest.substring(i)
            val end = tail.indexOf(';')
            if (end < 0 || end > 10) {
                out.append('&')
                rest = tail.substring(1)
                continue
            }
            val name = tail.substring(1, end)
            val ch: String? = when {
                name in ENTITIES -> ENTITIES[name]
                name.startsWith("#x") -> name.substring(2).toIntOrNull(16)?.let(::codePoint)
                name.startsWith("#") -> name.substring(1).toIntOrNull()?.let(::codePoint)
                else -> null
            }
            if (ch != null) {
                out.append(ch)
                rest = tail.substring(end + 1)
            } else {
                out.append('&')
                rest = tail.substring(1)
            }
        }
        out.append(rest)
        return out.toString()
    }

    private fun codePoint(cp: Int): String? =
        if (cp in 0..0x10FFFF && cp !in 0xD800..0xDFFF) String(Character.toChars(cp)) else null

    /** Lower case without accents, for matching. */
    fun fold(s: String): String = s.lowercase().map {
        when (it) {
            'à', 'á', 'â', 'ä', 'ã' -> 'a'
            'è', 'é', 'ê', 'ë' -> 'e'
            'ì', 'í', 'î', 'ï' -> 'i'
            'ò', 'ó', 'ô', 'ö', 'õ' -> 'o'
            'ù', 'ú', 'û', 'ü' -> 'u'
            'ç' -> 'c'
            'ñ' -> 'n'
            else -> it
        }
    }.joinToString("")

    /** Every leaf of a fraction's tree (the nodes that say what goes in), with the path to it. */
    fun leaves(nodes: List<GuideNode>): List<List<GuideNode>> = leafPaths(nodes).map { it.second }

    /** Every leaf with the indices of the path to it ("0/2" in a route) and the nodes on it. */
    fun leafPaths(nodes: List<GuideNode>): List<Pair<List<Int>, List<GuideNode>>> {
        val out = mutableListOf<Pair<List<Int>, List<GuideNode>>>()
        fun walk(list: List<GuideNode>, idx: List<Int>, path: List<GuideNode>) {
            list.forEachIndexed { i, n ->
                val ix = idx + i
                val p = path + n
                if (n.children.isEmpty()) out += ix to p else walk(n.children, ix, p)
            }
        }
        walk(nodes, emptyList(), emptyList())
        return out
    }

    /** The node at [path] ("0/2") in [nodes], or null. */
    fun nodeAt(nodes: List<GuideNode>, path: String): GuideNode? {
        var list = nodes
        var node: GuideNode? = null
        for (part in path.split('/').filter { it.isNotEmpty() }) {
            node = list.getOrNull(part.toIntOrNull() ?: return null) ?: return null
            list = node.children
        }
        return node
    }

    /**
     * Where opening a level leads: levels with a single entry are skipped ("Batteries" holds nothing but another
     * "Batteries"), so the first page always offers a choice or is the entry itself. [path] is the level's own path.
     */
    fun landing(nodes: List<GuideNode>, path: String = ""): String {
        var list = nodes
        var at = path
        while (list.size == 1) {
            at = if (at.isEmpty()) "0" else "$at/0"
            list = list[0].children
        }
        return at
    }

    /** A fraction in the list, with its place in the guide and, when another has the same name, what sets it apart. */
    data class Entry(val index: Int, val fraction: GuideFraction, val apart: String?, /** [apart] is something that does not go in. */ val not: Boolean = false)

    /**
     * The fractions to show. Recycle! can list a fraction twice under one name: with the same rules only the first is
     * kept, and one without any rules goes when another has them; with other rules both are kept, each with what tells
     * them apart. When nothing on screen would, only the first is kept as well.
     */
    fun entries(guide: List<GuideFraction>): List<Entry> {
        val out = mutableListOf<Entry>()
        for ((_, same) in guide.withIndex().groupBy { fold(it.value.fraction.name.get().trim()) }) {
            val kept = same.filter { countLeaves(it.value) > 0 }.ifEmpty { same }.distinctBy { rules(it.value.nodes) }
            if (kept.size == 1) {
                out += Entry(kept[0].index, kept[0].value, null)
                continue
            }
            val byName = apartNames(kept.map { it.value.fraction })
            if (byName != null) {
                kept.forEachIndexed { k, (i, gf) -> out += Entry(i, gf, byName[k]) }
                continue
            }
            val names = kept.map { (_, gf) -> lines(gf) }
            val nots = kept.map { (_, gf) -> leaves(gf.nodes).flatMap { p -> textLines(p.last().excludes) } }
            val found = mutableListOf<Entry>()
            kept.forEachIndexed { k, (i, gf) ->
                val others = names.filterIndexed { j, _ -> j != k }.flatten().toSet()
                val line = names[k].firstOrNull { it !in others }
                val not = if (line == null) nots[k].firstOrNull { l -> nots.withIndex().none { (j, o) -> j != k && l in o } } else null
                found += Entry(i, gf, line ?: not, not != null)
            }
            if (found.any { it.apart != null }) out += found else out += found.first()
        }
        return out.sortedBy { it.index }
    }

    /**
     * What tells fractions with the same name apart by their names alone, or null when nothing does. Recycle!'s
     * translations can drop the difference ("Grofvuil" and "Grofvuil op aanvraag" are both "Bulky waste"): the logo's
     * name often keeps it, and else the name in another language does. Null in the list: that one has nothing to add.
     */
    fun apartNames(list: List<Fraction>): List<String?>? {
        fun pick(text: (Fraction) -> String): List<String?>? {
            val all = list.map(text)
            if (all.any { it.isEmpty() } || all.distinctBy { fold(it) }.size != list.size) return null
            return list.mapIndexed { i, f -> all[i].takeIf { fold(it) != fold(f.name.get()) } }
        }
        return pick { it.logoName.get() } ?: listOf("nl", "fr", "de", "en").firstNotNullOfOrNull { l -> pick { it.name.getIn(l) } }
    }

    /** One switch in the reminder settings: a fraction, the ids it stands for and, for a double name, what sets it apart. */
    data class Choice(val ids: List<String>, val fraction: Fraction, val apart: String?)

    /**
     * The collected [fractions] by name, as choices. Those with the same name say what sets them apart: their names,
     * else the addresses they're collected at ([places], by id); when neither does, one choice stands for them all.
     */
    fun choices(fractions: List<Fraction>, places: (String) -> String): List<Choice> =
        fractions.groupBy { fold(it.name.get().trim()) }.values.flatMap { same ->
            if (same.size == 1) return@flatMap listOf(Choice(listOf(same[0].id), same[0], null))
            val at = same.map { places(it.id) }
            val apart = apartNames(same) ?: at.takeIf { l -> l.none { it.isEmpty() } && l.distinct().size == l.size }
            if (apart == null) listOf(Choice(same.map { it.id }, same[0], null)) else same.mapIndexed { i, f -> Choice(listOf(f.id), f, apart[i]) }
        }

    /** What the entries say, without the pictures. */
    private fun rules(nodes: List<GuideNode>): String =
        leaves(nodes).joinToString("\u0000") { p -> p.joinToString("/") { nodeTitle(it) } + "\u0001" + p.last().let { plain(it.includes.get()) + "\u0001" + plain(it.excludes.get()) + "\u0001" + plain(it.information.get()) } }

    /** The lines that may tell a fraction from another with its name: its entries' names first, then their rules. */
    private fun lines(gf: GuideFraction): List<String> {
        val name = gf.fraction.name.get()
        val all = leaves(gf.nodes)
        val titles = all.flatMap { p -> p.flatMap { listOf(it.title.get(), it.subtitle.get()) } }
        val texts = all.flatMap { p -> p.last().let { listOf(it.information, it.includes) } }.flatMap(::textLines)
        return (titles + texts).map { it.trim().removePrefix("• ") }.filter { it.isNotEmpty() && it != name && it != "/" && it != "-" }.distinct()
    }

    private fun textLines(n: Names): List<String> =
        plain(n.get()).lines().map { it.trim().removePrefix("• ").trim() }.filter { it.isNotEmpty() && it != "/" && it != "-" }

    /** How many entries with rules a fraction has. */
    fun countLeaves(g: GuideFraction): Int = leaves(g.nodes).count { it.last().hasRules }

    fun nodeTitle(n: GuideNode): String = n.title.get().ifEmpty { n.subtitle.get() }

    /** One search hit: the fraction (and its place in the guide), the path to the entry, and the line that matched. */
    data class Hit(val fractionIndex: Int, val fraction: GuideFraction, val indices: List<Int>, val path: List<GuideNode>, val snippet: String, val apart: String? = null) {
        val route: String get() = indices.joinToString("/")
        val leaf: GuideNode get() = path.last()

        /** "Glass › Bottles and jars". */
        fun line(): String {
            val name = fraction.fraction.name.get()
            val t = path.map { it.title.get() }.filter { it.isNotEmpty() && it != name }.joinToString(" › ")
            return listOfNotNull(name, apart, t.ifEmpty { null }).distinct().joinToString(" › ")
        }
    }

    /** Where [query] goes (its name, what goes in or what's good to know), and separately where it must not go. */
    fun search(d: AddressData, query: String, max: Int = 40): Pair<List<Hit>, List<Hit>> {
        val q = fold(query.trim())
        val yes = mutableListOf<Hit>()
        val no = mutableListOf<Hit>()
        for ((fi, gf, line, not) in entries(d.guide)) {
            val apart = line.takeUnless { not }
            for ((indices, path) in leafPaths(gf.nodes)) {
                val leaf = path.last()
                val names = path.joinToString("") { "${it.title.get()} ${it.subtitle.get()} " } + gf.fraction.name.get()
                val includes = plain(leaf.includes.get())
                val hitIn = fold(names).contains(q) || fold(includes).contains(q) || fold(plain(leaf.information.get())).contains(q)
                if (hitIn) {
                    if (yes.size < max) yes += Hit(fi, gf, indices, path, snippet(includes, q), apart)
                } else {
                    val excludes = plain(leaf.excludes.get())
                    if (fold(excludes).contains(q) && no.size < max) no += Hit(fi, gf, indices, path, snippet(excludes, q), apart)
                }
            }
        }
        return yes to no
    }

    /** The line of [text] with the first match of [q] (folded), or its first line. */
    fun snippet(text: String, q: String): String {
        for (line in text.lines()) if (fold(line).contains(q)) return line.removePrefix("• ")
        return text.lines().firstOrNull().orEmpty().removePrefix("• ").take(120)
    }
}
