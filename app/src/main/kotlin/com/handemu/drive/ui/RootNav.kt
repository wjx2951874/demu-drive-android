package com.handemu.drive.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.handemu.drive.core.AppState
import com.handemu.drive.core.Backup
import com.handemu.drive.core.DriveItem
import com.handemu.drive.core.Repo
import com.handemu.drive.core.Store
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

sealed interface Route {
    data object Boot : Route
    data object Onboarding : Route
    data object Login : Route
    data object Home : Route
    data object Trash : Route
    data object Shares : Route
    data object Me : Route
    data object Settings : Route
    data object Guide : Route
    data class Preview(val item: DriveItem) : Route
}

@Composable
fun RootNav() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var route by remember { mutableStateOf<Route>(Route.Boot) }

    // 全局掉登录（401）时统一回登录页，任何页面都不用各自处理
    LaunchedEffect(AppState.loggedIn) {
        if (!AppState.loggedIn && route != Route.Login && route != Route.Onboarding && route != Route.Boot) {
            route = Route.Login
        }
    }

    Box(Modifier.fillMaxSize()) {
        when (val r = route) {
            Route.Boot -> BootScreen(
                onNeedLogin = { route = Route.Login },
                onReady = {
                    route = Route.Home
                    // 开启相册备份时，进来顺手跑一次增量（不拦截用户操作）
                    if (Store.backupEnabled && Backup.hasPermission(ctx) && (!Store.backupWifiOnly || isWifi(ctx))) {
                        scope.launch {
                            runCatching { Backup.enqueue(ctx, backupDays()) }
                        }
                    }
                },
                onNeedOnboarding = { route = Route.Onboarding },
            )

            Route.Onboarding -> OnboardingScreen(onDone = {
                Store.onboarded = true
                route = Route.Login
            })

            Route.Login -> LoginScreen(onLoggedIn = { route = Route.Home })

            Route.Home -> HomeScreen(
                onOpenTrash = { route = Route.Trash },
                onOpenShares = { route = Route.Shares },
                onOpenMe = { route = Route.Me },
                onOpenSettings = { route = Route.Settings },
                onOpenPreview = { route = Route.Preview(it) },
            )

            Route.Trash -> TrashScreen(onBack = { route = Route.Home })

            Route.Shares -> SharesScreen(onBack = { route = Route.Home })

            Route.Me -> MeScreen(
                onBack = { route = Route.Home },
                onOpenSettings = { route = Route.Settings },
                onLoggedOut = { route = Route.Login },
            )

            Route.Settings -> SettingsScreen(
                onBack = { route = Route.Home },
                onOpenGuide = { route = Route.Guide },
            )

            Route.Guide -> GuideScreen(onBack = { route = Route.Settings })

            is Route.Preview -> PreviewScreen(
                item = r.item,
                onBack = { route = Route.Home },
                onUnauthorized = { route = Route.Login },
            )
        }

        ToastHost(Modifier.fillMaxSize())
    }
}

fun backupDays(): Int = 30

@Composable
private fun BootScreen(
    onNeedLogin: () -> Unit,
    onReady: () -> Unit,
    onNeedOnboarding: () -> Unit,
) {
    LaunchedEffect(Unit) {
        if (!Store.isLoggedIn()) {
            if (Store.onboarded) onNeedLogin() else onNeedOnboarding()
            return@LaunchedEffect
        }
        try {
            var me = Repo.session()
            if (!me.enabled) me = Repo.enable()
            AppState.me = me
            AppState.quota = me.quota
            AppState.loggedIn = true
            onReady()
        } catch (e: Exception) {
            Store.clearLogin()
            AppState.loggedIn = false
            onNeedLogin()
        }
    }

    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Demu 微盘", style = MiuixTheme.textStyles.title1)
        Text(
            "正在连接…",
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
