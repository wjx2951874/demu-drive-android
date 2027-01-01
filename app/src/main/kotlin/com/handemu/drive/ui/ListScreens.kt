package com.handemu.drive.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.handemu.drive.core.DriveItem
import com.handemu.drive.core.Repo
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 最近访问 / 星标：同一套骨架，只换数据来源和文案 */
@Composable
fun RecentScreen(
    onBack: () -> Unit,
    onOpenPreview: (DriveItem) -> Unit,
    onOpenFolder: (DriveItem) -> Unit,
) {
    ItemListScreen(
        title = "最近访问",
        onBack = onBack,
        emptyText = "还没打开过什么文件，去「文件」里点开一个，这里就有记录了",
        loader = { Repo.recent() },
        onOpenPreview = onOpenPreview,
        onOpenFolder = onOpenFolder,
    )
}

@Composable
fun StarredScreen(
    onBack: () -> Unit,
    onOpenPreview: (DriveItem) -> Unit,
    onOpenFolder: (DriveItem) -> Unit,
) {
    ItemListScreen(
        title = "星标",
        onBack = onBack,
        emptyText = "还没给任何文件加星。在文件上点右边的「…」，选「加星标」",
        loader = { Repo.starred() },
        onOpenPreview = onOpenPreview,
        onOpenFolder = onOpenFolder,
    )
}

@Composable
private fun ItemListScreen(
    title: String,
    onBack: () -> Unit,
    emptyText: String,
    loader: suspend () -> List<DriveItem>,
    onOpenPreview: (DriveItem) -> Unit,
    onOpenFolder: (DriveItem) -> Unit,
) {
    val color = MiuixTheme.colorScheme
    val scroll = MiuixScrollBehavior()
    var items by remember { mutableStateOf<List<DriveItem>?>(null) }
    var err by remember { mutableStateOf("") }
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(tick) {
        err = ""
        try {
            items = loader()
        } catch (e: Exception) {
            err = errorText(e)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection),
        containerColor = color.surface,
        topBar = {
            TopAppBar(
                title = title,
                largeTitle = title,
                color = color.surface,
                titleColor = color.onSurface,
                largeTitleColor = color.onSurface,
                scrollBehavior = scroll,
                navigationIcon = { MiuixBackButton(onClick = onBack) },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val list = items
            when {
                err.isNotBlank() -> Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(err, color = color.onSurface.copy(alpha = 0.6f))
                    Spacer(Modifier.height(10.dp))
                    TextButton(text = "重试", onClick = { tick++ })
                }

                list == null -> Text(
                    "加载中…",
                    style = MiuixTheme.textStyles.body2,
                    color = color.onSurface.copy(alpha = 0.5f),
                    modifier = Modifier.padding(24.dp),
                )

                list.isEmpty() -> Text(
                    emptyText,
                    style = MiuixTheme.textStyles.body2,
                    color = color.onSurface.copy(alpha = 0.5f),
                    modifier = Modifier.padding(24.dp),
                )

                else -> LazyColumn(Modifier.fillMaxSize()) {
                    item {
                        Spacer(Modifier.height(6.dp))
                        GroupTitle("${list.size} 项", Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                    }
                    items(list, key = { it.id }) { item ->
                        FileRow(
                            item = item,
                            onClick = {
                                when {
                                    item.isFolder -> onOpenFolder(item)
                                    item.isImage || item.isText -> onOpenPreview(item)
                                    else -> onOpenPreview(item)
                                }
                            },
                            onLongClick = { onOpenPreview(item) },
                        )
                    }
                    item {
                        Spacer(Modifier.height(10.dp))
                        GroupTitle(
                            "点一行就打开；想改名、移动、分享，回「文件」里长按",
                            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        )
                        Spacer(Modifier.height(28.dp))
                    }
                }
            }
        }
    }
}
