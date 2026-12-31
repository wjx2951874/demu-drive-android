package com.handemu.drive.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.handemu.drive.core.ApiException
import com.handemu.drive.core.DriveItem
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.icon.extended.File
import top.yukonga.miuix.kmp.icon.extended.Folder
import top.yukonga.miuix.kmp.icon.extended.Image
import top.yukonga.miuix.kmp.icon.extended.Music
import top.yukonga.miuix.kmp.icon.extended.Notes
import top.yukonga.miuix.kmp.icon.extended.Play
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun MiuixBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(imageVector = MiuixIcons.Back, contentDescription = "返回")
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

fun iconOf(item: DriveItem): ImageVector = when {
    item.isFolder -> MiuixIcons.Folder
    item.isImage -> MiuixIcons.Image
    item.isVideo -> MiuixIcons.Play
    item.mime.startsWith("audio/") -> MiuixIcons.Music
    item.isText -> MiuixIcons.Notes
    else -> MiuixIcons.File
}

fun errorText(e: Throwable): String = when (e) {
    is ApiException -> e.userMessage
    else -> e.message ?: "出了点问题"
}
