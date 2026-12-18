package com.qx.orbit.bili.presentation.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import com.qx.orbit.bili.presentation.miuix.Button
import androidx.wear.compose.material3.ButtonDefaults
import com.qx.orbit.bili.presentation.miuix.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import com.qx.orbit.bili.presentation.miuix.MiuixScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import com.qx.orbit.bili.presentation.player.PREF_SKIP_MODE
import com.qx.orbit.bili.presentation.player.SKIP_MODE_AUTO
import com.qx.orbit.bili.presentation.player.SKIP_MODE_MANUAL
import com.qx.orbit.bili.presentation.player.SKIP_MODE_OFF
import com.qx.orbit.bili.presentation.player.skipMode
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.ui.components.WysTimeText
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import com.qx.orbit.bili.util.SharedPreferencesUtil

/**
 * 番剧片头片尾的处理方式。
 *
 * 三档单选而不是两个开关：片头片尾本来就该同一套路处理，拆成「片头自动/片尾自动」
 * 两个独立开关反而要来回对，还不方便表达「手动跳过」这个中间态。
 */
@Composable
fun BangumiDanmakuSettingsScreen(navController: NavController) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current

    var mode by remember { mutableIntStateOf(skipMode()) }

    MiuixScaffold(
        timeText = { WysTimeText() },
        scrollState = listState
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                ) {
                    Text(
                        text = "番剧片头片尾",
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
            }

            val modes = listOf(
                Triple(SKIP_MODE_OFF, "关闭", "照常播放，不拦片头片尾"),
                Triple(SKIP_MODE_MANUAL, "手动跳过", "播到片头时右上角出现按钮，点一下才跳"),
                Triple(SKIP_MODE_AUTO, "自动跳过一次", "进片头直接跳；你拖回去再看不会被打断")
            )
            items(modes.size) { index ->
                val (value, title, desc) = modes[index]
                val selected = mode == value
                Button(
                    onClick = {
                        mode = value
                        SharedPreferencesUtil.putInt(PREF_SKIP_MODE, value)
                    },
                    colors = if (selected) {
                        ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    } else {
                        ButtonDefaults.filledTonalButtonColors()
                    },
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec)
                ) {
                    Text(
                        text = if (selected) "✓ $title" else title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            item {
                Text(
                    text = "只对番剧生效，普通投稿没有片头片尾数据",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec)
                )
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}
