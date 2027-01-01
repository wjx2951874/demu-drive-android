package com.handemu.drive.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.demu.account.ui.DemuAccountCard
import com.demu.account.ui.DemuProfile
import com.handemu.drive.core.AppState
import com.handemu.drive.core.DemuAuthAdapter
import com.handemu.drive.core.Repo
import com.handemu.drive.core.Store
import com.handemu.drive.core.bytesText
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 「我的」页：账户区直接用共享账户中心（demu-account-ui）的 DemuAccountCard，
 * 和 stamp 课程表、DemuConnect 是同一套组件、同一套文案；点卡片进全屏账户中心二级页。
 */
@Composable
fun MeScreen(
    onBack: (() -> Unit)? = null,
    onOpenAccount: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenShares: () -> Unit,
    onOpenGuide: () -> Unit,
    onLoggedOut: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val color = MiuixTheme.colorScheme
    val scroll = MiuixScrollBehavior()

    var profile by remember { mutableStateOf<DemuProfile?>(null) }
    var dav by remember { mutableStateOf<Repo.DavState?>(null) }
    var confirmLogout by remember { mutableStateOf(false) }
    val adapter = remember { DemuAuthAdapter() }

    LaunchedEffect(Unit) {
        runCatching { Repo.me() }.getOrNull()?.let {
            AppState.me = it
            AppState.quota = it.quota
        }
        runCatching { adapter.me() }.getOrNull()?.let {
            profile = it
            Store.nickname = it.nickname
            Store.email = it.email
            Store.avatar = it.avatarUrl
        } ?: run { profile = fallbackProfile() }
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
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
        ) {
            GroupTitle("Demu 账户")
            DemuAccountCard(
                profile = profile,
                onClick = onOpenAccount,
                loginSubtitle = "登录后可跨设备同步文件、分享和网络盘",
            )

            // 空间用量挂在账户卡下面，跟着账户走，不单独占一大块
            val q = AppState.me?.quota ?: AppState.quota
            Spacer(Modifier.height(8.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Demu 微盘空间", style = MiuixTheme.textStyles.body1, color = color.onSurface)
                        Spacer(Modifier.weight(1f))
                        Text(
                            "${bytesText(q.spaceUsed)} / ${bytesText(q.spaceLimit)}",
                            style = MiuixTheme.textStyles.footnote1,
                            color = color.primary,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(color.onSurface.copy(alpha = 0.10f))
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(
                                    if (q.spaceLimit > 0) (q.spaceUsed.toFloat() / q.spaceLimit).coerceIn(0f, 1f) else 0f
                                )
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(color.primary)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "本月流量 ${bytesText(q.monthUsed)} / ${bytesText(q.monthLimit)}",
                        style = MiuixTheme.textStyles.footnote1,
                        color = color.onSurface.copy(alpha = 0.5f),
                    )
                }
            }

            GroupTitle("文件")
            Card(Modifier.fillMaxWidth()) {
                Column {
                    ArrowPreference(
                        title = "回收站",
                        summary = "删掉的文件留 10 天，到期自动彻底删除",
                        onClick = onOpenTrash,
                    )
                    ArrowPreference(
                        title = "我的分享",
                        summary = "看已经发出去的链接，随时撤回",
                        onClick = onOpenShares,
                    )
                }
            }

            // 网络盘：账号填 Demu 邮箱，密码用这里生成的专属码
            GroupTitle("网络盘")
            Card(Modifier.fillMaxWidth()) {
                ArrowPreference(
                    title = "WebDAV 挂载",
                    summary = if (dav?.enabled == true)
                        "已开启 · 账号 ${dav?.account ?: Store.email}"
                    else "开了能在电脑上直接挂成盘符，不用装客户端",
                    onClick = {
                        scope.launch {
                            try {
                                if (dav?.enabled == true) {
                                    Repo.davDelete()
                                    dav = Repo.davState()
                                    Toaster.show("已关闭网络盘")
                                } else {
                                    val (pw, account) = Repo.davCreate()
                                    dav = Repo.davState()
                                    Toaster.show("专属码：$pw · 账号 $account")
                                }
                            } catch (e: Exception) {
                                Toaster.show(errorText(e))
                            }
                        }
                    },
                )
            }

            GroupTitle("其他")
            Card(Modifier.fillMaxWidth()) {
                Column {
                    ArrowPreference(title = "设置", summary = "外观、上传、缓存", onClick = onOpenSettings)
                    ArrowPreference(title = "使用教程", summary = "第一次用先看这个", onClick = onOpenGuide)
                }
            }

            Spacer(Modifier.height(20.dp))
            TextButton(
                text = "退出登录",
                onClick = { confirmLogout = true },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "退出只清这台设备的登录态，云端文件不受影响",
                style = MiuixTheme.textStyles.footnote2,
                color = color.onSurface.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )

            Spacer(Modifier.height(96.dp))
        }
    }

    if (confirmLogout) {
        OverlayDialog(
            show = true,
            title = "退出登录？",
            summary = "这台设备会退出，云端文件都还在。下次登录要重新输账号密码。",
            onDismissRequest = { confirmLogout = false },
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                TextButton(text = "算了", onClick = { confirmLogout = false }, modifier = Modifier.weight(1f))
                Button(
                    onClick = {
                        confirmLogout = false
                        scope.launch {
                            Repo.logout()
                            AppState.clear()
                            onLoggedOut()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(color = androidx.compose.ui.graphics.Color(0xFFE5484D)),
                    modifier = Modifier.weight(1f),
                ) { Text("退出", color = androidx.compose.ui.graphics.Color.White) }
            }
        }
    }
}

/** 拉不到账户资料时用本地缓存兜底，头像和昵称至少不空 */
private fun fallbackProfile(): DemuProfile? {
    if (Store.nickname.isBlank() && Store.email.isBlank()) return null
    return DemuProfile(
        username = Store.nickname,
        nickname = Store.nickname,
        email = Store.email,
        avatarUrl = Store.avatar,
    )
}
