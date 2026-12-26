package com.qx.orbit.bili.presentation.creator

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListSubHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import com.qx.orbit.bili.data.api.CreatorApi
import com.qx.orbit.bili.presentation.settings.SettingIconBadge
import com.qx.orbit.bili.presentation.ui.components.WearLoadingIndicator
import com.qx.orbit.bili.util.formatCountLong

// ------------------------------------------------------------------ 纯逻辑

/** 较昨日增量的方向。 */
internal enum class CreatorDeltaTrend { Up, Down, Flat, Unknown }

internal fun creatorDeltaTrend(delta: Long?): CreatorDeltaTrend = when {
    delta == null -> CreatorDeltaTrend.Unknown
    delta > 0L -> CreatorDeltaTrend.Up
    delta < 0L -> CreatorDeltaTrend.Down
    else -> CreatorDeltaTrend.Flat
}

/**
 * 增量文本：+120 / -2 / 持平 / —。
 * 正负号和箭头一起把方向说清楚，不靠颜色单独表达。
 */
internal fun formatCreatorDelta(delta: Long?): String = when (creatorDeltaTrend(delta)) {
    CreatorDeltaTrend.Up -> "+${formatCountLong(delta!!)}"
    CreatorDeltaTrend.Down -> "-${formatCountLong(-delta!!)}"
    CreatorDeltaTrend.Flat -> "持平"
    CreatorDeltaTrend.Unknown -> "—"
}

/** 给读屏用的完整描述：较昨日增加 120。 */
internal fun describeCreatorDelta(delta: Long?, label: String = "较昨日"): String =
    when (creatorDeltaTrend(delta)) {
        CreatorDeltaTrend.Up -> "${label}增加 ${formatCountLong(delta!!)}"
        CreatorDeltaTrend.Down -> "${label}减少 ${formatCountLong(-delta!!)}"
        CreatorDeltaTrend.Flat -> "${label}持平"
        CreatorDeltaTrend.Unknown -> "${label}暂无数据"
    }

/** 数据总览里的一组：组名 + 组内条目（保持接口给的顺序）。 */
internal data class CreatorStatGroup(
    val title: String,
    val items: List<Pair<String, CreatorApi.StatItem>>
)

/**
 * 八项数据分三组：粉丝单独一张大卡做主角，内容数据 2×2，互动数据 2+1。
 * 组的顺序和组内顺序都与 [CreatorApi.Stats.asList] 一致，只是重新分段。
 */
internal fun groupCreatorStats(stats: CreatorApi.Stats): List<CreatorStatGroup> = listOf(
    CreatorStatGroup("粉丝", listOf("粉丝" to stats.fans)),
    CreatorStatGroup(
        "内容数据",
        listOf(
            "播放" to stats.click,
            "点赞" to stats.like,
            "投币" to stats.coin,
            "收藏" to stats.fav
        )
    ),
    CreatorStatGroup(
        "互动数据",
        listOf(
            "分享" to stats.share,
            "评论" to stats.reply,
            "弹幕" to stats.dm
        )
    )
)

// ------------------------------------------------------------------ 组件

/**
 * 一行「较昨日」增量。
 *
 * 方向由箭头图标 + 正负号共同表达（读屏用 [describeCreatorDelta] 的完整句子），
 * 颜色只是辅助，不单独承载信息。
 */
@Composable
internal fun CreatorDelta(
    delta: Long?,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    label: String? = null,
    iconSize: Dp = 11.dp
) {
    val trend = creatorDeltaTrend(delta)
    Row(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = describeCreatorDelta(delta, label ?: "较昨日")
        },
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color.copy(alpha = 0.78f),
                maxLines = 1
            )
            Spacer(Modifier.width(3.dp))
        }
        when (trend) {
            CreatorDeltaTrend.Up -> {
                Icon(
                    imageVector = Icons.Default.ArrowUpward,
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                    tint = color
                )
                Spacer(Modifier.width(1.dp))
            }
            CreatorDeltaTrend.Down -> {
                Icon(
                    imageVector = Icons.Default.ArrowDownward,
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                    tint = color
                )
                Spacer(Modifier.width(1.dp))
            }
            else -> Unit
        }
        Text(
            text = formatCreatorDelta(delta),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1
        )
    }
}

/** 粉丝大数字：首页总览卡和「数据总览」页共用同一套层级。 */
@Composable
internal fun CreatorHeroValue(
    label: String,
    item: CreatorApi.StatItem,
    modifier: Modifier = Modifier,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    caption: String? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.78f),
                maxLines = 1
            )
            if (caption != null) {
                Spacer(Modifier.weight(1f))
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.7f),
                    maxLines = 1
                )
            }
        }
        Text(
            text = formatCountLong(item.total ?: -1L),
            style = MaterialTheme.typography.numeralSmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        CreatorDelta(delta = item.delta, color = contentColor, label = "较昨日")
    }
}

/**
 * 首页的「数据总览」卡。
 *
 * 主色容器卡片承担 hero 角色：粉丝大数字 + 较昨日，下面两格是播放 / 点赞。
 * 加载中、失败都在卡片内部就地切换，不额外插一条把入口顶下去。
 */
@Composable
internal fun CreatorOverviewCard(
    stats: CreatorApi.Stats?,
    creatorAge: String,
    loading: Boolean,
    error: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null
) {
    val scheme = MaterialTheme.colorScheme
    val content = scheme.onPrimaryContainer
    Card(
        onClick = onClick,
        modifier = modifier,
        transformation = transformation,
        colors = CardDefaults.cardColors(
            containerColor = scheme.primaryContainer,
            contentColor = content
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().animateContentSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "数据总览",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1
                )
                Spacer(Modifier.weight(1f))
                when {
                    loading -> WearLoadingIndicator(size = 16.dp, color = content)
                    error != null && stats == null -> Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = content
                    )
                    else -> Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = content.copy(alpha = 0.8f)
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            when {
                error != null && stats == null -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = content
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = error,
                                style = MaterialTheme.typography.labelSmall,
                                color = content,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "点击重试",
                                style = MaterialTheme.typography.labelSmall,
                                color = content.copy(alpha = 0.78f),
                                maxLines = 1
                            )
                        }
                    }
                }

                stats == null -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        WearLoadingIndicator(
                            size = 36.dp,
                            color = scheme.primary,
                            containerColor = scheme.surfaceContainerHigh,
                            contained = true
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "正在读取创作数据",
                            style = MaterialTheme.typography.labelSmall,
                            color = content.copy(alpha = 0.8f),
                            maxLines = 1
                        )
                    }
                }

                else -> {
                    CreatorHeroValue(
                        label = "粉丝",
                        item = stats.fans,
                        contentColor = content,
                        caption = if (creatorAge != "—") "创作第 $creatorAge 年" else null
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(content.copy(alpha = 0.16f))
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OverviewCell("播放", stats.click, Modifier.weight(1f), content)
                        OverviewCell("点赞", stats.like, Modifier.weight(1f), content)
                    }
                    if (error != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "刷新失败：$error",
                            style = MaterialTheme.typography.labelSmall,
                            color = content.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/** 总览卡里的一格：名称 + 总数 + 较昨日。 */
@Composable
private fun OverviewCell(
    label: String,
    item: CreatorApi.StatItem,
    modifier: Modifier = Modifier,
    content: Color
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = content.copy(alpha = 0.78f),
            maxLines = 1
        )
        Text(
            text = formatCountLong(item.total ?: -1L),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        CreatorDelta(delta = item.delta, color = content.copy(alpha = 0.92f), iconSize = 10.dp)
    }
}

/** 「数据总览」页顶部的粉丝大卡。 */
@Composable
internal fun CreatorStatHeroCard(
    label: String,
    item: CreatorApi.StatItem,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = modifier,
        transformation = transformation,
        colors = CardDefaults.cardColors(
            containerColor = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        CreatorHeroValue(label = label, item = item)
    }
}

/** 数据网格里的一格：名称 + 总数 + 较昨日，等宽两列排布。 */
@Composable
internal fun CreatorStatTile(
    label: String,
    item: CreatorApi.StatItem,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null
) {
    val scheme = MaterialTheme.colorScheme
    val deltaColor = if (creatorDeltaTrend(item.delta) == CreatorDeltaTrend.Up) {
        scheme.primary
    } else {
        scheme.onSurfaceVariant
    }
    Card(
        modifier = modifier,
        transformation = transformation,
        colors = CardDefaults.cardColors(
            containerColor = scheme.surfaceContainer,
            contentColor = scheme.onSurface
        ),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = formatCountLong(item.total ?: -1L),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            CreatorDelta(delta = item.delta, color = deltaColor, iconSize = 10.dp)
        }
    }
}

/** 分组小标题，用 Wear M3 官方的 ListSubHeader。 */
@Composable
internal fun CreatorSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null
) {
    ListSubHeader(
        modifier = modifier,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        transformation = transformation
    ) {
        Text(text = title, maxLines = 1)
    }
}

/** 读取中的整块等待态：圆底加载条 + 一句说明。 */
@Composable
internal fun CreatorLoadingBlock(
    text: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        WearLoadingIndicator(size = 40.dp, contained = true)
        Spacer(Modifier.height(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/** 统一的重试按钮。 */
@Composable
internal fun CreatorRetryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null,
    label: String = "重试"
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        transformation = transformation,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        icon = {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        }
    ) {
        Text(label)
    }
}

/**
 * 创作中心里的一条入口。
 *
 * 和设置页的 [com.qx.orbit.bili.presentation.settings.SettingEntry] 同一套骨架：
 * 标准 `Button` + 左侧圆形图标底座 + 中间两行文字 + 右侧箭头，
 * 这样从设置进创作中心不会有「换了一个 App」的感觉。
 */
@Composable
fun CreatorEntry(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        transformation = transformation,
        modifier = modifier
    ) {
        SettingIconBadge(imageVector = icon)
        Spacer(Modifier.width(8.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = description,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.size(12.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
