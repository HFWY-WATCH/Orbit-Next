package com.qx.orbit.bili.presentation.onboarding

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight

/**
 * 引导页正文页的标题项：大标题 + 可选副标题，居中。
 *
 * 挂了 transformedHeight，滚到屏幕上下边缘时会被按圆屏弧度压扁，
 * 和其它页面的标题表现一致。
 */
@Composable
fun TransformingLazyColumnItemScope.OnboardingHeader(
    title: String,
    subtitle: String? = null
) {
    val spec = rememberTransformationSpec()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // 底部留出间距：标题贴近 EdgeButton 时会被按钮压住（选主题色页曾出现过重叠），
            // 这里统一在标题块下方留 6dp，作为正文与底部按钮之间的最小缓冲。
            .padding(bottom = 6.dp)
            .adaptiveTransformedHeight(this, spec),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        subtitle?.let {
            Spacer(Modifier.height(2.dp))
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 把长文本按空行拆段，交给列表逐段懒加载。 */
fun splitParagraphs(body: String): List<String> = body
    .split(Regex("\n\\s*\n"))
    .map { it.trim() }
    .filter { it.isNotEmpty() }

/** 一段正文。 */
@Composable
fun OnboardingParagraph(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        lineHeight = 15.sp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    )
}
