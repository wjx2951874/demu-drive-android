package com.handemu.drive.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.handemu.drive.core.DriveItem
import com.handemu.drive.core.Repo
import com.handemu.drive.core.bytesText
import com.handemu.drive.core.timeText
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun TrashScreen(onBack: (() -> Unit)? = null) {
    val scope = rememberCoroutineScope()
    val color = MiuixTheme.colorScheme
    val scroll = MiuixScrollBehavior()

    var items by remember { mutableStateOf<List<DriveItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var tick by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf<DriveItem?>(null) }
    var confirmEmpty by remember { mutableStateOf(false) }

    LaunchedEffect(tick) {
        loading = true
        try {
            items = Repo.trash()
        } catch (e: Exception) {
            Toaster.show(errorText(e))
        } finally {
            loading = false
        }
    }

    BackHandler(enabled = onBack != null) { onBack?.invoke() }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection),
        containerColor = color.surface,
        topBar = {
            TopAppBar(
                title = "回收站",
                largeTitle = "回收站",
                color = color.surface,
                titleColor = color.onSurface,
                largeTitleColor = color.onSurface,
                scrollBehavior = scroll,
                navigationIcon = { onBack?.let { MiuixBackButton(onClick = it) } },
                actions = {
                    if (items.isNotEmpty()) {
                        TextButton(text = "清空", onClick = { confirmEmpty = true })
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(6.dp))
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.defaultColors(color = color.surfaceContainer)) {
                Text(
                    "文件在这里保留 10 天，到期自动清理并释放空间。笔记里还在用的附件不会被删，会退回盘里继续保留。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = color.onSurface.copy(alpha = 0.7f),
                    modifier = Modifier.padding(14.dp),
                )
            }

            if (!loading && items.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "回收站是空的",
                        style = MiuixTheme.textStyles.body2,
                        color = color.onSurface.copy(alpha = 0.5f),
                    )
                }
            } else {
                LazyColumn(Modifier.fillMaxSize().padding(top = 8.dp)) {
                    items(items, key = { it.id }) { item ->
                        Card(
                            Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            colors = CardDefaults.defaultColors(color = color.surfaceContainer),
                        ) {
                            Row(
                                Modifier.fillMaxWidth().clickable { picked = item }.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        item.name,
                                        style = MiuixTheme.textStyles.body2,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${if (item.isFolder) "文件夹" else bytesText(item.size)} · 删于 ${timeText(item.trashedAt ?: 0)}",
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = color.onSurface.copy(alpha = 0.5f),
                                    )
                                }
                                Text(
                                    "处理",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = color.primary,
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(30.dp)) }
                }
            }
        }
    }

    picked?.let { item ->
        OverlayDialog(
            show = true,
            title = item.name,
            summary = "还原还是彻底删掉？彻底删除不可恢复",
            onDismissRequest = { picked = null },
        ) {
            Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Button(
                    onClick = {
                        picked = null
                        scope.launch {
                            try {
                                Repo.restore(listOf(item.id))
                                tick++
                                Toaster.show("已还原")
                            } catch (e: Exception) {
                                Toaster.show(errorText(e))
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("还原") }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        picked = null
                        scope.launch {
                            try {
                                val r = Repo.purge(listOf(item.id))
                                tick++
                                val kept = r.optInt("keptInUse")
                                if (kept > 0) {
                                    Toaster.show("这个文件笔记还在用，没删，已退回盘里")
                                } else {
                                    Toaster.show("已彻底删除")
                                }
                            } catch (e: Exception) {
                                Toaster.show(errorText(e))
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(color = Color(0xFFE5484D)),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("彻底删除", color = Color.White) }
            }
        }
    }

    if (confirmEmpty) {
        OverlayDialog(
            show = true,
            title = "清空回收站",
            summary = "所有文件永久删除，空间立刻释放；笔记在用的会留下",
            onDismissRequest = { confirmEmpty = false },
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                TextButton(text = "取消", onClick = { confirmEmpty = false }, modifier = Modifier.weight(1f))
                Button(
                    onClick = {
                        confirmEmpty = false
                        scope.launch {
                            try {
                                val r = Repo.clearTrash()
                                val kept = r.optInt("keptInUse")
                                val freed = r.optLong("freed")
                                tick++
                                Toaster.show(
                                    if (kept > 0) "清理完成，$kept 个笔记在用的留下了"
                                    else "清空完成，释放 ${bytesText(freed)}"
                                )
                            } catch (e: Exception) {
                                Toaster.show(errorText(e))
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(color = Color(0xFFE5484D)),
                    modifier = Modifier.weight(1f),
                ) { Text("清空", color = Color.White) }
            }
        }
    }
}
