package com.qx.orbit.bili.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SurfaceTransformation
import com.qx.orbit.bili.util.AppConfig
import dev.roundwear.widgets.XwListItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronForward

/**
 * 设置页里的一条入口（miuix 列表行）。
 *
 * 统一走 miuix-wear 的 [XwListItem]，尺寸和菜单行（miuix Button）保持一致：
 * 单行 48dp / 带副标题 56dp、左右 16dp、上下 8dp、16sp 白色标题 + 12sp #999999 副标题，
 * 右侧一个灰色箭头，点击时是标准涟漪。
 * 打开「设置项图标」时左侧多一枚 24dp 圆角方形图标底座，并显示一句简介；
 * 关掉之后就是纯文字行，不再用两种不同的 M3 组件拼出来。
 *
 * @param iconRes 关闭图标模式时不加载，传了也没关系
 * @param description 图标模式下显示的一句简介
 */
@Composable
fun SettingEntry(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") transformation: SurfaceTransformation? = null
) {
    val withIcon = AppConfig.settingsIconsEnabled
    SettingEntryRow(
        title = title,
        description = description,
        leading = if (withIcon) ({ SettingIconBadge(icon) }) else null,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
fun SettingEntry(
    title: String,
    description: String,
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") transformation: SurfaceTransformation? = null
) {
    val withIcon = AppConfig.settingsIconsEnabled
    SettingEntryRow(
        title = title,
        description = description,
        leading = if (withIcon) ({ SettingIconBadge(iconRes) }) else null,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
private fun SettingEntryRow(
    title: String,
    description: String,
    leading: (@Composable () -> Unit)?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val withIcon = AppConfig.settingsIconsEnabled
    XwListItem(
        title = title,
        subtitle = if (withIcon) description else null,
        modifier = modifier,
        leading = leading,
        trailing = {
            Icon(
                imageVector = MiuixIcons.Regular.ChevronForward,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = Color(0xFF999999)
            )
        },
        onClick = onClick
    )
}

/**
 * 设置项左边那枚圆形图标底座。单独抽出来，方便已经有自定义布局的卡片
 * （菜单排序之类）在开启图标模式时也补上一枚。
 *
 * 底色用 miuix 的次级容器色（#2C2C2C），图标用高亮蓝（#277AF7），
 * 24dp 圆角方形（8dp 圆角）比正圆更贴合 HyperOS 设置列表的图标观感。
 */
@Composable
fun SettingIconBadge(
    iconRes: Int,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.primary
) {
    Box(
        modifier = modifier
            .size(24.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = contentColor
        )
    }
}

/**
 * 同一枚底座，图标换成 Material 官方 ImageVector。
 */
@Composable
fun SettingIconBadge(
    imageVector: ImageVector,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.primary
) {
    Box(
        modifier = modifier
            .size(24.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = contentColor
        )
    }
}
