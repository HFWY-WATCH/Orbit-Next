package com.qx.orbit.bili.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.ui.components.RoundToast
import com.qx.orbit.bili.presentation.ui.components.WearLoadingIndicator
import com.qx.orbit.bili.presentation.ui.components.WysAlertDialog
import com.qx.orbit.bili.presentation.ui.components.WysTimeText
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import com.qx.orbit.bili.util.AppConfig
import com.qx.orbit.bili.util.StorageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ------------------------------------------------------------------ 纯逻辑

/** 应用占用的三段构成：本体 + 用户数据 + 可清理缓存。 */
internal data class StorageBreakdown(
    val app: Long,
    val data: Long,
    val cache: Long
) {
    val total: Long get() = app + data + cache

    /** 某一段占应用总占用的比例，用来画构成条。 */
    fun share(value: Long): Float =
        if (total <= 0L) 0f else (value.toFloat() / total).coerceIn(0f, 1f)
}

internal fun storageBreakdown(snapshot: StorageManager.Snapshot): StorageBreakdown =
    StorageBreakdown(snapshot.appSize, snapshot.dataSize, snapshot.totalCache)

/** 把桶分成「可清理缓存」和「用户文件」两类；已下载视频单独放，避免和缓存混在一起。 */
internal fun splitStorageBuckets(
    buckets: List<StorageManager.Bucket>
): Pair<List<StorageManager.Bucket>, List<StorageManager.Bucket>> {
    val cache = buckets.filter { it.key != StorageManager.KEY_VIDEO }
    val userFiles = buckets.filter { it.key == StorageManager.KEY_VIDEO }
    return cache to userFiles
}

/**
 * 存储空间：看应用吃了多少地方，顺手清缓存。
 *
 * 版式对齐设置首页和创作中心：
 *  - 顶部主色 hero 卡：应用总占用大数字 + 可清理空间 + 本体 / 数据 / 缓存构成条；
 *  - 一键清理只清缓存，已下载视频单独归到「用户文件」分组，不会被误删；
 *  - 清理中在 hero 卡里显示加载条并锁住重复点击。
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

    ScreenScaffold(
        scrollState = listState,
        timeText = { WysTimeText() }
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            horizontalAlignment = Alignment.CenterHorizontally,
            // fillMaxSize 让圆屏上下边缘的条目能正常压缩，和设置首页保持一致
            modifier = Modifier.fillMaxSize(),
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
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (current == null) {
                item {
                    SettingsLoadingBlock(
                        text = "正在统计…",
                        modifier = Modifier
                            .fillMaxWidth()
                            .adaptiveTransformedHeight(this, transformationSpec)
                    )
                }
            } else {
                val breakdown = storageBreakdown(current)
                val (cacheBuckets, userBuckets) = splitStorageBuckets(current.buckets)

                // 总览：应用总占用（本体 + 数据 + 缓存）
                item {
                    Card(
                        onClick = { if (!busy) reloadKey++ },
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .adaptiveTransformedHeight(this, transformationSpec)
                    ) {
                        val content = MaterialTheme.colorScheme.onPrimaryContainer
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "应用占用",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = content.copy(alpha = 0.78f),
                                    maxLines = 1
                                )
                                Spacer(Modifier.weight(1f))
                                if (busy) {
                                    WearLoadingIndicator(size = 14.dp, color = content)
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "重新统计",
                                        modifier = Modifier.size(14.dp),
                                        tint = content.copy(alpha = 0.8f)
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = StorageManager.formatSize(breakdown.total),
                                style = MaterialTheme.typography.numeralSmall,
                                color = content,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (busy) {
                                    "正在清理…"
                                } else {
                                    "可清理 ${StorageManager.formatSize(current.totalCache)}"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Medium
                                ),
                                color = content,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(8.dp))
                            StorageUsageBar(breakdown = breakdown, contentColor = content)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "本体 ${StorageManager.formatSize(breakdown.app)} · " +
                                    "数据 ${StorageManager.formatSize(breakdown.data)} · " +
                                    "缓存 ${StorageManager.formatSize(breakdown.cache)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = content.copy(alpha = 0.78f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 一键清理：只清缓存，下载的视频不受影响
                item {
                    Button(
                        onClick = { confirmClearAll = true },
                        enabled = !busy && current.totalCache > 0L,
                        label = { Text("清理缓存") },
                        secondaryLabel = {
                            Text(
                                text = if (current.totalCache > 0L) {
                                    "释放 ${StorageManager.formatSize(current.totalCache)}"
                                } else {
                                    "暂无可清理缓存"
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            secondaryContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f)
                        ),
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .adaptiveTransformedHeight(this, transformationSpec)
                    )
                }

                // 可清理缓存
                item {
                    SettingsSectionHeader(
                        title = "可清理缓存",
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .adaptiveTransformedHeight(this, transformationSpec)
                    )
                }

                cacheBuckets.forEach { bucket ->
                    item(key = bucket.key) {
                        StorageBucketRow(
                            bucket = bucket,
                            busy = busy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                            onClick = {
                                if (!busy) {
                                    if (bucket.size <= 0L) {
                                        RoundToast.show(context, "已经是空的了")
                                    } else {
                                        pendingClear = bucket
                                    }
                                }
                            }
                        )
                    }
                }

                // 用户文件：已下载视频，一键清理不会动它
                if (userBuckets.isNotEmpty()) {
                    item {
                        SettingsSectionHeader(
                            title = "用户文件 · 手动清理",
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .adaptiveTransformedHeight(this, transformationSpec)
                        )
                    }
                    userBuckets.forEach { bucket ->
                        item(key = bucket.key) {
                            StorageBucketRow(
                                bucket = bucket,
                                busy = busy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .adaptiveTransformedHeight(this, transformationSpec),
                                transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                                onClick = {
                                    if (!busy) {
                                        if (bucket.size <= 0L) {
                                            RoundToast.show(context, "已经是空的了")
                                        } else {
                                            pendingClear = bucket
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = "剩余可用 ${StorageManager.formatSize(current.freeSpace)}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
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

/** 应用占用构成条：本体 / 数据 / 缓存按比例分段，颜色深浅区分，读屏给出完整数字。 */
@Composable
private fun StorageUsageBar(
    breakdown: StorageBreakdown,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    val appShare = breakdown.share(breakdown.app)
    val dataShare = breakdown.share(breakdown.data)
    val cacheShare = breakdown.share(breakdown.cache)
    val description = "占用构成：本体 ${StorageManager.formatSize(breakdown.app)}，" +
        "数据 ${StorageManager.formatSize(breakdown.data)}，" +
        "缓存 ${StorageManager.formatSize(breakdown.cache)}"
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape)
            .background(contentColor.copy(alpha = 0.14f))
            .clearAndSetSemantics { contentDescription = description }
    ) {
        if (appShare > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(appShare)
                    .background(contentColor)
            )
        }
        if (dataShare > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(dataShare)
                    .background(contentColor.copy(alpha = 0.55f))
            )
        }
        if (cacheShare > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .weight(cacheShare)
                    .background(contentColor.copy(alpha = 0.3f))
            )
        }
    }
}

/** 一条存储明细：图标 + 标题 / 说明 + 右侧大小和可执行动作。 */
@Composable
private fun StorageBucketRow(
    bucket: StorageManager.Bucket,
    busy: Boolean,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        transformation = transformation,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        modifier = modifier,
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
                    style = MaterialTheme.typography.labelMedium,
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
            Spacer(Modifier.width(4.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = StorageManager.formatSize(bucket.size),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = if (bucket.size > 0L) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1
                )
                Text(
                    text = when {
                        busy -> "处理中…"
                        bucket.size <= 0L -> "已清空"
                        bucket.key == StorageManager.KEY_VIDEO -> "点按删除"
                        else -> "点按清理"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}
