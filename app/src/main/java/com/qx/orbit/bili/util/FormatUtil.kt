package com.qx.orbit.bili.util

fun formatCount(count: Int): String {
    return if (count >= 10000) {
        String.format("%.1f万", count / 10000f)
    } else {
        count.toString()
    }
}

/** Long 版的数量格式化，创作中心的播放量/粉丝数动辄上百万，Int 装不下。 */
fun formatCountLong(count: Long): String {
    if (count < 0) return "—"
    return when {
        count >= 100_000_000L -> String.format("%.1f亿", count / 100_000_000.0)
        count >= 10_000L -> String.format("%.1f万", count / 10_000.0)
        else -> count.toString()
    }
}

fun String.fixCoverUrl(): String {
    return when {
        this.startsWith("//") -> "https:$this"
        this.startsWith("http://") -> this.replaceFirst("http://", "https://")
        else -> this
    }.replace(".avif", ".webp")
}

/**
 * 剥掉 B 站 CDN 的裁切/缩放后缀，拿到「原图」地址。
 *
 * B 站接口给的图经常自带 `@320w_200h_1c.webp` 这种缩略参数 —— 拿到手就直接用，
 * 在手表上铺开会糊成一片。所有要重新定尺寸的地方都先过一遍这个函数。
 *
 * 只认 hdslb / biliimg 这类图床，其它域名（含本地文件、content://）原样返回。
 */
fun String.stripBiliResize(): String {
    if (isEmpty()) return this
    if (!startsWith("http://") && !startsWith("https://") && !startsWith("//")) return this
    val fixed = fixCoverUrl()
    if (!fixed.contains("hdslb.com") && !fixed.contains("biliimg.com") &&
        !fixed.contains("bilivideo.com") && !fixed.contains("hdslb.net")
    ) {
        return fixed
    }
    return fixed.substringBefore("@")
}

/** URL 是不是动图 —— 动图套 webp 参数会变成静态首帧，只能原样加载。 */
private fun String.isBiliGif(): Boolean {
    val path = substringBefore("@").substringBefore("?").lowercase()
    return path.endsWith(".gif") || path.contains(".gif")
}

/**
 * 按显示尺寸向 B 站 CDN 要图。
 *
 * 参数格式照抄哔哩终端（`@0e_80q_2048w.webp`）：
 *   - `0e` —— 等比缩放，不裁切（铺满卡片的前提，裁切交给 Compose 的 ContentScale）
 *   - `85q` —— 显式要质量，不写的话 CDN 默认压得比较狠，放大后就是糊的
 *   - `1440w` —— 目标宽度
 *
 * @param width   目标宽度（像素）
 * @param height  目标高度，0 表示只限宽、高度按原比例
 * @param crop    height > 0 时是否裁成固定比例（_1c）
 * @param quality JPEG/WebP 质量，0 表示不指定
 */
fun String.biliImage(width: Int, height: Int = 0, crop: Boolean = true, quality: Int = 85): String {
    // 本地文件、content:// 之类别动
    if (!startsWith("http://") && !startsWith("https://") && !startsWith("//")) return this
    val base = stripBiliResize()
    if (base.isBlank()) return this
    if (base.isBiliGif()) return base
    if (!base.contains("hdslb.com") && !base.contains("biliimg.com") &&
        !base.contains("bilivideo.com") && !base.contains("hdslb.net")
    ) {
        return base
    }
    val q = if (quality in 1..100) "_${quality}q" else ""
    // 只限宽时按哔哩终端那套 `0e_<质量>q_<宽度>w` 写，实测 CDN 认这个格式；
    // 要裁成固定比例时才用 `<宽>w_<高>h[_1c]`。
    return if (height > 0) {
        val mode = if (crop) "_1c" else ""
        "$base@${width}w_${height}h${mode}${q}.webp"
    } else {
        "$base@0e_${quality.coerceIn(1, 100)}q_${width}w.webp"
    }
}

/**
 * 大图预览用的高清地址：2048 宽、质量 92、等比不裁。
 * 手表屏 454px，双指放大到 4 倍也够用。
 */
fun String.biliImageHd(): String = biliImage(width = 2048, quality = 92)
