package com.qx.orbit.bili.presentation.player

import com.qx.orbit.bili.util.SharedPreferencesUtil

internal const val PLAYER_ACTION_NONE = 0
internal const val PLAYER_ACTION_DANMAKU = 1
internal const val PLAYER_ACTION_SPEED = 2
internal const val PLAYER_ACTION_VOLUME = 3
internal const val PLAYER_ACTION_SUBTITLE = 4
internal const val PLAYER_ACTION_ROTATE = 5
internal const val PLAYER_ACTION_SCALE = 6
internal const val PLAYER_ACTION_SHORTS = 7

/** 单侧槽位数量：3 行 × 2 列 = 左右各 3 个，共 6 个可映射位。 */
internal const val PLAYER_SLOTS_PER_SIDE = 3

/**
 * 播放器按键映射。
 *
 * 从 2×2（左右各上下两个）扩到 3×2（左右各上中下三个）。
 * 索引顺序固定为「左侧自上而下，再右侧自上而下」：
 *
 * ```
 * 0 左上    3 右上
 * 1 左中    4 右中
 * 2 左下    5 右下
 * ```
 *
 * 老配置里只有 4 个键，新增的左中/右中读不到时回退为「无操作」，
 * 不会打乱用户已设置好的四个角。
 */
internal data class PlayerControlLayout(
    val leftTop: Int,
    val leftMiddle: Int,
    val leftBottom: Int,
    val rightTop: Int,
    val rightMiddle: Int,
    val rightBottom: Int
) {
    /** 按索引取值（0..5），越界返回 [PLAYER_ACTION_NONE]。 */
    fun actionAt(slot: Int): Int = when (slot) {
        0 -> leftTop
        1 -> leftMiddle
        2 -> leftBottom
        3 -> rightTop
        4 -> rightMiddle
        5 -> rightBottom
        else -> PLAYER_ACTION_NONE
    }

    /** 左侧槽位为 0/1/2。 */
    fun isLeftSide(slot: Int): Boolean = slot in 0..2

    /** 在某一侧自上而下的序号（0/1/2）。 */
    fun rowInSide(slot: Int): Int = slot % PLAYER_SLOTS_PER_SIDE

    /** 把 [slot] 改成 [action] 后的新布局。 */
    fun withAction(slot: Int, action: Int): PlayerControlLayout = when (slot) {
        0 -> copy(leftTop = action)
        1 -> copy(leftMiddle = action)
        2 -> copy(leftBottom = action)
        3 -> copy(rightTop = action)
        4 -> copy(rightMiddle = action)
        5 -> copy(rightBottom = action)
        else -> this
    }

    /** 按索引顺序展开成 6 个动作。 */
    fun toList(): List<Int> = listOf(leftTop, leftMiddle, leftBottom, rightTop, rightMiddle, rightBottom)
}

internal const val PLAYER_LEFT_TOP_KEY = "player_custom_btn_left"
internal const val PLAYER_LEFT_MIDDLE_KEY = "player_custom_btn_left_middle"
internal const val PLAYER_LEFT_BOTTOM_KEY = "player_custom_btn_left_bottom"
internal const val PLAYER_RIGHT_TOP_KEY = "player_custom_btn_right"
internal const val PLAYER_RIGHT_MIDDLE_KEY = "player_custom_btn_right_middle"
internal const val PLAYER_RIGHT_BOTTOM_KEY = "player_custom_btn_right_bottom"

internal fun loadPlayerControlLayout(): PlayerControlLayout {
    return PlayerControlLayout(
        leftTop = SharedPreferencesUtil.getInt(PLAYER_LEFT_TOP_KEY, PLAYER_ACTION_SCALE),
        // 中间两个默认留空：保持老用户的观感，想加功能自己点进去配
        leftMiddle = SharedPreferencesUtil.getInt(PLAYER_LEFT_MIDDLE_KEY, PLAYER_ACTION_NONE),
        leftBottom = SharedPreferencesUtil.getInt(PLAYER_LEFT_BOTTOM_KEY, PLAYER_ACTION_ROTATE),
        rightTop = SharedPreferencesUtil.getInt(PLAYER_RIGHT_TOP_KEY, PLAYER_ACTION_SPEED),
        rightMiddle = SharedPreferencesUtil.getInt(PLAYER_RIGHT_MIDDLE_KEY, PLAYER_ACTION_NONE),
        rightBottom = SharedPreferencesUtil.getInt(PLAYER_RIGHT_BOTTOM_KEY, PLAYER_ACTION_DANMAKU)
    )
}

/** 持久化单个槽位。 */
internal fun savePlayerControlAction(slot: Int, action: Int) {
    val key = when (slot) {
        0 -> PLAYER_LEFT_TOP_KEY
        1 -> PLAYER_LEFT_MIDDLE_KEY
        2 -> PLAYER_LEFT_BOTTOM_KEY
        3 -> PLAYER_RIGHT_TOP_KEY
        4 -> PLAYER_RIGHT_MIDDLE_KEY
        5 -> PLAYER_RIGHT_BOTTOM_KEY
        else -> return
    }
    SharedPreferencesUtil.putInt(key, action)
}

/** 槽位名称，用于设置页标题与占位文字。 */
internal fun playerSlotLabel(slot: Int): String = when (slot) {
    0 -> "左上"
    1 -> "左中"
    2 -> "左下"
    3 -> "右上"
    4 -> "右中"
    5 -> "右下"
    else -> "按键"
}
