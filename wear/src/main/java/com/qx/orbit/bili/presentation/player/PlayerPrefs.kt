package com.qx.orbit.bili.presentation.player

import com.qx.orbit.bili.util.SharedPreferencesUtil

/**
 * 番剧片头片尾的处理方式。
 *
 * 照抄哔哩终端的三档设计：默认「手动」，因为不少番的片头本身就是正片的一部分，
 * 一进来就被弹走反而让人懵；想省事的人自己切成自动。
 */
internal const val PREF_SKIP_MODE = "player_pgc_skip_mode"

/** 不管，播完片头再说。 */
internal const val SKIP_MODE_OFF = 0

/** 进区间时右上角出现「跳过片头」按钮，点一下才跳。 */
internal const val SKIP_MODE_MANUAL = 1

/** 进区间后自动跳，每段只跳一次 —— 你手动拖回去不会再被弹走。 */
internal const val SKIP_MODE_AUTO = 2

internal fun skipMode(): Int {
    val raw = SharedPreferencesUtil.getInt(PREF_SKIP_MODE, SKIP_MODE_MANUAL)
    return if (raw in SKIP_MODE_OFF..SKIP_MODE_AUTO) raw else SKIP_MODE_MANUAL
}

internal fun skipModeLabel(mode: Int): String = when (mode) {
    SKIP_MODE_OFF -> "关闭"
    SKIP_MODE_AUTO -> "自动跳过一次"
    else -> "手动跳过"
}
