package com.qx.orbit.bili.presentation.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.SurfaceTransformation
import dev.roundwear.widgets.XwEmptyState

/**
 * 列表空状态（miuix 版）：纯黑底上居中一行 18sp 白色标题 + 一行 14sp #999999 说明，
 * 不再套一层灰色卡片，和 miuix 的空态观感一致。
 */
@Composable
fun EmptyStateCard(
    title: String,
    hint: String? = null,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") transformation: SurfaceTransformation? = null
) {
    XwEmptyState(
        title = title,
        description = hint,
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp)
    )
}
