package com.handemu.drive.core

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

enum class UploadState { QUEUED, RUNNING, DONE, FAILED, CANCELED }

class UploadJob(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val parentId: String?,
    val displayName: String,
    val knownSize: Long,
) {
    var state by mutableStateOf(UploadState.QUEUED)
    var sent by mutableStateOf(0L)
    var size by mutableStateOf(knownSize)
    var message by mutableStateOf("")
    var speed by mutableStateOf(0L)

    private var lastTs = 0L
    private var lastAmount = 0L

    val progress: Float
        get() = if (size <= 0) 0f else (sent.toFloat() / size).coerceIn(0f, 1f)

    /** 剩多少还没传，速度未知时返回 0 */
    val remaining: Long
        get() = (size - sent).coerceAtLeast(0)

    /** 进度推进顺带算速率：约 0.4 秒采一次样，太快数字会乱跳 */
    fun markSent(n: Long) {
        sent = n
        val now = System.currentTimeMillis()
        if (lastTs == 0L) {
            lastTs = now
            lastAmount = n
            return
        }
        val dt = now - lastTs
        if (dt >= 400) {
            speed = (((n - lastAmount) * 1000) / dt).coerceAtLeast(0)
            lastTs = now
            lastAmount = n
        }
    }

    /** 开始/重试时清零，别让上一轮的速度和基数值串到这一轮 */
    fun resetProgress() {
        sent = 0
        speed = 0
        lastTs = 0
        lastAmount = 0
    }

    fun finish() {
        sent = size
        speed = 0
    }
}

/**
 * 上传队列：单线程顺序跑，一次一个，失败单独重试。
 * 小于 64MB 才算 sha256 走秒传；更大的不读全量，直接分片传。
 */
object Uploads {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val jobs = mutableStateListOf<UploadJob>()

    private const val SEC_UPLOAD_LIMIT = 64L * 1024 * 1024

    fun activeCount(): Int = jobs.count { it.state == UploadState.QUEUED || it.state == UploadState.RUNNING }

    fun doneCount(): Int = jobs.count { it.state == UploadState.DONE }

    fun failedCount(): Int = jobs.count { it.state == UploadState.FAILED }

    fun label(): String {
        val running = jobs.firstOrNull { it.state == UploadState.RUNNING }
        return when {
            running != null -> "正在上传 ${running.displayName}（${(running.progress * 100).toInt()}%）"
            activeCount() > 0 -> "排队 ${activeCount()} 个，等一会儿"
            failedCount() > 0 -> "${failedCount()} 个没传成功，点一下重试"
            else -> ""
        }
    }

    fun enqueue(ctx: Context, uris: List<Uri>, parentId: String?) {
        for (u in uris) {
            val name = queryName(ctx, u)
            val size = querySize(ctx, u)
            val job = UploadJob(uri = u, parentId = parentId, displayName = name, knownSize = size)
            jobs.add(job)
        }
        pump(ctx)
    }

    fun retry(ctx: Context, job: UploadJob) {
        if (job.state != UploadState.FAILED) return
        job.state = UploadState.QUEUED
        job.resetProgress()
        job.message = ""
        pump(ctx)
    }

    fun clearFinished() {
        jobs.removeAll { it.state == UploadState.DONE || it.state == UploadState.CANCELED }
    }

    private var running = false

    private fun pump(ctx: Context) {
        if (running) return
        running = true
        scope.launch {
            try {
                while (true) {
                    val next = jobs.firstOrNull { it.state == UploadState.QUEUED } ?: break
                    try {
                        uploadOne(ctx.applicationContext, next)
                    } catch (e: ApiException) {
                        next.state = UploadState.FAILED
                        next.message = e.userMessage
                        if (e.httpCode == 401) Store.clearLogin()
                    } catch (e: Exception) {
                        next.state = UploadState.FAILED
                        next.message = e.message ?: "上传失败"
                    }
                }
            } finally {
                running = false
            }
        }
    }

    private suspend fun uploadOne(ctx: Context, job: UploadJob) = withContext(Dispatchers.IO) {
        job.state = UploadState.RUNNING
        job.resetProgress()
        val cr = ctx.contentResolver
        val mime = cr.getType(job.uri) ?: "application/octet-stream"
        val name = job.displayName.ifBlank { "未命名文件" }
        var size = job.size
        if (size <= 0) size = querySize(ctx, job.uri)
        job.size = size

        val sha = if (size in 1..SEC_UPLOAD_LIMIT) sha256Of(ctx, job.uri) else ""

        val initBody = JSONObject()
            .put("name", name)
            .put("size", size)
            .put("mime", mime)
            .put("sha256", sha)
        if (job.parentId != null) initBody.put("parentId", job.parentId)
        val init = Api.post("/api/files/init", initBody)

        if (init.optBoolean("done")) {
            job.finish()
            job.state = UploadState.DONE
            job.message = if (init.optBoolean("instant")) "盘里已有同样的文件，秒传完成" else "已完成"
            return@withContext
        }

        val mode = init.optString("mode")
        if (mode == "cos") {
            val key = init.optString("key")
            val putUrl = init.optString("url")
            val code = Api.putStream(putUrl, size, mime) { out ->
                cr.openInputStream(job.uri)?.use { input ->
                    copyWithProgress(input, out) { n ->
                        job.markSent(n)
                    }
                } ?: throw IllegalStateException("读不到这个文件")
            }
            if (code !in 200..299) throw ApiException(code, null, "直传失败（$code），重试一下")
            val body = JSONObject()
                .put("key", key).put("name", name).put("size", size).put("mime", mime).put("sha256", sha)
            if (job.parentId != null) body.put("parentId", job.parentId)
            Api.post("/api/files/commit", body)
            job.finish()
            job.state = UploadState.DONE
            job.message = "已完成"
            return@withContext
        }

        val uploadId = init.optString("uploadId")
        if (uploadId.isBlank()) throw IllegalStateException("服务端没给上传任务")
        val chunkSize = init.optLong("chunkSize", 4L * 1024 * 1024).toInt()
        val chunkCount = init.optInt("chunkCount", 1)
        val buffer = ByteArray(chunkSize)
        var total = 0L
        cr.openInputStream(job.uri)?.use { input ->
            for (i in 0 until chunkCount) {
                var filled = 0
                while (filled < chunkSize) {
                    val n = input.read(buffer, filled, chunkSize - filled)
                    if (n <= 0) break
                    filled += n
                }
                if (filled == 0) break
                val payload = if (filled == chunkSize) buffer else buffer.copyOf(filled)
                val resp = Api.request(
                    "/api/files/chunk/$uploadId/$i",
                    "PUT",
                    payload,
                    "application/octet-stream",
                )
                if (!resp.optBoolean("ok", true)) throw IllegalStateException("第 ${i + 1} 片没传上去")
                total += filled
                job.markSent(total)
            }
        } ?: throw IllegalStateException("读不到这个文件")

        Api.post("/api/files/complete", JSONObject().put("uploadId", uploadId))
        job.finish()
        job.state = UploadState.DONE
        job.message = "已完成"
    }

    private fun copyWithProgress(
        input: java.io.InputStream,
        out: java.io.OutputStream,
        onProgress: (Long) -> Unit,
    ) {
        val buf = ByteArray(64 * 1024)
        var total = 0L
        var last = 0L
        while (true) {
            val n = input.read(buf)
            if (n <= 0) break
            out.write(buf, 0, n)
            total += n
            // 每 256KB 推一次进度，别把 UI 刷爆
            if (total - last >= 256 * 1024) {
                last = total
                onProgress(total)
            }
        }
        out.flush()
        onProgress(total)
    }

    private fun sha256Of(ctx: Context, uri: Uri): String {
        return try {
            val md = MessageDigest.getInstance("SHA-256")
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                val buf = ByteArray(128 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    md.update(buf, 0, n)
                }
            }
            md.digest().joinToString("") { String.format("%02x", it) }
        } catch (e: Exception) {
            ""
        }
    }

    fun queryName(ctx: Context, uri: Uri): String {
        var name = uri.lastPathSegment ?: "文件"
        try {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) {
                    val v = c.getString(idx)
                    if (!v.isNullOrBlank()) name = v
                }
            }
        } catch (e: Exception) { /* 忽略，用路径末段 */ }
        return name.substringAfterLast('/')
    }

    fun querySize(ctx: Context, uri: Uri): Long {
        try {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0 && c.moveToFirst() && !c.isNull(idx)) return c.getLong(idx)
            }
        } catch (e: Exception) { }
        return 0L
    }
}
