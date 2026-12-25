package com.vknxworks.binctrl.data

import com.vknxworks.binctrl.data.addresses.Address
import com.vknxworks.binctrl.data.api.RecycleApi
import com.vknxworks.binctrl.data.crypto.DataKeyStore
import com.vknxworks.binctrl.data.crypto.KeyWrapper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.CountDownLatch

/** A calendar that was deleted stays deleted, also when its answer was still on its way. */
class CalendarStoreTest {
    private object Hardware : KeyWrapper {
        override fun wrap(plain: ByteArray) = plain.reversedArray()
        override fun unwrap(wrapped: ByteArray) = wrapped.reversedArray()
    }

    private lateinit var top: File
    private val dir get() = File(top, "calendars")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val server = MockServer()
    private val a = Address(id = "one", zipcodeId = "9000-44021", streetId = "https://data.vlaanderen.be/id/straatnaam-71854", houseNumber = "1")

    @Before fun setUp() { top = Files.createTempDirectory("calendars").toFile() }
    @After fun tearDown() {
        runBlocking { scope.coroutineContext.job.cancelAndJoin() }
        server.close()
        top.deleteRecursively()
    }

    private fun keys() = DataKeyStore(top, Hardware)
    private fun store(keys: DataKeyStore = keys()) = CalendarStore(dir, keys, RecycleApi("BinCtrl/test", server.base), scope)
    private fun kept() = dir.list().orEmpty().toList()

    /** Starts a refresh, does [meanwhile] while the server still thinks about it, and gives what the refresh said. */
    private suspend fun during(s: CalendarStore, meanwhile: suspend () -> Unit): Boolean {
        val go = CountDownLatch(1)
        server.answer.set { seen -> go.await(); server.byPath(seen.path) }
        val asked = synchronized(server.seen) { server.seen.size }
        val refresh = scope.async { s.refresh(a, force = true) }
        withTimeout(10_000) { while (synchronized(server.seen) { server.seen.size } == asked) delay(5) }
        try { meanwhile() } finally { go.countDown(); server.answer.set(null) }
        return withTimeout(20_000) { refresh.await() }
    }

    @Test fun anAnswerThatComesAfterAResetIsNotKept() = runBlocking {
        val keys = keys()
        val s = store(keys)
        assertTrue(s.refresh(a, force = true))
        assertEquals(listOf("one.json"), kept())
        val wipe: suspend () -> Unit = { if (!s.clearAll()) throw IOException() }
        assertFalse(during(s) { assertTrue(forgetSealed(keys, wipe)) })
        assertEquals(emptyList<String>(), kept())
        assertTrue(top.list()!!.none { it.startsWith("data.key") })
        assertNull(s.data(a.id))
        // The same run goes on, and what it saves opens after a restart.
        assertTrue(s.refresh(a, force = true))
        assertTrue(store().load(a.id).data!!.collections.isNotEmpty())
    }

    @Test fun anAddressRemovedMeanwhileLeavesNothing() = runBlocking {
        val s = store()
        assertTrue(s.refresh(a, force = true))
        assertFalse(during(s) { s.forget(a.id); withTimeout(5_000) { while (kept().isNotEmpty()) delay(5) } })
        delay(50)
        assertEquals(emptyList<String>(), kept())
        assertTrue(a.id !in s.states.value)
    }

    @Test fun afterClearingANewRefreshCountsAndTheOldOneDoesNot() = runBlocking {
        val s = store()
        val new = arrayOfNulls<kotlinx.coroutines.Deferred<Boolean>>(1)
        assertFalse(during(s) {
            assertTrue(s.clearAll())
            new[0] = scope.async { s.refresh(a, force = true) }
            delay(50)
        })
        assertTrue(withTimeout(20_000) { new[0]!!.await() })
        assertEquals(listOf("one.json"), kept())
        assertFalse(s.states.value.getValue(a.id).loading)
    }
}
