package com.vknxworks.binctrl.data

import com.vknxworks.binctrl.data.addresses.Address
import com.vknxworks.binctrl.data.addresses.AddressStore
import com.vknxworks.binctrl.data.addresses.Addresses
import com.vknxworks.binctrl.data.addresses.MAX_ADDRESSES
import com.vknxworks.binctrl.data.crypto.DataKeyStore
import com.vknxworks.binctrl.data.crypto.KeyWrapper
import com.vknxworks.binctrl.data.crypto.SealedFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files

/** Your addresses when the phone's secure storage gives its key, is busy, or has lost it. */
class AddressStoreTest {
    private class Phone : KeyWrapper {
        var busy = false
        private var now = 0
        /** The keys that existed when the phone lost them; ones made later work. */
        var dead = emptySet<Int>()
        fun kill() { dead = (1..now).toSet() }
        override fun wrap(plain: ByteArray) = if (busy) throw IOException("busy") else plain.reversedArray() + (++now).toByte()
        override fun unwrap(wrapped: ByteArray): ByteArray = when {
            busy -> throw IOException("busy")
            wrapped.last().toInt() in dead -> throw IllegalStateException("lost")
            else -> wrapped.dropLast(1).reversed().toByteArray()
        }
        override fun isBusy(error: Throwable) = error is IOException
    }

    private lateinit var dir: File
    private val phone = Phone()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val file get() = File(dir, "addresses.json")

    @Before fun setUp() { dir = Files.createTempDirectory("addresses").toFile() }
    @After fun tearDown() { scope.cancel(); dir.deleteRecursively() }

    private fun address(n: Int) = Address(id = "id$n", zipcodeId = "1000-1", streetId = "s", houseNumber = "$n")
    private fun open(retries: List<Long> = emptyList()) = AddressStore(dir, DataKeyStore(dir, phone), scope, retries = retries).also { s -> runBlocking { withTimeout(5_000) { s.loaded.first { it } } } }
    private fun AddressStore.numbers() = all.value.list.map { it.houseNumber }
    private fun until(what: () -> Boolean) = runBlocking { withTimeout(5_000) { while (!what()) kotlinx.coroutines.delay(10) } }
    /** What is on the disk opens and holds [n]. Only reads: a second store here would take part in the saving. */
    private fun saved(vararg n: Int) = until {
        runCatching {
            val key = phone.unwrap(File(dir, DataKeyStore.FILE).readBytes())
            val list = Json { ignoreUnknownKeys = true }.decodeFromString(Addresses.serializer(), String(SealedFile.open(key, file.readBytes())))
            list.list.map { it.houseNumber } == n.map { "$it" }
        }.getOrDefault(false)
    }

    @Test fun addedSealedAndThereAgain() {
        assertEquals("id1", open().add(address(1)))
        saved(1)
        assertTrue(SealedFile.isSealed(file))
        assertEquals(listOf("1"), open().numbers())
    }

    @Test fun aBackupWaitsForTheAddressesAndIsNeverMadeWithoutThem() {
        open().add(address(1)); saved(1)
        // Straight after the start, before they have been read.
        val early = AddressStore(dir, DataKeyStore(dir, phone), scope, retries = emptyList())
        assertEquals(listOf("1"), runBlocking { withTimeout(5_000) { early.current() } }?.list?.map { it.houseNumber })
        phone.kill()
        val s = open()
        assertNull(runBlocking { s.current() })
        assertTrue(runBlocking { s.startEmpty() })
        // What was there is only kept aside now, and a backup says so.
        assertEquals(emptyList<Address>(), runBlocking { s.current() }?.list)
        assertTrue(s.aside.value)
    }

    @Test fun aBusyPhoneHidesNothingAndRefusesChanges() {
        open().add(address(1)); saved(1)
        val before = file.readBytes()
        phone.busy = true
        val s = open()
        assertTrue(s.unreadable.value)
        assertFalse(s.mayStartEmpty.value)
        assertNull(s.add(address(2)))
        assertNull(runBlocking { s.current() })
        assertArrayEquals(before, file.readBytes())
        assertEquals(1, dir.listFiles()!!.count { it.name.startsWith("addresses") })
        phone.busy = false
        s.retry()
        until { !s.unreadable.value }
        assertEquals(listOf("1"), s.numbers())
    }

    @Test fun whatVersion018LeftBehindComesTogetherAgain() {
        // One failed key: the list was set aside, and the next address was saved unencrypted.
        open().add(address(1)); saved(1)
        assertTrue(file.renameTo(File(dir, "addresses.json.unreadable")))
        file.writeText("""{"list":[{"id":"id2","zipcode_id":"1000-1","street_id":"s","house_number":"2"}],"selected":"id2"}""")
        val s = open()
        assertEquals(listOf("2", "1"), s.numbers())
        assertEquals("id2", s.all.value.selected)
        assertTrue(SealedFile.isSealed(file))
        assertFalse(File(dir, "addresses.json.unreadable").exists())
        assertEquals(listOf("2", "1"), open().numbers())
    }

    @Test fun aLostKeyThenStartEmptyThenTheKeyComesBack() {
        open().add(address(1)); saved(1)
        phone.kill()
        val before = file.readBytes()
        val s = open()
        assertTrue(s.unreadable.value && s.mayStartEmpty.value)
        assertNull(s.add(address(2)))
        assertArrayEquals(before, file.readBytes())
        assertTrue(runBlocking { s.startEmpty() })
        assertArrayEquals(before, dir.listFiles()!!.single { it.name.startsWith("addresses.json.unreadable") }.readBytes())
        assertEquals("id2", s.add(address(2)))
        saved(2)
        phone.dead = emptySet()
        assertEquals(listOf("2", "1"), open().numbers())
        assertEquals(0, dir.listFiles()!!.count { it.name.startsWith("addresses.json.unreadable") })
    }

    @Test fun joiningDropsNoAddressAboveTheUsualNumber() {
        val f = AddressStore.file(dir, DataKeyStore(dir, phone))
        val all = f.merge(Addresses((1..10).map(::address), "id3"), Addresses((8..20).map(::address), "id9"))
        assertEquals((1..20).map { "$it" }, all.list.map { it.houseNumber })
        assertEquals("id3", all.selected)
        // And no new one is taken silently above it.
        assertEquals(all to "", all.add(address(21)))
        assertEquals(MAX_ADDRESSES, 12)
    }
}
