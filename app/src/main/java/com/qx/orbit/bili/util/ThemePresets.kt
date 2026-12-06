package com.qx.orbit.bili.util

/**
 * 主题配色预设。
 *
 * 每一项只需要一个「种子色」，具体明暗由 Material Color Utilities 的
 * SchemeTonalSpot 推导，保证在手表深色底上对比度始终够用。
 */
object ThemePresets {

    /** 原生主题：不覆盖，用 Color.kt 里手调的粉色调色板。 */
    const val DEFAULT_ID = "default"

    data class Preset(
        val id: String,
        val label: String,
        /** 种子色 ARGB；0 表示使用原生 hand-tuned 色板。 */
        val seed: Int,
        /** 是否为重点展示的自定义项。 */
        val isCustom: Boolean = false
    )

    val list: List<Preset> = listOf(
        Preset(DEFAULT_ID, "原生粉", 0),
        // 预设种子色统一走「低饱和」路线：原来的荧光蓝、青柠太扎眼，
        // 这里换成同色相但更灰更柔和的色值，看着像调过色的莫兰迪。
        // 预设种子色统一走「低饱和 + 中明度」：颜色之间有共同的灰度，
        // 换主题时不会突然蹦出一个荧光色，整体更协调。
        Preset("ocean", "海盐蓝", 0xFF6E93B0.toInt()),
        Preset("mint", "薄荷绿", 0xFF6FA394.toInt()),
        Preset("grape", "葡萄紫", 0xFF9187B3.toInt()),
        Preset("sunset", "落日橙", 0xFFC0906F.toInt()),
        Preset("rose", "玫瑰红", 0xFFB47B85.toInt()),
        Preset("graphite", "石墨灰", 0xFF87909B.toInt()),
        Preset("cyan", "雾青", 0xFF7B9DA6.toInt())
    )

    /** 自定义项不参与上面列表的选择，用这个 id 标记。 */
    const val CUSTOM_ID = "custom"

    fun byId(id: String): Preset? = list.firstOrNull { it.id == id }
}
