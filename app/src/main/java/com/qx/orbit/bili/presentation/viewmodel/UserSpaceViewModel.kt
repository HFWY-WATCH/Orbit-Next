package com.qx.orbit.bili.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qx.orbit.bili.data.api.BiliApiService
import com.qx.orbit.bili.data.api.DynamicApi
import com.qx.orbit.bili.data.api.FollowApi
import com.qx.orbit.bili.data.api.UserInfoApi
import com.qx.orbit.bili.data.model.ArticleCard
import com.qx.orbit.bili.data.model.Dynamic
import com.qx.orbit.bili.data.model.UserInfo
import com.qx.orbit.bili.data.model.VideoCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.google.gson.JsonElement
import com.google.gson.JsonObject

class UserSpaceViewModel : ViewModel() {
    private val _userInfo = MutableStateFlow<UserInfo?>(null)
    val userInfo: StateFlow<UserInfo?> = _userInfo.asStateFlow()

    private val _isFollowed = MutableStateFlow(false)
    val isFollowed: StateFlow<Boolean> = _isFollowed.asStateFlow()

    private val _dynamics = MutableStateFlow<List<Dynamic>>(emptyList())
    val dynamics: StateFlow<List<Dynamic>> = _dynamics.asStateFlow()
    private var dynamicOffset: String = ""
    private var isDynamicEnd = false
    private val _isLoadingDynamics = MutableStateFlow(false)
    val isLoadingDynamics = _isLoadingDynamics.asStateFlow()

    private val _videos = MutableStateFlow<List<VideoCard>>(emptyList())
    val videos: StateFlow<List<VideoCard>> = _videos.asStateFlow()
    private var videoPage = 1
    private var isVideoEnd = false
    private val _isLoadingVideos = MutableStateFlow(false)
    val isLoadingVideos = _isLoadingVideos.asStateFlow()

    // 在该 UP 的投稿里搜索
    private val _videoSearchResults = MutableStateFlow<List<VideoCard>?>(null)
    val videoSearchResults: StateFlow<List<VideoCard>?> = _videoSearchResults.asStateFlow()
    private val _isSearchingVideos = MutableStateFlow(false)
    val isSearchingVideos = _isSearchingVideos.asStateFlow()
    private var searchJob: kotlinx.coroutines.Job? = null

    private val _articles = MutableStateFlow<List<ArticleCard>>(emptyList())
    val articles: StateFlow<List<ArticleCard>> = _articles.asStateFlow()
    private var articlePage = 1
    private var isArticleEnd = false
    private val _isLoadingArticles = MutableStateFlow(false)
    val isLoadingArticles = _isLoadingArticles.asStateFlow()

    var mid: Long = 0L

    fun initUser(mid: Long) {
        if (this.mid == mid) return
        this.mid = mid
        viewModelScope.launch {
            val info = UserInfoApi.getUserInfo(mid)
            _userInfo.value = info
            _isFollowed.value = info?.followed ?: false
        }
        loadMoreDynamics()
        loadMoreVideos()
        loadMoreArticles()
    }

    /** 只搜这个 UP 发的视频（keyword 交给空间投稿接口过滤） */
    fun searchVideos(keyword: String) {
        val value = keyword.trim()
        if (value.isEmpty() || mid <= 0L) {
            _videoSearchResults.value = null
            return
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _isSearchingVideos.value = true
            try {
                val pair = UserInfoApi.getUserVideos(mid, 1, value)
                _videoSearchResults.value = pair.second
            } catch (e: Exception) {
                _videoSearchResults.value = emptyList()
            } finally {
                _isSearchingVideos.value = false
            }
        }
    }

    fun clearVideoSearch() {
        searchJob?.cancel()
        _videoSearchResults.value = null
        _isSearchingVideos.value = false
    }

    fun toggleFollow() {
        val info = _userInfo.value ?: return
        val currentFollowed = _isFollowed.value
        viewModelScope.launch {
            _isFollowed.value = !currentFollowed
            val fansDelta = if (currentFollowed) -1 else 1
            _userInfo.value = info.copy(fans = (info.fans + fansDelta).coerceAtLeast(0))
            try {
                val result = UserInfoApi.followUser(info.mid, !currentFollowed)
                if (result != 0) {
                    _isFollowed.value = currentFollowed
                    _userInfo.value = info
                }
            } catch (e: Exception) {
                _isFollowed.value = currentFollowed
                _userInfo.value = info
            }
        }
    }

    fun loadMoreDynamics() {
        if (_isLoadingDynamics.value || isDynamicEnd) return
        _isLoadingDynamics.value = true
        viewModelScope.launch {
            try {
                val pair = DynamicApi.getDynamicList(offset = dynamicOffset, mid = mid, type = 0)
                val nextOffset = pair.first
                val items = pair.second
                if (items.isEmpty()) {
                    isDynamicEnd = true
                } else {
                    _dynamics.value = _dynamics.value + items
                    dynamicOffset = nextOffset.toString()
                    if (nextOffset == 0L) isDynamicEnd = true
                }
            } catch (e: Exception) {
            } finally {
                _isLoadingDynamics.value = false
            }
        }
    }

    fun removeDynamicLocally(dynamic: Dynamic) {
        _dynamics.value = _dynamics.value.filterNot { it.dynamicId == dynamic.dynamicId }
    }

    fun onReposted(dynamic: Dynamic) {
        _dynamics.value = _dynamics.value.map {
            if (it.dynamicId == dynamic.dynamicId) it.withRepostAdded() else it
        }
    }

    fun updateDynamicTop(dynamic: Dynamic, isTop: Boolean) {
        val updated = _dynamics.value.map { item ->
            when {
                item.dynamicId == dynamic.dynamicId -> item.copy(isTop = isTop)
                isTop && item.userInfo?.mid == dynamic.userInfo?.mid -> item.copy(isTop = false)
                else -> item
            }
        }
        _dynamics.value = if (isTop) {
            updated.sortedByDescending { it.dynamicId == dynamic.dynamicId }
        } else {
            updated
        }
    }

    fun loadMoreVideos() {
        if (_isLoadingVideos.value || isVideoEnd) return
        _isLoadingVideos.value = true
        viewModelScope.launch {
            try {
                val pair = UserInfoApi.getUserVideos(mid, videoPage)
                val items = pair.second
                if (items.isEmpty()) {
                    isVideoEnd = true
                } else {
                    _videos.value = _videos.value + items
                    videoPage++
                }
            } catch (e: Exception) {
            } finally {
                _isLoadingVideos.value = false
            }
        }
    }

    fun loadMoreArticles() {
        if (_isLoadingArticles.value || isArticleEnd) return
        _isLoadingArticles.value = true
        viewModelScope.launch {
            try {
                val pair = UserInfoApi.getUserArticles(mid, articlePage)
                val items = pair.second
                if (items.isEmpty()) {
                    isArticleEnd = true
                } else {
                    _articles.value = _articles.value + items
                    articlePage++
                }
            } catch (e: Exception) {
            } finally {
                _isLoadingArticles.value = false
            }
        }
    }

    // ===== 黑名单（只在「自己的主页」第 4 页用） =====

    private val _blacklist = MutableStateFlow<List<BlacklistUser>>(emptyList())
    val blacklist: StateFlow<List<BlacklistUser>> = _blacklist.asStateFlow()

    private val _isLoadingBlacklist = MutableStateFlow(false)
    val isLoadingBlacklist: StateFlow<Boolean> = _isLoadingBlacklist.asStateFlow()

    private var blacklistPage = 1
    private var isBlacklistEnd = false
    private var blacklistLoaded = false

    /**
     * 拉黑名单第一页。
     *
     * B 站把黑名单实现成一个特殊的关注分组（tagid = 0），
     * 所以走的是 `x/relation/tag`，不是单独的接口。
     * 只加载一次，翻页交给 [loadMoreBlacklist]。
     */
    fun loadBlacklist(force: Boolean = false) {
        if (_isLoadingBlacklist.value) return
        if (blacklistLoaded && !force) return
        _isLoadingBlacklist.value = true
        viewModelScope.launch {
            try {
                val users = fetchBlacklistPage(1)
                _blacklist.value = users
                blacklistPage = 2
                isBlacklistEnd = users.isEmpty()
                blacklistLoaded = true
            } catch (e: Exception) {
                // 失败不清空已有数据，下次进页面还能看到上次的
            } finally {
                _isLoadingBlacklist.value = false
            }
        }
    }

    fun loadMoreBlacklist() {
        if (_isLoadingBlacklist.value || isBlacklistEnd) return
        _isLoadingBlacklist.value = true
        viewModelScope.launch {
            try {
                val users = fetchBlacklistPage(blacklistPage)
                if (users.isEmpty()) {
                    isBlacklistEnd = true
                } else {
                    // 按 mid 去重：翻页期间如果刚好取消了拉黑，分页会错位
                    val existing = _blacklist.value.map { it.mid }.toHashSet()
                    _blacklist.value = _blacklist.value + users.filter { it.mid !in existing }
                    blacklistPage++
                }
            } catch (e: Exception) {
            } finally {
                _isLoadingBlacklist.value = false
            }
        }
    }

    /** 取消拉黑：接口成功才从列表里移除，失败就保持原样并返回 false。 */
    suspend fun unblock(mid: Long): Boolean {
        val code = runCatching { UserInfoApi.unblockUser(mid) }.getOrDefault(-1)
        if (code == 0) {
            _blacklist.value = _blacklist.value.filterNot { it.mid == mid }
            return true
        }
        return false
    }

    /**
     * 黑名单 = tagid 0 的关注分组，复用 FollowApi 已有的解析（返回 UserInfo）。
     * 以前这里自己手写 Gson 解析，既重复又容易踩 ApiResponse 的包装层。
     */
    private suspend fun fetchBlacklistPage(page: Int): List<BlacklistUser> =
        FollowApi.getFollowTagUsers(tagid = 0, page = page).map { user ->
            BlacklistUser(
                mid = user.mid,
                name = user.name,
                avatar = user.avatar,
                sign = user.sign
            )
        }
}

/** 黑名单里的一行：够画头像 + 名字 + 一句话签名就行，不引入完整 UserInfo。 */
data class BlacklistUser(
    val mid: Long,
    val name: String,
    val avatar: String,
    val sign: String = ""
)
