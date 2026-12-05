package com.qx.orbit.bili.presentation.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.wear.compose.material3.Icon
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import com.qx.orbit.bili.R
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.ui.components.WysTimeText
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import com.qx.orbit.bili.presentation.ui.components.RoundToast
import com.qx.orbit.bili.util.SharedPreferencesUtil
import com.qx.orbit.bili.presentation.KEY_ONBOARDING_DONE
import com.qx.orbit.bili.util.AppConfig
import kotlin.math.roundToInt
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.qx.orbit.bili.presentation.ui.components.ImagePickerScreen

/**
 * 实验室：还没想好放哪儿的调节项都塞这里。
 *
 * 目前有四项：设置项图标、菜单排序、Toast 显示时长、清除引导。
 * 都是稳定功能，不再是「不保证能用」的试验田。
 *
 * 滑块用 **androidx.compose.material3.Slider**，跟「自定义取色」里那三条是同一个组件 ——
 * Wear 自带的那个是分段条，只能点格子拖不动，手感完全不是一回事。
 */
@Composable
fun SettingLabScreen(navController: androidx.navigation.NavHostController) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current
    val context = LocalContext.current

    var value by remember { mutableFloatStateOf(AppConfig.toastDurationMs) }

    ScreenScaffold(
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
                    Text(text = "实验室", color = MaterialTheme.colorScheme.primary)
                }
            }

            // 设置项图标：打开后设置页的入口变成「图标 + 标题 + 一句简介」
            item {
                SwitchButton(
                    checked = AppConfig.settingsIconsEnabled,
                    onCheckedChange = { AppConfig.saveSettingsIcons(context, it) },
                    label = { Text("设置项图标", maxLines = 1) },
                    secondaryLabel = {
                        Text(
                            text = if (AppConfig.settingsIconsEnabled) {
                                "已开启 · 入口显示图标和一行说明"
                            } else {
                                "给每个入口加上图标和一行说明"
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec)
                )
            }

            // 菜单排序：点进去长按拖动，「菜单」页那一长串入口就按新顺序排
            item {
                Card(
                    onClick = { navController.navigate("settings_menu_order") },
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(CardDefaults.Height),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 图标只在「设置项图标」开着时出现，关掉就一点图形都不留
                        if (AppConfig.settingsIconsEnabled) {
                            SettingIconBadge(R.drawable.ic_setting_menu)
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("菜单排序", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            Text(
                                text = "长按拖动，调整菜单顺序",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // 一张卡片装完：标题 + 数值 + 滑块 + 说明。
            // 之前拆成四个 item，每条各自占一屏高，圆表盘上又宽又长。
            item {
                Card(
                    onClick = { },
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Toast 显示时长",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                        Text(
                            text = "${value.roundToInt()} ms · 默认 ${AppConfig.DEFAULT_TOAST_DURATION_MS}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                        Slider(
                            value = value,
                            onValueChange = {
                                value = it
                                AppConfig.previewToastDuration(it.roundToInt())
                            },
                            onValueChangeFinished = {
                                AppConfig.saveToastDuration(context, value.roundToInt())
                            },
                            valueRange = AppConfig.MIN_TOAST_DURATION_MS.toFloat()..
                                AppConfig.MAX_TOAST_DURATION_MS.toFloat(),
                            steps = 21,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                                activeTickColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f),
                                inactiveTickColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp)
                        )
                        Text(
                            text = "所有轻提示的停留时长，改完立即生效",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            // 自定义背景：选一张图，只作用在「背景本来就是纯黑」的页面。
            // 选图复用私信那套 ImagePickerScreen，交互完全一致。
            item {
                var showPicker by remember { mutableStateOf(false) }
                val hasCustom = AppConfig.customBackgroundPath.isNotBlank()
                Button(
                    onClick = { showPicker = true },
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    icon = {
                        if (AppConfig.settingsIconsEnabled) {
                            SettingIconBadge(imageVector = Icons.Default.Wallpaper)
                        }
                    },
                    label = { Text("自定义背景") },
                    secondaryLabel = {
                        Text(
                            text = if (hasCustom) "已设置 · 点击更换" else "只应用于纯黑背景的页面",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )

                if (showPicker) {
                    Dialog(
                        onDismissRequest = { showPicker = false },
                        properties = DialogProperties(usePlatformDefaultWidth = false)
                    ) {
                        ImagePickerScreen(
                            onImagesSelected = { files ->
                                val source = files.firstOrNull()
                                if (source != null) {
                                    val path = AppConfig.setCustomBackground(context, source)
                                    RoundToast.show(
                                        context,
                                        if (path != null) "背景已更换" else "保存失败，换张图试试"
                                    )
                                }
                                showPicker = false
                            },
                            onBack = { showPicker = false }
                        )
                    }
                }
            }

            // 恢复默认：有自定义背景时才出现，避免列表里挂一个永远点不动的条目
            if (AppConfig.customBackgroundPath.isNotBlank()) {
                item {
                    Button(
                        onClick = {
                            AppConfig.clearCustomBackground(context)
                            RoundToast.show(context, "已恢复默认背景")
                        },
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .adaptiveTransformedHeight(this, transformationSpec),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        icon = {
                            if (AppConfig.settingsIconsEnabled) {
                                SettingIconBadge(imageVector = Icons.Default.RestartAlt)
                            }
                        },
                        label = { Text("恢复默认背景") },
                        secondaryLabel = {
                            Text(
                                text = "删掉这张图，回到纯黑",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                    )
                }
            }

            // 清除引导：点一下把首启标记抹掉，下次开应用重新走一遍引导。
            // 用官方 Button（52dp 高、26dp 圆角），不用自己拼卡片。
            item {
                var cleared by remember { mutableStateOf(false) }
                Button(
                    onClick = {
                        SharedPreferencesUtil.putBoolean(KEY_ONBOARDING_DONE, false)
                        cleared = true
                        RoundToast.show(context, "已清除，下次启动会重新显示引导")
                    },
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    icon = {
                        if (AppConfig.settingsIconsEnabled) {
                            SettingIconBadge(iconRes = R.drawable.ic_setting_reply)
                        }
                    },
                    label = { Text("清除引导") },
                    secondaryLabel = {
                        Text(
                            text = if (cleared) "已清除，重启应用生效" else "下次冷启动重新走一遍引导",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}
