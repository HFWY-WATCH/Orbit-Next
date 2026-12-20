package com.qx.orbit.bili.presentation.settings

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import com.qx.orbit.bili.presentation.miuix.Button
import androidx.wear.compose.material3.ButtonDefaults
import com.qx.orbit.bili.presentation.miuix.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import com.qx.orbit.bili.presentation.miuix.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import com.qx.orbit.bili.presentation.miuix.MiuixScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.ui.components.RoundToast
import com.qx.orbit.bili.presentation.ui.components.WysAlertDialog
import com.qx.orbit.bili.presentation.ui.components.WearLoadingIndicator
import com.qx.orbit.bili.presentation.ui.components.WysTimeText
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import com.qx.orbit.bili.util.AppConfig
import com.qx.orbit.bili.util.StorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Delete

/**
 * 存储空间：看应用吃了多少地方，顺手清缓存。
 *
 * 分两类展示：
 *   - 上面一张总览卡：应用本体 + 用户数据
 *   - 下面逐条缓存：图片 / 临时 / 安装包残留 / 已下载视频
 *
 * 「已下载视频」单独标出来是因为它不属于缓存 —— 用户主动下的东西，
 * 一键清理时不能连它一起删掉，否则就成了删用户文件。
 *
 * 统计要遍历目录，首次进页面会慢一点，所以放 IO 线程 + 一个「计算中」占位。
 */
@Composable
fun SettingStorageScreen() {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var snapshot by remember { mutableStateOf<StorageManager.Snapshot?>(null) }
    var busy by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }
    // 二次确认：待清理的 bucket（null 表示清全部）
    var pendingClear by remember { mutableStateOf<StorageManager.Bucket?>(null) }
    var confirmClearAll by remember { mutableStateOf(false) }

    LaunchedEffect(reloadKey) {
        busy = true
        snapshot = withContext(Dispatchers.IO) { StorageManager.snapshot(context) }
        busy = false
    }

    val current = snapshot

    MiuixScaffold(
        scrollState = listState,
        timeText = { WysTimeText() }
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
            rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState),
            overscrollEffect = null,
        ) {
            item {
                ListHeader(
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec)
                ) {
                    Text(
                        text = "存储空间",
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (current == null) {
                // 统计要遍历目录，给个明确的「在干活」反馈：圆底加载条在上，文字在下
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .adaptiveTransformedHeight(this, transformationSpec),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        WearLoadingIndicator(
                            size = 48.dp,
                            color = MaterialTheme.colorScheme.onSurface,
                            contained = true
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "正在统计…",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
            } else {
                // 总览：应用本体 + 数据
                item {
                    Card(
                        onClick = { reloadKey++ },
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .adaptiveTransformedHeight(this, transformationSpec)
                    ) {
                        // 从原来的四行压到三行：表盘上四行文字的卡片能顶掉半屏
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = StorageManager.formatSize(current.appSize + current.dataSize),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            Text(
                                text = "应用占用 · 可清理 " +
                                    StorageManager.formatSize(current.totalCache),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "本体 ${StorageManager.formatSize(current.appSize)} · " +
                                    "数据 ${StorageManager.formatSize(current.dataSize)}",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 一键清理
                item {
                    Button(
                        onClick = { confirmClearAll = true },
                        label = { Text("清理缓存") },
                        secondaryLabel = {
                            Text(
                                text = "释放 ${StorageManager.formatSize(current.totalCache)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        icon = {
                            Icon(
                                imageVector = MiuixIcons.Regular.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .adaptiveTransformedHeight(this, transformationSpec)
                    )
                }

                // 逐项明细
                current.buckets.forEach { bucket ->
                    item(key = bucket.key) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            onClick = {
                                if (bucket.size <= 0L) {
                                    RoundToast.show(context, "已经是空的了")
                                } else {
                                    pendingClear = bucket
                                }
                            },
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .adaptiveTransformedHeight(this, transformationSpec),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(CardDefaults.Height),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // 图标改成真正的资源图，跟设置页那套底座一个画风；
                                // 「设置项图标」关掉时同样不显示
                                if (AppConfig.settingsIconsEnabled) {
                                    SettingIconBadge(bucket.iconRes)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bucket.title,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = bucket.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = StorageManager.formatSize(bucket.size),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "剩余可用 ${StorageManager.formatSize(current.freeSpace)}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .adaptiveTransformedHeight(this, transformationSpec)
                    )
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    // 单条清理确认
    val bucketToClear = pendingClear
    if (bucketToClear != null) {
        WysAlertDialog(
            show = true,
            title = "清理${bucketToClear.title}",
            content = {
                Text(
                    text = "将删除 ${StorageManager.formatSize(bucketToClear.size)} 的文件，此操作不可撤销。",
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            onDismissRequest = { pendingClear = null },
            onConfirm = {
                val target = bucketToClear
                pendingClear = null
                if (!busy) {
                    busy = true
                    scope.launch {
                        val freed = withContext(Dispatchers.IO) { StorageManager.clear(target) }
                        snapshot = withContext(Dispatchers.IO) { StorageManager.snapshot(context) }
                        busy = false
                        RoundToast.show(context, "已释放 ${StorageManager.formatSize(freed)}")
                    }
                }
            }
        )
    }

    if (confirmClearAll) {
        WysAlertDialog(
            show = true,
            title = "清理全部缓存",
            content = {
                Text(
                    text = "图片、临时文件、安装包残留会一并清除，已下载的视频不受影响。",
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            onDismissRequest = { confirmClearAll = false },
            onConfirm = {
                confirmClearAll = false
                val snap = snapshot
                if (!busy && snap != null) {
                    busy = true
                    scope.launch {
                        val freed = withContext(Dispatchers.IO) {
                            StorageManager.clearAllCache(context, snap)
                        }
                        snapshot = withContext(Dispatchers.IO) { StorageManager.snapshot(context) }
                        busy = false
                        RoundToast.show(context, "已释放 ${StorageManager.formatSize(freed)}")
                    }
                }
            }
        )
    }
}
