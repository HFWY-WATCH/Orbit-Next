package com.qx.orbit.bili.presentation.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * 全局背景层（miuix 版）：固定纯黑。
 *
 * miuix-wear 的观感是纯黑底 + #222222 卡片，所以不再叠加用户自定义背景图，
 * 也不做主题底色透传；所有页面共享同一张黑底。
 */
@Composable
fun OrbitBackground(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") contentAlpha: Float? = null
) {
    Box(modifier = modifier.fillMaxSize().background(Color.Black))
}
