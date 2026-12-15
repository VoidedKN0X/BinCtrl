package com.vknxworks.binctrl.data

import com.vknxworks.binctrl.data.crypto.DataKeyStore
import com.vknxworks.binctrl.data.crypto.SealedFile
import java.io.File

/**
 * One file of personal data in BinCtrl's private storage, encrypted at rest with the app's data key
 * ([DataKeyStore], [SealedFile]). A sealed file that can't be opened (the key in the phone's secure storage is
 * gone, or the file is damaged) is never overwritten: it is moved aside as `<name>.unreadable` and a new one
 * starts. Call from a background thread; callers keep one writer per file.
 */
class SealedJson(private val file: File, private val keys: DataKeyStore) {
    private val tmp = File(file.parentFile, "${file.name}.tmp")
    private val aside = File(file.parentFile, "${file.name}.unreadable")

    /** Set when an unreadable file couldn't be moved aside: nothing is written over it. */
    @Volatile private var blocked = false

    /** The file's text, or null when there is none (or it can't be read). */
    @Synchronized
    fun read(): String? {
        if (!file.exists()) return null
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
        if (!SealedFile.isSealed(bytes)) return String(bytes, Charsets.UTF_8)
        val key = keys.get(create = false)
        val plain = key?.let { runCatching { SealedFile.open(it, bytes) }.getOrNull() }
        if (plain == null) {
            val moved = runCatching {
                val target = if (aside.exists()) File(file.parentFile, "${aside.name}.${System.currentTimeMillis()}") else aside
                file.renameTo(target)
            }.getOrDefault(false)
            if (!moved) blocked = true
            return null
        }
        return String(plain, Charsets.UTF_8)
    }

    /** Writes [text] sealed (or deletes the file for null). False when it couldn't. */
    @Synchronized
    fun write(text: String?): Boolean {
        if (blocked) return false
        return runCatching {
            if (text == null) {
                file.delete()
            } else {
                file.parentFile?.mkdirs()
                val plain = text.toByteArray(Charsets.UTF_8)
                val sealed = keys.get(create = true)?.let { SealedFile.sealChecked(it, plain) }
                SealedFile.writeAtomic(file, tmp, sealed ?: plain)
            }
            true
        }.getOrDefault(false)
    }

    /** Deletes the file and anything set aside, and writes again from now on. */
    @Synchronized
    fun delete() {
        file.delete()
        tmp.delete()
        file.parentFile?.listFiles()?.filter { it.name.startsWith(aside.name) }?.forEach { it.delete() }
        blocked = false
    }
}
