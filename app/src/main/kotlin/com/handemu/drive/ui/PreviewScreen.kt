package com.handemu.drive.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.handemu.drive.core.Api
import com.handemu.drive.core.DriveItem
import com.handemu.drive.core.Thumbs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun PreviewScreen(
    item: DriveItem,
    onBack: () -> Unit,
    onUnauthorized: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val color = MiuixTheme.colorScheme

    var bmp by remember { mutableStateOf<android.graphics.Bitmap?>(Thumbs.cached(item.id)) }
    var text by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var downloading by remember { mutableStateOf(false) }

    LaunchedEffect(item.id) {
        loading = true
        try {
            when {
                item.isImage -> if (bmp == null) bmp = Thumbs.loadPreview(item.id)
                item.isText -> text = readText(item.id)
                else -> Unit
            }
        } catch (e: com.handemu.drive.core.ApiException) {
            if (e.httpCode == 401) onUnauthorized()
        } catch (e: Exception) {
            Toaster.show(errorText(e))
        } finally {
            loading = false
        }
    }

    BackHandler(enabled = true) { onBack() }

    Box(Modifier.fillMaxSize().background(if (item.isImage) Color.Black else color.background)) {
        Column(Modifier.fillMaxSize()) {
            TopAppBar(
                title = item.name,
                color = if (item.isImage) Color.Black else color.surface,
                titleColor = if (item.isImage) Color.White else color.onSurface,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            rememberMiuixIcon(MiuixIcons.Symbol.Back),
                            contentDescription = "返回",
                            tint = if (item.isImage) Color.White else color.onSurface,
                        )
                    }
                },
            )

            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when {
                    loading -> Text(
                        "加载中…",
                        color = if (item.isImage) Color.White.copy(alpha = 0.7f) else color.onSurface.copy(alpha = 0.6f),
                    )

                    item.isImage && bmp != null -> Image(
                        bitmap = bmp!!.asImageBitmap(),
                        contentDescription = item.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )

                    item.isImage -> Text(
                        "图打不开，可能是二进制损坏了",
                        color = Color.White.copy(alpha = 0.7f),
                    )

                    item.isText -> Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)
                    ) {
                        Text(
                            text,
                            style = MiuixTheme.textStyles.body2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(40.dp))
                    }

                    else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "这种文件在这里看不了",
                            style = MiuixTheme.textStyles.body2,
                            color = color.onSurface.copy(alpha = 0.6f),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${item.mime.ifBlank { "未知类型" }} · ${com.handemu.drive.core.bytesText(item.size)}",
                            style = MiuixTheme.textStyles.footnote1,
                            color = color.onSurface.copy(alpha = 0.4f),
                        )
                    }
                }
            }

            if (!item.isImage) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(
                        onClick = {
                            if (downloading) return@Button
                            downloading = true
                            scope.launch {
                                try {
                                    val dir = java.io.File(
                                        android.os.Environment.getExternalStoragePublicDirectory(
                                            android.os.Environment.DIRECTORY_DOWNLOADS
                                        ),
                                        "Demu微盘"
                                    )
                                    val f = Thumbs.downloadOriginal(item.id, item.name, dir) { }
                                    Toaster.show("已保存到 ${f.parentFile?.name}/${f.name}")
                                } catch (e: Exception) {
                                    Toaster.show(errorText(e))
                                } finally {
                                    downloading = false
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColorsPrimary(),
                        modifier = Modifier.weight(1f).height(46.dp),
                    ) {
                        Icon(rememberMiuixIcon(MiuixIcons.Symbol.Download), contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text(if (downloading) "正在下载" else "下载到手机", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

private suspend fun readText(id: String): String = withContext(Dispatchers.IO) {
    val (stream, len) = Api.stream("/api/files/$id/download?preview=1")
    val limit = 512 * 1024
    stream.use { input ->
        val buf = ByteArray(minOf(if (len > 0) len else limit.toLong(), limit.toLong()).toInt())
        var off = 0
        while (off < buf.size) {
            val n = input.read(buf, off, buf.size - off)
            if (n <= 0) break
            off += n
        }
        String(buf, 0, off, Charsets.UTF_8)
    }
}
