package com.handemu.drive.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 缩略图与预览：内存 LRU + 磁盘缓存，网络走盘上已经缩好的 320px WebP。 */
object Thumbs {
    private var ctx: Context? = null

    private val mem = object : LruCache<String, Bitmap>(32 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun init(c: Context) {
        ctx = c.applicationContext
    }

    fun cached(id: String): Bitmap? = mem.get("t:$id") ?: mem.get("p:$id")

    private fun dir(): File {
        val d = File(ctx!!.cacheDir, "thumbs")
        if (!d.exists()) d.mkdirs()
        return d
    }

    fun cacheBytes(): Long {
        val files = dir().listFiles() ?: return 0
        return files.sumOf { it.length() }
    }

    fun clear() {
        mem.evictAll()
        dir().listFiles()?.forEach { it.delete() }
    }

    suspend fun load(id: String): Bitmap? = withContext(Dispatchers.IO) {
        mem.get("t:$id")?.let { return@withContext it }
        val f = File(dir(), "t_$id.webp")
        if (!f.exists() || f.length() == 0L) {
            val ok = runCatching {
                val (stream, _) = Api.stream("/api/files/$id/download?thumb=1")
                stream.use { input ->
                    f.outputStream().use { out -> input.copyTo(out) }
                }
                true
            }.getOrDefault(false)
            if (!ok || !f.exists()) return@withContext null
        }
        val bm = runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull()
        if (bm != null) mem.put("t:$id", bm)
        bm
    }

    /** 点开看大图：preview 不扣月流量，按屏幕宽度采样，别把几十兆原图整个读进内存 */
    suspend fun loadPreview(id: String, maxWidth: Int = 1440): Bitmap? = withContext(Dispatchers.IO) {
        mem.get("p:$id")?.let { return@withContext it }
        val f = File(dir(), "p_$id.bin")
        if (!f.exists() || f.length() == 0L) {
            val ok = runCatching {
                val (stream, _) = Api.stream("/api/files/$id/download?preview=1")
                stream.use { input ->
                    f.outputStream().use { out -> input.copyTo(out) }
                }
                true
            }.getOrDefault(false)
            if (!ok || !f.exists()) return@withContext null
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, bounds)
        var sample = 1
        while (bounds.outWidth / sample > maxWidth * 2) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bm = runCatching { BitmapFactory.decodeFile(f.absolutePath, opts) }.getOrNull()
        if (bm != null) mem.put("p:$id", bm)
        bm
    }

    /** 下载原件到指定目录，返回落盘路径 */
    suspend fun downloadOriginal(id: String, name: String, destDir: File, onProgress: (Long) -> Unit): File =
        withContext(Dispatchers.IO) {
            if (!destDir.exists()) destDir.mkdirs()
            val target = File(destDir, uniqueName(destDir, name))
            val tmp = File(destDir, "${target.name}.part")
            val (stream, total) = Api.stream("/api/files/$id/download")
            stream.use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var sent = 0L
                    var last = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        sent += n
                        if (sent - last > 256 * 1024) {
                            last = sent
                            onProgress(if (total > 0) sent else sent)
                        }
                    }
                    onProgress(sent)
                }
            }
            if (tmp.exists()) {
                tmp.renameTo(target)
            }
            target
        }

    fun uniqueName(dir: File, name: String): String {
        if (!File(dir, name).exists()) return name
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 1
        while (File(dir, "$base ($i)$ext").exists()) i++
        return "$base ($i)$ext"
    }
}
