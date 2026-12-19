package com.qx.orbit.bili.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Undo
import com.qx.orbit.bili.presentation.miuix.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.ButtonDefaults
import com.qx.orbit.bili.presentation.miuix.Button
import com.qx.orbit.bili.presentation.miuix.EdgeButton
import androidx.wear.compose.material3.EdgeButtonDefaults
import androidx.wear.compose.material3.EdgeButtonSize
import com.qx.orbit.bili.presentation.miuix.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButtonDefaults
import com.qx.orbit.bili.presentation.miuix.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import com.qx.orbit.bili.presentation.miuix.MiuixScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.qx.orbit.bili.presentation.ui.components.WearLoadingIndicator
import com.qx.orbit.bili.data.api.EmoteRepository
import com.qx.orbit.bili.data.model.EmotePackage
import com.qx.orbit.bili.data.model.PrivateMessage
import com.qx.orbit.bili.data.model.displayText
import com.qx.orbit.bili.data.model.imageUrl
import com.qx.orbit.bili.data.remote.CookieManager
import com.qx.orbit.bili.presentation.ui.components.ImagePickerScreen
import com.qx.orbit.bili.presentation.ui.components.ImageViewerDialog
import com.qx.orbit.bili.presentation.ui.components.PrivateMessageBubble
import com.qx.orbit.bili.presentation.ui.components.RoundToast
import com.qx.orbit.bili.presentation.ui.components.WysActionMenu
import com.qx.orbit.bili.presentation.ui.components.WysActionMenuItem
import com.qx.orbit.bili.presentation.ui.components.WysTimeText
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.presentation.ui.components.rememberAdaptiveSurfaceTransformation
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import com.qx.orbit.bili.presentation.viewmodel.PrivateChatViewModel
import com.qx.orbit.bili.util.fixCoverUrl
import java.io.File
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Copy
import top.yukonga.miuix.kmp.icon.extended.Edit
import top.yukonga.miuix.kmp.icon.extended.Undo

@Composable
fun PrivateChatScreen(
    talkerId: Long,
    viewModel: PrivateChatViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    val emotePackages by EmoteRepository.packages.collectAsState()
    val emoteMap by EmoteRepository.emotes.collectAsState()
    val listState = rememberTransformingLazyColumnState()
    val configuration = LocalConfiguration.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val selfUid = CookieManager.getMid()
    val bubbleMaxWidth = (configuration.screenWidthDp.dp * 0.78f).coerceIn(132.dp, 196.dp)
    var showInput by remember { mutableStateOf(false) }
    // 长按某条消息后弹出的操作菜单
    var actionTarget by remember { mutableStateOf<PrivateMessage?>(null) }
    // 与评论区一致：点开任意一张，就能在这个查看器里左右滑看本次会话的所有图片
    var viewerState by remember { mutableStateOf<Pair<List<String>, Int>?>(null) }
    val sessionImageUrls = remember(state.messages) {
        state.messages.mapNotNull { message ->
            message.imageUrl().takeIf { it.isNotBlank() }?.fixCoverUrl()
        }
    }

    LaunchedEffect(talkerId) {
        viewModel.open(talkerId)
    }
    LaunchedEffect(Unit) {
        EmoteRepository.ensureLoaded(this)
    }
    // 只有「自己发的」或「本来就在底部」时才自动滚到底。
    // 第一次拉取整页历史时不滚（列表本来就是从最新一条开始排的），
    // 轮询带回来的新消息也不会把正在翻旧记录的人拽回底部。
    var lastAutoScrollKey by remember(talkerId) { mutableStateOf<String?>(null) }
    LaunchedEffect(state.messages.lastOrNull()?.stableKey()) {
        val newest = state.messages.lastOrNull() ?: return@LaunchedEffect
        val key = newest.stableKey()
        if (lastAutoScrollKey == null) {
            lastAutoScrollKey = key
            return@LaunchedEffect
        }
        lastAutoScrollKey = key
        val atBottom = listState.layoutInfo.visibleItems.firstOrNull()?.index in listOf(null, 0)
        if (newest.uid == selfUid || atBottom) {
            runCatching { listState.animateScrollToItem(0) }
        }
    }
    LaunchedEffect(state.sendErrorMessage) {
        state.sendErrorMessage?.let { message ->
            RoundToast.show(context, message)
            viewModel.clearSendError()
        }
    }

    viewerState?.let { (urls, index) ->
        ImageViewerDialog(
            imageUrls = urls,
            initialIndex = index,
            onDismiss = { viewerState = null }
        )
    }

    MiuixScaffold(
        timeText = { WysTimeText() },
        scrollState = listState,
        edgeButton = {
            val edgeButtonSize = EdgeButtonSize.Small
            EdgeButton(
                onClick = { showInput = true },
                buttonSize = edgeButtonSize,
                enabled = !state.isLoading && state.errorMessage == null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    iconColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Icon(
                    imageVector = MiuixIcons.Regular.Edit,
                    contentDescription = "输入私信",
                    modifier = Modifier.size(EdgeButtonDefaults.iconSizeFor(edgeButtonSize))
                )
            }
        },
        modifier = Modifier.fillMaxSize()
    ) { contentPadding ->
        when {
            state.isLoading && state.messages.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    WearLoadingIndicator(size = 28.dp)
                }
            }
            state.errorMessage != null && state.messages.isEmpty() -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Button(onClick = viewModel::retry) { Text("重试") }
                }
            }
            else -> {
                val displayMessages = state.messages.asReversed()
                TransformingLazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    reverseLayout = true,
                    contentPadding = contentPadding,
                    rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState),
                    overscrollEffect = null,
                ) {
                    item { Spacer(modifier = Modifier.height(56.dp)) }
                    if (displayMessages.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(120.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "暂无消息\n发条私信打个招呼吧",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                    itemsIndexed(
                        items = displayMessages,
                        key = { index, message -> message.stableKey(index) }
                    ) { index, message ->
                        PrivateMessageBubble(
                            message = message,
                            isMine = message.uid == selfUid,
                            maxWidth = bubbleMaxWidth,
                            emotes = emoteMap,
                            onImageClick = { url ->
                                val all = sessionImageUrls.ifEmpty { listOf(url) }
                                val index = all.indexOfFirst { it == url }.coerceAtLeast(0)
                                viewerState = all to index
                            },
                            onLongClick = {
                                val canRecall = message.uid == selfUid && message.msgId > 0L && !message.isPending
                                val canCopy = message.type == PrivateMessage.TYPE_TEXT
                                if (canRecall || canCopy) actionTarget = message
                            },
                            modifier = Modifier
                                .padding(vertical = 3.dp)
                                .animateItem()
                        )
                        if (index >= displayMessages.lastIndex - 2 &&
                            state.hasMore &&
                            !state.isLoadingOlder
                        ) {
                            LaunchedEffect(index) {
                                viewModel.loadOlder()
                            }
                        }
                    }
                    if (state.isLoadingOlder) {
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                WearLoadingIndicator(size = 20.dp)
                            }
                        }
                    }
                    item { Spacer(modifier = Modifier.height(contentPadding.calculateTopPadding())) }
                }
            }
        }
    }

    actionTarget?.let { target ->
        val items = buildList {
            if (target.uid == selfUid) {
                add(
                    WysActionMenuItem(label = "撤回", icon = MiuixIcons.Regular.Undo) {
                        viewModel.recall(target)
                    }
                )
            }
            if (target.type == PrivateMessage.TYPE_TEXT) {
                add(
                    WysActionMenuItem(label = "复制", icon = MiuixIcons.Regular.Copy) {
                        clipboard.setText(AnnotatedString(target.displayText()))
                        RoundToast.show(context, "已复制")
                    }
                )
            }
        }
        if (items.isEmpty()) {
            actionTarget = null
        } else {
            WysActionMenu(
                show = true,
                title = "消息操作",
                items = items,
                onDismissRequest = { actionTarget = null }
            )
        }
    }

    // 发送界面直接用评论区「发布评论」那一套版式
    PrivateChatComposer(
        visible = showInput,
        userName = state.user?.name?.ifBlank { null } ?: "用户 $talkerId",
        isSending = state.isSending,
        packages = emotePackages,
        onClose = { showInput = false },
        onSend = { text, images ->
            viewModel.send(text, images, onSuccess = { showInput = false })
        }
    )
}

private fun PrivateMessage.stableKey(index: Int = 0): String = when {
    msgSeqno > 0L -> "server_$msgSeqno"
    localId > 0L -> "local_$localId"
    msgId > 0L -> "id_$msgId"
    else -> "fallback_${uid}_${timestamp}_${type}_$index"
}
