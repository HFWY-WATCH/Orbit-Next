package com.qx.orbit.bili.presentation.util

import com.qx.orbit.bili.data.model.Emote

/**
 * 消息文本里逗号、空格、换行都可能被抹掉，只剩一串「[微笑][大笑][大笑]」。
 * 这里按「从长到短」尝试切分，尽量把它们还原成一个个独立的表情 token。
 *
 * 只有整段都由表情 token 拼成时才返回结果；一旦遇到任何无法识别的字符
 * （正常文字里也会有方括号），就放弃拆分，返回 null 让调用方照原样显示。
 */
fun splitEmoteTokens(text: String, emotes: Map<String, Emote>): List<Emote>? {
    val trimmed = text.trim()
    if (trimmed.length < 3 || !trimmed.startsWith("[")) return null
    val maxLen = emotes.keys.maxOfOrNull { it.length } ?: return null

    val result = ArrayList<Emote>()
    var index = 0
    while (index < trimmed.length) {
        if (trimmed[index] != '[') return null
        var matched: Emote? = null
        var matchedLen = 0
        val limit = minOf(maxLen, trimmed.length - index)
        var len = 3
        while (len <= limit) {
            val token = trimmed.substring(index, index + len)
            val emote = emotes[token]
            if (emote != null) {
                matched = emote
                matchedLen = len
                break
            }
            len++
        }
        val emote = matched ?: return null
        result += emote
        index += matchedLen
    }
    return result.takeIf { it.size >= 2 }
}

/** 从私信 / 评论正文里把表情找出来，识别不了就返回 null */
fun extractMessageEmotes(
    text: String,
    emotes: Map<String, Emote>,
    picUrl: String? = null
): List<Emote>? {
    // 有的表情消息不传 url，只在正文里留一个「[名称]」，这个最常见，先单独处理
    val single = emotes[text.trim()]
    if (single != null) return listOf(single)

    splitEmoteTokens(text, emotes)?.let { return it }

    val url = picUrl?.takeIf { it.isNotBlank() } ?: return null
    val byUrl = emotes.values.firstOrNull { it.url.isNotBlank() && it.url == url }
    if (byUrl != null) return listOf(byUrl)

    // B 站图床会给表情加 @尺寸 后缀，比对时去掉再试一次
    val bareUrl = url.substringBefore('@')
    return emotes.values.firstOrNull {
        it.url.isNotBlank() && it.url.substringBefore('@') == bareUrl
    }?.let { listOf(it) }
}
