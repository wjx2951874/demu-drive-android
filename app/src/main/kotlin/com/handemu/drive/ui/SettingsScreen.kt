package com.handemu.drive.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.handemu.drive.core.Backup
import com.handemu.drive.core.AppState
import com.handemu.drive.core.CrashLog
import com.handemu.drive.ui.glass.LocalLiquidBackdrop
import com.handemu.drive.core.Store
import com.handemu.drive.core.Thumbs
import com.handemu.drive.core.Uploads
import com.handemu.drive.core.bytesText
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenTrash: () -> Unit = {},
    onOpenShares: () -> Unit = {},
    barMode: Int = 0,
    onBarMode: (Int) -> Unit = {},
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val color = MiuixTheme.colorScheme
    val scroll = MiuixScrollBehavior()
    // 玻璃下拉要采样整页内容：AppShell 已经把录制层挂在这个 local 上
    val backdrop = LocalLiquidBackdrop.current

    var backupOn by remember { mutableStateOf(Store.backupEnabled) }
    var wifiOnly by remember { mutableStateOf(Store.backupWifiOnly) }
    var cacheSize by remember { mutableStateOf(Thumbs.cacheBytes()) }
    var running by remember { mutableStateOf(false) }

    fun startBackup() {
        scope.launch {
            try {
                running = true
                val p = Backup.plan(ctx, 30)
                if (p.photos.isEmpty()) {
                    Toaster.show("最近 30 天没有新照片")
                    return@launch
                }
                if (p.tooBig) {
                    Toaster.show(
                        "这些照片共 ${bytesText(p.totalBytes)}，盘里只剩 ${bytesText(p.freeBytes)}，先清点空间再备份"
                    )
                    return@launch
                }
                val n = Backup.enqueue(ctx, 30)
                Toaster.show(if (n == 0) "都已经备份过了" else "已加入上传队列 $n 张")
            } catch (e: Exception) {
                Toaster.show(errorText(e))
            } finally {
                running = false
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            Store.backupEnabled = true
            backupOn = true
            startBackup()
        } else {
            Store.backupEnabled = false
            backupOn = false
            Toaster.show("没给相册权限，自动备份开不了")
        }
    }

    BackHandler(enabled = true) { onBack() }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection),
        containerColor = color.surface,
        topBar = {
            TopAppBar(
                title = "设置",
                largeTitle = "设置",
                color = color.surface,
                titleColor = color.onSurface,
                largeTitleColor = color.onSurface,
                scrollBehavior = scroll,
                navigationIcon = { MiuixBackButton(onClick = onBack) },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(6.dp))
            SectionTitle("相册备份")
            Card(Modifier.fillMaxWidth()) {
                Column {
                    SwitchPreference(
                        checked = backupOn,
                        onCheckedChange = { on ->
                            if (on) {
                                if (!Backup.hasPermission(ctx)) {
                                    permLauncher.launch(Backup.permissionName())
                                } else {
                                    Store.backupEnabled = true
                                    backupOn = true
                                    startBackup()
                                }
                            } else {
                                Store.backupEnabled = false
                                backupOn = false
                            }
                        },
                        title = "自动备份相册",
                        summary = "每次打开 App 把最近 30 天的新照片传到「相册备份」文件夹，已传过的跳过",
                    )
                    SwitchPreference(
                        checked = wifiOnly,
                        onCheckedChange = {
                            wifiOnly = it
                            Store.backupWifiOnly = it
                        },
                        title = "只在 Wi-Fi 下备份",
                        summary = "用流量时不自动传，省流量",
                    )
                    ArrowPreference(
                        title = if (running) "正在排队…" else "立即备份一次",
                        summary = "只传最近 30 天里的新照片",
                        onClick = {
                            if (running) return@ArrowPreference
                            if (!Backup.hasPermission(ctx)) {
                                permLauncher.launch(Backup.permissionName())
                            } else {
                                startBackup()
                            }
                        },
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionTitle("文件")
            Card(Modifier.fillMaxWidth()) {
                Column {
                    ArrowPreference(
                        title = "回收站",
                        summary = "删掉的文件留 10 天，到期自动彻底删除；可以在这里还原",
                        onClick = onOpenTrash,
                    )
                    ArrowPreference(
                        title = "我的分享",
                        summary = "看已经发出去的链接，随时撤回",
                        onClick = onOpenShares,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionTitle("上传与缓存")
            Card(Modifier.fillMaxWidth()) {
                Column {
                    ArrowPreference(
                        title = "上传队列",
                        summary = Uploads.label().ifBlank { "现在没有在传的" },
                        onClick = {
                            Uploads.clearFinished()
                            Toaster.show("已清掉队列里完成的记录")
                        },
                    )
                    ArrowPreference(
                        title = "缩略图缓存",
                        summary = "${bytesText(cacheSize)}，清掉不影响盘里的文件，下次重新拉",
                        onClick = {
                            Thumbs.clear()
                            cacheSize = Thumbs.cacheBytes()
                            Toaster.show("缓存已清空")
                        },
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionTitle("外观")
            Card(Modifier.fillMaxWidth()) {
                Column {
                    // 和 HyperFlow / KernelSU 一样：外观类多选一用官方玻璃下拉（点开弹列表勾选），
                    // 不再自绘一排圆点 —— 那种既不像系统设置，也看不出当前是哪一项。
                    GlassDropdownPreference(
                        title = "界面外观",
                        summary = THEME_MODE_LABELS[AppState.themeMode.coerceIn(0, 2)],
                        items = THEME_MODE_LABELS,
                        selectedIndex = AppState.themeMode.coerceIn(0, 2),
                        backdrop = backdrop ?: rememberLayerBackdrop(),
                        onSelectedIndexChange = { i ->
                            AppState.themeMode = i
                            Store.themeMode = i
                        },
                    )
                    GlassDropdownPreference(
                        title = "底栏形态",
                        summary = barModeSummary(barMode),
                        items = BAR_MODE_LABELS,
                        selectedIndex = barMode.coerceIn(0, BAR_MODE_LABELS.lastIndex),
                        backdrop = backdrop ?: rememberLayerBackdrop(),
                        onSelectedIndexChange = { i -> onBarMode(i) },
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionTitle("帮助")
            Card(Modifier.fillMaxWidth()) {
                Column {
                    ArrowPreference(
                        title = "使用教程",
                        summary = "怎么传、怎么分享、笔记和盘怎么联动",
                        onClick = onOpenGuide,
                    )
                    ArrowPreference(
                        title = "关于",
                        summary = "Demu 微盘 1.1.2 · 和服务端共用一份空间",
                        onClick = {
                            Toaster.show("Demu 微盘 Android 1.1.2")
                        },
                    )
                    ArrowPreference(
                        title = "上次崩溃日志",
                        summary = CrashLog.last(ctx)?.let { "有记录，点一下复制路径发给我" } ?: "没有崩溃记录",
                        onClick = {
                            val text = CrashLog.last(ctx)
                            if (text == null) {
                                Toaster.show("没有崩溃记录")
                            } else {
                                val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                                cm?.setPrimaryClip(android.content.ClipData.newPlainText("crash", text))
                                Toaster.show("崩溃日志已复制，直接发给我就行")
                            }
                        },
                    )
                }
            }

            Spacer(Modifier.height(30.dp))
            Text(
                "账号：${Store.email.ifBlank { "未绑定" }}",
                style = MiuixTheme.textStyles.footnote1,
                color = color.onSurface.copy(alpha = 0.45f),
                modifier = Modifier.padding(start = 12.dp),
            )
            Spacer(Modifier.height(30.dp))
        }
    }
}

/** 四态的展示顺序：和设置里选到的下标一一对应（0..3） */
private val THEME_MODE_LABELS = listOf("跟随系统", "浅色", "深色")

private val BAR_MODE_LABELS = listOf("柔光玻璃", "液态玻璃", "悬浮", "默认")

private fun barModeSummary(mode: Int): String = when (mode) {
    0 -> "官方模糊材质，胶囊里透出下面的内容，两边留白"
    1 -> "iOS 风格折射 + 色散 + 高光，观感最重也最费电"
    2 -> "胶囊浮在上面只做模糊，不折射，老机型更稳"
    else -> "贴底的一条普通导航，最省电"
}

fun isWifi(ctx: Context): Boolean {
    val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val n = cm.activeNetwork ?: return false
    val cap = cm.getNetworkCapabilities(n) ?: return false
    return cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
}


/** 单选一行：左边两行字，右边一颗实心/空心圆点 */
@Composable
private fun RadioLine(title: String, summary: String, checked: Boolean, onClick: () -> Unit) {
    val color = MiuixTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MiuixTheme.textStyles.body2, fontWeight = FontWeight.Medium)
            Text(
                summary,
                style = MiuixTheme.textStyles.footnote1,
                color = color.onSurface.copy(alpha = 0.55f),
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier.size(20.dp).clip(CircleShape)
                .background(if (checked) color.primary else color.onSurface.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Color.White))
            }
        }
    }
}