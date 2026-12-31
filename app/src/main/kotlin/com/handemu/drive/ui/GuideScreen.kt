package com.handemu.drive.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun GuideScreen(onBack: () -> Unit) {
    val scroll = MiuixScrollBehavior()
    val color = MiuixTheme.colorScheme

    BackHandler(enabled = true) { onBack() }

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection),
        containerColor = color.surface,
        topBar = {
            TopAppBar(
                title = "使用教程",
                largeTitle = "使用教程",
                color = color.surface,
                titleColor = color.onSurface,
                largeTitleColor = color.onSurface,
                scrollBehavior = scroll,
                navigationIcon = { MiuixBackButton(onClick = onBack) },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp)
        ) {
            GTitle("一、传文件上来")
            GBody("首页底部两个按钮常显：左边「上传文件」随便选几个文件（也能选别的 App 分享过来的文件），右边「新建文件夹」整理用。")
            GBody("小于 4MB 的文件走服务器，大的直接传到对象存储，都不经过中转；同一个文件盘里已经有了会秒传，不重复占空间。")
            GBody("传的过程中顶部会有一条进度，切到别的页面也会继续传，只是安卓系统可能在你长时间离开时把它挂起。")

            GTitle("二、分享给别人")
            GBody("在文件行上点右边的「…」，选「分享链接」。有效期、最多下载几次、要不要密码、下载流量算谁的——这四项都得你自己选，App 不会替你默认。")
            GBody("建好之后链接自动复制。带密码的要把密码一起告诉对方。想停就在「我的分享」里撤销，链接立刻失效。")

            GTitle("三、删除和回收站")
            GBody("删除会先进回收站，保留 10 天，期间还能还原。10 天到期自动彻底删除、释放空间。")
            GBody("「清空回收站」会立刻释放空间，但不可恢复；如果里面有笔记还在用的附件，会保留下来不被清掉。")

            GTitle("四、和 Demu 笔记联动")
            GBody("同一个账号，微盘和 Demu 笔记共用一份空间。笔记里上传的图片和附件，字节就存在这个盘里。")
            GBody("这些被笔记用着的文件，在盘里不能直接删、也不能挪走——想清理它们只能回那篇笔记里把图或附件删掉。这样做是为了不让笔记里的图突然裂开。")

            GTitle("五、相册备份")
            GBody("设置里打开「自动备份相册」，每次打开 App 会把最近 30 天的新照片传到「相册备份」文件夹，已经传过的会跳过。")
            GBody("备份前会先算总量：如果这些照片比盘里剩下的空间还大，会直接提示你，不会传到一半撑爆配额。只在 Wi-Fi 下备份可以在设置里开。")

            GTitle("六、电脑上挂成网络盘")
            GBody("个人中心 → 外部访问 → 生成应用专用密码。然后在电脑的文件管理器里添加网络位置，地址填 https://drive.handemu.com/dav，登录名用你的账号邮箱，密码填这串专属码。")
            GBody("专属码只显示一次，忘了就重新生成一个，旧的立刻作废。")

            Spacer(Modifier.height(10.dp))
            Card(Modifier.fillMaxWidth()) {
                Text(
                    "碰到的绝大多数问题都是账号或网络：先确认网页端 note.handemu.com / drive.handemu.com 能正常打开，再看 App 里是不是掉了登录。",
                    style = MiuixTheme.textStyles.footnote1,
                    color = color.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(14.dp),
                )
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
private fun GTitle(text: String) {
    Text(
        text,
        style = MiuixTheme.textStyles.body1,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 16.dp, bottom = 6.dp),
    )
}

@Composable
private fun GBody(text: String) {
    Text(
        text,
        style = MiuixTheme.textStyles.body2,
        color = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.82f),
        modifier = Modifier.padding(vertical = 3.dp),
    )
}
