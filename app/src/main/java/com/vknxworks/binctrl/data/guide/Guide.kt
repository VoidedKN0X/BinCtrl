package com.vknxworks.binctrl.data.guide

import com.vknxworks.binctrl.data.model.AddressData
import com.vknxworks.binctrl.data.model.GuideFraction
import com.vknxworks.binctrl.data.model.GuideNode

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

    /** How many entries with rules a fraction has. */
    fun countLeaves(g: GuideFraction): Int = leaves(g.nodes).count { it.last().hasRules }

    fun nodeTitle(n: GuideNode): String = n.title.get().ifEmpty { n.subtitle.get() }

    /** One search hit: the fraction (and its place in the guide), the path to the entry, and the line that matched. */
    data class Hit(val fractionIndex: Int, val fraction: GuideFraction, val indices: List<Int>, val path: List<GuideNode>, val snippet: String) {
        val route: String get() = indices.joinToString("/")
        val leaf: GuideNode get() = path.last()

        /** "Glass › Bottles and jars". */
        fun line(): String {
            val name = fraction.fraction.name.get()
            val t = path.map { it.title.get() }.filter { it.isNotEmpty() && it != name }.joinToString(" › ")
            return if (t.isEmpty()) name else "$name › $t"
        }
    }

    /** Where [query] goes (its name, what goes in or what's good to know), and separately where it must not go. */
    fun search(d: AddressData, query: String, max: Int = 40): Pair<List<Hit>, List<Hit>> {
        val q = fold(query.trim())
        val yes = mutableListOf<Hit>()
        val no = mutableListOf<Hit>()
        d.guide.forEachIndexed { fi, gf ->
            for ((indices, path) in leafPaths(gf.nodes)) {
                val leaf = path.last()
                val names = path.joinToString("") { "${it.title.get()} ${it.subtitle.get()} " } + gf.fraction.name.get()
                val includes = plain(leaf.includes.get())
                val hitIn = fold(names).contains(q) || fold(includes).contains(q) || fold(plain(leaf.information.get())).contains(q)
                if (hitIn) {
                    if (yes.size < max) yes += Hit(fi, gf, indices, path, snippet(includes, q))
                } else {
                    val excludes = plain(leaf.excludes.get())
                    if (fold(excludes).contains(q) && no.size < max) no += Hit(fi, gf, indices, path, snippet(excludes, q))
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
