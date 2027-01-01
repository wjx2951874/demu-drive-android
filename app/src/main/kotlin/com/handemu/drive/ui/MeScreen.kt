package com.handemu.drive.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.handemu.drive.core.AppState
import com.handemu.drive.core.Repo
import com.handemu.drive.core.Store
import com.handemu.drive.core.bytesText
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
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun MeScreen(
    onBack: (() -> Unit)? = null,
    onOpenSettings: () -> Unit,
    onLoggedOut: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val color = MiuixTheme.colorScheme
    val scroll = MiuixScrollBehavior()

    var nick by remember { mutableStateOf(Store.nickname.ifBlank { "Demu 用户" }) }
    var mail by remember { mutableStateOf(Store.email) }
    var dav by remember { mutableStateOf<Repo.DavState?>(null) }
    var davBusy by remember { mutableStateOf(false) }
    var newPw by remember { mutableStateOf("") }
    var confirmLogout by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        runCatching { Repo.me() }.getOrNull()?.let {
            AppState.me = it
            AppState.quota = it.quota
            if (it.nickname.isNotBlank()) nick = it.nickname
            if (it.email.isNotBlank()) mail = it.email
        }
        runCatching { Repo.davState() }.getOrNull()?.let { dav = it }
    }

    BackHandler(enabled = onBack != null) { onBack?.invoke() }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection),
        containerColor = color.surface,
        topBar = {
            TopAppBar(
                title = "我的",
                largeTitle = "我的",
                color = color.surface,
                titleColor = color.onSurface,
                largeTitleColor = color.onSurface,
                scrollBehavior = scroll,
                navigationIcon = { onBack?.let { MiuixBackButton(onClick = it) } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(6.dp))

            Card(Modifier.fillMaxWidth(), colors = CardDefaults.defaultColors(color = color.surfaceContainer)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(56.dp).clip(CircleShape).background(color.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            nick.take(1).ifBlank { "D" },
                            style = MiuixTheme.textStyles.title2,
                            color = Color.White,
                        )
                    }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(nick, style = MiuixTheme.textStyles.title3, fontWeight = FontWeight.SemiBold)
                        Text(
                            mail.ifBlank { "未绑定邮箱" },
                            style = MiuixTheme.textStyles.footnote1,
                            color = color.onSurface.copy(alpha = 0.55f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            SectionTitle("Demu 微盘空间")
            SpaceCard()

            Spacer(Modifier.height(14.dp))
            SectionTitle("外部访问")
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.defaultColors(color = color.surfaceContainer)) {
                Column {
                    ArrowPreference(
                        title = if (dav?.enabled == true) "应用专用密码：已开启" else "应用专用密码：没开",
                        summary = "电脑上把这个盘挂成网络盘（WebDAV）时用。登录名是你的账号邮箱，密码用这串专属码。",
                        onClick = {
                            if (davBusy) return@ArrowPreference
                            davBusy = true
                            scope.launch {
                                try {
                                    if (dav?.enabled == true) {
                                        Toaster.show("已经开着；忘了码就在下面重新生成")
                                    } else {
                                        val (pw, acc) = Repo.davCreate()
                                        newPw = pw
                                        dav = Repo.davState()
                                        Toaster.show("生成好了，登录名 $acc")
                                    }
                                } catch (e: Exception) {
                                    Toaster.show(errorText(e))
                                } finally {
                                    davBusy = false
                                }
                            }
                        },
                    )
                    ArrowPreference(
                        title = "重新生成专属码",
                        summary = "旧码立刻作废，新码只显示一次",
                        onClick = {
                            if (davBusy) return@ArrowPreference
                            davBusy = true
                            scope.launch {
                                try {
                                    val (pw, _) = Repo.davCreate()
                                    newPw = pw
                                    dav = Repo.davState()
                                } catch (e: Exception) {
                                    Toaster.show(errorText(e))
                                } finally {
                                    davBusy = false
                                }
                            }
                        },
                    )
                    if (dav?.enabled == true) {
                        ArrowPreference(
                            title = "撤销专属码",
                            summary = "撤销后网络盘立刻连不上",
                            onClick = {
                                scope.launch {
                                    try {
                                        Repo.davDelete()
                                        dav = Repo.davState()
                                        Toaster.show("已撤销")
                                    } catch (e: Exception) {
                                        Toaster.show(errorText(e))
                                    }
                                }
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionTitle("账号")
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.defaultColors(color = color.surfaceContainer)) {
                Column {
                    ArrowPreference(
                        title = "设置",
                        summary = "相册备份、缓存、使用教程",
                        onClick = onOpenSettings,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { confirmLogout = true },
                colors = ButtonDefaults.buttonColors(color = color.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) { Text("退出登录", color = Color(0xFFE5484D)) }

            Spacer(Modifier.height(96.dp))
        }
    }

    if (newPw.isNotBlank()) {
        OverlayDialog(
            show = true,
            title = "应用专用密码",
            summary = "这串只显示这一次，记下来再关",
            onDismissRequest = { newPw = "" },
        ) {
            Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.defaultColors(color = color.surfaceContainerHigh)) {
                    Text(
                        newPw,
                        style = MiuixTheme.textStyles.title3,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "登录名：${dav?.account ?: Store.email}\n地址：${dav?.url ?: "https://drive.handemu.com/dav"}",
                    style = MiuixTheme.textStyles.footnote1,
                    color = color.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(start = 4.dp),
                )
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(
                        text = "复制密码",
                        onClick = {
                            val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                    as android.content.ClipboardManager
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("Demu 微盘专属码", newPw))
                            Toaster.show("已复制")
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = { newPw = "" },
                        colors = ButtonDefaults.buttonColorsPrimary(),
                        modifier = Modifier.weight(1f),
                    ) { Text("记下了") }
                }
            }
        }
    }

    if (confirmLogout) {
        OverlayDialog(
            show = true,
            title = "退出登录",
            summary = "退出后需要重新登录才能进微盘。盘里的文件不受影响。",
            onDismissRequest = { confirmLogout = false },
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(text = "取消", onClick = { confirmLogout = false }, modifier = Modifier.weight(1f))
                Button(
                    onClick = {
                        confirmLogout = false
                        scope.launch {
                            Repo.logout()
                            AppState.clear()
                            onLoggedOut()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(color = Color(0xFFE5484D)),
                    modifier = Modifier.weight(1f),
                ) { Text("退出", color = Color.White) }
            }
        }
    }
}

@Composable
private fun SpaceCard() {
    val q = AppState.quota
    val color = MiuixTheme.colorScheme
    val ratio = if (q.spaceLimit <= 0) 0f else (q.spaceUsed.toFloat() / q.spaceLimit).coerceIn(0f, 1f)
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.defaultColors(color = color.surfaceContainer)) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${bytesText(q.spaceUsed)} / ${bytesText(q.spaceLimit)}",
                    style = MiuixTheme.textStyles.title3,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "已用 ${(ratio * 100).toInt()}%",
                    style = MiuixTheme.textStyles.footnote1,
                    color = color.onSurface.copy(alpha = 0.55f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                    .background(color.onSurface.copy(alpha = 0.1f))
            ) {
                Box(
                    Modifier.fillMaxWidth(ratio.coerceAtLeast(0.02f)).height(8.dp)
                        .clip(RoundedCornerShape(4.dp)).background(color.primary)
                )
            }
            Spacer(Modifier.height(10.dp))
            val me = AppState.me
            Text(
                "本月已下行 ${bytesText(q.monthUsed)} / ${bytesText(q.monthLimit)}" +
                        if (me != null) " · 文件 ${me.fileCount} 个，文件夹 ${me.folderCount} 个" else "",
                style = MiuixTheme.textStyles.footnote1,
                color = color.onSurface.copy(alpha = 0.55f),
            )
        }
    }
}
