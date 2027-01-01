package com.handemu.drive

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.handemu.drive.core.AppState
import com.handemu.drive.core.CrashLog
import com.handemu.drive.core.Store
import com.handemu.drive.core.Thumbs
import com.handemu.drive.ui.RootNav
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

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
    // 外观不再走 ThemeController：它每切一次都要新建控制器，整棵 MiuixTheme 的
    // CompositionLocal 全部换新，观感上就像"重启一下"。这里直接按当前模式挑一套色板
    // 丢给 MiuixTheme(colors = ...)，只是一次重组，页面和滚动位置都不动。
    val themeMode = AppState.themeMode
    val systemDark = isSystemInDarkTheme()
    val dark = when (themeMode) {
        1 -> false
        2 -> true
        else -> systemDark
    }
    val colors = remember(dark) { if (dark) darkColorScheme() else lightColorScheme() }

    // 系统栏图标跟着翻转：app 内切深浅色时状态栏/导航栏立刻变白或变黑。
    // 和 HyperFlow 一样用 SystemBarStyle.auto 的 detectDarkMode，不碰 uiMode、不重建 Activity。
    val activity = LocalContext.current as ComponentActivity
    SideEffect {
        activity.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { dark },
            navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { dark },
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

    MiuixTheme(colors = colors) {
        CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides fallbackOwner) {
            RootNav()
        }
    }
}
