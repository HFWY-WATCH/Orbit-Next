package com.qx.orbit.bili.presentation.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.qx.orbit.bili.util.AppConfig
import java.io.File

/**
 * 全局背景层：纯黑底 + 可选的自定义图片 + 一层黑色蒙版。
 *
 * 放在 `AppScaffold` 内容的最底层，铺满整屏。页面要透出这张图，
 * 自身就不能再画不透明底色 —— 这一点由 [com.qx.orbit.bili.presentation.theme.OrbitTheme]
 * 把 `colorScheme.background` 换成透明来统一保证（`ScreenScaffold`、`AppScaffold`
 * 以及各页 `background(MaterialTheme.colorScheme.background)` 都会跟着透明）。
 *
 * 沉浸页面（播放器、登录、看图、个人主页）自己铺的是写死的纯黑或视频画面，
 * 不受影响，背景图不会跑到那些地方去。
 *
 * @param contentAlpha 蒙版不透明度。0 表示不压暗，1 表示全黑盖住；
 *   传 null（推荐）时跟随实验室里用户自己调的「背景遮罩」强度。
 */
@Composable
fun OrbitBackground(
    modifier: Modifier = Modifier,
    contentAlpha: Float? = null
) {
    val maskStrength = contentAlpha ?: AppConfig.backgroundMaskStrength
    val context = LocalContext.current
    val path = AppConfig.customBackgroundPath

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        if (path.isNotBlank()) {
            // remember(path) 保证换图时重建请求；文件被删时 AsyncImage 走 error，
            // 底下那层黑还在，不会露出白底。
            val request = remember(path) {
                ImageRequest.Builder(context)
                    .data(File(path))
                    // 不走淡入：Coil 命中内存缓存就是同步出图，
                    // 开 crossfade 反而会在每次切回菜单页时闪一下
                    .crossfade(false)
                    .memoryCacheKey("orbit_bg_$path")
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // 蒙版：纯黑半透明，压暗照片保证浅色文字可读
            if (maskStrength > 0f) {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = maskStrength)))
            }
        }
    }
}
