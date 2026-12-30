package com.vknxworks.binctrl.ui.common

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * What [load] gave, or how it failed. When something newer has taken its place meanwhile (you typed on, or tapped
 * another kind), this throws, whichever way the load ended: only the newest one says how it goes.
 */
suspend fun <T> loaded(load: suspend () -> T): Result<T> {
    val r = runCatching { withContext(Dispatchers.IO) { load() } }
    currentCoroutineContext().ensureActive()
    return r
}
