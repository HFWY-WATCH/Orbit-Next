package com.qx.orbit.bili.presentation.menu

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Recommend
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import com.qx.orbit.bili.util.SharedPreferencesUtil

/**
 * 「菜单」页里可以排序的条目。
 *
 * 只收菜单本身，账号卡（头像 / 登录）不参与排序 —— 它是身份区，不该被拖到中间。
 *
 * @param key 持久化用的稳定标识，**改名可以，改这个不行**，改了老用户的顺序会丢
 * @param loginOnly 仅在登录后显示
 * @param accountOnly 仅在已添加多账号时显示
 */
enum class MenuEntry(
    val key: String,
    val title: String,
    val icon: ImageVector,
    val loginOnly: Boolean = false,
    val accountOnly: Boolean = false
) {
    ACCOUNT("account", "账号管理", Icons.Default.PersonAdd, accountOnly = true),
    SEARCH("search", "搜索", Icons.Default.Search),
    FOLLOWING("following", "关注列表", Icons.Default.People, loginOnly = true),
    MESSAGE("message", "消息", Icons.Default.Mail, loginOnly = true),
    CREATOR("creator", "创作中心", Icons.Default.Insights, loginOnly = true),
    ANNOUNCE("announce", "公告", Icons.Default.Campaign),
    TAB_RECOMMEND("tab_recommend", "推荐", Icons.Default.Recommend),
    TAB_POPULAR("tab_popular", "热门", Icons.Default.LocalFireDepartment),
    TAB_DYNAMIC("tab_dynamic", "动态", Icons.AutoMirrored.Filled.Article),
    BANGUMI("bangumi", "追番", Icons.Default.Movie),
    CINEMA("cinema", "追剧", Icons.Default.LiveTv),
    FAVORITE("favorite", "收藏", Icons.Default.Favorite),
    HISTORY("history", "历史", Icons.Default.History),
    WATCH_LATER("watch_later", "稍后再看", Icons.Default.Schedule),
    DOWNLOAD("download", "缓存", Icons.Default.Cached),
    SETTINGS("settings", "设置", Icons.Default.Settings)
}

/**
 * 菜单排序的存取。
 *
 * [entries] 是 Compose 可观察状态，主界面菜单直接读它，改完立刻重排，
 * 不需要重启或者手动刷新。
 *
 * 顺序里缺失的条目（比如版本升级后新增的）会自动补到末尾，
 * 这样新增菜单项不会因为老用户存过顺序就永远不显示。
 */
object MenuOrder {
    private const val KEY_MENU_ORDER = "menu_order"

    /** 用户排好的顺序，默认就是 [MenuEntry] 的声明顺序。 */
    var entries by mutableStateOf(load())
        private set

    private fun load(): List<MenuEntry> {
        val saved = SharedPreferencesUtil.getString(KEY_MENU_ORDER, "")
        val ordered = saved.split(',')
            .mapNotNull { key -> MenuEntry.entries.firstOrNull { it.key == key.trim() } }
            .distinct()
        return ordered + MenuEntry.entries.filter { it !in ordered }
    }

    /** 拖完落盘。 */
    fun save(newOrder: List<MenuEntry>) {
        entries = newOrder
        SharedPreferencesUtil.putString(KEY_MENU_ORDER, newOrder.joinToString(",") { it.key })
    }

    /** 恢复默认顺序。 */
    fun reset() {
        entries = MenuEntry.entries.toList()
        SharedPreferencesUtil.putString(KEY_MENU_ORDER, "")
    }
}
