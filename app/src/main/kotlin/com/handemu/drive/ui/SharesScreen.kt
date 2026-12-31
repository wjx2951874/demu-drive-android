package com.handemu.drive.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.handemu.drive.core.Repo
import com.handemu.drive.core.ShareItem
import com.handemu.drive.core.timeText
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SharesScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val color = MiuixTheme.colorScheme
    val scroll = MiuixScrollBehavior()

    var items by remember { mutableStateOf<List<ShareItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var tick by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf<ShareItem?>(null) }

    LaunchedEffect(tick) {
        loading = true
        try {
            items = Repo.shares()
        } catch (e: Exception) {
            Toaster.show(errorText(e))
        } finally {
            loading = false
        }
    }

    BackHandler(enabled = true) { onBack() }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection),
        containerColor = color.surface,
        topBar = {
            TopAppBar(
                title = "我的分享",
                largeTitle = "我的分享",
                color = color.surface,
                titleColor = color.onSurface,
                largeTitleColor = color.onSurface,
                scrollBehavior = scroll,
                navigationIcon = { MiuixBackButton(onClick = onBack) },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(6.dp))
            Text(
                "别人打开链接就能下载；带密码的要说对密码。撤销后链接立刻失效。",
                style = MiuixTheme.textStyles.footnote1,
                color = color.onSurface.copy(alpha = 0.55f),
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            )

            if (!loading && items.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "还没有分享过文件",
                        style = MiuixTheme.textStyles.body2,
                        color = color.onSurface.copy(alpha = 0.5f),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "在文件上点「更多 → 分享链接」",
                        style = MiuixTheme.textStyles.footnote1,
                        color = color.onSurface.copy(alpha = 0.4f),
                    )
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(items, key = { it.id }) { s ->
                        Card(
                            Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            colors = CardDefaults.defaultColors(color = color.surfaceContainer),
                        ) {
                            Column(
                                Modifier.fillMaxWidth().clickable { picked = s }.padding(14.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        s.nodeName,
                                        style = MiuixTheme.textStyles.body2,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (s.revoked) {
                                        Text(
                                            "已撤销",
                                            style = MiuixTheme.textStyles.footnote1,
                                            color = Color(0xFFE5484D),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    buildString {
                                        append("下载 ${s.downloads} 次")
                                        if (s.maxDownloads > 0) append(" / 上限 ${s.maxDownloads}")
                                        append(" · 看过 ${s.views} 次")
                                        if (s.hasPassword) append(" · 有密码")
                                        if (s.expiresAt != null) append(" · ${timeText(s.expiresAt)} 到期") else append(" · 永久")
                                    },
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = color.onSurface.copy(alpha = 0.5f),
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(30.dp)) }
                }
            }
        }
    }

    picked?.let { s ->
        val link = Repo.shareLink(s.token)
        OverlayDialog(
            show = true,
            title = s.nodeName,
            summary = link,
            onDismissRequest = { picked = null },
        ) {
            Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Button(
                    onClick = {
                        val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("Demu 微盘分享", link))
                        Toaster.show("链接已复制")
                        picked = null
                    },
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("复制链接") }

                if (!s.revoked) {
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            picked = null
                            scope.launch {
                                try {
                                    Repo.revokeShare(s.id)
                                    tick++
                                    Toaster.show("链接已撤销")
                                } catch (e: Exception) {
                                    Toaster.show(errorText(e))
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(color = Color(0xFFE5484D)),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("撤销这条分享", color = Color.White) }
                }

                Spacer(Modifier.height(4.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(text = "关闭", onClick = { picked = null })
                }
            }
        }
    }
}
