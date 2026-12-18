package com.qx.orbit.bili.presentation.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScrollProgress
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.lazy.TransformationSpec
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * miuix-wear 的鱼眼曲线：屏幕中段保持原尺寸，越靠上下边缘缩得越小（1.0 → 0.8 → 0.5）。
 * 与 miuix-wear 的 FisheyeColumn 用的是同一条曲线，逐项对齐。
 */
private fun fisheyeScaleAt(centerFraction: Float): Float {
    val distance = abs(centerFraction - .5f)
    return when {
        distance <= .14166667f -> 1f
        distance <= .39583334f -> 1f - .2f * (distance - .14166667f) / (.39583334f - .14166667f)
        distance < .5833333f -> .8f - .3f * (distance - .39583334f) / (.5833333f - .39583334f)
        else -> .5f
    }
}

private fun TransformingLazyColumnItemScrollProgress.fisheyeScale(): Float {
    if (isUnspecified) return 1f
    return fisheyeScaleAt((topOffsetFraction + bottomOffsetFraction) * .5f)
}

/**
 * 全应用的列表条目统一走 miuix 鱼眼缩放：
 * 用「缩放后的高度」参与列表排版，再用 graphicsLayer 以顶部中点为原点缩放，
 * 两者是同一个 scale，所以条目不会互相压住，也不会留下空档。
 */
@Composable
fun Modifier.adaptiveTransformedHeight(
    scope: TransformingLazyColumnItemScope,
    @Suppress("UNUSED_PARAMETER") transformationSpec: TransformationSpec
): Modifier = with(scope) {
    this@adaptiveTransformedHeight
        .transformedHeight { height, progress -> (height * progress.fisheyeScale()).roundToInt() }
        .graphicsLayer {
            val scale = scrollProgress.fisheyeScale()
            transformOrigin = TransformOrigin(.5f, 0f)
            scaleX = scale
            scaleY = scale
        }
}

@Composable
fun TransformingLazyColumnItemScope.rememberAdaptiveSurfaceTransformation(
    transformationSpec: TransformationSpec
): SurfaceTransformation? {
    val isRound = LocalScreenRound.current
    val scope = this
    return remember(scope, transformationSpec, isRound) {
        if (isRound) with(scope) { SurfaceTransformation(transformationSpec) } else null
    }
}
