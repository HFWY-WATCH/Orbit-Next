package com.qx.orbit.bili.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.ScreenRotationAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material.dialog.Dialog
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import com.qx.orbit.bili.R
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import androidx.wear.compose.material3.SurfaceTransformation
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import com.qx.orbit.bili.presentation.player.PLAYER_ACTION_DANMAKU
import com.qx.orbit.bili.presentation.player.PLAYER_ACTION_ROTATE
import com.qx.orbit.bili.presentation.player.PLAYER_ACTION_SCALE
import com.qx.orbit.bili.presentation.player.PLAYER_ACTION_SHORTS
import com.qx.orbit.bili.presentation.player.PLAYER_ACTION_SPEED
import com.qx.orbit.bili.presentation.player.PLAYER_ACTION_SUBTITLE
import com.qx.orbit.bili.presentation.player.PLAYER_ACTION_VOLUME
import com.qx.orbit.bili.presentation.player.PLAYER_SLOTS_PER_SIDE
import com.qx.orbit.bili.presentation.player.loadPlayerControlLayout
import com.qx.orbit.bili.presentation.player.playerSlotLabel
import com.qx.orbit.bili.presentation.player.savePlayerControlAction
import com.qx.orbit.bili.util.AppConfig

/**
 * 播放器按键自定义。
 *
 * 现在是 3×2 映射：左右各竖排 3 个，共 6 个槽位。点任意位置弹出动作列表，
 * 同一个动作只能占用一个槽位（已被别处占用时置灰）。
 */
@Composable
fun PlayerCustomizationScreen(
    onBack: () -> Unit
) {
    val initialLayout = remember { loadPlayerControlLayout() }
    // 6 个槽位的当前动作，索引与 PlayerControlLayout 一致
    var actions by remember { mutableStateOf(initialLayout.toList()) }
    var showActionDialog by remember { mutableStateOf(false) }
    var configuringSlot by remember { mutableIntStateOf(0) }
    // 按键组：4 = 经典四键，6 = 全能六键。改这里只是切换显示，槽位映射不丢
    var keyCount by remember { mutableIntStateOf(AppConfig.playerKeyCount) }
    var showKeyCountDialog by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current

    val actionNames = buildList {
        add("留白")
        add("弹幕开关")
        add("播放倍速")
        add("音量调节")
        add("字幕设置")
        add("画面转向")
        add("三段缩放")
        // 实验性功能：实验室里打开后才出现在可选项里
        if (AppConfig.experimentalShortsEnabled) add("竖屏刷视频")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 顶部：一行返回提示 + 按键组切换入口（点一下弹窗选 4 键 / 6 键）
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "自定义按键预览",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .clickable { onBack() }
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.12f))
                        .clickable { showKeyCountDialog = true }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = keyCountLabel(keyCount),
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = "切换按键组",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 左列：四键时只显示上/下，六键时上/中/下
                SlotColumn(
                    slots = leftSlotsFor(keyCount),
                    actions = actions,
                    modifier = Modifier.offset(x = (-20).dp),
                    spread = keyCount == AppConfig.PLAYER_KEY_COUNT_CLASSIC,
                    onClick = { configuringSlot = it; showActionDialog = true }
                )

                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play",
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(42.dp)
                )

                // 右列：3 上 / 4 中 / 5 下
                SlotColumn(
                    slots = rightSlotsFor(keyCount),
                    actions = actions,
                    modifier = Modifier.offset(x = 20.dp),
                    spread = keyCount == AppConfig.PLAYER_KEY_COUNT_CLASSIC,
                    onClick = { configuringSlot = it; showActionDialog = true }
                )
            }

            // 进度条
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.White.copy(alpha = 0.3f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.5f)
                            .fillMaxHeight()
                            .background(Color.White)
                    )
                }
                Text(
                    text = "点击两侧按钮配置",
                    color = Color.White,
                    fontSize = 12.sp
                )
            }
        }

        // 动作选择弹窗
        Dialog(
            showDialog = showActionDialog,
            onDismissRequest = { showActionDialog = false }
        ) {
            val listState = rememberTransformingLazyColumnState()
            val transformationSpec = rememberTransformationSpec()
            val isRound = LocalScreenRound.current

            TransformingLazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState),
                horizontalAlignment = Alignment.CenterHorizontally,
                overscrollEffect = null,
            ) {
                item { Spacer(modifier = Modifier.height(16.dp)) }
                item {
                    ListHeader(
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .adaptiveTransformedHeight(this, transformationSpec)
                    ) {
                        Text(
                            text = "设置${playerSlotLabel(configuringSlot)}按钮",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                itemsIndexed(actionNames) { index, name ->
                    val isSelected = index == actions.getOrNull(configuringSlot)
                    // 同一动作不允许出现在两个槽位；「无操作」可以随便设
                    val occupiedElsewhere = index != 0 &&
                        actions.withIndex().any { (slot, act) -> slot != configuringSlot && act == index }
                    val isDisabled = !isSelected && occupiedElsewhere

                    Button(
                        onClick = {
                            if (!isDisabled) {
                                actions = actions.toMutableList().also { it[configuringSlot] = index }
                                savePlayerControlAction(configuringSlot, index)
                                showActionDialog = false
                            }
                        },
                        colors = if (isSelected) ButtonDefaults.buttonColors()
                        else ButtonDefaults.filledTonalButtonColors(),
                        icon = {
                            if (isSelected) {
                                Icon(Icons.Default.Check, contentDescription = null)
                            } else if (isDisabled) {
                                Icon(Icons.Default.Close, contentDescription = null)
                            }
                        },
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec),
                        enabled = !isDisabled
                    ) {
                        Text(text = name)
                    }
                }
                item { Spacer(modifier = Modifier.height(32.dp)) }
            }
        }

        // 按键组弹窗：只在「经典四键 / 全能六键」之间二选一
        Dialog(
            showDialog = showKeyCountDialog,
            onDismissRequest = { showKeyCountDialog = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "按键组",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "四键画面干净，六键抬手就到",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                keyCountOptions.forEach { option ->
                    val selected = option.count == keyCount
                    Button(
                        onClick = {
                            keyCount = option.count
                            AppConfig.savePlayerKeyCount(context, option.count)
                            showKeyCountDialog = false
                        },
                        colors = if (selected) ButtonDefaults.buttonColors()
                        else ButtonDefaults.filledTonalButtonColors(),
                        icon = {
                            if (selected) {
                                Icon(Icons.Default.Check, contentDescription = null)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "${option.name} · ${option.hint}", maxLines = 1)
                    }
                }
            }
        }
    }
}

/** 按键组选项。四键保留老版本的四角手感，六键把左右中排也放出来。 */
private data class KeyCountOption(val count: Int, val name: String, val hint: String)

private val keyCountOptions = listOf(
    KeyCountOption(AppConfig.PLAYER_KEY_COUNT_CLASSIC, "经典四键", "上下两排"),
    KeyCountOption(AppConfig.PLAYER_KEY_COUNT_FULL, "全能六键", "左右各三颗")
)

private fun keyCountLabel(count: Int): String =
    "按键组 · " + (keyCountOptions.firstOrNull { it.count == count }?.name ?: "全能六键")

private fun leftSlotsFor(count: Int): List<Int> =
    if (count == AppConfig.PLAYER_KEY_COUNT_CLASSIC) listOf(0, 2)
    else (0 until PLAYER_SLOTS_PER_SIDE).toList()

private fun rightSlotsFor(count: Int): List<Int> =
    if (count == AppConfig.PLAYER_KEY_COUNT_CLASSIC) listOf(3, 5)
    else (PLAYER_SLOTS_PER_SIDE until PLAYER_SLOTS_PER_SIDE * 2).toList()

/** 一列 3 个槽位按钮，空槽位显示位置文字。 */
@Composable
private fun SlotColumn(
    slots: List<Int>,
    actions: List<Int>,
    modifier: Modifier = Modifier,
    spread: Boolean = false,
    onClick: (Int) -> Unit
) {
    Column(
        modifier = modifier.then(if (spread) Modifier.height(100.dp) else Modifier),
        verticalArrangement = if (spread) Arrangement.SpaceBetween else Arrangement.spacedBy(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        slots.forEach { slot ->
            val action = actions.getOrNull(slot) ?: 0
            IconButton(
                onClick = { onClick(slot) },
                modifier = Modifier.size(32.dp)
            ) {
                PlayerActionIcon(action = action)
                if (action == 0) {
                    Text(
                        text = playerSlotLabel(slot),
                        color = MaterialTheme.colorScheme.onBackground,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

@Composable
fun PlayerActionIcon(action: Int) {
    when (action) {
        PLAYER_ACTION_DANMAKU -> {
            Icon(
                painter = painterResource(R.drawable.ic_danmaku_inline_switch_v2_on),
                contentDescription = "Danmaku",
                tint = Color.Unspecified,
                modifier = Modifier.size(36.dp)
            )
        }
        PLAYER_ACTION_SPEED -> {
            Icon(
                painter = painterResource(R.drawable.speed_1x),
                contentDescription = "Playback Speed",
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(28.dp)
            )
        }
        PLAYER_ACTION_VOLUME -> {
            Icon(
                imageVector = Icons.AutoMirrored.Default.VolumeUp,
                contentDescription = "Volume",
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(24.dp)
            )
        }
        PLAYER_ACTION_SUBTITLE -> {
            Icon(
                painter = painterResource(R.drawable.ic_subtitle_setting),
                contentDescription = "Subtitle",
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(24.dp)
            )
        }
        PLAYER_ACTION_ROTATE -> {
            Icon(
                imageVector = Icons.Filled.ScreenRotation,
                contentDescription = "Rotate Screen",
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(20.dp)
            )
        }
        PLAYER_ACTION_SCALE -> {
            Icon(
                imageVector = Icons.Filled.Fullscreen,
                contentDescription = "Three-stage Scale",
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(22.dp)
            )
        }
        PLAYER_ACTION_SHORTS -> {
            Icon(
                imageVector = Icons.Filled.SmartDisplay,
                contentDescription = "竖屏刷视频",
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(22.dp)
            )
        }
        else -> {
            // Nothing for 0
        }
    }
}
