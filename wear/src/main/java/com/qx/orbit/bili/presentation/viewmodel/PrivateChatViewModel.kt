package com.qx.orbit.bili.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.JsonObject
import com.qx.orbit.bili.data.api.DynamicApi
import com.qx.orbit.bili.data.api.PrivateMsgApi
import com.qx.orbit.bili.data.model.PrivateMessage
import com.qx.orbit.bili.data.model.UserInfo
import com.qx.orbit.bili.data.model.displayText
import com.qx.orbit.bili.data.remote.CookieManager
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class PrivateChatUiState(
    val talkerId: Long = 0L,
    val user: UserInfo? = null,
    val messages: List<PrivateMessage> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingOlder: Boolean = false,
    val isSending: Boolean = false,
    val hasMore: Boolean = false,
    val errorMessage: String? = null,
    val sendErrorMessage: String? = null
)

class PrivateChatViewModel : ViewModel() {
    private val _state = MutableStateFlow(PrivateChatUiState())
    val state: StateFlow<PrivateChatUiState> = _state.asStateFlow()

    private var refreshJob: Job? = null

    fun open(talkerId: Long) {
        if (talkerId <= 0L || (_state.value.talkerId == talkerId && _state.value.messages.isNotEmpty())) return
        refreshJob?.cancel()
        // 先用路由带过来的信息占位，等接口回来再补全，避免顶部标题长时间是「用户 12345」
        val seed = userCache[talkerId]
        _state.value = PrivateChatUiState(talkerId = talkerId, user = seed, isLoading = true)
        viewModelScope.launch {
            try {
                val page = PrivateMsgApi.getPrivateMsgPage(talkerId, INITIAL_PAGE_SIZE, 0L, 0L)
                // 期间用户可能已经切到别的会话，旧请求回来不要覆盖新会话
                if (_state.value.talkerId != talkerId) return@launch
                _state.value = _state.value.copy(
                    user = _state.value.user ?: userCache[talkerId],
                    messages = page.messages.reversed().deduplicated(),
                    isLoading = false,
                    hasMore = page.hasMore
                )
                // 用户资料单独一条协程去补，别拖慢会话首屏
                launch {
                    val user = runCatching { PrivateMsgApi.getUsersInfo(listOf(talkerId))[talkerId] }.getOrNull()
                    if (user != null) {
                        userCache[talkerId] = user
                        if (_state.value.talkerId == talkerId) {
                            _state.value = _state.value.copy(user = user)
                        }
                    }
                }
                launch { runCatching { PrivateMsgApi.updateAck(talkerId, 1, 0L) } }
                startRefreshLoop(talkerId)
            } catch (error: Exception) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    errorMessage = error.message ?: "聊天记录加载失败"
                )
            }
        }
    }

    /** 进入会话前从个人中心等入口预置的用户资料，省掉一次 cards 请求 */
    fun seedUser(user: UserInfo?) = Companion.seedUser(user)

    fun retry() {
        val talkerId = _state.value.talkerId
        _state.value = PrivateChatUiState(talkerId = talkerId)
        open(talkerId)
    }

    fun loadOlder() {
        val current = _state.value
        if (current.isLoading || current.isLoadingOlder || !current.hasMore) return
        val oldestSeqno = current.messages.firstOrNull { it.msgSeqno > 0L }?.msgSeqno ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoadingOlder = true)
            try {
                val page = PrivateMsgApi.getPrivateMsgPage(
                    current.talkerId,
                    HISTORY_PAGE_SIZE,
                    0L,
                    oldestSeqno
                )
                val older = page.messages.reversed()
                _state.value = _state.value.copy(
                    messages = (older + _state.value.messages).deduplicated(),
                    isLoadingOlder = false,
                    hasMore = page.hasMore
                )
            } catch (error: Exception) {
                _state.value = _state.value.copy(
                    isLoadingOlder = false,
                    errorMessage = error.message ?: "更多消息加载失败"
                )
            }
        }
    }

    /**
     * 发送一条消息。文字和图片可以同时带：
     * 先发文字（一条文本消息），再逐张上传并发图片消息，跟客户端行为一致。
     */
    fun send(
        text: String,
        images: List<File> = emptyList(),
        onSuccess: () -> Unit,
        keepInput: Boolean = false
    ) {
        val messageText = text.trim()
        val current = _state.value
        val selfUid = CookieManager.getMid()
        if ((messageText.isEmpty() && images.isEmpty()) || current.isSending || selfUid <= 0L) return

        val timestamp = System.currentTimeMillis() / 1000L
        val textLocalId = System.nanoTime()
        val imageLocalIds = images.indices.map { textLocalId + it + 1 }

        val pendingMessages = buildList {
            if (messageText.isNotEmpty()) {
                add(
                    PrivateMessage(
                        content = JsonObject().apply { addProperty("content", messageText) },
                        type = PrivateMessage.TYPE_TEXT,
                        timestamp = timestamp,
                        uid = selfUid,
                        localId = textLocalId,
                        isPending = true
                    )
                )
            }
            images.forEachIndexed { index, file ->
                add(
                    PrivateMessage(
                        content = JsonObject().apply { addProperty("url", file.toURI().toString()) },
                        type = PrivateMessage.TYPE_PIC,
                        timestamp = timestamp,
                        uid = selfUid,
                        localId = imageLocalIds[index],
                        isPending = true
                    )
                )
            }
        }
        val pendingIds = mutableSetOf(textLocalId).apply { addAll(imageLocalIds) }

        _state.value = current.copy(
            messages = current.messages + pendingMessages,
            isSending = true,
            sendErrorMessage = null
        )

        viewModelScope.launch {
            try {
                if (messageText.isNotEmpty()) {
                    PrivateMsgApi.sendMsg(
                        senderUid = selfUid,
                        receiverUid = current.talkerId,
                        msgType = PrivateMessage.TYPE_TEXT,
                        timestamp = timestamp,
                        content = JsonObject().apply { addProperty("content", messageText) }.toString()
                    )
                }
                images.forEach { file ->
                    val uploaded = withContext(Dispatchers.IO) { DynamicApi.uploadImageBFSOrThrow(file) }
                    val picContent = JsonObject().apply {
                        addProperty("url", uploaded.image_url)
                        addProperty("width", uploaded.image_width)
                        addProperty("height", uploaded.image_height)
                        addProperty("fileSize", uploaded.img_size)
                        addProperty("original", 1)
                    }
                    PrivateMsgApi.sendMsg(
                        senderUid = selfUid,
                        receiverUid = current.talkerId,
                        msgType = PrivateMessage.TYPE_PIC,
                        timestamp = System.currentTimeMillis() / 1000L,
                        content = picContent.toString()
                    )
                }
                _state.value = _state.value.copy(
                    messages = _state.value.messages.map { message ->
                        if (message.localId in pendingIds) message.copy(isPending = false) else message
                    },
                    isSending = false
                )
                // 连续发表情时不关输入页，让用户接着点
                if (!keepInput) onSuccess()
                delay(SEND_REFRESH_DELAY_MILLIS)
                refreshNewer(current.talkerId)
            } catch (error: Exception) {
                _state.value = _state.value.copy(
                    messages = _state.value.messages.filterNot { it.localId in pendingIds },
                    isSending = false,
                    sendErrorMessage = error.message ?: "发送失败"
                )
            }
        }
    }

    fun clearSendError() {
        _state.value = _state.value.copy(sendErrorMessage = null)
    }

    /** 撤回一条自己发出的消息；成功后本地把这条换成「已撤回」样式 */
    fun recall(message: PrivateMessage) {
        val talkerId = _state.value.talkerId
        if (talkerId <= 0L || message.msgId <= 0L || message.isPending) {
            _state.value = _state.value.copy(sendErrorMessage = "这条消息暂时不能撤回")
            return
        }
        viewModelScope.launch {
            try {
                PrivateMsgApi.revokeMsg(talkerId = talkerId, msgKey = message.msgId)
                _state.value = _state.value.copy(
                    messages = _state.value.messages.map { item ->
                        if (item.msgId == message.msgId) {
                            item.copy(type = PrivateMessage.TYPE_RETRACT)
                        } else {
                            item
                        }
                    },
                    sendErrorMessage = null
                )
            } catch (error: Exception) {
                _state.value = _state.value.copy(
                    sendErrorMessage = error.message ?: "撤回失败"
                )
            }
        }
    }

    private fun startRefreshLoop(talkerId: Long) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            while (isActive) {
                delay(REFRESH_INTERVAL_MILLIS)
                runCatching { refreshNewer(talkerId) }
            }
        }
    }

    /**
     * 页面销毁时一定要停轮询。
     *
     * viewModelScope 本身会随 ViewModel 取消，但 refreshJob 里每一轮都会发请求，
     * 如果页面被反复压栈（同一个人主页连点几次「私信」），几个 ViewModel 各跑一条
     * 15 秒轮询，内存和连接数会一路涨。显式 cancel 一次，退出即干净。
     */
    override fun onCleared() {
        refreshJob?.cancel()
        refreshJob = null
        super.onCleared()
    }

    private suspend fun refreshNewer(talkerId: Long) {
        if (_state.value.talkerId != talkerId || _state.value.isLoading) return
        val latestSeqno = _state.value.messages.lastOrNull { it.msgSeqno > 0L }?.msgSeqno ?: 0L
        val page = PrivateMsgApi.getPrivateMsgPage(talkerId, INITIAL_PAGE_SIZE, latestSeqno, 0L)
        val incoming = page.messages.reversed()
        if (incoming.isNotEmpty()) {
            _state.value = _state.value.copy(
                messages = mergeIncoming(_state.value.messages, incoming)
            )
            runCatching { PrivateMsgApi.updateAck(talkerId, 1, 0L) }
        }
    }
    private fun mergeIncoming(
        current: List<PrivateMessage>,
        incoming: List<PrivateMessage>
    ): List<PrivateMessage> {
        val merged = current.toMutableList()
        incoming.forEach { serverMessage ->
            if (serverMessage.msgSeqno > 0L && merged.any { it.msgSeqno == serverMessage.msgSeqno }) {
                return@forEach
            }
            val localIndex = merged.indexOfFirst { localMessage ->
                localMessage.localId > 0L &&
                    localMessage.uid == serverMessage.uid &&
                    localMessage.type == serverMessage.type &&
                    localMessage.displayText() == serverMessage.displayText() &&
                    abs(localMessage.timestamp - serverMessage.timestamp) <= LOCAL_MATCH_WINDOW_SECONDS
            }
            if (localIndex >= 0) merged[localIndex] = serverMessage else merged += serverMessage
        }
        return merged.deduplicated()
    }

    /**
     * 去重。
     *
     * 三个 id 各管一段：seqno 是服务端序号，localId 是本地乐观消息，
     * msgId 是消息本身的 id。三条都要查 —— 只查前两个的话，两条 seqno/localId
     * 都为 0、msgId 相同的消息会同时留下，列表那边拿 msgId 当 LazyColumn 的 key，
     * 直接抛 "Key was already used" 把私信页带崩。反复进出会话时轮询合并最容易撞上。
     */
    private fun List<PrivateMessage>.deduplicated(): List<PrivateMessage> {
        val seenSeqnos = hashSetOf<Long>()
        val seenLocalIds = hashSetOf<Long>()
        val seenMsgIds = hashSetOf<Long>()
        return filter { message ->
            when {
                message.msgSeqno > 0L -> seenSeqnos.add(message.msgSeqno)
                message.localId > 0L -> seenLocalIds.add(message.localId)
                message.msgId > 0L -> seenMsgIds.add(message.msgId)
                else -> true
            }
        }
    }

    companion object {
        private const val INITIAL_PAGE_SIZE = 50
        private const val HISTORY_PAGE_SIZE = 20
        private const val REFRESH_INTERVAL_MILLIS = 15_000L
        private const val SEND_REFRESH_DELAY_MILLIS = 600L
        private const val LOCAL_MATCH_WINDOW_SECONDS = 10L

        /** 会话对方资料缓存，从个人中心 / 消息中心进来时直接复用 */
        private val userCache = object : LinkedHashMap<Long, UserInfo>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, UserInfo>?): Boolean =
                size > 32
        }

        /** 静态入口：在别的页面拿到完整用户资料后先塞进来，进会话就是现成的 */
        fun seedUser(user: UserInfo?) {
            if (user == null || user.mid <= 0L) return
            userCache[user.mid] = user
        }
    }
}
