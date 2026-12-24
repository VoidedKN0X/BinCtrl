package com.vknxworks.binctrl.data

import com.vknxworks.binctrl.data.crypto.DataKeyStore
import com.vknxworks.binctrl.data.crypto.SealedFile
import com.vknxworks.binctrl.data.crypto.isCurrent
import com.vknxworks.binctrl.data.crypto.openSealed
import com.vknxworks.binctrl.data.crypto.sealNew
import java.io.File

/**
 * One file in BinCtrl's private storage that can be fetched again (an address's calendar), encrypted at rest with the
 * app's data key and never written unencrypted. One that can't be opened stays until a new one takes its place. What
 * exists nowhere else, your addresses, is kept by [com.vknxworks.binctrl.data.crypto.KeptFile] instead. Call from a
 * background thread; callers keep one writer per file.
 */
class SealedJson(private val file: File, private val keys: DataKeyStore) {
    private val tmp = File(file.parentFile, "${file.name}.tmp")

    /** The file's text, or null when there is none (or it can't be read). One that isn't sealed yet is sealed. */
    @Synchronized
    fun read(): String? {
        if (!file.exists()) return null
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
        val sealed = SealedFile.isSealed(bytes)
        val plain = if (sealed) keys.openSealed(bytes) ?: return null else bytes
        val text = String(plain, Charsets.UTF_8)
        if (!sealed || !keys.isCurrent(bytes)) write(text)
        return text
    }

    /** Writes [text] sealed. False when it couldn't: then the file is as it was. */
    @Synchronized
    fun write(text: String): Boolean = runCatching {
        val sealed = keys.sealNew(text.toByteArray(Charsets.UTF_8)) ?: return false
        file.parentFile?.mkdirs()
        SealedFile.writeAtomic(file, tmp, sealed)
        true
    }.getOrDefault(false)

    /** Deletes the file and any copy an earlier version set aside. */
    @Synchronized
    fun delete() {
        file.delete()
        tmp.delete()
        file.parentFile?.listFiles()?.filter { it.name.startsWith("${file.name}.unreadable") }?.forEach { it.delete() }
    }
}
