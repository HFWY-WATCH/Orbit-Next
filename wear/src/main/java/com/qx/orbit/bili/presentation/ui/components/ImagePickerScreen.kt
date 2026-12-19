package com.qx.orbit.bili.presentation.ui.components

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import com.qx.orbit.bili.presentation.miuix.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.compose.animation.core.spring
import androidx.compose.material.icons.rounded.Check
import com.qx.orbit.bili.presentation.miuix.EdgeButton
import com.qx.orbit.bili.presentation.miuix.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.MaterialTheme
import com.qx.orbit.bili.presentation.miuix.MiuixScaffold
import androidx.wear.compose.material3.Text
import com.qx.orbit.bili.presentation.miuix.ListHeader
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import androidx.wear.compose.material3.SurfaceTransformation
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Ok

data class MediaItem(
    val uri: Uri,
    val path: String
)

@Composable
fun ImagePickerScreen(
    onImagesSelected: (List<File>) -> Unit,
    onBack: () -> Unit,
    /** 标题，默认「选取图片」 */
    title: String = "选取图片",
    /** 确认按钮文案，默认「发送」 */
    confirmLabel: String = "发送",
    /** 最多可选数量，默认不限 */
    maxSelection: Int = Int.MAX_VALUE
) {
    val context = LocalContext.current
    var mediaItems by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var selectedUris by remember { mutableStateOf<Set<Uri>>(emptySet()) }
    var resolving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val items = mutableListOf<MediaItem>()

            // Images。DATA 列在 Android 10+ 已经废弃，个别 ROM 上干脆不返回这一列，
            // 用 getColumnIndexOrThrow 会直接抛 IllegalArgumentException 把整个私信页带崩。
            // 改成可选列，拿不到就留空，URI 本身照样能预览。
            runCatching {
                val imageProjection = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DATA)
                context.contentResolver.query(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    imageProjection,
                    null,
                    null,
                    "${MediaStore.Images.Media.DATE_ADDED} DESC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndex(MediaStore.Images.Media._ID)
                    val dataCol = cursor.getColumnIndex(MediaStore.Images.Media.DATA)
                    if (idCol >= 0) {
                        while (cursor.moveToNext()) {
                            val id = cursor.getLong(idCol)
                            val path = if (dataCol >= 0) cursor.getString(dataCol).orEmpty() else ""
                            items.add(
                                MediaItem(
                                    ContentUris.withAppendedId(
                                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                                        id
                                    ),
                                    path
                                )
                            )
                        }
                    }
                }
            }

            withContext(Dispatchers.Main) {
                mediaItems = items
            }
        }
    }

    MiuixScaffold(
        scrollState = listState,
    ) { contentPadding ->
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            TransformingLazyColumn(
                state = listState,
                contentPadding = contentPadding,
                rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState),
                modifier = Modifier.fillMaxSize(),
                overscrollEffect = null,
            ) {
                item {
                    ListHeader(
                        modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec),
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                    ) {
                        Text(title, color = Color.White)
                    }
                }
                
                if (mediaItems.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(110.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "相册中没有可用图片，或尚未授予相册权限",
                                color = Color.White.copy(alpha = 0.6f),
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }

                // Group into 3 columns
                val rows = mediaItems.chunked(3)
                items(rows.size) { rowIndex ->
                    val row = rows[rowIndex]
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        row.forEach { item ->
                            MediaTile(
                                item = item,
                                isSelected = selectedUris.contains(item.uri),
                                onToggle = {
                                    // maxSelection 为 1 时点新图直接替换，再点一次取消
                                    selectedUris = when {
                                        selectedUris.contains(item.uri) -> selectedUris - item.uri
                                        maxSelection == 1 -> setOf(item.uri)
                                        selectedUris.size >= maxSelection -> selectedUris
                                        else -> selectedUris + item.uri
                                    }
                                },
                                modifier = Modifier.weight(1f).aspectRatio(1f)
                            )
                        }
                        // Fill remaining space
                        repeat(3 - row.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            // Bouncy send button (appears at count > 0, pops only on 0->1 transition)
            AnimatedVisibility(
                visible = selectedUris.isNotEmpty(),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = spring(
                        dampingRatio = 0.6f,
                        stiffness = 400f
                    )
                ) + fadeIn(),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = spring(
                        dampingRatio = 1.0f,
                        stiffness = 300f
                    )
                ) + fadeOut()
            ) {
                val count = selectedUris.size
                FilledIconButton(
                    onClick = {
                        if (resolving) return@FilledIconButton
                        val uris = mediaItems
                            .filter { selectedUris.contains(it.uri) }
                            .map { it.uri }
                        if (uris.isEmpty()) return@FilledIconButton
                        resolving = true
                        scope.launch {
                            val files = withContext(Dispatchers.IO) {
                                uris.mapNotNull { copyUriToCache(context, it) }
                            }
                            resolving = false
                            if (files.isNotEmpty()) onImagesSelected(files)
                        }
                    },
                    shapes = IconButtonDefaults.animatedShapes(),
                    modifier = Modifier.height(48.dp).fillMaxWidth(if (count > 1) 0.6f else 0.5f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Regular.Ok,
                            contentDescription = confirmLabel,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            when {
                                resolving -> "处理中"
                                count > 1 -> "$confirmLabel($count)"
                                else -> confirmLabel
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaTile(
    item: MediaItem,
    isSelected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF222222))
            .border(
                width = 1.dp,
                color = if (isSelected) Color.Transparent else Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(8.dp)
            )
            .clickable { onToggle() }
            .then(
                if (isSelected) Modifier.border(2.dp, Color(0xFF277AF7), RoundedCornerShape(8.dp))
                else Modifier
            )
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(item.uri)
                .size(120)
                .crossfade(true)
                .build(),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        // Selection overlay
        if (isSelected) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.TopEnd
            ) {
                Icon(
                    imageVector = MiuixIcons.Regular.Ok,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.padding(2.dp).size(16.dp)
                )
            }
        }
    }
}

/**
 * 把相册 Uri 复制成缓存目录里的 File。
 *
 * MediaStore 的 DATA 列（真实文件路径）在 Android 10 之后经常返回 null，
 * 之前直接按 path 构造 File 会得到空列表，表现为「选完图什么也没有发生」。
 * 统一走 ContentResolver 流式复制，任何系统版本都能拿到文件。
 */
private fun copyUriToCache(context: Context, uri: Uri): File? = runCatching {
    val dir = File(context.cacheDir, "picked_images").apply { mkdirs() }
    val target = File(dir, "pick_${System.currentTimeMillis()}_${uri.hashCode()}.jpg")
    val input = context.contentResolver.openInputStream(uri) ?: return@runCatching null
    input.use { source ->
        target.outputStream().use { sink -> source.copyTo(sink) }
    }
    target.takeIf { it.length() > 0L }
}.getOrNull()
