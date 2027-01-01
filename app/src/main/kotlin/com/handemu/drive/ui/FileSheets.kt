package com.handemu.drive.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import top.yukonga.miuix.kmp.basic.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.handemu.drive.core.Crumb
import com.handemu.drive.core.DriveItem
import com.handemu.drive.core.Repo
import com.handemu.drive.core.bytesText
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.icon.extended.Share
import top.yukonga.miuix.kmp.icon.extended.Settings

@Composable
private fun SheetRow(text: String, danger: Boolean = false, onClick: () -> Unit) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.body1,
        color = if (danger) Color(0xFFE5484D) else MiuixTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 4.dp, vertical = 14.dp),
    )
}

/** 单个文件的动作面板 */
@Composable
fun ItemSheet(
    item: DriveItem,
    onDismiss: () -> Unit,
    onPreview: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onShare: () -> Unit,
    onDownload: () -> Unit,
    onStar: () -> Unit,
    onDelete: () -> Unit,
) {
    OverlayDialog(
        show = true,
        title = item.name,
        summary = if (item.isFolder) "文件夹" else bytesText(item.size) +
                if (item.refs > 1) " · 盘里有 ${item.refs} 份相同的" else "",
        onDismissRequest = onDismiss,
    ) {
        Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            if (!item.isFolder) SheetRow("预览") { onPreview() }
            if (!item.isFolder) SheetRow("下载到手机") { onDownload() }
            SheetRow(if (item.starred) "取消星标" else "加星标") { onStar() }
            SheetRow("重命名") { onRename() }
            SheetRow("移动到…") { onMove() }
            SheetRow("分享链接") { onShare() }
            SheetRow("删除（进回收站，留 10 天）", danger = true) { onDelete() }
        }
    }
}

/** 文本输入弹窗：新建文件夹 / 重命名共用 */
@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    OverlayDialog(show = true, title = title, onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            TextField(
                value = text,
                onValueChange = { text = it },
                label = "名称",
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                TextButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f))
                Button(
                    onClick = { if (text.isNotBlank()) onConfirm(text.trim()) },
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                ) { Text(confirmText) }
            }
        }
    }
}

/** 目标文件夹选择器：逐级进入，底部「放到这里」 */
@Composable
fun FolderPicker(
    title: String,
    onDismiss: () -> Unit,
    onPick: (String?) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf<String?>(null) }
    var folders by remember { mutableStateOf<List<DriveItem>>(emptyList()) }
    var crumbs by remember { mutableStateOf<List<Crumb>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(current) {
        loading = true
        try {
            val r = Repo.ls(current)
            folders = r.items.filter { it.isFolder }
            crumbs = r.crumbs
        } catch (e: Exception) {
            folders = emptyList()
        } finally {
            loading = false
        }
    }

    OverlayDialog(show = true, title = title, summary = "选一个文件夹，点「放到这里」", onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text(
                "全部文件" + crumbs.joinToString("") { " / ${it.name}" },
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Column(Modifier.fillMaxWidth().height(220.dp).verticalScroll(rememberScrollState())) {
                if (current != null) {
                    Text(
                        "‹ 回到上一层",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.clickable {
                            current = crumbs.getOrNull(crumbs.size - 2)?.id
                        }.padding(vertical = 10.dp),
                    )
                }
                if (loading) {
                    Text("加载中…", style = MiuixTheme.textStyles.footnote1, modifier = Modifier.padding(8.dp))
                }
                if (!loading && folders.isEmpty()) {
                    Text(
                        "这里没有子文件夹",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        modifier = Modifier.padding(8.dp),
                    )
                }
                folders.forEach { f ->
                    Text(
                        "📁 ${f.name}",
                        style = MiuixTheme.textStyles.body2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { current = f.id }
                            .padding(vertical = 10.dp),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                TextButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f))
                Button(
                    onClick = { onPick(current) },
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                ) { Text("放到这里") }
            }
        }
    }
}

/** 分享：四个参数都要人自己选，不给默认值 */
@Composable
fun ShareDialog(
    item: DriveItem,
    onDismiss: () -> Unit,
    onCreated: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var days by remember { mutableStateOf<Int?>(null) }
    var maxDl by remember { mutableStateOf<Int?>(null) }
    var withPw by remember { mutableStateOf<Boolean?>(null) }
    var password by remember { mutableStateOf("") }
    var mineCost by remember { mutableStateOf<Boolean?>(null) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }

    val ready = days != null && maxDl != null && withPw != null && mineCost != null &&
            (!(withPw == true) || password.isNotBlank())

    OverlayDialog(
        show = true,
        title = "分享「${item.name}」",
        summary = "有效期、下载次数、密码、流量谁出，四项都选一下",
        onDismissRequest = onDismiss,
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 6.dp)) {
            ChoiceRow("有效期", listOf("1 天" to 1, "7 天" to 7, "30 天" to 30, "永久" to 0), days) { days = it }
            Spacer(Modifier.height(10.dp))
            ChoiceRow("最多下载", listOf("1 次" to 1, "5 次" to 5, "20 次" to 20, "不限" to 0), maxDl) { maxDl = it }
            Spacer(Modifier.height(10.dp))
            ChoiceRow("要不要密码", listOf("不要" to 0, "要密码" to 1), withPw?.let { if (it) 1 else 0 }) {
                withPw = it == 1
            }
            if (withPw == true) {
                Spacer(Modifier.height(8.dp))
                TextField(
                    value = password,
                    onValueChange = { password = it },
                    label = "分享密码",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(10.dp))
            ChoiceRow("下载走的流量算谁的", listOf("算我的" to 1, "算对方的" to 0), mineCost?.let { if (it) 1 else 0 }) {
                mineCost = it == 1
            }

            if (err.isNotBlank()) {
                Text(
                    err,
                    style = MiuixTheme.textStyles.footnote1,
                    color = Color(0xFFE5484D),
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                TextButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f))
                Button(
                    onClick = {
                        if (!ready || busy) return@Button
                        busy = true
                        err = ""
                        scope.launch {
                            try {
                                val s = Repo.createShare(
                                    nodeId = item.id,
                                    expiresDays = days!!,
                                    maxDownloads = maxDl!!,
                                    usePassword = withPw == true,
                                    password = if (withPw == true) password else "",
                                    sponsor = mineCost == true,
                                )
                                onCreated(Repo.shareLink(s.token))
                            } catch (e: Exception) {
                                err = errorText(e)
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = ready && !busy,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                ) { Text(if (busy) "正在创建" else "创建链接") }
            }
        }
    }
}

/** 一排可点的小胶囊，单选；不预选 */
@Composable
private fun ChoiceRow(label: String, options: List<Pair<String, Int>>, selected: Int?, onPick: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            label,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        )
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (text, value) ->
                val on = selected == value
                val base = Modifier
                    .clickable { onPick(value) }
                    .padding(horizontal = 2.dp, vertical = 2.dp)
                val styled = if (on) base.background(MiuixTheme.colorScheme.primary, RoundedCornerShape(10.dp)) else base
                Text(
                    text,
                    style = MiuixTheme.textStyles.footnote1,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (on) Color.White else MiuixTheme.colorScheme.onSurface,
                    modifier = styled.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** 顶栏「更多」：回收站 / 分享管理 / 个人中心 / 设置 */
@Composable
fun MoreSheet(
    show: Boolean,
    onDismiss: () -> Unit,
    onTrash: () -> Unit,
    onShares: () -> Unit,
    onSettings: () -> Unit,
) {
    // 和 stamp 课程表一样的右上角气泡菜单：点「⋮」就地弹出，不再居中弹大框
    OverlayListPopup(
        show = show,
        alignment = PopupPositionProvider.Align.End,
        onDismissRequest = onDismiss,
        enableWindowDim = false,
        popupPositionProvider = MenuPositionProvider,
    ) {
        Column(
            Modifier
                .width(232.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MiuixTheme.colorScheme.surface)
                .padding(vertical = 6.dp)
        ) {
            MenuRow(MiuixIcons.Delete, "回收站", "留 10 天") { onTrash() }
            MenuRow(MiuixIcons.Share, "我的分享", "") { onShares() }
            MenuRow(MiuixIcons.Settings, "设置", "") { onSettings() }
        }
    }
}

@Composable
private fun MenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    hint: String,
    onClick: () -> Unit,
) {
    val color = MiuixTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = color.onSurface.copy(alpha = 0.75f), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(title, style = MiuixTheme.textStyles.body1, color = color.onSurface)
        Spacer(Modifier.weight(1f))
        if (hint.isNotEmpty()) {
            Text(hint, style = MiuixTheme.textStyles.footnote1, color = color.onSurface.copy(alpha = 0.45f))
        }
    }
}

/** 菜单贴着锚点右上角往下挂，左右贴边内收 8dp */
private object MenuPositionProvider : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntRect,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
        popupBounds: IntRect,
        align: PopupPositionProvider.Align,
    ): IntOffset {
        val x = (anchorBounds.right - popupContentSize.width).coerceAtLeast(8)
        val maxY = (windowSize.height - popupContentSize.height).coerceAtLeast(0)
        val y = anchorBounds.bottom.coerceIn(0, maxY)
        return IntOffset(x, y)
    }

    override fun getMargins(): PaddingValues = PaddingValues(0.dp)
}
