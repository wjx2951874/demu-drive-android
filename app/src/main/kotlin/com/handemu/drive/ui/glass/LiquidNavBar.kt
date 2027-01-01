package com.handemu.drive.ui.glass

// 底栏四态（和 HyperFlow / KernelSU 管理器的分工一致）：
//   0 柔光玻璃 = 官方 miuix-glass 的 GlassNavigationBar（KernelSU 同源），
//                 必须按 KSU 上游给组件传 padding(horizontal=24).widthIn(max=400)，否则贴边成一条长带
//   1 液态玻璃 = 自写 FloatingBottomBar(mode = LiquidGlass)：折射 + 色散 + 高光
//   2 悬浮     = 自写 FloatingBottomBar(mode = Blur)：只有模糊，不做折射
//   3 默认     = Miuix NavigationBar 贴底一条

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 底栏四态：设置页存的就是这四个值，白名单别漏任何一个 */
const val BAR_GLASS = 0
const val BAR_LIQUID = 1
const val BAR_FLOATING = 2
const val BAR_DEFAULT = 3

val LocalLiquidBackdrop = compositionLocalOf<Backdrop?> { null }

/** 背景捕获宿主：把整页内容录成 backdrop，供玻璃采样（不录的话玻璃会退化成纯色块） */
@Composable
fun BarBlurHost(enabled: Boolean, content: @Composable () -> Unit) {
    val surface = MiuixTheme.colorScheme.surface
    val backdrop = if (enabled) {
        rememberLayerBackdrop {
            drawRect(surface)
            drawContent()
        }
    } else {
        null
    }
    CompositionLocalProvider(LocalLiquidBackdrop provides backdrop) { content() }
}

@Composable
private fun PlainBar(
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    items: List<Pair<ImageVector, String>>,
) {
    NavigationBar {
        items.forEachIndexed { i, (icon, label) ->
            NavigationBarItem(
                selected = selectedTabIndex == i,
                onClick = { onTabSelected(i) },
                icon = icon,
                label = label,
                badge = null,
            )
        }
    }
}

@Composable
fun LiquidNavBar(
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    items: List<Pair<ImageVector, String>>,
    mode: Int,
    backdrop: LayerBackdrop? = null,
    badgeIndex: Int? = null,
) {
    if (items.isEmpty()) return
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPad = if (navBottom != 0.dp) 8.dp + navBottom else 28.dp

    when (mode) {
        BAR_GLASS -> {
            // 柔光玻璃：官方组件 + 左右各 24dp 内缩（KSU 上游写法），平板/横屏也不会拉成长带。
            // 文案用 Miuix 主题字号，不写死 sp。
            Box(
                Modifier.fillMaxWidth().padding(bottom = bottomPad),
                contentAlignment = Alignment.Center,
            ) {
                GlassNavigationBar(
                    items = items.map { (icon, label) ->
                        GlassNavigationItem(icon = icon, label = label)
                    },
                    selectedIndex = selectedTabIndex,
                    onSelect = onTabSelected,
                    backdrop = backdrop,
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .widthIn(max = 400.dp)
                        .fillMaxWidth(),
                )
            }
        }

        BAR_LIQUID, BAR_FLOATING -> {
            val bd = backdrop ?: rememberLayerBackdrop()
            val fbMode = if (mode == BAR_LIQUID) FloatingBottomBarMode.LiquidGlass else FloatingBottomBarMode.Blur
            Box(
                Modifier.fillMaxWidth().padding(bottom = bottomPad),
                contentAlignment = Alignment.Center,
            ) {
                FloatingBottomBar(
                    items = items,
                    selectedIndex = { selectedTabIndex },
                    onSelected = onTabSelected,
                    backdrop = bd,
                    mode = fbMode,
                    iconContent = { item, _ ->
                        Icon(
                            imageVector = item.first,
                            contentDescription = null,
                            tint = LocalFloatingBottomBarContentColor.current,
                            modifier = Modifier.size(24.dp),
                        )
                    },
                    labelContent = { item, _ ->
                        Text(
                            item.second,
                            fontSize = 11.sp,
                            color = LocalFloatingBottomBarContentColor.current,
                        )
                    },
                )
            }
        }

        else -> PlainBar(selectedTabIndex, onTabSelected, items)
    }
}
