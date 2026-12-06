package com.qx.orbit.bili.presentation.announce

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qx.orbit.bili.BuildConfig
import com.qx.orbit.bili.data.announce.Announcement
import com.qx.orbit.bili.data.announce.AnnouncementFile
import com.qx.orbit.bili.data.announce.GitHubRelease
import com.qx.orbit.bili.data.announce.GiteeRepo
import com.qx.orbit.bili.data.announce.ReleaseInfo
import com.qx.orbit.bili.data.announce.UpdateApi
import com.qx.orbit.bili.data.remote.GsonConfig
import com.qx.orbit.bili.util.AppConfig
import com.google.gson.reflect.TypeToken
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class UpdatePhase {
    IDLE, CHECKING, UP_TO_DATE, AVAILABLE,
    /** 正在下载 */
    DOWNLOADING,
    /** 用户点了暂停，.part 文件还在，可以继续 */
    PAUSED,
    /** 下载完成，可以安装 */
    READY,
    FAILED, INSTALLING
}

data class UpdateUiState(
    val phase: UpdatePhase = UpdatePhase.IDLE,
    val info: ReleaseInfo? = null,
    val downloaded: Long = 0L,
    val total: Long = 0L,
    val message: String? = null,
    /** 这次检查实际读到的数据来源（GitHub API / update.json），方便排查。 */
    val source: String = "",
    /** 这次检查的时间戳（毫秒），0 表示还没检查过。 */
    val checkedAt: Long = 0L,
    /** 这次可选的下载入口，固定为 Gitee 与 GitHub 两条。 */
    val entries: List<GitHubRelease.Entry> = emptyList(),
    /** 这次下载用的镜像域名；空串表示直接用 GitHub 官方地址 */
    val selectedMirror: String = ""
) {
    val progress: Float
        get() = when {
            total > 0 -> (downloaded.toFloat() / total).coerceIn(0f, 1f)
            else -> 0f
        }

    /** 下载弹窗是否应该显示 */
    val downloading: Boolean
        get() = phase == UpdatePhase.DOWNLOADING || phase == UpdatePhase.PAUSED || phase == UpdatePhase.READY
}

class UpdateViewModel : ViewModel() {
    private val _state = MutableStateFlow(UpdateUiState())
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    private var apkFile: File? = null
    private var downloadJob: Job? = null

    fun check() {
        if (_state.value.phase == UpdatePhase.CHECKING || _state.value.downloading) return
        _state.value = _state.value.copy(phase = UpdatePhase.CHECKING, message = null)
        viewModelScope.launch {
            val result = UpdateApi.fetchLatest()
            val checked = result.getOrNull()
            // 发现新版本时顺手把更新公告补发一次（已发过的会跳过），
            // 保证「每次更新都有公告」这条线不依赖人工操作。
            if (checked != null && UpdateApi.isNewer(checked.info)) {
                publishUpdateAnnouncement(checked.info, checked.checkedAt)
            }
            _state.value = when {
                checked == null -> _state.value.copy(
                    phase = UpdatePhase.FAILED,
                    message = result.exceptionOrNull()?.message ?: "检查更新失败",
                    checkedAt = System.currentTimeMillis()
                )
                UpdateApi.isNewer(checked.info) -> _state.value.copy(
                    phase = UpdatePhase.AVAILABLE,
                    info = checked.info,
                    source = checked.source,
                    checkedAt = checked.checkedAt
                )
                else -> _state.value.copy(
                    phase = UpdatePhase.UP_TO_DATE,
                    info = checked.info,
                    source = checked.source,
                    checkedAt = checked.checkedAt
                )
            }
            // 有新版才列出下载入口；不做测速，直接给两个固定选项
            if (_state.value.phase == UpdatePhase.AVAILABLE) {
                val info = _state.value.info
                _state.value = _state.value.copy(
                    entries = info?.let { GitHubRelease.entriesFor(it) }.orEmpty()
                )
            }
        }
    }

    /**
     * 用指定入口开始下载；[mirrorHost] 为空则按默认顺序（官方优先）。
     *
     * 顺序是「选中的入口 → 其它入口（官方、两个反代、Gitee）」，
     * 前一个失败自动换下一个，不至于因为某个站抽风就完全下不了。
     */
    fun download(context: Context, mirrorHost: String) {
        val info = _state.value.info ?: return
        if (_state.value.phase == UpdatePhase.DOWNLOADING) return

        val appContext = context.applicationContext
        val all = GitHubRelease.entriesFor(info)
        val candidates = buildList {
            all.firstOrNull { it.host == mirrorHost }?.let { add(it.url) }
            all.filter { it.host != mirrorHost }.forEach { add(it.url) }
        }.distinct()

        // 续传的起点：.part 里已经有了多少字节
        val already = UpdateApi.downloadedBytes(appContext, info.versionName)
        _state.value = _state.value.copy(
            phase = UpdatePhase.DOWNLOADING,
            selectedMirror = mirrorHost,
            downloaded = already,
            total = if (info.apkSize > 0) info.apkSize else _state.value.total,
            message = null
        )

        downloadJob = viewModelScope.launch {
            var lastError: Exception? = null
            for (url in candidates) {
                val result = UpdateApi.download(appContext, info, url) { downloaded, total ->
                    if (_state.value.phase == UpdatePhase.DOWNLOADING) {
                        _state.value = _state.value.copy(
                            downloaded = downloaded,
                            total = if (total > 0) total else info.apkSize
                        )
                    }
                }
                if (result.isSuccess) {
                    apkFile = result.getOrThrow().file
                    _state.value = _state.value.copy(
                        phase = UpdatePhase.READY,
                        downloaded = _state.value.total,
                        total = _state.value.total
                    )
                    return@launch
                }
                lastError = result.exceptionOrNull() as? Exception
            }
            _state.value = _state.value.copy(
                phase = UpdatePhase.FAILED,
                message = lastError?.message ?: "下载失败"
            )
        }
    }

    /** 暂停：取消协程，.part 保留，回到 AVAILABLE 之上的暂停态。 */
    fun pauseDownload(context: Context) {
        val version = _state.value.info?.versionName.orEmpty()
        downloadJob?.cancel()
        downloadJob = null
        _state.value = _state.value.copy(
            phase = UpdatePhase.PAUSED,
            downloaded = UpdateApi.downloadedBytes(context.applicationContext, version),
            message = "已暂停"
        )
    }

    /** 继续：从 .part 已有的字节往后接着下。 */
    fun resumeDownload(context: Context) {
        download(context, _state.value.selectedMirror)
    }

    /** 彻底放弃这次下载：删掉 .part，回到「发现新版本」。 */
    fun cancelDownload(context: Context) {
        downloadJob?.cancel()
        downloadJob = null
        val version = _state.value.info?.versionName.orEmpty()
        runCatching { UpdateApi.partFile(context.applicationContext, version).delete() }
        if (_state.value.downloading) {
            _state.value = _state.value.copy(
                phase = UpdatePhase.AVAILABLE,
                downloaded = 0L,
                total = 0L,
                message = "已取消下载"
            )
        }
    }

    /** 调起系统安装器，全程在应用内完成，不需要外部浏览器。 */
    fun install(context: Context) {
        val file = apkFile ?: return
        val result = runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.update.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
        _state.value = if (result.isSuccess) {
            _state.value.copy(phase = UpdatePhase.INSTALLING)
        } else {
            _state.value.copy(phase = UpdatePhase.FAILED, message = "无法调起安装器：请允许「安装未知应用」")
        }
    }

    fun reset() {
        downloadJob?.cancel()
        downloadJob = null
        _state.value = UpdateUiState()
    }

    /**
     * 把「新版本已发布」写进 Gitee 仓库的 announcements.json（站内公告仍然走 Gitee）。
     *
     * 幂等：公告 id 固定为 `release-<versionName>`，仓库里已有同 id 就什么都不做，
     * 所以每次检查更新都可以无脑调一遍，不会刷屏。写入需要发布令牌，
     * 没配令牌时静默跳过（不影响正常的更新检测）。
     */
    private suspend fun publishUpdateAnnouncement(info: ReleaseInfo, now: Long) {
        if (info.versionName.isBlank()) return
        val id = "release-${info.versionName}"
        val existing = runCatching {
            GiteeRepo.readJson(AppConfig.ANNOUNCE_FILE)
        }.getOrNull()
        val items = runCatching {
            if (existing == null) emptyList()
            else {
                val type = object : TypeToken<AnnouncementFile>() {}.type
                GsonConfig.gson.fromJson<AnnouncementFile>(existing, type)?.items ?: emptyList()
            }
        }.getOrDefault(emptyList())
        if (items.any { it.id == id }) return

        val stamp = dateStamp(now)
        val fresh = Announcement(
            id = id,
            title = "Orbit-Next ${info.versionName} 已发布",
            content = buildString {
                append("新版本 ${info.versionName}（versionCode ${info.versionCode}）")
                append(if (info.apkSize > 0) " · ${UpdateApi.formatSize(info.apkSize)}" else "")
                append(" 已上线。")
                if (info.changelog.isNotBlank()) {
                    append("\n\n更新内容：\n")
                    append(info.changelog.trim())
                }
                append("\n\n在「关于 → 检查更新」里可以直接下载安装。")
            },
            date = stamp,
            /* 固定在公告列表顶部，方便用户一眼看到这次更新改了什么 */
            pinned = true,
            level = Announcement.LEVEL_UPDATE
        )
        val merged = AnnouncementFile(
            version = 1,
            updatedAt = stamp,
            items = (listOf(fresh) + items)
        )
        val json = GsonConfig.gson.toJson(merged)
        runCatching { GiteeRepo.writeFile(AppConfig.ANNOUNCE_FILE, json, "chore: 公告 · ${info.versionName}") }
    }

    private fun dateStamp(millis: Long): String {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = millis }
        return "%04d-%02d-%02d %02d:%02d:%02d".format(
            cal.get(java.util.Calendar.YEAR),
            cal.get(java.util.Calendar.MONTH) + 1,
            cal.get(java.util.Calendar.DAY_OF_MONTH),
            cal.get(java.util.Calendar.HOUR_OF_DAY),
            cal.get(java.util.Calendar.MINUTE),
            cal.get(java.util.Calendar.SECOND)
        )
    }

    companion object {
        fun currentVersionText(): String = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

        fun deviceLabel(): String {
            val abi = UpdateApi.deviceAbi()
            return "${Build.MODEL} · $abi"
        }

        fun openUrl(context: Context, url: String) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        }
    }
}
