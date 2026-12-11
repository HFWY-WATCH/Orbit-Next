package com.qx.orbit.bili.presentation.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.qx.orbit.bili.R

/**
 * 第 0 步：欢迎页。
 *
 * 版式自上而下三段，正文与底部按钮的空间全部由 ScreenScaffold 分配，
 * 按钮走 edgeButton 槽位（标准 EdgeButton）：
 *
 *   1. 顶部：「欢迎使用 / Orbit-Next」两行标题；
 *   2. 中部：圆形应用图标；
 *   3. 底部：EdgeButton，文案「开始」。
 *
 * 注意：图标必须用位图（drawable/orbit.png）。
 * `R.mipmap.ic_launcher` 在 API 26+ 会解析成 adaptive-icon 的 XML，
 * Compose 的 painterResource 读不了这种格式，会直接抛异常闪退。
 */
@Composable
fun WelcomeStep(onNext: () -> Unit) {
    EdgeButtonScrollPage(
        buttonText = "开始",
        onButtonClick = onNext
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "欢迎使用",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Orbit-Next",
                    fontSize = 24.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
            }
        }

        // 圆形应用图标：浅色圆底 + 星球位图，和桌面图标同一套观感
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFFF4F8)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.orbit),
                        contentDescription = "Orbit-Next 应用图标",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(72.dp)
                    )
                }
            }
        }

        // 图标与底部 EdgeButton 之间留出固定间距，避免内容贴到按钮上
        item { Spacer(Modifier.height(96.dp)) }
    }
}
