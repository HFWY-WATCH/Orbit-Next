package com.qx.orbit.bili.data.announce

import android.content.Context
import android.util.Log
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import com.qx.orbit.bili.BuildConfig
import com.qx.orbit.bili.data.remote.GsonConfig
import com.qx.orbit.bili.util.AppConfig
import com.qx.orbit.bili.util.SharedPreferencesUtil
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 公告中心：从公告站拉取公告、维护已读状态。
 *
 * 读取顺序：公告站 API（首选）→ Gitee 仓库 raw（站点不可用时的兜底）。
 * 写入仍然走仓库 —— 公告台发完公告，公告站回源时自然就能读到。
 *
 * 所有方法都是幂等且可并发调用的，内部用锁串行化写入。
 */
object AnnouncementRepository {
    private const val TAG = "AnnouncementRepo"
    private const val KEY_READ_IDS = "announce_read_ids"

    private val mutex = Mutex()

    private val _items = MutableStateFlow<List<Announcement>>(emptyList())
    val items: StateFlow<List<Announcement>> = _items.asStateFlow()

    private val _unread = MutableStateFlow<List<Announcement>>(emptyList())
    val unread: StateFlow<List<Announcement>> = _unread.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val readIds = linkedSetOf<String>()

    private var inited = false

    /** 首次进入应用时调用：确保已读记录已加载。 */
    fun init(context: Context) {
        if (inited) return
        inited = true
        runCatching {
            val raw = SharedPreferencesUtil.getString(KEY_READ_IDS, "")
            readIds.clear()
            if (raw.isNotBlank()) readIds += raw.split(",").filter { it.isNotBlank() }
        }
    }

    fun isRead(id: String): Boolean = id in readIds

    /** 排序：置顶优先，其次按发布时间倒序。 */
    private fun sort(list: List<Announcement>): List<Announcement> =
        list.sortedWith(compareByDescending<Announcement> { it.pinned }.thenByDescending { parseDate(it.date) })

    /**
     * 先读公告站，站点不可用时回退仓库。
     *
     * 站点返回 502 或网关的 HTML 页面时不能当成「没有公告」——
     * 一定要确认结构里有 items 数组才算有效响应，否则该走兜底。
     */
    private suspend fun fetchRemote(): JsonElement? {
        val text = runCatching { GiteeRepo.readText(AppConfig.ANNOUNCEMENTS_URL) }.getOrNull()
        if (!text.isNullOrBlank() && !text.trimStart().startsWith("<")) {
            val parsed = runCatching { JsonParser.parseString(text) }.getOrNull()
            val usable = parsed != null && when {
                parsed.isJsonArray -> true
                parsed.isJsonObject -> parsed.asJsonObject.has("items")
                else -> false
            }
            if (usable) {
                Log.d(TAG, "公告来自公告站")
                return parsed
            }
        }
        Log.w(TAG, "公告站不可用，回退 Gitee 仓库")
        return GiteeRepo.readJson(AppConfig.ANNOUNCE_FILE)
    }

    /**
     * 从公告站拉取最新公告。
     * @return 是否成功（失败时保留旧数据）
     */
    suspend fun refresh(context: Context): Boolean = mutex.withLock {
        init(context)
        val element = fetchRemote()
        if (element == null) {
            _error.value = "公告拉取失败，请检查网络"
            return@withLock false
        }
        val parsed = runCatching {
            val type = object : TypeToken<AnnouncementFile>() {}.type
            GsonConfig.gson.fromJson<AnnouncementFile>(element, type)
        }.getOrNull()
        val list = parsed?.items ?: runCatching {
            val type = object : TypeToken<List<Announcement>>() {}.type
            GsonConfig.gson.fromJson<List<Announcement>>(element, type)
        }.getOrNull() ?: emptyList()

        val valid = list.filter { it.id.isNotBlank() && it.title.isNotBlank() }
        _items.value = sort(valid)
        recomputeUnread()
        _error.value = null
        Log.d(TAG, "刷新公告成功，共 ${valid.size} 条，未读 ${_unread.value.size} 条")
        true
    }

    /** 标记已读（会立即持久化，重启后依然有效）。 */
    fun markRead(context: Context, id: String) {
        init(context)
        if (id.isBlank() || !readIds.add(id)) return
        persist()
        recomputeUnread()
    }

    fun markAllRead(context: Context) {
        init(context)
        var changed = false
        _items.value.forEach { if (readIds.add(it.id)) changed = true }
        if (changed) {
            persist()
            recomputeUnread()
        }
    }

    /** 清空已读记录（用于测试「首次进入弹窗」）。 */
    fun clearRead(context: Context) {
        init(context)
        readIds.clear()
        persist()
        recomputeUnread()
    }

    private fun persist() {
        runCatching {
            SharedPreferencesUtil.putString(KEY_READ_IDS, readIds.joinToString(","))
        }
    }

    private fun recomputeUnread() {
        _unread.value = _items.value.filter { it.id !in readIds }
    }

    // ===== 发布（公告台用） =====

    data class Draft(
        var id: String = "",
        var title: String = "",
        var content: String = "",
        var pinned: Boolean = false,
        var level: String = Announcement.LEVEL_INFO,
        var date: String = ""
    )

    suspend fun publish(context: Context, draft: Draft): Result<Unit> = mutex.withLock {
        if (draft.title.isBlank()) {
            return@withLock Result.failure(IllegalArgumentException("标题不能为空"))
        }
        if (draft.content.isBlank()) {
            return@withLock Result.failure(IllegalArgumentException("内容不能为空"))
        }
        // 基于远端最新版本合并，避免覆盖别人刚发的公告
        val remote = GiteeRepo.readJson(AppConfig.ANNOUNCE_FILE) ?: JsonArray()
        val existing = parseItems(remote)
        val item = Announcement(
            id = draft.id.ifBlank { "ann-${System.currentTimeMillis()}" },
            title = draft.title.trim(),
            content = draft.content.trim(),
            date = draft.date.ifBlank { nowString() },
            pinned = draft.pinned,
            author = GiteeRepo.PUBLISHER,
            level = draft.level
        )
        val merged = sort(existing.filter { it.id != item.id } + item)
        val payload = JsonObject().apply {
            addProperty("version", 1)
            addProperty("updated_at", nowString())
            add("items", GsonConfig.gson.toJsonTree(merged))
        }
        val result = GiteeRepo.writeFile(
            path = AppConfig.ANNOUNCE_FILE,
            content = GsonConfig.gson.newBuilder().setPrettyPrinting().create().toJson(payload),
            message = "公告: ${item.title}"
        )
        if (result.isSuccess) {
            _items.value = merged
            recomputeUnread()
            _error.value = null
        }
        result
    }

    suspend fun deleteAnnouncement(id: String): Result<Unit> = mutex.withLock {
        val remote = GiteeRepo.readJson(AppConfig.ANNOUNCE_FILE) ?: JsonArray()
        val existing = parseItems(remote)
        val merged = existing.filter { it.id != id }
        if (merged.size == existing.size) {
            return@withLock Result.failure(IllegalStateException("公告不存在"))
        }
        val payload = JsonObject().apply {
            addProperty("version", 1)
            addProperty("updated_at", nowString())
            add("items", GsonConfig.gson.toJsonTree(merged))
        }
        val result = GiteeRepo.writeFile(
            path = AppConfig.ANNOUNCE_FILE,
            content = GsonConfig.gson.newBuilder().setPrettyPrinting().create().toJson(payload),
            message = "删除公告: $id"
        )
        if (result.isSuccess) {
            _items.value = sort(merged)
            recomputeUnread()
        }
        result
    }

    private fun parseItems(element: com.google.gson.JsonElement): List<Announcement> {
        return runCatching {
            if (element.isJsonArray) {
                val type = object : TypeToken<List<Announcement>>() {}.type
                GsonConfig.gson.fromJson<List<Announcement>>(element, type) ?: emptyList()
            } else {
                val type = object : TypeToken<AnnouncementFile>() {}.type
                GsonConfig.gson.fromJson<AnnouncementFile>(element, type)?.items ?: emptyList()
            }
        }.getOrElse {
            Log.w(TAG, "解析远端公告失败: ${it.message}")
            emptyList()
        }.filter { it.id.isNotBlank() && it.title.isNotBlank() }
    }

    // ===== 工具 =====

    private val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA)

    fun nowString(): String = formatter.format(Date())

    fun parseDate(date: String): Long = runCatching { formatter.parse(date)?.time ?: 0L }.getOrDefault(0L)

    fun formatRelative(date: String): String {
        val time = parseDate(date)
        if (time <= 0L) return date
        val diff = System.currentTimeMillis() - time
        return when {
            diff < 0 -> date
            diff < 60_000L -> "刚刚"
            diff < 3_600_000L -> "${diff / 60_000L} 分钟前"
            diff < 86_400_000L -> "${diff / 3_600_000L} 小时前"
            diff < 7 * 86_400_000L -> "${diff / 86_400_000L} 天前"
            else -> date.take(10)
        }
    }
}
