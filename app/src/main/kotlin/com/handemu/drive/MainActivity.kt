package com.handemu.drive

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.handemu.drive.core.AppState
import com.handemu.drive.core.CrashLog
import com.handemu.drive.core.Store
import com.handemu.drive.core.Thumbs
import com.handemu.drive.ui.RootNav
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        CrashLog.install(this)
        Store.init(this)
        Thumbs.init(this)
        setContent { AppRoot() }
    }
}

@Composable
private fun AppRoot() {
    val themeMode = AppState.themeMode
    val controller = remember(themeMode) {
        ThemeController(
            when (themeMode) {
                1 -> ColorSchemeMode.Light
                2 -> ColorSchemeMode.Dark
                else -> ColorSchemeMode.System
            }
        )
    }

    // Miuix 的弹窗/菜单内部会调 NavigationBackHandler，而它们被提升到根 Scaffold 的
    // 独立 composition，读不到 LocalNavigationEventDispatcherOwner 会直接闪退，
    // 这里在最外层兜底一个空 dispatcher（DemuSteps / FaceTool 已验证的写法）
    val fallbackDispatcher = remember { NavigationEventDispatcher() }
    val fallbackOwner = remember(fallbackDispatcher) {
        object : NavigationEventDispatcherOwner {
            override val navigationEventDispatcher = fallbackDispatcher
        }
    }

    MiuixTheme(controller = controller) {
        CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides fallbackOwner) {
            RootNav()
        }
    }
}
