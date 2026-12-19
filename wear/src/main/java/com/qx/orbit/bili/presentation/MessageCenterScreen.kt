package com.qx.orbit.bili.presentation

import androidx.wear.compose.material3.RevealDirection
import androidx.wear.compose.material3.RevealValue
import androidx.wear.compose.material3.SwipeToReveal
import androidx.wear.compose.material3.rememberRevealState
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Settings
import androidx.wear.compose.material3.Dialog
import com.qx.orbit.bili.presentation.miuix.IconButton
import androidx.wear.compose.material3.IconButtonDefaults
import com.qx.orbit.bili.presentation.miuix.SwitchButton
import androidx.compose.ui.text.style.TextOverflow
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.util.SharedPreferencesUtil
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import com.qx.orbit.bili.presentation.miuix.Button
import androidx.wear.compose.material3.ButtonDefaults
import com.qx.orbit.bili.presentation.miuix.CircularProgressIndicator
import androidx.wear.compose.material3.Icon
import com.qx.orbit.bili.presentation.miuix.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import com.qx.orbit.bili.presentation.miuix.MiuixScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import com.qx.orbit.bili.presentation.ui.components.WearLoadingIndicator
import com.qx.orbit.bili.data.api.EmoteRepository
import com.qx.orbit.bili.data.model.PrivateMsgSession
import com.qx.orbit.bili.presentation.ui.components.PrivateSessionCard
import com.qx.orbit.bili.presentation.ui.components.SESSION_ROW_HEIGHT
import com.qx.orbit.bili.presentation.ui.components.RoundToast
import com.qx.orbit.bili.presentation.ui.components.UnreadBadge
import com.qx.orbit.bili.presentation.ui.components.WysAlertDialog
import com.qx.orbit.bili.presentation.ui.components.WysTimeText
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.presentation.ui.components.rememberAdaptiveSurfaceTransformation
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import com.qx.orbit.bili.presentation.viewmodel.MessageCenterViewModel
import com.qx.orbit.bili.presentation.viewmodel.NotificationType
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Email
import top.yukonga.miuix.kmp.icon.extended.FavoritesFill
import top.yukonga.miuix.kmp.icon.extended.Messages
import top.yukonga.miuix.kmp.icon.extended.Ok
import top.yukonga.miuix.kmp.icon.extended.Refresh
import top.yukonga.miuix.kmp.icon.extended.Settings

/** 只看未读会话：列表里隐藏已读。 */
internal const val PREF_MSG_UNREAD_ONLY = "message_center_unread_only"

/** 隐藏消息内容：摘要显示「···」。 */
internal const val PREF_MSG_HIDE_CONTENT = "message_center_hide_content"

@Composable
fun MessageCenterScreen(
    navController: NavController,
    viewModel: MessageCenterViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    val emoteMap by EmoteRepository.emotes.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val context = LocalContext.current
    // 左滑拉黑：先弹确认框，确认后才真正拉黑
    var sessionToBlock by remember { mutableStateOf<PrivateMsgSession?>(null) }
    // 一键已读同样要二次确认：误触一下把红点全清了很难受
    var showMarkAllReadConfirm by remember { mutableStateOf(false) }
    var showMessageSettings by remember { mutableStateOf(false) }
    var markingAllRead by remember { mutableStateOf(false) }
    // 有任何未读（私信会话或四类通知）时，「一键已读」才可点
    val hasUnread = state.sessions.any { it.unread > 0 } ||
        state.unread.reply > 0 || state.unread.like > 0 ||
        state.unread.at > 0 || state.unread.system > 0
    // 这两个开关在「消息设置」里改，改完立刻反映到列表上，所以在这里读而不是在弹窗里闭包
    var unreadOnly by remember {
        mutableStateOf(SharedPreferencesUtil.getBoolean(PREF_MSG_UNREAD_ONLY, false))
    }
    var hideContent by remember {
        mutableStateOf(SharedPreferencesUtil.getBoolean(PREF_MSG_HIDE_CONTENT, false))
    }
    val visibleSessions = remember(state.sessions, unreadOnly) {
        if (unreadOnly) state.sessions.filter { it.unread > 0 } else state.sessions
    }

    LaunchedEffect(Unit) {
        EmoteRepository.ensureLoaded(this)
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    MiuixScaffold(
        timeText = { WysTimeText() },
        scrollState = listState,
        modifier = Modifier.fillMaxSize()
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize(),
            rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState),
            overscrollEffect = null,
        ) {
            item {
                ListHeader(
                    modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec),
                    transformation = rememberAdaptiveSurfaceTransformation(transformationSpec)
                ) {
                    // 标题和两个操作放同一行：表盘横向空间紧，顶栏只留一条
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "消息中心",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        HeaderActionButton(
                            icon = MiuixIcons.Regular.Ok,
                            contentDescription = "一键已读",
                            enabled = hasUnread,
                            onClick = { showMarkAllReadConfirm = true }
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        HeaderActionButton(
                            icon = MiuixIcons.Regular.Settings,
                            contentDescription = "消息设置",
                            enabled = true,
                            onClick = { showMessageSettings = true }
                        )
                    }
                }
            }
            item {
                NotificationCategoryButton(
                    title = NotificationType.Reply.title,
                    unread = state.unread.reply,
                    icon = MiuixIcons.Regular.Messages,
                    onClick = { navController.navigate("notification/${NotificationType.Reply.routeValue}") },
                    transformation = rememberAdaptiveSurfaceTransformation(transformationSpec),
                    modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec)
                )
            }
            item {
                NotificationCategoryButton(
                    title = NotificationType.Like.title,
                    unread = state.unread.like,
                    icon = MiuixIcons.Regular.FavoritesFill,
                    onClick = { navController.navigate("notification/${NotificationType.Like.routeValue}") },
                    transformation = rememberAdaptiveSurfaceTransformation(transformationSpec),
                    modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec)
                )
            }
            item {
                NotificationCategoryButton(
                    title = NotificationType.At.title,
                    unread = state.unread.at,
                    icon = MiuixIcons.Regular.Email,
                    onClick = { navController.navigate("notification/${NotificationType.At.routeValue}") },
                    transformation = rememberAdaptiveSurfaceTransformation(transformationSpec),
                    modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec)
                )
            }
            item {
                NotificationCategoryButton(
                    title = NotificationType.System.title,
                    unread = state.unread.system,
                    icon = Icons.Default.Notifications,
                    onClick = { navController.navigate("notification/${NotificationType.System.routeValue}") },
                    transformation = rememberAdaptiveSurfaceTransformation(transformationSpec),
                    modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec)
                )
            }
            item {
                Text(
                    text = "私信",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .adaptiveTransformedHeight(this, transformationSpec)
                )
            }

            if (state.errorMessage != null && state.sessions.isEmpty()) {
                item {
                    MessageCenterStatus(
                        message = state.errorMessage.orEmpty(),
                        modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec)
                    )
                }
            } else if (!state.isLoading && visibleSessions.isEmpty()) {
                item {
                    MessageCenterStatus(
                        message = if (unreadOnly && state.sessions.isNotEmpty()) {
                            "没有未读会话"
                        } else {
                            "暂无私信会话"
                        },
                        modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec)
                    )
                }
            }

            items(
                items = visibleSessions,
                key = { session -> session.talkerUid }
            ) { session ->
                val targetName = state.users[session.talkerUid]?.name?.ifBlank { null }
                    ?: "用户 ${session.talkerUid}"
                val revealState = rememberRevealState()
                val scope = rememberCoroutineScope()

                fun closeReveal() {
                    scope.launch {
                        if (revealState.currentValue != RevealValue.Covered) {
                            revealState.animateTo(RevealValue.Covered)
                        }
                    }
                }

                // 列表一开始滚动就把露出的按钮收回
                LaunchedEffect(listState.isScrollInProgress) {
                    if (listState.isScrollInProgress) closeReveal()
                }
                // 拉黑确认框关掉之后同样收回
                LaunchedEffect(sessionToBlock) {
                    if (sessionToBlock == null) closeReveal()
                }

                // 置顶功能已按需求移除：左滑只保留「拉黑」一个动作，
                // 走官方的单向 SwipeToReveal，逻辑比双向简单，也不会再出现「滑一下出来俩」的困惑。
                SwipeToReveal(
                    revealState = revealState,
                    revealDirection = RevealDirection.RightToLeft,
                    transformation = null,
                    modifier = Modifier
                        .adaptiveTransformedHeight(this, transformationSpec)
                        .animateItem(),
                    primaryAction = {
                        PrimaryActionButton(
                            onClick = { sessionToBlock = session },
                            icon = { Icon(Icons.Default.Block, contentDescription = null) },
                            text = { Text("拉黑") },
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    },
                    onSwipePrimaryAction = { sessionToBlock = session }
                ) {
                    PrivateSessionCard(
                        session = session,
                        user = state.users[session.talkerUid],
                        // 会话行统一 56dp，和滑动露出的 48dp 操作按钮同一行垂直居中
                        modifier = Modifier.height(SESSION_ROW_HEIGHT),
                        onClick = {
                            // 按钮露出来时，点卡片先收回，不直接进会话
                            if (revealState.currentValue != RevealValue.Covered) {
                                closeReveal()
                            } else {
                                navController.navigate("private_chat/${session.talkerUid}")
                            }
                        },
                        emotes = emoteMap,
                        hideContent = hideContent,
                        transformation = rememberAdaptiveSurfaceTransformation(transformationSpec)
                    )
                }
            }

            if (state.isLoading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .adaptiveTransformedHeight(this, transformationSpec),
                        contentAlignment = Alignment.Center
                    ) {
                        WearLoadingIndicator(size = 24.dp)
                    }
                }
            } else {
                item {
                    Button(
                        onClick = viewModel::refresh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .adaptiveTransformedHeight(this, transformationSpec),
                        colors = ButtonDefaults.filledTonalButtonColors(),
                        transformation = rememberAdaptiveSurfaceTransformation(transformationSpec)
                    ) {
                        Icon(MiuixIcons.Regular.Refresh, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("刷新消息")
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(28.dp)) }
        }
    }

    // ===== 一键已读：二次确认 =====
    val unreadSessionCount = state.sessions.count { it.unread > 0 }
    WysAlertDialog(
        show = showMarkAllReadConfirm,
        title = "一键已读",
        content = {
            Text(
                text = if (unreadSessionCount > 0) {
                    "确定把 $unreadSessionCount 个私信会话全部标记为已读吗？此操作不可撤销。"
                } else {
                    "确定把所有消息标记为已读吗？此操作不可撤销。"
                },
                textAlign = TextAlign.Center
            )
        },
        onDismissRequest = { showMarkAllReadConfirm = false },
        onConfirm = {
            showMarkAllReadConfirm = false
            if (!markingAllRead) {
                markingAllRead = true
                viewModel.markAllRead { ok, error ->
                    markingAllRead = false
                    if (ok) {
                        RoundToast.show(context, "已全部标记为已读")
                    } else {
                        RoundToast.show(context, error ?: "标记失败")
                    }
                }
            }
        }
    )

    // ===== 消息设置 =====
    MessageSettingsDialog(
        visible = showMessageSettings,
        sessions = state.sessions,
        onDismiss = {
            // 弹窗里可能改了开关，收起时把最新值同步回列表
            unreadOnly = SharedPreferencesUtil.getBoolean(PREF_MSG_UNREAD_ONLY, false)
            hideContent = SharedPreferencesUtil.getBoolean(PREF_MSG_HIDE_CONTENT, false)
            showMessageSettings = false
        },
        onRefresh = {
            showMessageSettings = false
            viewModel.refresh()
        }
    )

    val blockTargetName = sessionToBlock?.let { target ->
        state.users[target.talkerUid]?.name?.ifBlank { null } ?: "用户 ${target.talkerUid}"
    }.orEmpty()
    WysAlertDialog(
        show = sessionToBlock != null,
        title = "拉黑用户",
        content = {
            Text(
                text = "确定要拉黑「$blockTargetName」吗？拉黑后对方将无法再给你发送私信。",
                textAlign = TextAlign.Center
            )
        },
        onDismissRequest = { sessionToBlock = null },
        onConfirm = {
            val target = sessionToBlock
            if (target != null) {
                val targetName = state.users[target.talkerUid]?.name?.ifBlank { null }
                    ?: "用户 ${target.talkerUid}"
                viewModel.blockSession(target) { ok, error ->
                    if (ok) {
                        RoundToast.show(context, "已拉黑 $targetName")
                    } else {
                        RoundToast.show(context, error ?: "拉黑失败")
                    }
                    sessionToBlock = null
                }
            } else {
                sessionToBlock = null
            }
        }
    )
}

/**
 * 顶栏上的小圆形图标按钮。
 *
 * 表盘上顶栏高度有限，用 32dp 的图标按钮而不是带文字的 Button，
 * 未读数等信息已经在下面的列表里体现了，这里只放操作。
 */
@Composable
private fun HeaderActionButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    IconButton(
        onClick = { if (enabled) onClick() },
        enabled = enabled,
        modifier = Modifier.size(32.dp),
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = if (enabled) {
                MaterialTheme.colorScheme.surfaceContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.4f)
            },
            contentColor = if (enabled) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            }
        )
    ) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(18.dp))
    }
}

/**
 * 消息设置弹窗。
 *
 * 不重复放「一键已读」——那个在顶栏上，两个入口做同一件事容易点错。
 * 这里只放真正属于「设置」的：刷新频率之外的手动刷新、以及几个一次性操作。
 */
@Composable
private fun MessageSettingsDialog(
    visible: Boolean,
    sessions: List<PrivateMsgSession>,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit
) {
    if (!visible) return

    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val context = LocalContext.current
    var showUnreadOnly by remember {
        mutableStateOf(SharedPreferencesUtil.getBoolean(PREF_MSG_UNREAD_ONLY, false))
    }
    var hideContent by remember {
        mutableStateOf(SharedPreferencesUtil.getBoolean(PREF_MSG_HIDE_CONTENT, false))
    }

    Dialog(visible = visible, onDismissRequest = onDismiss) {
        TransformingLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState),
            overscrollEffect = null,
        ) {
            item {
                ListHeader {
                    Text(
                        text = "消息设置",
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                SwitchButton(
                    checked = showUnreadOnly,
                    onCheckedChange = {
                        showUnreadOnly = it
                        SharedPreferencesUtil.putBoolean(PREF_MSG_UNREAD_ONLY, it)
                        RoundToast.show(context, if (it) "只显示未读会话" else "显示全部会话")
                    },
                    label = { Text("只看未读") },
                    secondaryLabel = { Text("列表里隐藏已读的会话", maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    transformation = if (LocalScreenRound.current) {
                        SurfaceTransformation(transformationSpec)
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec)
                )
            }

            item {
                SwitchButton(
                    checked = hideContent,
                    onCheckedChange = {
                        hideContent = it
                        SharedPreferencesUtil.putBoolean(PREF_MSG_HIDE_CONTENT, it)
                    },
                    label = { Text("隐藏消息内容") },
                    secondaryLabel = { Text("会话行的消息摘要用「···」代替，公共场合防偷窥", maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    transformation = if (LocalScreenRound.current) {
                        SurfaceTransformation(transformationSpec)
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec)
                )
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onRefresh,
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    transformation = if (LocalScreenRound.current) {
                        SurfaceTransformation(transformationSpec)
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec)
                ) {
                    Icon(MiuixIcons.Regular.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("立即刷新（${sessions.size} 个会话）")
                }
            }

            item {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    transformation = if (LocalScreenRound.current) {
                        SurfaceTransformation(transformationSpec)
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec)
                ) {
                    Text("关闭")
                }
            }
        }
    }
}

@Composable
private fun NotificationCategoryButton(
    title: String,
    unread: Int,
    icon: ImageVector,
    onClick: () -> Unit,
    transformation: SurfaceTransformation?,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        transformation = transformation
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Text(text = title, modifier = Modifier.weight(1f))
            if (unread > 0) UnreadBadge(unread)
        }
    }
}

@Composable
private fun MessageCenterStatus(message: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
