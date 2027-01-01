package com.handemu.drive.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.handemu.drive.core.DownloadJob
import com.handemu.drive.core.DownloadState
import com.handemu.drive.core.Downloads
import com.handemu.drive.core.UploadJob
import com.handemu.drive.core.UploadState
import com.handemu.drive.core.Uploads
import com.handemu.drive.core.bytesText
import com.handemu.drive.core.etaText
import com.handemu.drive.core.rateText
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.ui.graphics.Color

private val DL_GREEN = Color(0xFF3DBE72)
private val FAIL_RED = Color(0xFFE5484D)

/**
 * 传输页：上传、下载分成两栏（顶部分段切换），各自三段：正在传 / 失败 / 已完成。
 * 上传方向 ↑ 蓝色，下载方向 ↓ 绿色，一眼能分清是往云端还是往本机。
 */
@Composable
fun TransferScreen() {
    val color = MiuixTheme.colorScheme
    val ctx = LocalContext.current
    val scroll = MiuixScrollBehavior()
    var pane by remember { mutableIntStateOf(0) }   // 0=上传 1=下载

    val upRunning = Uploads.jobs.filter { it.state == UploadState.QUEUED || it.state == UploadState.RUNNING }
    val upFailed = Uploads.jobs.filter { it.state == UploadState.FAILED }
    val upDone = Uploads.jobs.filter { it.state == UploadState.DONE }

    val downRunning = Downloads.jobs.filter { it.state == DownloadState.QUEUED || it.state == DownloadState.RUNNING }
    val downFailed = Downloads.jobs.filter { it.state == DownloadState.FAILED }
    val downDone = Downloads.jobs.filter { it.state == DownloadState.DONE }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection),
        containerColor = color.surface,
        topBar = {
            TopAppBar(
                title = "传输",
                largeTitle = "传输",
                color = color.surface,
                titleColor = color.onSurface,
                largeTitleColor = color.onSurface,
                scrollBehavior = scroll,
                actions = {
                    TextButton(
                        text = "清理已完成",
                        onClick = {
                            Uploads.clearFinished()
                            Downloads.clearFinished()
                            Toaster.show("已清理完成记录")
                        },
                    )
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            // 分段：直接上 Miuix 官方的带轮廓 TabRow（最新那套玻璃分段控件），不自己拼方块
            TabRowWithContour(
                listOf(
                    if (upRunning.isNotEmpty()) "上传 · ${upRunning.size}" else "上传",
                    if (downRunning.isNotEmpty()) "下载 · ${downRunning.size}" else "下载",
                ),
                pane,
                { pane = it },
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )

            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                if (pane == 0) {
                    item { GroupTitle("正在上传 · ${upRunning.size}", Modifier.padding(horizontal = 0.dp)) }
                    if (upRunning.isEmpty()) item { EmptyLine("现在没有在上传") }
                    items(upRunning, key = { it.id }) { job -> UploadRow(job) }

                    item { GroupTitle("没传成功 · ${upFailed.size}", Modifier.padding(horizontal = 0.dp)) }
                    if (upFailed.isEmpty()) item { EmptyLine("都挺顺利的") } else
                        items(upFailed, key = { it.id }) { job ->
                            UploadRow(job) {
                                PillButton("重试", color.primary) { Uploads.retry(ctx, job) }
                            }
                        }

                    item { GroupTitle("已完成 · ${upDone.size}", Modifier.padding(horizontal = 0.dp)) }
                    if (upDone.isEmpty()) item { EmptyLine("还没有传过东西") } else
                        items(upDone.take(60), key = { it.id }) { job -> UploadRow(job) }
                } else {
                    item { GroupTitle("正在下载 · ${downRunning.size}", Modifier.padding(horizontal = 0.dp)) }
                    if (downRunning.isEmpty()) item { EmptyLine("现在没有在下载") }
                    items(downRunning, key = { it.id }) { job -> DownloadRow(job) }

                    item { GroupTitle("没下成功 · ${downFailed.size}", Modifier.padding(horizontal = 0.dp)) }
                    if (downFailed.isEmpty()) item { EmptyLine("没有失败的") } else
                        items(downFailed, key = { it.id }) { job ->
                            DownloadRow(job) {
                                PillButton("重试", color.primary) { Downloads.retry(job) }
                            }
                        }

                    item { GroupTitle("已下载 · ${downDone.size}", Modifier.padding(horizontal = 0.dp)) }
                    if (downDone.isEmpty()) item {
                        EmptyLine("下载会存到「Download/Demu微盘」")
                    } else
                        items(downDone.take(60), key = { it.id }) { job -> DownloadRow(job) }
                }
                item { Spacer(Modifier.height(96.dp)) }
            }
        }
    }
}

@Composable
private fun SegmentTab(text: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val color = MiuixTheme.colorScheme
    Box(
        modifier
            .clip(RoundedCornerShape(15.dp))
            .background(if (active) color.surface else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MiuixTheme.textStyles.body2,
            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
            color = if (active) color.onSurface else color.onSurface.copy(alpha = 0.55f),
        )
    }
}

@Composable
private fun EmptyLine(text: String) {
    Text(
        text,
        style = MiuixTheme.textStyles.footnote1,
        color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.4f),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

@Composable
private fun UploadRow(job: UploadJob, trailing: @Composable (() -> Unit)? = null) {
    val color = MiuixTheme.colorScheme
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("↑", style = MiuixTheme.textStyles.body1, color = color.primary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Text(
                    job.displayName,
                    style = MiuixTheme.textStyles.body2,
                    color = color.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (trailing != null) trailing()
            }
            Spacer(Modifier.height(8.dp))
            ProgressLine(job.progress, color.primary)
            Spacer(Modifier.height(6.dp))
            Text(
                when (job.state) {
                    UploadState.QUEUED -> "排队中"
                    UploadState.RUNNING -> run {
                        val eta = etaText(job.remaining, job.speed)
                        "${bytesText(job.sent)} / ${bytesText(job.size)} · ${(job.progress * 100).toInt()}% · ${rateText(job.speed)}" +
                            if (eta.isBlank()) "" else " · $eta"
                    }
                    UploadState.DONE -> "已完成 · ${bytesText(job.size)}"
                    UploadState.FAILED -> job.message.ifBlank { "没传成功" }
                    UploadState.CANCELED -> "已取消"
                },
                style = MiuixTheme.textStyles.footnote1,
                color = if (job.state == UploadState.FAILED) FAIL_RED else color.onSurface.copy(alpha = 0.5f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DownloadRow(job: DownloadJob, trailing: @Composable (() -> Unit)? = null) {
    val color = MiuixTheme.colorScheme
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("↓", style = MiuixTheme.textStyles.body1, color = DL_GREEN, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Text(
                    job.displayName,
                    style = MiuixTheme.textStyles.body2,
                    color = color.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (trailing != null) trailing()
            }
            Spacer(Modifier.height(8.dp))
            ProgressLine(job.progress, DL_GREEN)
            Spacer(Modifier.height(6.dp))
            Text(
                when (job.state) {
                    DownloadState.QUEUED -> "排队中"
                    DownloadState.RUNNING -> run {
                        val pct = (job.progress * 100).toInt()
                        val eta = etaText(job.remaining, job.speed)
                        "${bytesText(job.received)} / ${bytesText(job.size)} · $pct% · ${rateText(job.speed)}" +
                            if (eta.isBlank()) "" else " · $eta"
                    }
                    DownloadState.DONE -> "已存到 Download/Demu微盘"
                    DownloadState.FAILED -> job.message.ifBlank { "没下成功" }
                },
                style = MiuixTheme.textStyles.footnote1,
                color = if (job.state == DownloadState.FAILED) FAIL_RED else color.onSurface.copy(alpha = 0.5f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProgressLine(progress: Float, tint: androidx.compose.ui.graphics.Color) {
    val color = MiuixTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(color.onSurface.copy(alpha = 0.10f))
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(tint)
        )
    }
}
