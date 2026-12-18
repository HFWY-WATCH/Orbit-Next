package com.qx.orbit.bili.presentation.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import com.qx.orbit.bili.presentation.miuix.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Dialog
import com.qx.orbit.bili.presentation.miuix.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import com.qx.orbit.bili.data.api.BangumiApi
import com.qx.orbit.bili.data.model.Bangumi
import com.qx.orbit.bili.data.model.PlayerData
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.ui.components.WearLoadingIndicator
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import kotlinx.coroutines.delay

/**
 * 「同系列切季」弹窗。
 *
 * 逻辑分两步：这里只负责列出同系列的其它季并让用户选一季，
 * 选中后回调 [onPickSeason]，由播放页去拉那一季的分集首集再跳过去。
 */
@Composable
internal fun SeasonSwitchDialog(
    visible: Boolean,
    seasons: List<Bangumi.Season>,
    currentMediaId: Long,
    onPickSeason: (Bangumi.Season) -> Unit,
    onClose: () -> Unit
) {
    if (!visible) return

    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current

    Dialog(visible = visible, onDismissRequest = onClose) {
        TransformingLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState),
            overscrollEffect = null,
        ) {
            item {
                ListHeader {
                    Text(
                        text = "切换季度",
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            items(seasons) { season ->
                val isCurrent = season.media_id == currentMediaId
                Button(
                    onClick = { if (!isCurrent) onPickSeason(season) },
                    colors = if (isCurrent) {
                        ButtonDefaults.buttonColors()
                    } else {
                        ButtonDefaults.filledTonalButtonColors()
                    },
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    enabled = !isCurrent
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = season.season_title.ifBlank { "第 ${seasons.indexOf(season) + 1} 季" },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        // 徽章（「完结」「更新至第 12 话」）和类型名做副标题，信息密度刚好
                        val subtitle = listOfNotNull(
                            season.season_type_name.takeIf { it.isNotBlank() },
                            season.badge.takeIf { it.isNotBlank() }
                        ).joinToString(" · ")
                        if (isCurrent) {
                            Text("正在看", fontSize = 10.sp)
                        } else if (subtitle.isNotBlank()) {
                            Text(subtitle, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec)
                ) {
                    Text("取消")
                }
            }
        }
    }
}

/**
 * 「续看」弹窗：告诉用户上次看到第几集第几秒，一键跳过去。
 *
 * 只在番剧播放页、且接口确实返回了观看进度时才显示入口。
 */
@Composable
internal fun ResumeWatchDialog(
    visible: Boolean,
    resume: BangumiApi.ResumePoint?,
    episodeTitle: String,
    onResume: () -> Unit,
    onClose: () -> Unit
) {
    if (!visible) return

    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current

    Dialog(visible = visible, onDismissRequest = onClose) {
        TransformingLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState),
            overscrollEffect = null,
        ) {
            item {
                ListHeader {
                    Text(
                        text = "继续观看",
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = episodeTitle.ifBlank { "第 ${resume?.epIndex.orEmpty()} 集" },
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "看到 ${formatDanmakuTime(resume?.positionMs ?: 0L)}",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onResume,
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec)
                ) {
                    Text("从上次位置继续")
                }
            }

            item {
                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec)
                ) {
                    Text("从头开始")
                }
            }
        }
    }
}

/**
 * 把毫秒位置格式化成 mm:ss / hh:mm:ss。
 *
 * 续看弹窗要显示「上次看到 12:34」，播放页的「更多」按钮也要用同一套格式，
 * 所以放这里共用。
 */
internal fun formatDanmakuTime(positionMs: Long): String {
    val totalSeconds = (positionMs / 1000).coerceAtLeast(0)
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) {
        "%d:%02d:%02d".format(h, m, s)
    } else {
        "%02d:%02d".format(m, s)
    }
}

/**
 * 拉某一季的分集首集，拼成可以直接交给播放页的 [PlayerData]。
 *
 * 切季本质上就是「换一季 + 从第一集从头播」，所以这里把 progress 归零，
 * 调用方拿去替换当前播放数据即可。
 */
internal suspend fun buildSeasonPlayerData(
    season: Bangumi.Season,
    playQuality: Int,
    fallbackTitle: String
): PlayerData? {
    val info = BangumiApi.getInfo(season.media_id) ?: return null
    val sections = BangumiApi.getSections(info.season_id)
    val episodes = sections.flatMap { it.episodes }
    val firstEp = episodes.firstOrNull() ?: return null
    // 分集列表为空时退化成一集，至少能播
    val allEpisodes = episodes.ifEmpty { listOf(firstEp) }
    return PlayerData(
        title = firstEp.title_long.ifEmpty { firstEp.title },
        aid = firstEp.aid,
        cid = firstEp.cid,
        cids = allEpisodes.map { it.cid },
        epids = allEpisodes.map { it.id },
        aids = allEpisodes.map { it.aid },
        pagenames = allEpisodes.map { it.title_long.ifEmpty { it.title } },
        currentPageIndex = 0,
        type = PlayerData.TYPE_BANGUMI,
        epid = firstEp.id,
        sid = info.season_id,
        qn = playQuality,
        progress = 0,
        bvid = "",
        cover = firstEp.cover.ifEmpty { info.cover },
        seasonId = info.media_id,
        seriesId = info.series?.series_id ?: 0
    )
}

/**
 * 按 epId 拼一个「续看」用的 PlayerData：直接定位到上次看到的那一集。
 *
 * 注意 progress 传的是秒，接口给的是毫秒，这里顺手换算。
 */
internal suspend fun buildResumePlayerData(
    seasonMediaId: Long,
    resume: BangumiApi.ResumePoint,
    playQuality: Int
): PlayerData? {
    val info = BangumiApi.getInfo(seasonMediaId) ?: return null
    val sections = BangumiApi.getSections(info.season_id)
    val allEpisodes = sections.flatMap { it.episodes }
    val targetIndex = allEpisodes.indexOfFirst { it.id == resume.epId }
    val ep = allEpisodes.getOrNull(targetIndex) ?: return null
    return PlayerData(
        title = ep.title_long.ifEmpty { ep.title },
        aid = ep.aid,
        cid = ep.cid,
        cids = allEpisodes.map { it.cid },
        epids = allEpisodes.map { it.id },
        aids = allEpisodes.map { it.aid },
        pagenames = allEpisodes.map { it.title_long.ifEmpty { it.title } },
        currentPageIndex = targetIndex.coerceAtLeast(0),
        type = PlayerData.TYPE_BANGUMI,
        epid = ep.id,
        sid = info.season_id,
        qn = playQuality,
        progress = (resume.positionMs / 1000L).toInt(),
        bvid = "",
        cover = ep.cover.ifEmpty { info.cover },
        seasonId = info.media_id,
        seriesId = info.series?.series_id ?: 0
    )
}
