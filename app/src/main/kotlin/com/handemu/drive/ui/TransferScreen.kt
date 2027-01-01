package com.handemu.drive.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.handemu.drive.core.UploadJob
import com.handemu.drive.core.UploadState
import com.handemu.drive.core.Uploads
import com.handemu.drive.core.bytesText
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.UploadCloud
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 传输：一级 Tab，落在底栏中间。
 * 上传是单线程顺序跑的（一次一个），所以这里按「正在/排队 → 失败 → 已完成」三段摊开，
 * 失败给单条重试，全部完成给一次清理，不藏进设置。
 */
@Composable
fun TransferScreen() {
    val ctx = LocalContext.current
    val color = MiuixTheme.colorScheme
    val scroll = MiuixScrollBehavior()

    val running = Uploads.jobs.filter { it.state == UploadState.RUNNING || it.state == UploadState.QUEUED }
    val failed = Uploads.jobs.filter { it.state == UploadState.FAILED }
    val done = Uploads.jobs.filter { it.state == UploadState.DONE }.reversed()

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
                    if (done.isNotEmpty()) {
                        TextButton(text = "清理已完成", onClick = { Uploads.clearFinished() })
                    }
                },
            )
        },
    ) { padding ->
        if (running.isEmpty() && failed.isEmpty() && done.isEmpty()) {
            EmptyBlock("现在没有在传的东西。回「文件」，点列表头右边那个 ↑ 就能传")
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding)) {
                item { Spacer(Modifier.height(6.dp)) }

                if (running.isNotEmpty()) {
                    item {
                        GroupTitle("正在传 · ${running.size}", Modifier.padding(horizontal = 4.dp))
                    }
                    items(running, key = { it.id }) { job -> TransferRow(job) }
                }

                if (failed.isNotEmpty()) {
                    item {
                        GroupTitle("没传成功 · ${failed.size}", Modifier.padding(horizontal = 4.dp))
                    }
                    items(failed, key = { it.id }) { job ->
                        TransferRow(job, trailing = {
                            PillButton("重试", color.primary) { Uploads.retry(ctx, job) }
                        })
                    }
                }

                if (done.isNotEmpty()) {
                    item {
                        GroupTitle("已完成 · ${done.size}", Modifier.padding(horizontal = 4.dp))
                    }
                    items(done, key = { it.id }) { job -> TransferRow(job) }
                }

                item { Spacer(Modifier.height(96.dp)) }
            }
        }
    }
}

@Composable
private fun TransferRow(job: UploadJob, trailing: (@Composable () -> Unit)? = null) {
    val color = MiuixTheme.colorScheme
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp),
        colors = CardDefaults.defaultColors(color = color.surfaceContainer),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                    .background(color.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                top.yukonga.miuix.kmp.basic.Icon(
                    MiuixIcons.UploadCloud,
                    contentDescription = null,
                    tint = color.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    job.displayName,
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    when (job.state) {
                        UploadState.RUNNING -> "${(job.progress * 100).toInt()}% · ${bytesText(job.sent)} / ${bytesText(job.size)}"
                        UploadState.QUEUED -> "排队中 · ${bytesText(job.size)}"
                        UploadState.FAILED -> job.message.ifBlank { "没传成功" }
                        UploadState.DONE -> "已完成 · ${bytesText(job.size)}"
                        else -> ""
                    },
                    style = MiuixTheme.textStyles.footnote1,
                    color = if (job.state == UploadState.FAILED) {
                        androidx.compose.ui.graphics.Color(0xFFE5484D)
                    } else {
                        color.onSurface.copy(alpha = 0.55f)
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (job.state == UploadState.RUNNING || job.state == UploadState.QUEUED) {
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier.fillMaxWidth().height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(color.onSurface.copy(alpha = 0.1f))
                    ) {
                        Box(
                            Modifier.fillMaxWidth(job.progress.coerceIn(0.01f, 1f)).height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(color.primary)
                        )
                    }
                }
            }
            if (trailing != null) {
                Spacer(Modifier.size(10.dp))
                trailing()
            }
        }
    }
}

/** 和首页空态同一套：一个大图标 + 一句人话 */
@Composable
private fun EmptyBlock(text: String) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        top.yukonga.miuix.kmp.basic.Icon(
            MiuixIcons.UploadCloud,
            contentDescription = null,
            tint = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.22f),
            modifier = Modifier.size(56.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.5f),
        )
    }
}
