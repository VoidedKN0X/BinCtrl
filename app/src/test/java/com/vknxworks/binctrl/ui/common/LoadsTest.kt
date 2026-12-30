package com.vknxworks.binctrl.ui.common

import com.vknxworks.binctrl.data.api.ApiException
import com.vknxworks.binctrl.data.api.ApiProblem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Test

/** Two loads, the second takes the first one's place; the first can't be broken off and ends when told to. */
class LoadsTest {
    private fun shown(oldEndsLast: Boolean, old: () -> String, new: () -> String = { "new" }): List<String> = runBlocking {
        val shown = mutableListOf<String>()
        val started = CompletableDeferred<Unit>()
        val oldMayEnd = CompletableDeferred<Unit>()
        suspend fun one(load: suspend () -> String) {
            shown += loaded(load).fold({ it }, { "failed: " + (it as? ApiException)?.problem })
        }
        val first: Job = launch { one { started.complete(Unit); withContext(NonCancellable) { oldMayEnd.await() }; old() } }
        started.await()
        first.cancel()
        if (!oldEndsLast) { oldMayEnd.complete(Unit); first.join() }
        launch { one { new() } }.join()
        if (oldEndsLast) { oldMayEnd.complete(Unit); first.join() }
        shown
    }

    private val fails: () -> String = { throw ApiException(ApiProblem.OFFLINE) }

    @Test
    fun onlyTheNewestLoadSaysHowItGoes() {
        for (last in listOf(true, false)) {
            assertEquals("a late answer, old last=$last", listOf("new"), shown(last, { "old" }))
            assertEquals("a late fault, old last=$last", listOf("new"), shown(last, fails))
            assertEquals("the newest fault counts, old last=$last", listOf("failed: OFFLINE"), shown(last, { "old" }, fails))
        }
    }
}
