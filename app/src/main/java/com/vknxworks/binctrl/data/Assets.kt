package com.vknxworks.binctrl.data

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.vknxworks.binctrl.data.api.RecycleApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * The fractions' logos and the sorting guide's pictures from assets.recycleapp.be: fetched once, kept in the
 * cache folder and shown from there (also offline). Public pictures, so they aren't encrypted.
 */
class Assets(private val dir: File, private val api: RecycleApi, private val scope: CoroutineScope) {
    private val memory = LruCache<String, ImageBitmap>(96)
    private val failed = ConcurrentHashMap.newKeySet<String>()
    @Volatile private var cleared = 0
    private val loading = ConcurrentHashMap<String, Deferred<ImageBitmap?>>()

    private fun file(path: String) = File(dir, path.map { if (it.isLetterOrDigit() || it in ".-_@") it else '_' }.joinToString(""))

    /** The picture at [path] when it's already in memory. */
    fun cached(path: String): ImageBitmap? = if (path.isEmpty()) null else memory.get(path)

    /** The picture at [path]: from memory, the cache folder, or fetched (null when there is none). */
    suspend fun get(path: String): ImageBitmap? {
        if (path.isEmpty() || !RecycleApi.validAssetPath(path)) return null
        memory.get(path)?.let { return it }
        if (path in failed) return null
        val job = loading.getOrPut(path) {
            scope.async(Dispatchers.IO) {
                try {
                    val f = file(path)
                    val round = cleared
                    decode(runCatching { f.readBytes() }.getOrNull())?.let { return@async it }
                    val bytes = runCatching { api.asset(path) }.getOrNull()
                    val bmp = decode(bytes)
                    if (bmp != null && bytes != null) {
                        runCatching { keep(f, bytes, round) }
                    } else {
                        failed += path
                    }
                    bmp
                } finally {
                    loading.remove(path)
                }
            }
        }
        val bmp = job.await()
        if (bmp != null) memory.put(path, bmp)
        return bmp
    }

    private fun decode(bytes: ByteArray?): ImageBitmap? {
        if (bytes == null || bytes.isEmpty()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
        }.getOrNull()
    }

    /** Not when everything was deleted while it was being fetched. */
    @Synchronized
    private fun keep(f: File, bytes: ByteArray, round: Int) {
        if (round != cleared) return
        dir.mkdirs()
        val tmp = File(dir, "${f.name}.tmp")
        tmp.writeBytes(bytes)
        tmp.renameTo(f)
    }

    /** Forgets every picture (Settings → Clear saved data). False when a file stayed. */
    @Synchronized
    fun clear(): Boolean {
        cleared++
        memory.evictAll()
        failed.clear()
        dir.listFiles()?.forEach { it.delete() }
        return dir.listFiles().isNullOrEmpty()
    }
}
