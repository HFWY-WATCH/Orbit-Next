package com.qx.orbit.bili.presentation.creator

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qx.orbit.bili.data.api.BlacklistApi
import com.qx.orbit.bili.data.api.CreatorApi
import com.qx.orbit.bili.data.api.UserInfoApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 创作中心首页：只负责「总览数据」。
 *
 * 数据来自 member.bilibili.com，和普通视频接口不是一套，
 * 未登录 / 登录失效 / 风控都会抛 [CreatorApi.CreatorException]，
 * 这里把 message 原样留下来给界面显示，不再翻译一遍。
 */
class CreatorCenterViewModel : ViewModel() {

    data class UiState(
        val loading: Boolean = false,
        val stats: CreatorApi.Stats? = null,
        val creatorAge: String = "—",
        val error: String? = null,
        val loaded: Boolean = false
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    fun load(force: Boolean = false) {
        if (_state.value.loading) return
        if (_state.value.loaded && !force) return
        _state.value = _state.value.copy(loading = true, error = null)
        viewModelScope.launch {
            try {
                val stats = CreatorApi.statistics()
                val age = CreatorApi.creatorAge()
                _state.value = UiState(
                    loading = false,
                    stats = stats,
                    creatorAge = age,
                    error = null,
                    loaded = true
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    loading = false,
                    error = e.message ?: "创作数据加载失败，请稍后重试",
                    loaded = true
                )
            }
        }
    }
}

/**
 * 稿件管理：分页 + 筛选。
 *
 * 翻页用 `pn`，筛选切换时整体重置；失败保留已加载的稿件，
 * 只在首次加载失败时把 error 抛给界面。
 */
class CreatorArchivesViewModel : ViewModel() {

    data class UiState(
        val loading: Boolean = false,
        val items: List<CreatorApi.Archive> = emptyList(),
        val filterIndex: Int = 0,
        val total: Long = 0L,
        val end: Boolean = false,
        val error: String? = null,
        val loaded: Boolean = false
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var page = 1

    fun setFilter(index: Int) {
        val safe = index.coerceIn(0, CreatorApi.FILTER_VALUES.lastIndex)
        if (safe == _state.value.filterIndex && _state.value.loaded) return
        page = 1
        _state.value = UiState(filterIndex = safe)
        load(reset = true)
    }

    fun load(reset: Boolean = false) {
        if (_state.value.loading) return
        if (!reset && _state.value.end && _state.value.loaded) return
        if (reset) page = 1
        _state.value = _state.value.copy(loading = true, error = null)
        viewModelScope.launch {
            try {
                val result = CreatorApi.archives(
                    page = page,
                    filter = CreatorApi.FILTER_VALUES[_state.value.filterIndex]
                )
                val merged = if (reset) result.items else _state.value.items + result.items
                _state.value = _state.value.copy(
                    loading = false,
                    items = merged,
                    total = result.total,
                    end = !result.hasMore || result.items.isEmpty(),
                    error = null,
                    loaded = true
                )
                page += 1
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    loading = false,
                    error = e.message ?: "稿件列表加载失败，请稍后重试",
                    loaded = true
                )
            }
        }
    }

    fun loadMore() {
        if (_state.value.loading || _state.value.end) return
        load(reset = false)
    }
}

/**
 * 黑名单：从创作中心进入的独立页面。
 *
 * 和「个人主页 → 黑名单」共用 [BlacklistApi]，只是不再依赖 UserSpaceViewModel，
 * 免得为了一个列表去初始化整个个人中心。
 */
class CreatorBlacklistViewModel : ViewModel() {

    data class UiState(
        val loading: Boolean = false,
        val users: List<BlacklistApi.BlacklistUser> = emptyList(),
        val end: Boolean = false,
        val error: String? = null,
        val loaded: Boolean = false
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var page = 1

    fun load(force: Boolean = false) {
        if (_state.value.loading) return
        if (_state.value.loaded && !force) return
        _state.value = _state.value.copy(loading = true, error = null)
        viewModelScope.launch {
            try {
                val result = BlacklistApi.getPage(1)
                _state.value = UiState(
                    loading = false,
                    users = result.users,
                    end = result.users.isEmpty(),
                    error = null,
                    loaded = true
                )
                page = 2
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    loading = false,
                    error = e.message ?: "黑名单加载失败，请稍后重试",
                    loaded = true
                )
            }
        }
    }

    fun loadMore() {
        if (_state.value.loading || _state.value.end) return
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            try {
                val result = BlacklistApi.getPage(page)
                val existing = _state.value.users.map { it.mid }.toHashSet()
                val added = result.users.filter { it.mid !in existing }
                _state.value = _state.value.copy(
                    loading = false,
                    users = _state.value.users + added,
                    end = added.isEmpty(),
                    error = null
                )
                if (added.isNotEmpty()) page += 1
            } catch (e: Exception) {
                _state.value = _state.value.copy(loading = false)
            }
        }
    }

    /** 取消拉黑：接口成功才从列表移除。 */
    suspend fun unblock(mid: Long): Boolean {
        val code = runCatching { UserInfoApi.unblockUser(mid) }.getOrDefault(-1)
        if (code == 0) {
            _state.value = _state.value.copy(
                users = _state.value.users.filterNot { it.mid == mid }
            )
            return true
        }
        return false
    }
}
