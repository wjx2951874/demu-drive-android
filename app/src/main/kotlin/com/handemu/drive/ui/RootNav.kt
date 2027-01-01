package com.handemu.drive.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.handemu.drive.core.AppState
import com.handemu.drive.core.Backup
import com.handemu.drive.core.DriveItem
import com.handemu.drive.core.Repo
import com.handemu.drive.core.Store
import com.handemu.drive.ui.glass.AppShell
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.icon.extended.Favorites
import top.yukonga.miuix.kmp.icon.extended.Folder
import top.yukonga.miuix.kmp.icon.extended.Recent
import top.yukonga.miuix.kmp.icon.extended.UploadCloud
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 一级页面：五个 Tab，底栏是悬浮胶囊（可切玻璃/悬浮/默认） */
private val TABS: List<Pair<String, ImageVector>> = listOf(
    "文件" to MiuixIcons.Folder,
    "传输" to MiuixIcons.UploadCloud,
    "我的" to Icons.Filled.Person,
)

/** 二级页：整屏进入，底栏收起，系统返回先回上一级而不是退出 App */
sealed interface Detail {
    data object Recent : Detail
    data object Starred : Detail
    data object Trash : Detail
    data object Account : Detail
    data object Settings : Detail
    data object Guide : Detail
    data object Shares : Detail
    data class Preview(val item: DriveItem) : Detail
}

sealed interface Route {
    data object Boot : Route
    data object Onboarding : Route
    data object Login : Route
    data object Main : Route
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
        when (route) {
            Route.Boot -> BootScreen(
                onNeedLogin = { route = Route.Login },
                onReady = {
                    route = Route.Main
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

            Route.Login -> LoginScreen(onLoggedIn = { route = Route.Main })

            Route.Main -> MainShell()
        }

        ToastHost(Modifier.fillMaxSize())
    }
}

/**
 * 主壳：和 stamp 课程表 / DemuConnect 同一套结构。
 * AppShell 在最外层录制页面内容，悬浮胶囊画在内容层之外（采样不会卷进自己）；
 * 一级 Tab 页面各带 Miuix 大标题顶栏，二级页 showBar=false 收起底栏。
 */
@Composable
private fun MainShell() {
    var tab by remember { mutableIntStateOf(0) }
    var detail by remember { mutableStateOf<Detail?>(null) }
    var barMode by remember { mutableIntStateOf(Store.barMode) }
    var folderJump by remember { mutableStateOf<String?>(null) }
    // 二级页的返回目标：从设置点进回收站就回设置，从别处进来就回 Tab
    var backTo by remember { mutableStateOf<Detail?>(null) }
    val openDetail: (Detail) -> Unit = { d ->
        backTo = detail
        detail = d
    }

    val inPreview = detail is Detail.Preview

    // 二级页系统返回：先落回 Tab，不直接退出 App
    BackHandler(enabled = detail != null) { detail = null }

    // 切到后台就把二级页收掉：下次打开一定是文件页，不会停在上次的设置页
    val lifecycle = androidx.compose.ui.platform.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_STOP) {
                detail = null
                backTo = null
                tab = 0
            }
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    AppShell(
        barMode = barMode,
        selected = tab,
        tabs = TABS,
        onSelect = { i ->
            tab = i
            detail = null
        },
        showBar = detail == null && !inPreview,
    ) {
        when (val d = detail) {
            Detail.Settings -> SettingsScreen(
                onBack = {
                    detail = backTo
                    backTo = null
                },
                onOpenGuide = { openDetail(Detail.Guide) },
                onOpenTrash = { openDetail(Detail.Trash) },
                onOpenShares = { openDetail(Detail.Shares) },
                barMode = barMode,
                onBarMode = {
                    barMode = it
                    Store.barMode = it
                },
            )

            Detail.Guide -> GuideScreen(onBack = { detail = Detail.Settings })


            Detail.Shares -> SharesScreen(onBack = {
                detail = backTo
                backTo = null
            })

            is Detail.Preview -> PreviewScreen(
                item = d.item,
                onBack = { detail = null },
                onUnauthorized = { AppState.loggedIn = false },
            )

            Detail.Recent -> RecentScreen(
                onBack = {
                    detail = backTo
                    backTo = null
                },
                onOpenPreview = { detail = Detail.Preview(it) },
                onOpenFolder = {
                    folderJump = it.id
                    detail = null
                    tab = 0
                },
            )

            Detail.Starred -> StarredScreen(
                onBack = {
                    detail = backTo
                    backTo = null
                },
                onOpenPreview = { detail = Detail.Preview(it) },
                onOpenFolder = {
                    folderJump = it.id
                    detail = null
                    tab = 0
                },
            )

            Detail.Account -> AccountScreen(
                onBack = {
                    detail = backTo
                    backTo = null
                },
                onLoggedOut = {
                    detail = null
                    tab = 0
                    AppState.loggedIn = false
                },
            )

            Detail.Trash -> TrashScreen(onBack = {
                detail = backTo
                backTo = null
            })

            null -> when (tab) {
                0 -> HomeScreen(
                    jumpTo = folderJump,
                    onJumpConsumed = { folderJump = null },
                    onOpenRecent = { openDetail(Detail.Recent) },
                    onOpenStarred = { openDetail(Detail.Starred) },
                    onOpenTrash = { openDetail(Detail.Trash) },
                    onOpenShares = { openDetail(Detail.Shares) },
                    onOpenSettings = { openDetail(Detail.Settings) },
                    onOpenPreview = { detail = Detail.Preview(it) },
                )

                1 -> TransferScreen()

                else -> MeScreen(
                    onOpenAccount = { openDetail(Detail.Account) },
                    onOpenSettings = { openDetail(Detail.Settings) },
                    onOpenTrash = { openDetail(Detail.Trash) },
                    onOpenShares = { openDetail(Detail.Shares) },
                    onOpenGuide = { openDetail(Detail.Guide) },
                    onLoggedOut = {
                        AppState.loggedIn = false
                        detail = null
                        tab = 0
                    },
                )
            }
        }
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
