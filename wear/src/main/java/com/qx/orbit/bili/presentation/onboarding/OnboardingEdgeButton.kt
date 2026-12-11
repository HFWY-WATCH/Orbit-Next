package com.qx.orbit.bili.presentation.onboarding

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnScope
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.ButtonColors
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.EdgeButtonSize
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.qx.orbit.bili.presentation.ui.components.WysTimeText
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior

/**
 * 引导页「下一步」按钮的配色。正文页和主题色页共用，改样式只动这里。
 */
@Composable
fun onboardingEdgeButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = MaterialTheme.colorScheme.primary,
    contentColor = MaterialTheme.colorScheme.onPrimary,
    iconColor = MaterialTheme.colorScheme.onPrimary
)

/** 引导页统一用 Small（56dp 容器高），不随内容多少换来换去。 */
val OnboardingEdgeButtonSize = EdgeButtonSize.Small

/**
 * 引导页里「正文很长、按钮钉在底部」的那种页面。
 *
 * 要说的两件事：
 *  - 按钮交给 ScreenScaffold 的 edgeButton 槽位，固定在屏幕最底部那条弧上，
 *    上下滚动时按圆屏弧度拉伸变形，不跟正文一起滚；
 *  - 正文 contentPadding 由 ScreenScaffold 算好（自动躲开 edgeButton 和状态栏），
 *    不会被按钮压住；
 *  - overscrollEffect 传 null，滑到底不弹。
 *
 * 间距不再自己拍：把 [ScreenScaffoldDefaults.EdgeButtonSpacing]（官方 16dp）原样交给
 * Scaffold。之前写死 6dp，正文和按钮几乎贴在一起，滚起来就像内容从按钮底下穿过去。
 * 按钮自身也不加 fillMaxWidth —— EdgeButton 的宽度是它自己按滚动进度算的，
 * 外面再撑满会把收缩动画顶掉。
 */
@Composable
fun EdgeButtonScrollPage(
    buttonText: String,
    buttonEnabled: Boolean = true,
    onButtonClick: () -> Unit,
    content: TransformingLazyColumnScope.() -> Unit
) {
    val listState = rememberTransformingLazyColumnState()

    ScreenScaffold(
        scrollState = listState,
        modifier = Modifier.fillMaxSize(),
        timeText = { WysTimeText() },
        overscrollEffect = null,
        edgeButton = {
            EdgeButton(
                onClick = { if (buttonEnabled) onButtonClick() },
                buttonSize = OnboardingEdgeButtonSize,
                enabled = buttonEnabled,
                colors = onboardingEdgeButtonColors()
            ) {
                Text(
                    text = buttonText,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1
                )
            }
        }
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize(),
            rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState),
            overscrollEffect = null
        ) {
            content()
        }
    }
}
