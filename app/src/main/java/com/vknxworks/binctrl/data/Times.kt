package com.vknxworks.binctrl.data

/** "07:30" → (7, 30); null for anything that isn't a time of day. The same rules as BinCtrl for Linux. */
fun parseHm(s: String?): Pair<Int, Int>? {
    val parts = s?.split(':') ?: return null
    if (parts.size != 2) return null
    val h = parts[0].trim().toIntOrNull() ?: return null
    val m = parts[1].trim().toIntOrNull() ?: return null
    return if (h in 0..23 && m in 0..59) h to m else null
}

/** Minutes since midnight of "07:30", or [fallback]. */
fun minutesOf(s: String?, fallback: Int): Int = parseHm(s)?.let { it.first * 60 + it.second } ?: fallback

/** "07:30". */
fun hm(h: Int, m: Int): String = "%02d:%02d".format(h, m)
