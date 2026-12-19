package com.qx.orbit.bili.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavHostController
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.foundation.pager.HorizontalPager
import androidx.wear.compose.foundation.pager.rememberPagerState
import com.qx.orbit.bili.presentation.miuix.Button
import androidx.wear.compose.material3.ButtonDefaults
import com.qx.orbit.bili.presentation.miuix.EdgeButton
import androidx.wear.compose.material3.EdgeButtonDefaults
import androidx.wear.compose.material3.EdgeButtonSize
import com.qx.orbit.bili.presentation.miuix.HorizontalPageIndicator
import androidx.wear.compose.material3.Icon
import com.qx.orbit.bili.presentation.miuix.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import com.qx.orbit.bili.presentation.miuix.MiuixScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import com.qx.orbit.bili.presentation.miuix.TextButton
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.qx.orbit.bili.presentation.ui.components.WearLoadingIndicator
import com.qx.orbit.bili.data.model.ArticleCard
import com.qx.orbit.bili.data.model.Dynamic
import com.qx.orbit.bili.data.model.UserInfo
import com.qx.orbit.bili.data.model.VideoCard
import com.qx.orbit.bili.data.remote.CookieManager
import com.qx.orbit.bili.presentation.ui.components.EmptyStateCard
import com.qx.orbit.bili.presentation.theme.ActiveDynamicTheme
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.theme.extractSeedColorFromBitmap
import com.qx.orbit.bili.presentation.theme.generateWearColorSchemeFromSeed
import com.qx.orbit.bili.presentation.ui.components.DynamicCard
import com.qx.orbit.bili.presentation.ui.components.LevelIcon
import com.qx.orbit.bili.presentation.ui.components.RecommendVideoCard
import com.qx.orbit.bili.presentation.ui.components.UserAvatar
import com.qx.orbit.bili.presentation.ui.components.UserNameText
import com.qx.orbit.bili.presentation.ui.components.WysTimeText
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.data.cache.PlaylistQueue
import com.qx.orbit.bili.presentation.util.navigateToVideoDetail
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import com.qx.orbit.bili.presentation.util.toPreview
import com.qx.orbit.bili.presentation.viewmodel.PrivateChatViewModel
import com.qx.orbit.bili.presentation.viewmodel.BlacklistUser
import com.qx.orbit.bili.presentation.viewmodel.UserSpaceViewModel
import com.qx.orbit.bili.util.formatCount
import androidx.compose.runtime.rememberCoroutineScope
import com.qx.orbit.bili.presentation.miuix.AlertDialog
import com.qx.orbit.bili.presentation.miuix.Card
import androidx.wear.compose.material3.CardDefaults
import com.qx.orbit.bili.presentation.ui.components.RoundToast
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Search


@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UserSpaceScreen(
    mid: Long,
    viewModel: UserSpaceViewModel,
    navController: NavHostController
) {
    LaunchedEffect(mid) {
        viewModel.initUser(mid)
    }

    val userInfo by viewModel.userInfo.collectAsState()
    val dynamics by viewModel.dynamics.collectAsState()
    val videos by viewModel.videos.collectAsState()
    val articles by viewModel.articles.collectAsState()
    val isFollowed by viewModel.isFollowed.collectAsState()
    val blacklist by viewModel.blacklist.collectAsState()

    val currentMid = remember { CookieManager.getMid() }
    val isSelf = mid == currentMid
    // 黑名单页只在看自己的主页时才有意义：别人的拉黑列表接口也拿不到。
    val pageCount = if (isSelf) 4 else 3
    val pagerState = rememberPagerState(pageCount = { pageCount })
    val focusRequesters = remember(pageCount) { List(pageCount) { FocusRequester() } }

    val context = LocalContext.current
    var dynamicColorScheme by com.qx.orbit.bili.presentation.theme.rememberPageColorScheme(userInfo?.avatar.orEmpty())
    var isColorExtracted by remember(userInfo?.avatar) { mutableStateOf(dynamicColorScheme != null) }
    val defaultColorScheme = MaterialTheme.colorScheme

    LaunchedEffect(userInfo) {
        if (dynamicColorScheme != null) return@LaunchedEffect
        val rawCover = userInfo?.avatar ?: ""
        if (rawCover.isNotEmpty()) {
            val secureCover = rawCover.replace("http://", "https://")
            val coverUrl = if (secureCover.contains("@")) secureCover else "${secureCover}@128w_128h_1c.webp"
            val request = ImageRequest.Builder(context)
                .data(coverUrl)
                .size(128)
                .allowHardware(false)
                .build()
            val result = context.imageLoader.execute(request)
            if (result is SuccessResult) {
                val bitmap = (result.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
                if (bitmap != null) {
                    val seedColor = extractSeedColorFromBitmap(bitmap)
                    if (seedColor != null) {
                        dynamicColorScheme = generateWearColorSchemeFromSeed(seedColor, defaultColorScheme)
                        ActiveDynamicTheme.colorScheme = dynamicColorScheme
                    }
                }
            }
        }
        if (userInfo != null) {
            isColorExtracted = true
        }
    }

    MaterialTheme(colorScheme = dynamicColorScheme ?: defaultColorScheme) {
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = userInfo == null || !isColorExtracted,
                transitionSpec = { fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(300)) },
                label = "LoadingAnimation"
            ) { isInitialLoading ->
                if (isInitialLoading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        WearLoadingIndicator(size = 40.dp)
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            val isFocusedPage = pagerState.currentPage == page
                            LaunchedEffect(isFocusedPage) {
                                if (isFocusedPage) {
                                    try { focusRequesters[page].requestFocus() } catch (e: Exception) {}
                                }
                            }
    
                            when (page) {
                                0 -> UserDynamicsPage(userInfo, dynamics, focusRequesters[0], navController, viewModel, isFollowed, isSelf)
                                1 -> UserVideosPage(userInfo, videos, focusRequesters[1], navController, viewModel)
                                2 -> UserArticlesPage(userInfo, articles, focusRequesters[2], navController, viewModel)
                                3 -> if (isSelf) {
                                    UserBlacklistPage(blacklist, focusRequesters[3], viewModel)
                                }
                            }
                        }
                        HorizontalPageIndicator(
                            pagerState = pagerState,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun UserDynamicsPage(
    userInfo: UserInfo?,
    dynamics: List<Dynamic>,
    focusRequester: FocusRequester,
    navController: NavHostController,
    viewModel: UserSpaceViewModel,
    isFollowed: Boolean = false,
    isSelf: Boolean = false
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current
    val signExpanded = remember { mutableStateOf(false) }
    
    MiuixScaffold(
        timeText = { WysTimeText() },
        scrollState = listState, 
        modifier = Modifier.fillMaxSize().focusRequester(focusRequester)
    ) { contentPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            UserSpaceBackground(listState, userInfo?.avatar, userInfo?.topPhoto)
            TransformingLazyColumn(
                state = listState,
                contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize()
            , rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState), overscrollEffect = null) {
            item {
                userInfo?.let { info ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .adaptiveTransformedHeight(this, transformationSpec)
                            .graphicsLayer { if (isRound) { with(transformationSpec) { applyContainerTransformation(scrollProgress) } } },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val isLive = info.live_room?.live_status == 1
                        val avatarModifier = Modifier
                            .size(60.dp)
                            .let {
                                if (isLive) {
                                    it.clickable {
                                        navController.navigate("live_room/${info.live_room.roomid}")
                                    }
                                } else {
                                    it
                                }
                            }

                        UserAvatar(
                            avatarUrl = info.avatar,
                            officialRole = info.official,
                            modifier = avatarModifier,
                            isVip = info.vip_role > 0,
                            isLive = isLive
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            UserNameText(
                                name = info.name,
                                isVip = info.vip_role > 0,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            LevelIcon(level = info.level, isSenior = info.is_senior_member == 1)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = "${formatCount(info.fans)}粉丝", fontSize = 12.sp, color = Color(0xFF999999))
                            Spacer(modifier = Modifier.width(8.dp))
                            TextButton(onClick = { navController.navigate("following_list/${info.mid}") }) {
                                Text(text = "${info.following}关注", fontSize = 12.sp)
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = info.sign,
                            fontSize = 12.sp,
                            color = Color(0xFF999999),
                            maxLines = if (signExpanded.value) Int.MAX_VALUE else 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { signExpanded.value = !signExpanded.value }
                        )
                        if (!isSelf) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Button(
                                    onClick = { viewModel.toggleFollow() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isFollowed) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.primary,
                                        contentColor = if (isFollowed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text(
                                        text = if (isFollowed) "已关注" else "关注",
                                        fontSize = 12.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                // 就在「关注 / 已关注」右边，点一下直接进私信会话。
                                // 顺手把已经拿到的用户资料塞进会话缓存，进去就是名字，不用再等一次 cards 请求
                                Button(
                                    onClick = {
                                        PrivateChatViewModel.seedUser(info)
                                        // launchSingleTop：连点两下不会叠出两层会话页，
                                        // 每层都是一个 15 秒轮询的 ViewModel，叠多了会 OOM
                                        navController.navigate("private_chat/${info.mid}") {
                                            launchSingleTop = true
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text(text = "私信", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            itemsIndexed(dynamics) { index, item ->
                if (index >= dynamics.size - 3) {
                    LaunchedEffect(index) {
                        viewModel.loadMoreDynamics()
                    }
                }
                Box(modifier = Modifier.adaptiveTransformedHeight(this@itemsIndexed, transformationSpec)) {
                    DynamicCard(
                        item = item,
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        onClick = { if (item.major_type == "MAJOR_TYPE_OPUS" || item.major_type == "MAJOR_TYPE_ARTICLE") navController.navigate("opus_detail/${item.dynamicId}") else navController.navigate("dynamic_detail/${item.dynamicId}") },
                        onUserClick = { mid -> navController.navigate("user_space/$mid") },
                        onArchiveClick = { bvid, aid -> navController.navigateToVideoDetail(bvid, aid) },
                        onLiveClick = { roomId -> navController.navigate("live_room/$roomId") },
                        onRemove = viewModel::removeDynamicLocally,
                        onTopChanged = viewModel::updateDynamicTop,
                        onReposted = viewModel::onReposted
                    )
                }
            }
        }
        }
    }
}

/**
 * 投稿 / 图文列表为空时，区分三种原因给不同提示。
 *
 * 以前这里什么都不画，纯黑一片，用户分不清是「没登录」「被风控」还是「真没内容」。
 */
@Composable
private fun UserListEmptyState(
    scope: androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope,
    transformationSpec: androidx.wear.compose.material3.lazy.TransformationSpec,
    kind: String
) {
    val loggedIn = CookieManager.getMid() > 0L
    val title = when {
        !loggedIn -> "登录后可查看 TA 发布的$kind"
        else -> "TA 尚未发布$kind"
    }
    val hint = when {
        !loggedIn -> "请先登录，也可使用扫码登录"
        else -> null
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .adaptiveTransformedHeight(scope, transformationSpec),
        contentAlignment = Alignment.Center
    ) {
        EmptyStateCard(
            title = title,
            hint = hint,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun UserVideosPage(
    userInfo: UserInfo?,
    videos: List<VideoCard>,
    focusRequester: FocusRequester,
    navController: NavHostController,
    viewModel: UserSpaceViewModel
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current
    var showSearch by remember { mutableStateOf(false) }
    MiuixScaffold(
        timeText = { WysTimeText() },
        scrollState = listState, 
        modifier = Modifier.fillMaxSize().focusRequester(focusRequester)
    ) { contentPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            // 视频 / 图文页同样铺 TA 自己的头像取色背景，不透出「我」设的自定义背景
            UserSpaceBackground(listState, userInfo?.avatar, userInfo?.topPhoto)
            TransformingLazyColumn(
                state = listState,
                contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize()
            , rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState), overscrollEffect = null) {
            item {
                ListHeader(
                    modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("发布的视频", color = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.weight(1f))
                        // 放大镜：只搜这个 UP 发的视频，取色跟随个人中心
                        Icon(
                            imageVector = MiuixIcons.Regular.Search,
                            contentDescription = "搜索 TA 发布的视频",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .size(24.dp)
                                .clip(CircleShape)
                                .clickable { showSearch = true }
                                .padding(3.dp)
                        )
                    }
                }
            }
            if (videos.isEmpty()) {
                item { UserListEmptyState(this, transformationSpec, "视频") }
            }
            itemsIndexed(videos) { index, item ->
                if (index >= videos.size - 3) {
                    LaunchedEffect(index) {
                        viewModel.loadMoreVideos()
                    }
                }
                Box(modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp).adaptiveTransformedHeight(this@itemsIndexed, transformationSpec)) {
                    RecommendVideoCard(
                        item = item,
                        onClick = {
                            // UP 主投稿当成播放列表，进来后能接着看下一个
                            PlaylistQueue.set(
                                newEntries = videos.map {
                                    PlaylistQueue.Entry(
                                        bvid = it.bvid,
                                        aid = it.aid,
                                        title = it.title,
                                        cover = it.cover
                                    )
                                },
                                bvid = item.bvid,
                                aid = item.aid,
                                sourceName = "UP 主投稿"
                            )
                            navController.navigateToVideoDetail(item.bvid, item.aid, item.toPreview())
                        },
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                    )
                }
            }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    if (showSearch) {
        UserVideoSearchDialog(
            viewModel = viewModel,
            navController = navController,
            onDismiss = { showSearch = false }
        )
    }
}

@Composable
fun UserArticlesPage(
    userInfo: UserInfo?,
    articles: List<ArticleCard>,
    focusRequester: FocusRequester,
    navController: NavHostController,
    viewModel: UserSpaceViewModel
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current
    MiuixScaffold(
        timeText = { WysTimeText() },
        scrollState = listState, 
        modifier = Modifier.fillMaxSize().focusRequester(focusRequester)
    ) { contentPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            // 视频 / 图文页同样铺 TA 自己的头像取色背景，不透出「我」设的自定义背景
            UserSpaceBackground(listState, userInfo?.avatar, userInfo?.topPhoto)
            TransformingLazyColumn(
                state = listState,
                contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize()
            , rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState), overscrollEffect = null) {
            item {
                ListHeader(
                    modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                ) {
                    Text("发布的图文", color = MaterialTheme.colorScheme.onSurface)
                }
            }
            if (articles.isEmpty()) {
                item { UserListEmptyState(this, transformationSpec, "图文") }
            }
            itemsIndexed(articles) { index, item ->
                if (index >= articles.size - 3) {
                    LaunchedEffect(index) {
                        viewModel.loadMoreArticles()
                    }
                }
                Box(modifier = Modifier.adaptiveTransformedHeight(this@itemsIndexed, transformationSpec)) {
                    ArticleCardItem(
                        item = item, 
                        onClick = {
                            navController.navigate("article_detail/${item.id}")
                        },
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                    )
                }
            }
                item { Spacer(Modifier.height(24.dp)) }
        }
        }
    }
}

@Composable
fun UserSpaceBackground(
    listState: androidx.wear.compose.foundation.lazy.TransformingLazyColumnState,
    avatarUrl: String?,
    /** 对方自己设置的空间头图；没有设置时回退到头像取色 */
    coverUrl: String? = null
) {
    // 主人自己的头图优先：这是「他自己的背景」，不是「我」设的图
    val secureCover = (coverUrl?.takeIf { it.isNotBlank() } ?: (avatarUrl ?: ""))
        .replace("http://", "https://")
        .let { if (it.startsWith("//")) "https:$it" else it }
    if (secureCover.isNotEmpty()) {
        val isTopPhoto = coverUrl?.isNotBlank() == true
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(secureCover)
                .crossfade(true)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                // 头图是横幅，手表上是竖屏：不模糊直接铺会被拉得很糊，
                // 稍微压暗 + 渐变遮罩，下半部分本来就盖黑
                .then(if (isTopPhoto) Modifier else Modifier.blur(48.dp))
                .graphicsLayer { alpha = if (isTopPhoto) 0.75f else 0.6f }
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black)
                )
            )
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val headerItem = listState.layoutInfo.visibleItems.find { it.index == 0 }
                alpha = if (headerItem != null) {
                    val scrolled = -headerItem.offset.toFloat()
                    (scrolled / 200f).coerceIn(0f, 1f)
                } else {
                    1f
                }
            }
            .background(Color.Black)
    )
}

/**
 * 「黑名单」页：只在**自己的**主页出现（第 4 页）。
 *
 * 数据走 `x/relation/blacks`（真正的黑名单接口）。
 * 点击卡片即移出黑名单 —— 手表上无法使用右键菜单，
 * 用确认弹窗问一句再执行，避免误触。取消成功后直接从列表移除，不重拉整页。
 */
@Composable
fun UserBlacklistPage(
    users: List<BlacklistUser>,
    focusRequester: FocusRequester,
    viewModel: UserSpaceViewModel
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current
    val context = LocalContext.current
    var pending by remember { mutableStateOf<BlacklistUser?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.loadBlacklist()
    }

    MiuixScaffold(
        timeText = { WysTimeText() },
        scrollState = listState,
        modifier = Modifier.fillMaxSize().focusRequester(focusRequester)
    ) { contentPadding ->
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            TransformingLazyColumn(
                state = listState,
                contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize(),
                rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState),
                overscrollEffect = null
            ) {
                item {
                    ListHeader(
                        modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec),
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("黑名单", color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.weight(1f))
                            if (users.isNotEmpty()) {
                                Text(
                                    text = "${users.size} 人",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (users.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .adaptiveTransformedHeight(this, transformationSpec)
                        ) {
                            EmptyStateCard(
                                title = "黑名单为空",
                                hint = "在评论或动态中长按用户，即可加入黑名单",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else {
                    itemsIndexed(users, key = { _, it -> it.mid }) { index, user ->
                        if (index >= users.size - 3) {
                            LaunchedEffect(index) { viewModel.loadMoreBlacklist() }
                        }
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .adaptiveTransformedHeight(this@itemsIndexed, transformationSpec)
                        ) {
                            Card(
                                onClick = { pending = user },
                                transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                                )
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(LocalContext.current)
                                            .data(user.avatar.replace("http://", "https://"))
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = user.name.ifBlank { "用户 ${user.mid}" },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "点击移出黑名单",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }

    pending?.let { user ->
        AlertDialog(
            visible = true,
            onDismissRequest = { pending = null },
            title = { Text("移出黑名单") },
            text = {
                Text(
                    text = "确定将「${user.name.ifBlank { user.mid.toString() }}」移出黑名单？",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = user
                        pending = null
                        scope.launch {
                            val ok = viewModel.unblock(target.mid)
                            RoundToast.show(
                                context,
                                if (ok) "已移出黑名单" else "操作失败，请稍后重试"
                            )
                        }
                    },
                    label = { Text("确定") }
                )
            },
            dismissButton = {
                Button(
                    onClick = { pending = null },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    label = { Text("取消") }
                )
            }
        )
    }
}

/**
 * 在某位 UP 的投稿里搜索：只搜 TA 发的视频，结果直接复用投稿卡片。
 * 配色跟着个人中心的动态主题走（外层 MaterialTheme 已按头像取色）。
 */
@Composable
private fun UserVideoSearchDialog(
    viewModel: UserSpaceViewModel,
    navController: NavHostController,
    onDismiss: () -> Unit
) {
    val results by viewModel.videoSearchResults.collectAsState()
    val searching by viewModel.isSearchingVideos.collectAsState()
    var keyword by remember { mutableStateOf("") }
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current
    val close = {
        viewModel.clearVideoSearch()
        onDismiss()
    }

    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            MiuixScaffold(
                scrollState = listState,
                modifier = Modifier.fillMaxSize(),
                edgeButton = {
                    val size = EdgeButtonSize.ExtraSmall
                    EdgeButton(
                        onClick = close,
                        buttonSize = size,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            iconColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Text("关闭", maxLines = 1)
                    }
                }
            ) { contentPadding ->
                TransformingLazyColumn(
                    state = listState,
                    contentPadding = contentPadding,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState),
                    overscrollEffect = null,
                ) {
                    item {
                        ListHeader(
                            modifier = Modifier.adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                        ) {
                            Text("搜索 TA 的视频", color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = keyword,
                            onValueChange = { keyword = it },
                            placeholder = {
                                Text("输入关键词", color = MaterialTheme.colorScheme.outline)
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { viewModel.searchVideos(keyword) }),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Button(
                            onClick = { viewModel.searchVideos(keyword) },
                            enabled = keyword.isNotBlank() && !searching,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text("搜索")
                        }
                    }
                    if (searching) {
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(64.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                WearLoadingIndicator(size = 22.dp)
                            }
                        }
                    }
                    val list = results
                    if (list != null && !searching) {
                        if (list.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(64.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "没有找到相关视频",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(list) { _, item ->
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                        .adaptiveTransformedHeight(this@itemsIndexed, transformationSpec)
                                ) {
                                    RecommendVideoCard(
                                        item = item,
                                        onClick = {
                                            close()
                                            navController.navigateToVideoDetail(item.bvid, item.aid, item.toPreview())
                                        },
                                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                                    )
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}
