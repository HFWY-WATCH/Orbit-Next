package com.qx.orbit.bili.presentation.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Wallpaper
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.AlertDialog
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.qx.orbit.bili.presentation.ui.components.ImagePickerScreen
import com.qx.orbit.bili.util.AppConfig
import java.io.File
import kotlin.math.roundToInt

/**
 * 实验室：还没想好放哪儿的调节项都塞这里。
 *
 * 目前有四项：设置项图标、菜单排序、Toast 显示时长、自定义背景、清除引导。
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
    // 背景遮罩强度：改了立刻生效，主界面那层 OrbitBackground 会跟着重组
    var maskValue by remember { mutableFloatStateOf(AppConfig.backgroundMaskStrength) }

    // 翻译来源 / 目标语言的选择弹窗
    var showTranslateProviderDialog by remember { mutableStateOf(false) }
    var showTranslateLangDialog by remember { mutableStateOf(false) }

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

            // 菜单排序：点进去长按拖动，「菜单」页那一长串入口就按新顺序排。
            // 这里不再自己拼 Card + Row，直接用设置页同款 SettingEntry：
            // 图标开关、两行文案、右侧箭头、圆屏形变全都跟其它入口一致。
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

            // 翻译来源：评论区的「翻译」按钮走哪家服务
            item {
                SettingEntry(
                    title = "翻译来源",
                    description = "评论翻译 · ${AppConfig.translateProviderLabel()}",
                    iconRes = R.drawable.ic_setting_reply,
                    onClick = { showTranslateProviderDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                )
            }

            // 译文目标语言：官方与微软两套代码在 AppConfig 里各记一份
            item {
                SettingEntry(
                    title = "翻译语言",
                    description = "译文目标 · ${AppConfig.translateLanguage().label}",
                    iconRes = R.drawable.ic_setting_reply,
                    onClick = { showTranslateLangDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                )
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

            // 背景遮罩：背景图铺满全应用，亮图需要压一层才读得清白字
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
                            text = "背景遮罩",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                        Text(
                            text = maskLabel(maskValue),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                        Slider(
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
                            text = "背景图压黑的程度，0 为原图，100% 为纯黑；所有页面统一",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 自定义背景：选一张图片，铺在菜单及二级菜单页的底色上。
            // 选图复用私信那套 ImagePickerScreen，但限定单选、确认按钮文案为「应用」。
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
                            text = if (cleared) "已清除，重启应用后生效" else "下次冷启动时重新显示引导",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            // 测试崩溃报告：手动抛一个异常，验证崩溃页能否正常拉起
            item {
                Button(
                    onClick = {
                        throw RuntimeException("测试崩溃报告：由实验室手动触发，用于验证崩溃页")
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

        // 翻译来源：微软翻译（自动检测语言）/ B 站官方接口
        AlertDialog(
            visible = showTranslateProviderDialog,
            onDismissRequest = { showTranslateProviderDialog = false },
            title = { Text("翻译来源") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TranslateChoice(
                        title = "微软翻译",
                        description = "自动检测语言，任意语种互译",
                        selected = AppConfig.translateProvider == AppConfig.TRANSLATE_PROVIDER_MICROSOFT,
                        onClick = {
                            AppConfig.saveTranslateProvider(context, AppConfig.TRANSLATE_PROVIDER_MICROSOFT)
                            showTranslateProviderDialog = false
                            RoundToast.show(context, "翻译来源已切换为微软翻译")
                        }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    TranslateChoice(
                        title = "B 站官方",
                        description = "App 同款接口，仅跨语言时返回",
                        selected = AppConfig.translateProvider == AppConfig.TRANSLATE_PROVIDER_BILI,
                        onClick = {
                            AppConfig.saveTranslateProvider(context, AppConfig.TRANSLATE_PROVIDER_BILI)
                            showTranslateProviderDialog = false
                            RoundToast.show(context, "翻译来源已切换为 B 站官方")
                        }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showTranslateProviderDialog = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    label = { Text("关闭") }
                )
            }
        )

        // 译文目标语言
        AlertDialog(
            visible = showTranslateLangDialog,
            onDismissRequest = { showTranslateLangDialog = false },
            title = { Text("翻译语言") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AppConfig.TRANSLATE_LANGUAGES.forEachIndexed { index, language ->
                        if (index > 0) Spacer(modifier = Modifier.height(4.dp))
                        TranslateChoice(
                            title = language.label,
                            selected = AppConfig.translateLanguage().msCode == language.msCode,
                            onClick = {
                                AppConfig.saveTranslateTargetLang(context, language.msCode)
                                showTranslateLangDialog = false
                                RoundToast.show(context, "译文语言已设为${language.label}")
                            }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showTranslateLangDialog = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    label = { Text("关闭") }
                )
            }
        )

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
private fun maskLabel(strength: Float): String {
    val percent = (strength.coerceIn(0f, 1f) * 100).roundToInt()
    return when {
        percent == 0 -> "0% · 原图直出"
        percent >= 100 -> "100% · 纯黑"
        else -> "$percent% · 默认 ${(AppConfig.DEFAULT_BG_MASK * 100).roundToInt()}%"
    }
}

/**
 * 弹窗里的单选条目：选中时用主题色填充，未选中用 surfaceContainer，
 * 高度和设置页的 Button 条目一致，圆屏上也能整行点。
 */
@Composable
private fun TranslateChoice(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    description: String? = null
) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
            contentColor = if (selected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            secondaryContentColor = if (selected) {
                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        ),
        label = { Text(title, maxLines = 1) },
        secondaryLabel = description?.let { text ->
            {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    )
}
