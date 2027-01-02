package com.handemu.drive.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.handemu.drive.core.AppState
import com.handemu.drive.core.DriveItem
import com.handemu.drive.core.Repo
import com.handemu.drive.core.Store
import com.handemu.drive.core.Thumbs
import com.handemu.drive.core.UploadState
import com.handemu.drive.core.Downloads
import com.handemu.drive.core.Uploads
import com.handemu.drive.core.bytesText
import com.handemu.drive.core.etaText
import com.handemu.drive.core.rateText
import com.handemu.drive.core.timeText
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.AddFolder
import top.yukonga.miuix.kmp.icon.symbol.Favorites
import top.yukonga.miuix.kmp.icon.symbol.RecentTasks
import top.yukonga.miuix.kmp.icon.symbol.File
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.UploadCloud
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun HomeScreen(
    jumpTo: String? = null,
    onJumpConsumed: () -> Unit = {},
    onOpenRecent: () -> Unit,
    onOpenStarred: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenShares: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPreview: (DriveItem) -> Unit,
    onGoTransfer: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val scroll = MiuixScrollBehavior()
    val color = MiuixTheme.colorScheme

    var parentId by rememberSaveable { mutableStateOf(Store.lastFolder.ifBlank { null }) }
    var items by remember { mutableStateOf<List<DriveItem>>(emptyList()) }
    var crumbs by remember { mutableStateOf<List<com.handemu.drive.core.Crumb>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var err by remember { mutableStateOf("") }
    var reloadTick by remember { mutableIntStateOf(0) }

    // 从「最近 / 星标」点文件夹跳进来：直接落到那个目录
    LaunchedEffect(jumpTo) {
        if (jumpTo != null) {
            parentId = jumpTo
            onJumpConsumed()
        }
    }

    var view by rememberSaveable { mutableIntStateOf(0) }   // 0=目录 1=最近 2=星标
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }

    var sheetItem by remember { mutableStateOf<DriveItem?>(null) }
    var renaming by remember { mutableStateOf<DriveItem?>(null) }
    var moving by remember { mutableStateOf<DriveItem?>(null) }
    var sharing by remember { mutableStateOf<DriveItem?>(null) }
    var newFolder by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }

    val finishedBefore = remember { intArrayOf(Uploads.doneCount()) }

    LaunchedEffect(parentId, reloadTick, query, view) {
        loading = true
        err = ""
        try {
            if (view == 0) {
                val r = Repo.ls(parentId, query)
                items = r.items
                crumbs = r.crumbs
                if (parentId != null) Store.lastFolder = parentId!!
            } else {
                items = if (view == 1) Repo.recent() else Repo.starred()
                crumbs = emptyList()
            }
            val m = runCatching { Repo.me() }.getOrNull()
            if (m != null) {
                AppState.me = m
                AppState.quota = m.quota
            }
        } catch (e: Exception) {
            err = errorText(e)
            if (e is com.handemu.drive.core.ApiException && e.httpCode == 401) AuthLost()
        } finally {
            loading = false
        }
    }

    // 上传队列里有新完成的，自动刷新当前目录
    LaunchedEffect(Uploads.doneCount()) {
        if (Uploads.doneCount() > finishedBefore[0]) {
            finishedBefore[0] = Uploads.doneCount()
            reloadTick++
        }
    }

    val pickFiles = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            Uploads.enqueue(ctx, uris, parentId)
            Toaster.show("已加入上传队列 ${uris.size} 个")
        }
    }

    BackHandler(enabled = parentId != null) {
        parentId = crumbs.getOrNull(crumbs.size - 2)?.id
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = color.surface,
        topBar = {
            TopAppBar(
                title = when {
                    view == 1 -> "最近访问"
                    view == 2 -> "星标"
                    parentId == null -> "Demu 微盘"
                    else -> crumbs.lastOrNull()?.name ?: "文件夹"
                },
                largeTitle = when {
                    view == 1 -> "最近访问"
                    view == 2 -> "星标"
                    parentId == null -> "Demu 微盘"
                    else -> crumbs.lastOrNull()?.name ?: "文件夹"
                },
                color = color.surface,
                titleColor = color.onSurface,
                largeTitleColor = color.onSurface,
                scrollBehavior = scroll,
                navigationIcon = {
                    if (parentId != null) MiuixBackButton(onClick = {
                        parentId = crumbs.getOrNull(crumbs.size - 2)?.id
                    })
                },
                actions = {
                    IconButton(onClick = {
                        searching = !searching
                        if (!searching) query = ""
                    }) {
                        Icon(rememberMiuixIcon(MiuixIcons.Symbol.Search), contentDescription = "搜索")
                    }
                    IconButton(onClick = { moreMenu = true }) {
                        Icon(rememberMiuixIcon(MiuixIcons.Symbol.More), contentDescription = "更多")
                    }
                    MoreSheet(
                        show = moreMenu,
                        onDismiss = { moreMenu = false },
                        onTrash = { moreMenu = false; onOpenTrash() },
                        onShares = { moreMenu = false; onOpenShares() },
                        onSettings = { moreMenu = false; onOpenSettings() },
                    )
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {

            SpaceBar(Modifier.padding(horizontal = 16.dp, vertical = 6.dp))

            // 最近 / 星标 不占底栏，放在这里当两个小入口
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuickChip("最近", rememberMiuixIcon(MiuixIcons.Symbol.RecentTasks), view == 1) { view = if (view == 1) 0 else 1 }
                QuickChip("星标", rememberMiuixIcon(MiuixIcons.Symbol.Favorites), view == 2) { view = if (view == 2) 0 else 2 }
            }

            // 列表头：面包屑在左，上传 / 新建文件夹在右——主操作常显，不藏进抽屉
            Row(
                Modifier.fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.weight(1f)) {
                    if (view == 0) {
                        CrumbsBar(crumbs) { id ->
                            query = ""
                            parentId = id
                        }
                    } else {
                        Text(
                            "← 我的文件",
                            style = MiuixTheme.textStyles.body2,
                            color = color.primary,
                            modifier = Modifier.clickable { view = 0; parentId = null }.padding(vertical = 6.dp),
                        )
                    }
                }
                RoundMiniButton(
                    rememberMiuixIcon(MiuixIcons.Symbol.AddFolder),
                    "新建文件夹",
                    tint = color.onSurface.copy(alpha = 0.65f),
                ) { newFolder = true }
                RoundMiniButton(rememberMiuixIcon(MiuixIcons.Symbol.UploadCloud), "上传文件", tint = color.primary) {
                    pickFiles.launch(arrayOf("*/*"))
                }
            }

            if (searching) {
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        label = "在全部文件里搜名字",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            UploadBanner(onOpenTransfer = onGoTransfer)

            if (err.isNotBlank()) {
                Text(
                    err,
                    style = MiuixTheme.textStyles.footnote1,
                    color = androidx.compose.ui.graphics.Color(0xFFE5484D),
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                )
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading && items.isEmpty() -> Text(
                        "加载中…",
                        style = MiuixTheme.textStyles.body2,
                        color = color.onSurface.copy(alpha = 0.5f),
                        modifier = Modifier.padding(24.dp),
                    )

                    items.isEmpty() -> EmptyHome(
                        text = when {
                            view == 1 -> "最近还没动过文件"
                            view == 2 -> "还没有打星标的文件，长按文件就能标"
                            query.isNotBlank() -> "没找到叫「$query」的文件"
                            else -> "这个位置还是空的"
                        },
                        showActions = view == 0 && query.isBlank(),
                        onUpload = { pickFiles.launch(arrayOf("*/*")) },
                        onNewFolder = { newFolder = true },
                    )

                    else -> LazyColumn(Modifier.fillMaxSize()) {
                        if (view == 0 && query.isBlank()) {
                            item {
                                Text(
                                    "长按文件：重命名、移动、分享、下载、星标、删除",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = color.onSurface.copy(alpha = 0.4f),
                                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 6.dp),
                                )
                            }
                        }
                        items(items, key = { it.id }) { item ->
                            FileRow(
                                item = item,
                                onClick = {
                                    when {
                                        item.isFolder -> {
                                            query = ""
                                            view = 0
                                            parentId = item.id
                                        }
                                        item.isImage || item.isText -> onOpenPreview(item)
                                        else -> sheetItem = item
                                    }
                                },
                                onLongClick = { sheetItem = item },
                            )
                        }
                        item { Spacer(Modifier.height(96.dp)) }
                    }
                }
            }

        }
    }

    sheetItem?.let { item ->
        ItemSheet(
            item = item,
            onDismiss = { sheetItem = null },
            onPreview = { sheetItem = null; onOpenPreview(item) },
            onRename = { sheetItem = null; renaming = item },
            onMove = { sheetItem = null; moving = item },
            onShare = { sheetItem = null; sharing = item },
            onDownload = {
                sheetItem = null
                // 走下载队列，进度能在「传输 → 下载」里看到
                Downloads.enqueue(ctx, item.id, item.name, item.size)
                Toaster.show("已加入下载，进度看「传输」")
            },
            onStar = {
                sheetItem = null
                scope.launch {
                    try {
                        Repo.star(listOf(item.id), !item.starred)
                        reloadTick++
                        Toaster.show(if (item.starred) "已取消星标" else "已加星标")
                    } catch (e: Exception) {
                        Toaster.show(errorText(e))
                    }
                }
            },
            onDelete = {
                sheetItem = null
                scope.launch {
                    try {
                        Repo.toTrash(listOf(item.id))
                        reloadTick++
                        Toaster.show("已移入回收站，保留 10 天")
                    } catch (e: Exception) {
                        Toaster.show(errorText(e))
                    }
                }
            },
        )
    }

    renaming?.let { item ->
        TextInputDialog(
            title = "重命名",
            initial = item.name,
            confirmText = "保存",
            onDismiss = { renaming = null },
            onConfirm = { name ->
                renaming = null
                scope.launch {
                    try {
                        Repo.rename(item.id, name)
                        reloadTick++
                    } catch (e: Exception) {
                        Toaster.show(errorText(e))
                    }
                }
            },
        )
    }

    if (newFolder) {
        TextInputDialog(
            title = "新建文件夹",
            initial = "",
            confirmText = "创建",
            onDismiss = { newFolder = false },
            onConfirm = { name ->
                newFolder = false
                scope.launch {
                    try {
                        Repo.mkdir(parentId, name)
                        reloadTick++
                        Toaster.show("文件夹建好了")
                    } catch (e: Exception) {
                        Toaster.show(errorText(e))
                    }
                }
            },
        )
    }

    moving?.let { item ->
        FolderPicker(
            title = "把「${item.name}」放到",
            onDismiss = { moving = null },
            onPick = { target ->
                moving = null
                scope.launch {
                    try {
                        Repo.move(listOf(item.id), target)
                        reloadTick++
                        Toaster.show("已移动")
                    } catch (e: Exception) {
                        Toaster.show(errorText(e))
                    }
                }
            },
        )
    }

    sharing?.let { item ->
        ShareDialog(
            item = item,
            onDismiss = { sharing = null },
            onCreated = { link ->
                sharing = null
                Toaster.show("分享建好了，链接已复制")
                val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                        as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("Demu 微盘分享", link))
            },
        )
    }
}

fun AuthLost() {
    AppState.loggedIn = false
}

private suspend fun downloadToLocal(ctx: android.content.Context, item: DriveItem) {
    try {
        val dir = java.io.File(
            android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS),
            "Demu微盘"
        )
        val f = Thumbs.downloadOriginal(item.id, item.name, dir) { }
        Toaster.show("已保存到 ${f.parentFile?.name}/${f.name}")
    } catch (e: Exception) {
        Toaster.show(errorText(e))
    }
}

@Composable
private fun SpaceBar(modifier: Modifier = Modifier) {
    val q = AppState.quota
    val ratio = if (q.spaceLimit <= 0) 0f else (q.spaceUsed.toFloat() / q.spaceLimit).coerceIn(0f, 1f)
    val color = MiuixTheme.colorScheme
    Card(modifier.fillMaxWidth(), colors = CardDefaults.defaultColors(color = color.surfaceContainer)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Demu 微盘空间", style = MiuixTheme.textStyles.footnote1, fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                Text(
                    "${bytesText(q.spaceUsed)} / ${bytesText(q.spaceLimit)}",
                    style = MiuixTheme.textStyles.footnote1,
                    color = color.onSurface.copy(alpha = 0.6f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier.fillMaxWidth().height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(color.onSurface.copy(alpha = 0.1f))
            ) {
                Box(
                    Modifier.fillMaxWidth(ratio.coerceAtLeast(0.02f)).height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(color.primary)
                )
            }
        }
    }
}

@Composable
private fun UploadBanner(onOpenTransfer: () -> Unit) {
    if (Uploads.activeCount() == 0 && Uploads.failedCount() == 0) return
    val color = MiuixTheme.colorScheme
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clickable { onOpenTransfer() },
        colors = CardDefaults.defaultColors(color = color.surfaceContainer),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(Uploads.label(), style = MiuixTheme.textStyles.footnote1)
            val running = Uploads.jobs.firstOrNull { it.state == UploadState.RUNNING }
            if (running != null) {
                Spacer(Modifier.height(4.dp))
                // 速度和剩余时间都摆在这儿，不用再切页才知道传得多快
                val eta = etaText(running.remaining, running.speed)
                Text(
                    "${bytesText(running.sent)} / ${bytesText(running.size)} · ${rateText(running.speed)}" +
                        if (eta.isBlank()) "" else " · $eta",
                    style = MiuixTheme.textStyles.footnote1,
                    color = color.onSurface.copy(alpha = 0.55f),
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier.fillMaxWidth().height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(color.onSurface.copy(alpha = 0.1f))
                ) {
                    Box(
                        Modifier.fillMaxWidth(running.progress.coerceIn(0.01f, 1f)).height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(color.primary)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyBlock(text: String) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            rememberMiuixIcon(MiuixIcons.Symbol.Folder),
            contentDescription = null,
            tint = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.25f),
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileRow(item: DriveItem, onClick: () -> Unit, onLongClick: () -> Unit) {
    val color = MiuixTheme.colorScheme
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp),
        colors = CardDefaults.defaultColors(color = color.surfaceContainer),
    ) {
        Row(
            Modifier.fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(44.dp)) {
                if (item.isImage) {
                    ThumbImage(item.id, Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)))
                } else {
                    Box(
                        Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp))
                            .background(color.primary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            iconOf(item),
                            contentDescription = null,
                            tint = color.primary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        item.name,
                        style = MiuixTheme.textStyles.body2,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (item.starred) {
                        Text(" ★", color = color.primary, fontSize = 12.sp)
                    }
                    if (item.refs > 1) {
                        Text(
                            "  ×${item.refs}",
                            style = MiuixTheme.textStyles.footnote1,
                            color = color.onSurface.copy(alpha = 0.45f),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    if (item.isFolder) "文件夹" else "${bytesText(item.size)} · ${timeText(item.updatedAt)}",
                    style = MiuixTheme.textStyles.footnote1,
                    color = color.onSurface.copy(alpha = 0.5f),
                )
            }
        }
    }
}

@Composable
fun ThumbImage(id: String, modifier: Modifier = Modifier) {
    var bmp by remember(id) { mutableStateOf(Thumbs.cached(id)) }
    LaunchedEffect(id) {
        if (bmp == null) bmp = Thumbs.load(id)
    }
    val b = bmp
    if (b != null) {
        Image(
            bitmap = b.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        Box(
            modifier.background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                rememberMiuixIcon(MiuixIcons.Symbol.File),
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun CrumbsBar(crumbs: List<com.handemu.drive.core.Crumb>, onPick: (String?) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "全部文件",
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.primary,
            modifier = Modifier.clickable { onPick(null) }.padding(vertical = 4.dp),
        )
        crumbs.forEach { c ->
            Text(
                " / ",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.4f),
            )
            Text(
                c.name,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable { onPick(c.id) }.padding(vertical = 4.dp),
            )
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun ButtonPrimary(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    top.yukonga.miuix.kmp.basic.Button(
        onClick = onClick,
        colors = top.yukonga.miuix.kmp.basic.ButtonDefaults.buttonColorsPrimary(),
        modifier = modifier.height(46.dp),
    ) {
        Icon(icon, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text)
    }
}

@Composable
private fun ButtonSecondary(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    top.yukonga.miuix.kmp.basic.Button(
        onClick = onClick,
        colors = top.yukonga.miuix.kmp.basic.ButtonDefaults.buttonColors(
            color = MiuixTheme.colorScheme.surfaceContainerHigh
        ),
        modifier = modifier.height(46.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MiuixTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text)
    }
}

/** 快捷入口胶囊：和分组标题同行的那种小入口，圆角 14、主色 10% 底 */
@Composable
private fun QuickChip(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val color = MiuixTheme.colorScheme
    Row(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) color.primary.copy(alpha = 0.16f) else color.onSurface.copy(alpha = 0.06f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = color.primary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text,
            style = MiuixTheme.textStyles.footnote1,
            color = if (selected) color.primary else color.onSurface.copy(alpha = 0.8f),
        )
    }
}

/** 空状态：直接给两个真能点的动作，不只放一句话 */
@Composable
private fun EmptyHome(
    text: String,
    showActions: Boolean,
    onUpload: () -> Unit,
    onNewFolder: () -> Unit,
) {
    val color = MiuixTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text,
            style = MiuixTheme.textStyles.body2,
            color = color.onSurface.copy(alpha = 0.5f),
        )
        if (showActions) {
            Spacer(Modifier.height(18.dp))
            Button(onClick = onUpload, modifier = Modifier.fillMaxWidth()) {
                Text("上传文件")
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onNewFolder,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(color = color.onSurface.copy(alpha = 0.08f)),
            ) {
                Text("新建文件夹", color = color.onSurface)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "传上来的文件会按账号分开存，换手机登录还在",
                style = MiuixTheme.textStyles.footnote1,
                color = color.onSurface.copy(alpha = 0.35f),
            )
        }
    }
}
