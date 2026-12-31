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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.handemu.drive.core.AppState
import com.handemu.drive.core.Repo
import com.handemu.drive.core.Store
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Backup
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 登录 / 注册 / 找回密码三态同页。
 * 必须同时给注册与找回入口——只给登录会被当成缺项。
 */
@Composable
fun LoginScreen(onLoggedIn: () -> Unit) {
    val color = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()

    var mode by remember { mutableStateOf("login") } // login / register / forgot
    var identifier by remember { mutableStateOf(Store.email) }
    var password by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf("") }

    fun afterLogin() {
        scope.launch {
            try {
                var me = Repo.session()
                if (!me.enabled) me = Repo.enable()
                AppState.me = me
                AppState.quota = me.quota
                AppState.loggedIn = true
                onLoggedIn()
            } catch (e: Exception) {
                err = errorText(e)
                busy = false
            }
        }
    }

    fun submit() {
        if (busy) return
        err = ""
        notice = ""
        when (mode) {
            "login" -> {
                if (identifier.isBlank() || password.isBlank()) {
                    err = "账号和密码都要填"
                    return
                }
                busy = true
                scope.launch {
                    try {
                        Repo.login(identifier.trim(), password)
                        afterLogin()
                    } catch (e: Exception) {
                        err = errorText(e)
                        busy = false
                    }
                }
            }

            "register" -> {
                if (email.isBlank() || code.isBlank() || username.isBlank() || password.isBlank()) {
                    err = "邮箱、验证码、用户名、密码都要填"
                    return
                }
                busy = true
                scope.launch {
                    try {
                        val r = Repo.register(email.trim(), code.trim(), username.trim(), password)
                        if (r.optBoolean("needLogin")) {
                            err = "账号建好了，用新密码登录一下"
                            mode = "login"
                            identifier = email.trim()
                            busy = false
                        } else {
                            afterLogin()
                        }
                    } catch (e: Exception) {
                        err = errorText(e)
                        busy = false
                    }
                }
            }

            else -> {
                if (identifier.isBlank() || code.isBlank() || password.isBlank()) {
                    err = "账号、验证码、新密码都要填"
                    return
                }
                busy = true
                scope.launch {
                    try {
                        val r = Repo.resetPassword(identifier.trim(), code.trim(), password)
                        if (r.optBoolean("needLogin")) {
                            err = "密码改好了，用新密码登录一下"
                            mode = "login"
                            busy = false
                        } else {
                            afterLogin()
                        }
                    } catch (e: Exception) {
                        err = errorText(e)
                        busy = false
                    }
                }
            }
        }
    }

    fun sendCode() {
        if (sending) return
        err = ""
        notice = ""
        val target = if (mode == "register") email.trim() else identifier.trim()
        if (target.isBlank()) {
            err = if (mode == "register") "先填邮箱" else "先填账号或邮箱"
            return
        }
        sending = true
        scope.launch {
            try {
                val msg = if (mode == "register") Repo.sendCode(target) else Repo.forgotCode(target)
                notice = msg
            } catch (e: Exception) {
                err = errorText(e)
            } finally {
                sending = false
            }
        }
    }

    val title = when (mode) {
        "register" -> "注册 Demu 账户"
        "forgot" -> "找回密码"
        else -> "Demu 微盘"
    }
    val subtitle = when (mode) {
        "register" -> "邮箱收验证码，注册完直接进微盘"
        "forgot" -> "验证码发到绑定邮箱，改完直接登录"
        else -> "登录 Demu 账户，手机和网页共用一份空间"
    }
    val primaryText = when (mode) {
        "register" -> "注册并登录"
        "forgot" -> "重设密码"
        else -> "登录"
    }
    val busyText = when (mode) {
        "register" -> "正在注册"
        "forgot" -> "正在重置"
        else -> "正在登录"
    }

    Box(Modifier.fillMaxSize().background(color.background)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
        ) {
            Spacer(Modifier.height(52.dp))

            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = MiuixIcons.Backup,
                    contentDescription = null,
                    tint = color.primary,
                    modifier = Modifier.size(60.dp),
                )
                Spacer(Modifier.height(14.dp))
                Text(title, style = MiuixTheme.textStyles.title2, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(
                    subtitle,
                    style = MiuixTheme.textStyles.body2,
                    color = color.onBackground.copy(alpha = 0.62f),
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(26.dp))

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    if (mode == "login") {
                        TextField(
                            value = identifier,
                            onValueChange = { identifier = it },
                            label = "邮箱或用户名",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(14.dp))
                        TextField(
                            value = password,
                            onValueChange = { password = it },
                            label = "密码",
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else if (mode == "register") {
                        TextField(
                            value = email,
                            onValueChange = { email = it },
                            label = "邮箱",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) {
                                TextField(
                                    value = code,
                                    onValueChange = { code = it.trim().take(8) },
                                    label = "邮箱验证码",
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            TextButton(text = if (sending) "发送中" else "发验证码", onClick = { sendCode() })
                        }
                        Spacer(Modifier.height(14.dp))
                        TextField(
                            value = username,
                            onValueChange = { username = it.trim().take(24) },
                            label = "用户名",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(14.dp))
                        TextField(
                            value = password,
                            onValueChange = { password = it },
                            label = "设置密码",
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        TextField(
                            value = identifier,
                            onValueChange = { identifier = it },
                            label = "账号或邮箱",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) {
                                TextField(
                                    value = code,
                                    onValueChange = { code = it.trim().take(8) },
                                    label = "邮箱验证码",
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            TextButton(text = if (sending) "发送中" else "发验证码", onClick = { sendCode() })
                        }
                        Spacer(Modifier.height(14.dp))
                        TextField(
                            value = password,
                            onValueChange = { password = it },
                            label = "新密码",
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (notice.isNotBlank()) {
                Text(
                    notice,
                    style = MiuixTheme.textStyles.footnote1,
                    color = color.primary,
                    modifier = Modifier.padding(start = 12.dp, top = 10.dp),
                )
            }
            if (err.isNotBlank()) {
                Text(
                    err,
                    style = MiuixTheme.textStyles.footnote1,
                    color = Color(0xFFE5484D),
                    modifier = Modifier.padding(start = 12.dp, top = 10.dp),
                )
            }

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = { submit() },
                enabled = !busy,
                colors = ButtonDefaults.buttonColorsPrimary(),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                if (busy) {
                    InfiniteProgressIndicator(size = 18.dp, color = Color.White, strokeWidth = 2.dp, orbitingDotSize = 3.dp)
                    Spacer(Modifier.size(8.dp))
                    Text(busyText)
                } else {
                    Text(primaryText)
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                if (mode == "login") {
                    TextButton(text = "注册新账号", onClick = {
                        mode = "register"; err = ""; notice = ""
                    })
                    TextButton(text = "忘记密码？", onClick = {
                        mode = "forgot"; err = ""; notice = ""; password = ""
                    })
                } else {
                    TextButton(text = "返回登录", onClick = {
                        mode = "login"; err = ""; notice = ""; password = ""
                    })
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                "第一次进微盘会自动开通空间，和 Demu 笔记共用同一份容量。",
                style = MiuixTheme.textStyles.footnote1,
                color = color.onBackground.copy(alpha = 0.5f),
                textAlign = TextAlign.Center,
                lineHeight = 18.sp,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(40.dp))
        }
    }
}
