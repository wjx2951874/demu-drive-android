package com.handemu.drive.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 相册备份：扫系统相册里指定天数内的照片，整批塞进「相册备份」文件夹。
 * 不做常驻后台上传（会被系统杀、也费电），只在打开 App 或手动点的时候跑增量。
 */
object Backup {

    data class Photo(val uri: Uri, val name: String, val size: Long, val date: Long)

    fun permissionName(): String =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES
        else Manifest.permission.READ_EXTERNAL_STORAGE

    fun hasPermission(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, permissionName()) == PackageManager.PERMISSION_GRANTED

    suspend fun scan(ctx: Context, days: Int): List<Photo> = withContext(Dispatchers.IO) {
        val out = ArrayList<Photo>()
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.DATE_MODIFIED,
        )
        val selection: String?
        val args: Array<String>?
        if (days > 0) {
            val sinceSec = System.currentTimeMillis() / 1000 - days * 86400L
            selection = "${MediaStore.Images.Media.DATE_MODIFIED} >= ?"
            args = arrayOf(sinceSec.toString())
        } else {
            selection = null
            args = null
        }
        runCatching {
            ctx.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                args,
                "${MediaStore.Images.Media.DATE_MODIFIED} DESC",
            )?.use { c ->
                val idIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val sizeIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                val dateIdx = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
                while (c.moveToNext() && out.size < 2000) {
                    val id = c.getLong(idIdx)
                    val name = c.getString(nameIdx) ?: "IMG_$id.jpg"
                    val size = c.getLong(sizeIdx)
                    val date = c.getLong(dateIdx) * 1000
                    val uri = Uri.withAppendedPath(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id.toString()
                    )
                    out.add(Photo(uri, name, size, date))
                }
            }
        }
        out
    }

    suspend fun ensureFolder(): String {
        val cached = Store.backupFolderId
        if (cached.isNotBlank()) return cached
        val root = Repo.ls(null)
        val existing = root.items.firstOrNull { it.isFolder && it.name == "相册备份" }
        val id = existing?.id ?: Repo.mkdir(null, "相册备份").id
        Store.backupFolderId = id
        return id
    }

    data class Plan(val photos: List<Photo>, val totalBytes: Long, val freeBytes: Long) {
        val tooBig: Boolean get() = totalBytes > freeBytes
    }

    /** 先算清楚：要传多少张、多少字节、盘里还剩多少，别一股脑传爆配额 */
    suspend fun plan(ctx: Context, days: Int): Plan {
        val photos = scan(ctx, days)
        val total = photos.sumOf { it.size }
        val me = runCatching { Repo.me() }.getOrNull()
        val q = me?.quota ?: AppState.quota
        val free = (q.spaceLimit - q.spaceUsed).coerceAtLeast(0)
        return Plan(photos, total, free)
    }

    /** 只把还没备份过的塞进上传队列；返回入队张数 */
    suspend fun enqueue(ctx: Context, days: Int): Int {
        val p = plan(ctx, days)
        if (p.photos.isEmpty()) return 0
        val folder = ensureFolder()
        val since = Store.backupSince
        val todo = p.photos.filter { it.date > since }.map { it.uri }
        if (todo.isEmpty()) return 0
        Uploads.enqueue(ctx, todo, folder, fromBackup = true)
        Store.backupSince = p.photos.maxOf { it.date }
        return todo.size
    }
}
