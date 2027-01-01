package com.handemu.drive.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class DriveItem(
    val id: String,
    val name: String,
    val kind: String,
    val size: Long,
    val mime: String,
    val parentId: String?,
    val starred: Boolean,
    val updatedAt: Long,
    val trashedAt: Long?,
    val refs: Int,
) {
    val isFolder: Boolean get() = kind == "folder"
    val isImage: Boolean get() = mime.startsWith("image/")
    val isVideo: Boolean get() = mime.startsWith("video/")
    val isText: Boolean get() = mime.startsWith("text/") || mime.contains("json") || mime.contains("xml")
}

data class Crumb(val id: String, val name: String)

data class LsResult(val parentId: String?, val crumbs: List<Crumb>, val items: List<DriveItem>)

data class Quota(
    val spaceUsed: Long = 0,
    val spaceLimit: Long = 5L * 1024 * 1024 * 1024,
    val monthUsed: Long = 0,
    val monthLimit: Long = 3L * 1024 * 1024 * 1024,
)

data class MeInfo(
    val enabled: Boolean = true,
    val uid: String = "",
    val nickname: String = "",
    val email: String = "",
    val quota: Quota = Quota(),
    val fileCount: Int = 0,
    val folderCount: Int = 0,
)

data class ShareItem(
    val id: String,
    val token: String,
    val url: String,
    val nodeName: String,
    val hasPassword: Boolean,
    val sponsor: Boolean,
    val expiresAt: Long?,
    val maxDownloads: Int,
    val downloads: Int,
    val views: Int,
    val revoked: Boolean,
)

/** 应用全局可观察状态：登录态、配额、上传队列、当前目录 */
object AppState {
    var me by mutableStateOf<MeInfo?>(null)
    var loggedIn by mutableStateOf(Store.isLoggedIn())
    var quota by mutableStateOf(Quota())
    var uploading by mutableStateOf(0)
    var uploadDone by mutableStateOf(0)
    var lastError by mutableStateOf("")
    /** 界面外观（0 跟随系统 / 1 浅 / 2 深），设置页改完主页立刻跟着变 */
    var themeMode by mutableStateOf(Store.themeMode)

    fun clear() {
        loggedIn = false
        me = null
        quota = Quota()
    }
}

fun bytesText(n: Long): String {
    if (n < 1024) return "$n B"
    val kb = n / 1024.0
    if (kb < 1024) return String.format("%.0f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format("%.1f MB", mb)
    return String.format("%.2f GB", mb / 1024.0)
}

/** 速率：3.2 MB/s 这种写法，B/s 时保留整数 */
fun rateText(bps: Long): String {
    if (bps <= 0) return "— /s"
    if (bps < 1024) return "$bps B/s"
    val kb = bps / 1024.0
    if (kb < 1024) return String.format("%.0f KB/s", kb)
    val mb = kb / 1024.0
    return String.format("%.1f MB/s", mb)
}

/** 剩余时间：按当前速度粗估，说不出就不说 */
fun etaText(remaining: Long, bps: Long): String {
    if (bps <= 0 || remaining <= 0) return ""
    val sec = remaining / bps
    return when {
        sec < 1 -> "马上好"
        sec < 60 -> "还剩 ${sec} 秒"
        sec < 3600 -> "还剩 ${sec / 60} 分 ${sec % 60} 秒"
        else -> "还剩 ${sec / 3600} 小时 ${(sec % 3600) / 60} 分"
    }
}

fun timeText(ts: Long): String {
    if (ts <= 0) return ""
    val d = java.util.Date(ts)
    val fmt = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA)
    return fmt.format(d)
}
