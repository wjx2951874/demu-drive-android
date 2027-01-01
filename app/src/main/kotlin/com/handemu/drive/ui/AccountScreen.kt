package com.handemu.drive.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.demu.account.ui.DemuAccountPage
import com.demu.account.ui.DemuProfile
import com.handemu.drive.core.AppState
import com.handemu.drive.core.DemuAuthAdapter
import com.handemu.drive.core.Repo
import com.handemu.drive.core.Store
import com.handemu.drive.core.bytesText
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 账户中心：直接铺共享账户库的 [DemuAccountPage]（改昵称 / 换头像 / 换绑邮箱 / 改密码 / 退出登录都在里面），
 * 下面补一条微盘自己的空间信息；不重造账户 UI。
 */
@Composable
fun AccountScreen(onBack: () -> Unit, onLoggedOut: () -> Unit) {
    val adapter = remember { DemuAuthAdapter() }
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf<DemuProfile?>(null) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        profile = runCatching { adapter.me() }.getOrNull() ?: DemuProfile(
            username = Store.nickname,
            nickname = Store.nickname.ifBlank { "Demu 用户" },
            email = Store.email,
            avatarUrl = Store.avatar,
        )
        loaded = true
    }

    val p = profile
    if (p != null) {
        DemuAccountPage(
            api = adapter,
            profile = p,
            onBack = onBack,
            onLogout = {
                scope.launch {
                    Repo.logout()
                    AppState.clear()
                    onLoggedOut()
                }
            },
            onSessionExpired = {
                scope.launch {
                    Store.clearLogin()
                    AppState.clear()
                    onLoggedOut()
                }
            },
            onSessionUpdated = { s ->
                // 改密/重置后旧 token 会立刻失效，这里必须把新票写回，并重新拉一次资料：
                // 否则返回「我的」还是老昵称，刷新一次就掉登录。
                Store.token = s.token
                if (s.email.isNotBlank()) Store.email = s.email
                val n = s.nickname.ifBlank { s.username }
                if (n.isNotBlank()) Store.nickname = n
                scope.launch {
                    runCatching { Repo.me() }.getOrNull()?.let { me ->
                        AppState.me = me
                        AppState.quota = me.quota
                        if (me.nickname.isNotBlank()) Store.nickname = me.nickname
                    }
                    runCatching { adapter.me() }.getOrNull()?.let { Store.avatar = it.avatarUrl }
                }
            },
            extraContent = {
                val q = AppState.me?.quota ?: AppState.quota
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(
                            "Demu 微盘空间",
                            style = MiuixTheme.textStyles.body1,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        Text(
                            "${bytesText(q.spaceUsed)} / ${bytesText(q.spaceLimit)} · 本月流量 ${bytesText(q.monthUsed)} / ${bytesText(q.monthLimit)}",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            },
        )
    } else if (!loaded) {
        Box(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface))
    }
}
