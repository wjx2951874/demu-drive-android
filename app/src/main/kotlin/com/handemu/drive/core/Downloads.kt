package com.handemu.drive.core

import android.content.Context
import android.os.Environment
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

enum class DownloadState { QUEUED, RUNNING, DONE, FAILED }

class DownloadJob(
    val id: String = UUID.randomUUID().toString(),
    val nodeId: String,
    val displayName: String,
    val size: Long,
) {
    var state by mutableStateOf(DownloadState.QUEUED)
    var received by mutableStateOf(0L)
    var message by mutableStateOf("")
    var path by mutableStateOf("")
    var speed by mutableStateOf(0L)

    private var lastTs = 0L
    private var lastAmount = 0L

    val progress: Float
        get() = if (size <= 0) 0f else (received.toFloat() / size).coerceIn(0f, 1f)

    val remaining: Long
        get() = (size - received).coerceAtLeast(0)

    /** 和上传一样：0.4 秒采一次样算速率 */
    fun markReceived(n: Long) {
        received = n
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

    fun resetProgress() {
        received = 0
        speed = 0
        lastTs = 0
        lastAmount = 0
    }
}

/**
 * 下载队列：和上传队列同一个套路（单线程顺序、失败重试、进度可观测），
 * 只是方向相反：云端 → 本机 Download/Demu微盘。
 */
object Downloads {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val jobs = mutableStateListOf<DownloadJob>()

    fun activeCount(): Int = jobs.count { it.state == DownloadState.QUEUED || it.state == DownloadState.RUNNING }

    fun doneCount(): Int = jobs.count { it.state == DownloadState.DONE }

    fun failedCount(): Int = jobs.count { it.state == DownloadState.FAILED }

    fun clearFinished() {
        jobs.removeAll { it.state == DownloadState.DONE }
    }

    fun targetDir(): File {
        val base = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        return File(base, "Demu微盘")
    }

    fun enqueue(ctx: Context, nodeId: String, name: String, size: Long) {
        val existing = jobs.firstOrNull {
            it.nodeId == nodeId && (it.state == DownloadState.QUEUED || it.state == DownloadState.RUNNING)
        }
        if (existing != null) return
        jobs.add(0, DownloadJob(nodeId = nodeId, displayName = name, size = size))
        scope.launch { pump() }
    }

    fun retry(job: DownloadJob) {
        job.state = DownloadState.QUEUED
        job.message = ""
        job.resetProgress()
        scope.launch { pump() }
    }

    private var running = false

    private suspend fun pump() {
        if (running) return
        running = true
        try {
            while (true) {
                val job = jobs.firstOrNull { it.state == DownloadState.QUEUED } ?: break
                job.state = DownloadState.RUNNING
                try {
                    val f = Thumbs.downloadOriginal(job.nodeId, job.displayName, targetDir()) { sent ->
                        job.markReceived(sent)
                    }
                    job.path = f.absolutePath
                    if (job.size > 0) job.markReceived(job.size)
                    job.speed = 0
                    job.state = DownloadState.DONE
                } catch (e: Exception) {
                    job.state = DownloadState.FAILED
                    job.message = errText(e)
                }
            }
        } finally {
            running = false
        }
    }
}

/** core 层统一错误文案，避免和 ui 层的 errorText 撞名 */
fun errText(e: Throwable): String = when (e) {
    is ApiException -> e.userMessage
    else -> e.message?.takeIf { it.isNotBlank() } ?: "出了点问题，稍后再试"
}
