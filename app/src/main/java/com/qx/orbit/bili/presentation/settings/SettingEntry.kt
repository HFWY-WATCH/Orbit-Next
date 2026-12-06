package com.qx.orbit.bili.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import com.qx.orbit.bili.util.AppConfig

/**
 * 设置页里的一条入口。
 *
 * 「实验室 → 设置项图标」关着的时候就是原来那颗纯文字按钮，一个像素都不变；
 * 打开之后换成带图标的卡片：左边一枚圆角小图标，中间标题 + 一句简介，右边一个箭头。
 * 图标用的是哔哩终端那套（icon_player / icon_storage / icon_laboratory …），
 * 换成了可着色矢量，跟着主题走。
 *
 * @param iconRes 关闭图标模式时不加载，传了也没关系
 * @param description 图标模式下显示的一句简介
 */
@Composable
fun SettingEntry(
    title: String,
    description: String,
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null
) {
    // 统一成菜单 / 筛选同款的 Button 规格：不管图标开关开没开，条目都是一个模子，
    // 高度由 Button + adaptiveTransformedHeight 决定，不再出现「开图标是 Card、关图标是 Button」两种长高。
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
        if (AppConfig.settingsIconsEnabled) {
            SettingIconBadge(iconRes)
            Spacer(Modifier.width(8.dp))
        }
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
            if (AppConfig.settingsIconsEnabled) {
                Text(
                    // 只给一行：手表上一行标题 + 一行说明刚好塞满，两行说明会挤小字号
                    text = description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.size(12.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 设置项左边那枚圆形图标底座。单独抽出来，方便已经有自定义布局的卡片
 * （主题取色、菜单排序之类）在开启图标模式时也补上一枚。
 *
 * 用正圆不用小圆角：Wear 的卡片是 26dp 大圆角（52dp 高正好是胶囊），
 * 底座要是 8dp 小圆角，两种圆度并排看着就是「一个圆一个方」，对不上。
 * 26dp 的圆配 26dp 的卡片圆角，弧度才是同一条曲线。
 */
@Composable
fun SettingIconBadge(
    iconRes: Int,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Box(
        modifier = modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(15.dp),
            tint = contentColor
        )
    }
}

/**
 * 同一枚底座，图标换成 Material 官方 ImageVector。
 * 菜单里那些图标（Icons.Default.Campaign 之类）本来就是官方矢量，画得比自制的靠谱，
 * 直接复用它，视觉上也跟菜单一致。
 */
@Composable
fun SettingIconBadge(
    imageVector: ImageVector,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Box(
        modifier = modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = null,
            modifier = Modifier.size(15.dp),
            tint = contentColor
        )
    }
}
