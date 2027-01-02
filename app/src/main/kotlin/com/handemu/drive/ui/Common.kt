package com.handemu.drive.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.handemu.drive.core.ApiException
import com.handemu.drive.core.DriveItem
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.File
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Image
import top.yukonga.miuix.kmp.icon.symbol.Music
import top.yukonga.miuix.kmp.icon.symbol.Notes
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 返回键：普通图标按钮。
 * 之前试过 GlassIconButton + 把 AppShell 的 backdrop 通过 CompositionLocal 交给页面，
 * 但按钮画在被录制的图层里，采样到的就是自己正在绘制的内容，会递归重录直接闪退，故回退。
 */
@Composable
fun MiuixBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(imageVector = rememberMiuixIcon(MiuixIcons.Symbol.Back), contentDescription = "返回")
    }
}

/** 分区小标题：左上角那种灰字 */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.footnote1,
        color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        modifier = modifier.padding(start = 12.dp, bottom = 6.dp),
    )
}

/** 轻提示：底部一条，两秒半自动消失，不打断操作 */
object Toaster {
    var text by mutableStateOf("")
    var seq by mutableIntStateOf(0)

    fun show(t: String) {
        text = t
        seq++
    }
}

@Composable
fun ToastHost(modifier: Modifier = Modifier) {
    val current = Toaster.seq
    LaunchedEffect(current) {
        if (Toaster.text.isBlank()) return@LaunchedEffect
        delay(2600)
        if (Toaster.seq == current) Toaster.text = ""
    }
    if (Toaster.text.isBlank()) return
    Box(
        modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 96.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(MiuixTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(Toaster.text, style = MiuixTheme.textStyles.body2)
        }
    }
}

@Composable
fun iconOf(item: DriveItem): ImageVector = when {
    item.isFolder -> rememberMiuixIcon(MiuixIcons.Symbol.Folder)
    item.isImage -> rememberMiuixIcon(MiuixIcons.Symbol.Image)
    item.isVideo -> rememberMiuixIcon(MiuixIcons.Symbol.Play)
    item.mime.startsWith("audio/") -> rememberMiuixIcon(MiuixIcons.Symbol.Music)
    item.isText -> rememberMiuixIcon(MiuixIcons.Symbol.Notes)
    else -> rememberMiuixIcon(MiuixIcons.Symbol.File)
}

fun errorText(e: Throwable): String = when (e) {
    is ApiException -> e.userMessage
    else -> e.message ?: "出了点问题"
}

/** 分组小标题：照搬 stamp 课程表的 GroupTitle —— body2、onBackground 0.5、左边 16、上 16 下 8 */
@Composable
fun GroupTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MiuixTheme.textStyles.body2,
        color = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.5f),
        modifier = modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
    )
}

/** 小圆底图标按钮：30dp、12% 主色底（列表头右侧那种加号） */
@Composable
fun RoundMiniButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = MiuixTheme.colorScheme.primary,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(30.dp)
            .background(tint.copy(alpha = 0.12f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(17.dp))
    }
}

/** 一排胶囊小按钮（卡片右侧「停止」那种） */
@Composable
fun PillButton(text: String, tint: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .height(30.dp)
            .background(tint.copy(alpha = 0.14f), RoundedCornerShape(15.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = tint)
    }
}