package com.qx.orbit.bili.util

import coil.ImageLoader
import coil.intercept.Interceptor
import coil.request.ImageResult
import coil.size.Dimension
import coil.size.Size

/**
 * 给所有 B 站图床请求兜底：URL 里那点缩略参数不够看的时候，按真实显示尺寸重新要一张。
 *
 * 为什么需要它 —— B 站接口返回的图片字段大量自带 `@320w_200h_1c.webp` 这种参数，
 * 各处加载图片的代码不一定都记得重新拼尺寸，结果就是「接口给了多大的图就糊多大」。
 * 评论区、私信、动态卡片这几个地方尤其明显。
 *
 * 三条原则，避免帮倒忙：
 *   1. **只升不降**：URL 里已有的宽度够用就原样放过，绝不给显式要了大图的调用降档；
 *   2. **没有参数的原图不动**：原图本来就最清晰，加参数反而会被 CDN 重压一遍；
 *   3. **认不出尺寸（ORIGINAL / 0 / Infinity）就跳过**，交给 Coil 自己按原图处理。
 *
 * 顺带补充质量参数（88q），B 站 CDN 不写质量时压得比较狠，放大看就是一片糊。
 */
class BiliImageInterceptor : Interceptor {

    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val request = chain.request
        val data = request.data as? String ?: return chain.proceed(request)

        val rewritten = rewrite(data, chain.size)
        if (rewritten == null || rewritten == data) return chain.proceed(request)

        return chain.proceed(request.newBuilder().data(rewritten).build())
    }

    /** 返回 null 表示这条不用管。 */
    private fun rewrite(url: String, size: Size): String? {
        if (!url.startsWith("http")) return null
        if (!url.contains("hdslb.com") && !url.contains("biliimg.com") &&
            !url.contains("bilivideo.com") && !url.contains("hdslb.net")
        ) {
            return null
        }
        // 动图不能碰
        if (url.substringBefore("@").substringBefore("?").contains(".gif", ignoreCase = true)) return null
        // 本来就按原图取，别画蛇添足
        if (!url.contains("@")) return null

        // Coil 2.7 的 Size 用 Dimension 表达，Undefined 就是「不限制 / 原图」
        val w = (size.width as? Dimension.Pixels)?.px ?: return null
        val h = (size.height as? Dimension.Pixels)?.px ?: return null
        val needed = maxOf(w, h)
        if (needed <= 0) return null
        val target = (needed * 1.15f).toInt().coerceIn(320, 2048)

        val existing = parseWidth(url)
        if (existing != null && existing >= target) return null

        // 已经是裁切方图（_1c）的保留裁切，只把宽高抬上去
        val cropped = url.substringAfter("@").contains("_1c")
        val base = url.stripBiliResize()
        if (base.isBlank()) return null
        return if (cropped) {
            base.biliImage(width = target, height = target)
        } else {
            base.biliImage(width = target)
        }
    }

    /** 从 `@320w_200h_1c.webp` 里抠出 320。 */
    private fun parseWidth(url: String): Int? {
        val params = url.substringAfter("@", "")
        if (params.isEmpty()) return null
        val match = Regex("""(\d+)w""").find(params) ?: return null
        return match.groupValues[1].toIntOrNull()
    }
}

/** 注册到 ImageLoader 上的快捷方法。 */
fun ImageLoader.Builder.withBiliImageSizing(): ImageLoader.Builder =
    components { add(BiliImageInterceptor()) }
