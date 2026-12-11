package com.qx.orbit.bili.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qx.orbit.bili.data.api.MessageApi
import com.qx.orbit.bili.data.api.PrivateMsgApi
import com.qx.orbit.bili.data.api.UserInfoApi
import com.qx.orbit.bili.data.model.PrivateMsgSession
import com.qx.orbit.bili.data.model.UserInfo
import com.qx.orbit.bili.data.remote.CookieManager
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MessageCenterUiState(
    val unread: MessageApi.UnreadData = MessageApi.UnreadData(),
    val sessions: List<PrivateMsgSession> = emptyList(),
    val users: Map<Long, UserInfo> = emptyMap(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class MessageCenterViewModel : ViewModel() {
    private val _state = MutableStateFlow(MessageCenterUiState())
    val state: StateFlow<MessageCenterUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        if (_state.value.isLoading) return
        if (CookieManager.getMid() <= 0L) {
            _state.value = MessageCenterUiState(errorMessage = "登录后才能查看消息")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, errorMessage = null)
            try {
                val (unread, sessions) = coroutineScope {
                    val unreadRequest = async { MessageApi.getUnread() }
                    val sessionRequest = async { PrivateMsgApi.getSessionsList(30) }
                    unreadRequest.await() to sessionRequest.await()
                }
                val sortedSessions = sessions.sortedWith(
                    compareByDescending<PrivateMsgSession> { if (it.unread > 0) 1 else 0 }
                        .thenByDescending(PrivateMsgSession::timestamp)
                )
                val users = runCatching {
                    PrivateMsgApi.getUsersInfo(sortedSessions.map(PrivateMsgSession::talkerUid))
                }.getOrDefault(emptyMap())
                _state.value = MessageCenterUiState(
                    unread = unread,
                    sessions = sortedSessions,
                    users = users
                )
            } catch (error: Exception) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    errorMessage = error.message ?: "消息加载失败"
                )
            }
        }
    }

    /**
     * 会话排序：未读优先，其次时间倒序。
     *
     * 置顶功能已经移除，这里不再按 topTs 排序；服务端仍可能把 top_ts 带回来，
     * 但不参与展示，避免出现「明明没有置顶入口，会话却被顶到最前」的怪现象。
     */
    private fun sortSessions(sessions: List<PrivateMsgSession>): List<PrivateMsgSession> =
        sessions.sortedWith(
            compareByDescending<PrivateMsgSession> { it.unread > 0 }
                .thenByDescending(PrivateMsgSession::timestamp)
        )

    /**
     * 拉黑会话对方：调用关系接口 act=5。
     * 成功后把该会话从本地列表移除，避免继续显示在消息中心。
     */
    fun blockSession(session: PrivateMsgSession, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            try {
                val code = UserInfoApi.blockUser(session.talkerUid)
                if (code == 0) {
                    _state.value = _state.value.copy(
                        sessions = _state.value.sessions.filterNot { it.talkerUid == session.talkerUid },
                        users = _state.value.users - session.talkerUid
                    )
                    onResult(true, null)
                } else {
                    onResult(false, "拉黑失败（错误码 $code）")
                }
            } catch (error: Exception) {
                onResult(false, error.message ?: "拉黑失败")
            }
        }
    }

    /**
     * 一键已读：把所有有未读的私信会话都 ack 到最新一条。
     *
     * 只处理私信，不动回复/点赞/@ 那几类通知（那些没有批量已读接口，
     * 而且用户点「一键已读」时想清掉的通常就是私信红点）。
     *
     * 会话是并发 ack 的，单个失败不影响其它会话；最后统一重拉一次列表，
     * 让未读数以服务端为准，避免本地和服务端算的对不上。
     */
    fun markAllRead(onResult: (Boolean, String?) -> Unit) {
        val targets = _state.value.sessions.filter { it.unread > 0 }
        if (targets.isEmpty()) {
            onResult(true, null)
            return
        }
        viewModelScope.launch {
            var failed = 0
            coroutineScope {
                targets.map { session ->
                    async {
                        runCatching {
                            PrivateMsgApi.updateAck(
                                talkerId = session.talkerUid,
                                sessionType = session.sessionType,
                                ackSeqno = session.lastMsgSeqno
                            )
                        }.onFailure { failed++ }
                    }
                }.forEach { it.await() }
            }
            // 本地先把未读清零，界面立刻有反馈；随后重拉用服务端数据校正。
            // 这里不能直接调 refresh()：它开头有 isLoading 就去重，万一此时正在拉列表会被跳过。
            _state.value = _state.value.copy(
                isLoading = false,
                sessions = _state.value.sessions.map { session ->
                    if (session.unread > 0) session.copy(unread = 0) else session
                }
            )
            refresh()
            if (failed == 0) {
                onResult(true, null)
            } else {
                onResult(false, "有 $failed 个会话标记失败")
            }
        }
    }
}
