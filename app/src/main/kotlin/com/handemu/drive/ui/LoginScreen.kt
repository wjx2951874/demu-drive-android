package com.handemu.drive.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.demu.account.ui.DemuAccountScreen
import com.demu.account.ui.DemuAuthMode
import com.handemu.drive.core.AppState
import com.handemu.drive.core.DemuAuthAdapter
import com.handemu.drive.core.Repo
import com.handemu.drive.core.Store
import kotlinx.coroutines.launch

/**
 * 登录页：直接用共享库的 DemuAccountScreen（和笔记、课程表、DemuConnect 同一套界面），
 * 不再自己画一套表单 —— 登录 / 注册 / 验证码 / 忘记密码都由库里带，
 * 盘的登录仍然落盘服务，登录完网页端和盘里同时可用。
 */
@Composable
fun LoginScreen(onLoggedIn: () -> Unit) {
    val adapter = remember { DemuAuthAdapter() }
    val scope = rememberCoroutineScope()

    DemuAccountScreen(
        api = adapter,
        onLoggedIn = { session ->
            // 先把票据和资料写回本地，再进主页，避免首屏空昵称
            Store.token = session.token
            Store.email = session.email
            Store.nickname = session.nickname.ifBlank { session.username }
            scope.launch {
                runCatching { Repo.me() }.getOrNull()?.let {
                    AppState.me = it
                    AppState.quota = it.quota
                    if (it.nickname.isNotBlank()) Store.nickname = it.nickname
                }
                // 头像是账户服务的字段，盘服务没有，单独取一次
                runCatching { adapter.me() }.getOrNull()?.let { Store.avatar = it.avatarUrl }
                onLoggedIn()
            }
        },
        onClose = { onLoggedIn() },
        title = "Demu 账户",
        subtitle = "同一个账号，笔记和微盘都能用",
        initialMode = DemuAuthMode.Login,
        showRegister = true,
        showReset = true,
        showBrandHeader = true,
    )
}
