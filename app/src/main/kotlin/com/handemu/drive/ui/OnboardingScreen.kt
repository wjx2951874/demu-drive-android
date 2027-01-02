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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Backup
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Notes
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 首次启动引导：三屏，讲清楚「空间 / 笔记联动 / 回收站 10 天」。 */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val color = MiuixTheme.colorScheme
    var step by remember { mutableIntStateOf(0) }

    val pages = listOf(
        Triple(
            rememberMiuixIcon(MiuixIcons.Symbol.Backup),
            "一个空间，处处都在",
            "手机、电脑网页、Demu 笔记共用同一份空间。从这里传上去的文件，笔记里能直接用；网页上放的图，这里也看得到。",
        ),
        Triple(
            rememberMiuixIcon(MiuixIcons.Symbol.Notes),
            "笔记用着的文件，盘里锁着",
            "笔记里插的图片和附件，在微盘里删不掉也挪不走，只能回笔记里处理。反过来，只要笔记里还在用，字节就一直留着。",
        ),
        Triple(
            rememberMiuixIcon(MiuixIcons.Symbol.Delete),
            "删掉的东西留十天",
            "移入回收站的文件保留 10 天，到期自动清理、释放空间。笔记还在用的会退回盘里继续保留，不会让笔记里的图裂开。",
        ),
    )

    Box(Modifier.fillMaxSize().background(color.background)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 28.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.End) {
                TextButton(text = "跳过", onClick = onDone)
            }

            val page = pages[step]
            Column(
                Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = page.first,
                    contentDescription = null,
                    tint = color.primary,
                    modifier = Modifier.size(88.dp),
                )
                Spacer(Modifier.height(28.dp))
                Text(
                    text = page.second,
                    style = MiuixTheme.textStyles.title2,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = page.third,
                    style = MiuixTheme.textStyles.body2,
                    color = color.onBackground.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp,
                )
            }

            Row(
                Modifier.fillMaxWidth().padding(bottom = 18.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                repeat(pages.size) { i ->
                    Box(
                        Modifier
                            .padding(horizontal = 4.dp)
                            .size(if (i == step) 18.dp else 7.dp, 7.dp)
                            .background(
                                if (i == step) color.primary else color.onBackground.copy(alpha = 0.22f),
                                CircleShape,
                            )
                    )
                }
            }

            Button(
                onClick = { if (step < pages.lastIndex) step++ else onDone() },
                colors = ButtonDefaults.buttonColorsPrimary(),
                modifier = Modifier.fillMaxWidth().height(50.dp).padding(bottom = 2.dp),
            ) {
                Text(if (step < pages.lastIndex) "下一步" else "开始使用")
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}
