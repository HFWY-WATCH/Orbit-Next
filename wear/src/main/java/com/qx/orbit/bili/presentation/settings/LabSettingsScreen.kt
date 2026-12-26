package com.qx.orbit.bili.presentation.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.qx.orbit.bili.R
import com.qx.orbit.bili.presentation.KEY_ONBOARDING_DONE
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.ui.components.ImagePickerScreen
import com.qx.orbit.bili.presentation.ui.components.RoundToast
import com.qx.orbit.bili.presentation.ui.components.WysAlertDialog
import com.qx.orbit.bili.presentation.ui.components.WysTimeText
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import com.qx.orbit.bili.util.AppConfig
import com.qx.orbit.bili.util.SharedPreferencesUtil
import java.io.File
import kotlin.math.roundToInt

/**
 * 实验室：还没想好放哪儿的调节项都塞这里。
 *
 * 包含功能开关（设置项图标、实验性竖屏视频流）、菜单排序、Toast 时长、背景遮罩、
 * 自定义背景、清除引导与测试崩溃。竖屏视频流为实验性功能，默认关闭。
 *
 * 版式对齐设置首页和创作中心：
 *  - 三个分组用 Wear M3 官方 ListSubHeader 隔开（功能开关 / 外观与菜单 / 调试）；
 *  - 滑块收进统一卡片：标题右侧显示当前值，下面一行说明；
 *  - 「测试崩溃报告」改用错误色，并先弹确认框 —— 误触一次代价太大。
 */
@Composable
fun SettingLabScreen(navController: NavHostController) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current
    val context = LocalContext.current

    var value by remember { mutableFloatStateOf(AppConfig.toastDurationMs) }
    // 背景遮罩强度：改了立刻生效，主界面那层 OrbitBackground 会跟着重组
    var maskValue by remember { mutableFloatStateOf(AppConfig.backgroundMaskStrength) }
    var showCrashConfirm by remember { mutableStateOf(false) }

    // 自定义背景：选图前先确认相册权限。Android 13 起是 READ_MEDIA_IMAGES，
    // 12 及以下是 READ_EXTERNAL_STORAGE；已授予「所有文件访问」的机器直接放行。
    var showBackgroundPicker by remember { mutableStateOf(false) }
    var showMediaPermissionDialog by remember { mutableStateOf(false) }
    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showBackgroundPicker = true
        } else {
            RoundToast.show(context, "未授予相册权限，暂时无法选择背景图片", 3000)
        }
    }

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
                        text = "实验室",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // ---------------------------------------------------------- 功能开关
            item {
                SettingsSectionHeader(
                    title = "功能开关",
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec)
                )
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

            // 实验性竖屏视频流：开启后播放器按键自定义里多出「竖屏刷视频」动作
            item {
                SwitchButton(
                    checked = AppConfig.experimentalShortsEnabled,
                    onCheckedChange = { AppConfig.saveExperimentalShorts(context, it) },
                    label = { Text("实验性竖屏视频流", maxLines = 1) },
                    secondaryLabel = {
                        Text(
                            text = if (AppConfig.experimentalShortsEnabled) {
                                "已开启 · 可在播放器按键中选择「竖屏刷视频」"
                            } else {
                                "开启后可在播放器按键中启用「竖屏刷视频」"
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

            // ---------------------------------------------------------- 外观与菜单
            item {
                SettingsSectionHeader(
                    title = "外观与菜单",
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec)
                )
            }

            // 菜单排序：点进去长按拖动，「菜单」页那一长串入口就按新顺序排。
            item {
                SettingEntry(
                    title = "菜单排序",
                    description = "长按拖动，调整菜单顺序",
                    iconRes = R.drawable.ic_setting_menu,
                    onClick = { navController.navigate("settings_menu_order") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                )
            }

            // Toast 显示时长：标题右侧直接显示当前值，改完松手落盘
            item {
                SettingsSliderCard(
                    title = "Toast 显示时长",
                    valueText = "${value.roundToInt()} ms",
                    hint = "默认 ${AppConfig.DEFAULT_TOAST_DURATION_MS} ms · 所有轻提示的停留时长，改完立即生效",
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                )
            }

            // 背景遮罩：背景图铺满全应用，亮图需要压一层才读得清白字
            item {
                SettingsSliderCard(
                    title = "背景遮罩",
                    valueText = maskLabel(maskValue),
                    hint = "背景图压黑的程度，0 为原图，100% 为纯黑；所有页面统一",
                    value = maskValue,
                    onValueChange = {
                        maskValue = it
                        AppConfig.previewBackgroundMask(it)
                    },
                    onValueChangeFinished = {
                        AppConfig.saveBackgroundMask(context, maskValue)
                    },
                    valueRange = 0f..1f,
                    steps = 19,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                )
            }

            // 自定义背景：选一张图片，铺在菜单及二级菜单页的底色上。
            item {
                val hasCustom = AppConfig.customBackgroundPath.isNotBlank()
                Button(
                    onClick = {
                        if (hasMediaAccess(context)) {
                            showBackgroundPicker = true
                        } else {
                            showMediaPermissionDialog = true
                        }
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
                            if (hasCustom) {
                                // 已设置时直接把当前背景缩成小圆预览
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(File(AppConfig.customBackgroundPath))
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                SettingIconBadge(imageVector = Icons.Default.Wallpaper)
                            }
                        }
                    },
                    label = { Text("自定义背景") },
                    secondaryLabel = {
                        Text(
                            text = if (hasCustom) "已设置 · 点击更换图片" else "应用于菜单及二级菜单页面",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            // 恢复默认：只在设过图片时出现，避免列表里挂一个永远点不动的条目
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
                                text = "清除当前图片，恢复主题默认底色",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                    )
                }
            }

            // ---------------------------------------------------------- 调试
            item {
                SettingsSectionHeader(
                    title = "调试",
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec)
                )
            }

            // 清除引导：点一下把首启标记抹掉，下次开应用重新走一遍引导。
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
                            text = if (cleared) "已清除，重启应用后生效" else "下次冷启动时重新显示引导",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            // 测试崩溃报告：先确认再抛异常，验证崩溃页能否正常拉起
            item {
                Button(
                    onClick = { showCrashConfirm = true },
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        secondaryContentColor = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
                    ),
                    icon = {
                        if (AppConfig.settingsIconsEnabled) {
                            SettingIconBadge(
                                imageVector = Icons.Default.BugReport,
                                containerColor = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.12f),
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    },
                    label = { Text("测试崩溃报告") },
                    secondaryLabel = {
                        Text(
                            text = "立即触发一次崩溃，检查崩溃页",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }

        // 相册权限说明：先解释用途，再由用户决定是否授权
        AlertDialog(
            visible = showMediaPermissionDialog,
            onDismissRequest = { showMediaPermissionDialog = false },
            title = { Text("需要相册权限") },
            text = {
                Text(
                    text = "选择背景图片需要读取本机相册。应用仅读取你主动选中的图片，不访问其他内容。",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showMediaPermissionDialog = false
                        mediaPermissionLauncher.launch(mediaPermissionName())
                    },
                    label = { Text("去授权") }
                )
            },
            dismissButton = {
                Button(
                    onClick = { showMediaPermissionDialog = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    label = { Text("取消") }
                )
            }
        )

        // 崩溃测试确认：避免误触直接把应用干掉
        if (showCrashConfirm) {
            WysAlertDialog(
                show = true,
                title = "测试崩溃报告",
                content = {
                    Text(
                        text = "应用会立即关闭并弹出崩溃页，未保存的操作可能丢失。",
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                onDismissRequest = { showCrashConfirm = false },
                onConfirm = {
                    showCrashConfirm = false
                    throw RuntimeException("测试崩溃报告：由实验室手动触发，用于验证崩溃页")
                }
            )
        }

        if (showBackgroundPicker) {
            Dialog(
                onDismissRequest = { showBackgroundPicker = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                ImagePickerScreen(
                    title = "选择背景图片",
                    confirmLabel = "应用",
                    maxSelection = 1,
                    onImagesSelected = { files ->
                        val source = files.firstOrNull()
                        if (source != null) {
                            val path = AppConfig.setCustomBackground(context, source)
                            RoundToast.show(
                                context,
                                if (path != null) "背景图片已更新" else "背景图片保存失败，请重新选择"
                            )
                        }
                        showBackgroundPicker = false
                    },
                    onBack = { showBackgroundPicker = false }
                )
            }
        }
    }
}

/** 读取相册所需的运行时权限名称：Android 13 起改为 READ_MEDIA_IMAGES。 */
private fun mediaPermissionName(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_IMAGES
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

/**
 * 是否已具备读取相册的能力。
 *
 * 三种情况放行：已授予「所有文件访问」（实验室里可用 Shizuku 开启）、
 * 已授予完整相册权限、Android 14 上授予了「仅选择的照片」。
 */
private fun hasMediaAccess(context: android.content.Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()) return true
    if (ContextCompat.checkSelfPermission(context, mediaPermissionName()) == PackageManager.PERMISSION_GRANTED) return true
    if (Build.VERSION.SDK_INT >= 34 &&
        ContextCompat.checkSelfPermission(
            context,
            "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"
        ) == PackageManager.PERMISSION_GRANTED
    ) return true
    return false
}

/** 遮罩强度的文字标签：0 原图，1 纯黑，中间给个直观百分比。 */
internal fun maskLabel(strength: Float): String {
    val percent = (strength.coerceIn(0f, 1f) * 100).roundToInt()
    return when {
        percent == 0 -> "0% · 原图直出"
        percent >= 100 -> "100% · 纯黑"
        else -> "$percent% · 默认 ${(AppConfig.DEFAULT_BG_MASK * 100).roundToInt()}%"
    }
}
