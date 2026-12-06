package com.qx.orbit.bili.data.api

import com.qx.orbit.bili.data.model.Emote
import com.qx.orbit.bili.data.model.EmotePackage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 当前账号可用表情的进程内缓存。
 *
 * 表情面板接口（user/panel/web）在部分登录态下会直接返回 packages=null，
 * 导致表情选择页空白、消息里的表情也渲染不出来。所以这里同时维护一份
 * 「内置通用表情」兜底：面板接口拿不到时，至少 B 站最常用的那批表情还能
 * 正常显示、正常发出去。
 *
 * 表情名 -> Emote 的 key 统一带方括号（"[微笑]"），因为消息文本里的 token
 * 就是 "[微笑]" 这种形式，parseRichText 直接拿整段 token 查表。
 */
object EmoteRepository {
    private val _packages = MutableStateFlow<List<EmotePackage>>(emptyList())

    /** 完整表情包，按面板顺序，供选择页按系列分页展示 */
    val packages: StateFlow<List<EmotePackage>> = _packages.asStateFlow()

    private val _emotes = MutableStateFlow<Map<String, Emote>>(emptyMap())

    /** 表情名 -> 表情，供富文本渲染 */
    val emotes: StateFlow<Map<String, Emote>> = _emotes.asStateFlow()

    private var loadingJob: Job? = null

    fun ensureLoaded(scope: CoroutineScope) {
        if (_emotes.value.isNotEmpty() || loadingJob?.isActive == true) return
        loadingJob = scope.launch {
            // 先拿官方的 12 个基础表情包（稳定）；拿不到再看当前账号的面板
            val official = runCatching { EmoteApi.getOfficialPackages(EmoteApi.BUSINESS_REPLY) }
                .getOrNull()
                ?.let { convert(it) }
                .orEmpty()

            val fromPanel = if (official.isNotEmpty()) {
                runCatching { EmoteApi.getEmotes(EmoteApi.BUSINESS_REPLY) }
                    .getOrNull()
                    ?.let { convert(it) }
                    .orEmpty()
            } else {
                runCatching { EmoteApi.getEmotes(EmoteApi.BUSINESS_REPLY) }
                    .getOrNull()
                    ?.let { convert(it) }
                    .orEmpty()
                    .ifEmpty {
                        runCatching { EmoteApi.getEmotes(EmoteApi.BUSINESS_DYNAMIC) }
                            .getOrNull()
                            ?.let { convert(it) }
                            .orEmpty()
                    }
            }

            // 内置小黄脸排最前，接着是官方 12 个包，最后是当前账号自己的表情包
            val merged = merge(
                builtInPackages(),
                if (official.isEmpty()) fromPanel + TYPOGRAPHIC_PACKAGE else official + fromPanel
            )
            _packages.value = merged
            _emotes.value = merged
                .flatMap { it.emotes }
                .filter { it.name.isNotBlank() && (it.textOnly || it.url.isNotBlank()) }
                // 颜文字是纯文本，normalizeTypographic 里把 url 清空了，key 只能用名字本身
                .associateBy { if (it.textOnly) it.name else "[${it.name}]" }
        }
    }

    private fun convert(raw: List<EmoteApi.EmotePackage>): List<EmotePackage> = raw.map { pkg ->
        EmotePackage(
            id = pkg.id,
            text = pkg.text,
            url = pkg.url,
            type = pkg.type,
            attr = pkg.attr,
            size = pkg.meta?.size ?: 1,
            item_id = pkg.meta?.itemId ?: -1,
            emotes = pkg.emotes.map { emote ->
                Emote(
                    id = emote.id,
                    packageId = emote.packageId,
                    name = emote.name.trim().removeSurrounding("[", "]"),
                    alias = emote.meta?.alias ?: "",
                    url = emote.url,
                    size = emote.meta?.size ?: 1,
                    textOnly = emote.type == 4 || !emote.url.startsWith("http")
                )
            },
            permanent = pkg.flags?.permanent ?: false
        )
    }.normalizeTypographic()

    /** 颜文字包里的条目本身就是一段文本，url 字段填的是它自己，这里统一规整 */
    private fun List<EmotePackage>.normalizeTypographic(): List<EmotePackage> = map { pkg ->
        if (pkg.text.contains("颜文字") || pkg.type == 4) {
            pkg.copy(emotes = pkg.emotes.map { it.copy(textOnly = true, url = "") })
        } else {
            pkg
        }
    }

    /** 内置那批排前面；后面同名表情不再重复出现 */
    private fun merge(base: List<EmotePackage>, own: List<EmotePackage>): List<EmotePackage> {
        val seen = mutableSetOf<String>()
        return (base + own).map { pkg ->
            pkg.copy(emotes = pkg.emotes.filter { it.name.isNotBlank() && seen.add(it.name) })
        }.filter { it.emotes.isNotEmpty() }
    }

    // ===== 内置通用表情 =====

    /** 官方「颜文字」包，条目本身是文本，面板返回空时也能照常用 */
    private val TYPOGRAPHIC_PACKAGE: EmotePackage by lazy { EmotePackage(
        id = 4,
        text = "颜文字",
        permanent = true,
        emotes = TYPOGRAPHIC_FALLBACK.map { text ->
            Emote(
                id = 0,
                packageId = 4,
                name = text,
                alias = text,
                url = "",
                size = 1,
                textOnly = true
            )
        }
    ) }

    private const val SIZE_SUFFIX = "@160w_160h_1e_1c.webp"

    private fun emote(pkg: Int, name: String, path: String, id: Int = 0) = Emote(
        id = id,
        packageId = pkg,
        name = name,
        alias = name,
        url = "https://i0.hdslb.com/bfs/emote/$path$SIZE_SUFFIX",
        size = 1
    )

    private fun builtInPackages(): List<EmotePackage> = listOf(
        EmotePackage(
            id = 1,
            text = "小黄脸",
            permanent = true,
            emotes = listOf(
                emote(1, "金箍doge", "aadaca1895e09c5596fc6365192ec93a23718cf0.png", 83964),
                emote(1, "笑哭", "c3043ba94babf824dea03ce500d0e73763bf4f40.png", 509),
                emote(1, "蹲蹲", "878f1dfac79622050f730d1fee5f7b1a55951c74.png", 91170),
                emote(1, "星星眼", "63c9d1a31c0da745b61cdb35e0ecb28635675db2.png", 1956),
                emote(1, "微笑", "685612eadc33f6bc233776c6241813385844f182.png", 1),
                emote(1, "吃瓜", "4191ce3c44c2b3df8fd97c33f85d3ab15f4f3c84.png", 415),
                emote(1, "打call", "431432c43da3ee5aab5b0e4f8931953e649e9975.png", 510),
                emote(1, "OK", "4683fd9ffc925fa6423110979d7dcac5eda297f4.png", 1950),
                emote(1, "doge", "3087d273a78ccaff4bb1e9972e2ba2a7583c9f11.png", 26),
                emote(1, "大哭", "2caafee2e5db4db72104650d87810cc2c123fc86.png", 5),
                emote(1, "辣眼睛", "35d62c496d1e4ea9e091243fa812866f5fecc101.png", 2374),
                emote(1, "滑稽", "d15121545a99ac46774f1f4465b895fe2d1411c3.png", 27),
                emote(1, "喜极而泣", "485a7e0c01c2d70707daae53bee4a9e2e31ef1ed.png", 791),
                emote(1, "呲牙", "b5a5898491944a4268360f2e7a84623149672eb6.png", 1902),
                emote(1, "歪嘴", "4384050fbab0586259acdd170b510fe262f08a17.png", 2373),
                emote(1, "调皮", "8290b7308325e3179d2154327c85640af1528617.png", 1128),
                emote(1, "妙啊", "b4cb77159d58614a9b787b91b1cd22a81f383535.png", 435),
                emote(1, "嗑瓜子", "28a91da1685d90124cfeead74622e1ebb417c0eb.png", 3223),
                emote(1, "藏狐", "ba0937ef6f3ccca85e2e0047e6263f3b4da37201.png", 4000),
                emote(1, "脱单doge", "bf7e00ecab02171f8461ee8cf439c73db9797748.png", 3301),
                emote(1, "笑", "81edf17314cea3b48674312b4364df44d5c01f17.png", 1958),
                emote(1, "给心心", "1597302b98827463f5b75c7cac1f29ea6ce572c4.png", 3302),
                emote(1, "脸红", "0922c375da40e6b69002bd89b858572f424dcfca.png", 5406),
                emote(1, "嘟嘟", "abd7404537d8162720ccbba9e0a8cdf75547e07a.png", 3303),
                emote(1, "哦呼", "362bded07ea5434886271d23fa25f5d85d8af06c.png", 1940),
                emote(1, "喜欢", "8a10a4d73a89f665feff3d46ca56e83dc68f9eb8.png", 3),
                emote(1, "酸了", "92b1c8cbceea3ae0e8e32253ea414783e8ba7806.png", 1273),
                emote(1, "害羞", "9d2ec4e1fbd6cb1b4d12d2bbbdd124ccb83ddfda.png", 6),
                emote(1, "嫌弃", "de4c0783aaa60ec03de0a2b90858927bfad7154b.png", 2),
                emote(1, "疑惑", "b7840db4b1f9f4726b7cb23c0972720c1698d661.png", 1938),
                emote(1, "偷笑", "6c49d226e76c42cd8002abc47b3112bc5a92f66a.png", 833),
                emote(1, "惊讶", "f8e9a59cad52ae1a19622805696a35f0a0d853f3.png", 13),
                emote(1, "捂脸", "6921bb43f0c634870b92f4a8ad41dada94a5296d.png", 15),
                emote(1, "阴险", "ba8d5f8e7d136d59aab52c40fd3b8a43419eb03c.png", 23),
                emote(1, "呆", "33ad6000d9f9f168a0976bc60937786f239e5d8c.png", 4),
                emote(1, "抠鼻", "cb89184c97e3f6d50acfd7961c313ce50360d70f.png", 18),
                emote(1, "大笑", "ca94ad1c7e6dac895eb5b33b7836b634c614d1c0.png", 12),
                emote(1, "惊喜", "0afecaf3a3499479af946f29749e1a6c285b6f65.png", 19),
                emote(1, "点赞", "1a67265993913f4c35d15a6028a30724e83e7d35.png", 25),
                emote(1, "无语", "44667b7d9349957e903b1b62cb91fb9b13720f04.png", 7)
            )
        )
    )

    private val TYPOGRAPHIC_FALLBACK = listOf(
        "( ゜- ゜)つロ",
        "_(:з」∠)_",
        "（⌒▽⌒）",
        "（￣▽￣）",
        "⌓‿⌓",
        "(=・ω・=)",
        "(*°▽°*)八(*°▽°*)♪",
        "✿ヽ(°▽°)ノ✿",
        "(¦3【▓▓】",
        "눈_눈",
        "(ಡωಡ)",
        "_(≧∇≦」∠)_",
        "━━━∑(ﾟ□ﾟ*川━",
        "(｀・ω・´)",
        "(￣3￣)",
        "✧(≖ ◡ ≖✿)",
        "(･∀･)",
        "(〜￣△￣)〜",
        "→_→",
        "(°∀°)ﾉ",
        "╮(￣▽￣)╭",
        "( ´_ゝ｀)",
        "←_←",
        "(;¬_¬)",
        "(ﾟДﾟ≡ﾟдﾟ)!?",
        "( ´･･)ﾉ(._.`)",
        "Σ(ﾟдﾟ;)",
        "Σ( ￣□￣||)<",
        "(´；ω；`)",
        "（/TДT)/",
        "(^・ω・^)",
        "(｡･ω･｡)",
        "(●￣(ｴ)￣●)",
        "ε=ε=(ノ≧∇≦)ノ",
        "(´･_･`)",
        "(-_-#)",
        "（￣へ￣）",
        "(￣ε(#￣) Σ",
        "(╯°口°)╯(┴—┴",
        "ヽ(`Д´)ﾉ",
        "(\"▔□▔)/",
        "(º﹃º )",
        "(๑>؂<๑）",
        "｡ﾟ(ﾟ´Д｀)ﾟ｡",
        "(∂ω∂)",
        "(┯_┯)",
        "(・ω< )★",
        "( ๑ˊ•̥▵•)੭₎₎",
        "¥ㄟ(´･ᴗ･`)ノ¥",
        "Σ_(꒪ཀ꒪」∠)_",
        "٩(๛ ˘ ³˘)۶❤",
        "(๑‾᷅^‾᷅๑)",
    )
}
