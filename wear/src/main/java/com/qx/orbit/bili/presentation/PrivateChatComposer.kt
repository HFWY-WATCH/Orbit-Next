package com.qx.orbit.bili.presentation

import android.view.inputmethod.InputMethodManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import com.qx.orbit.bili.presentation.miuix.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.rotary.onPreRotaryScrollEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.foundation.pager.HorizontalPager
import androidx.wear.compose.foundation.pager.rememberPagerState
import com.qx.orbit.bili.presentation.miuix.FilledIconButton
import com.qx.orbit.bili.presentation.miuix.HorizontalPageIndicator
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButtonDefaults
import com.qx.orbit.bili.presentation.miuix.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import com.qx.orbit.bili.presentation.miuix.MiuixScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import coil.compose.AsyncImage
import coil.imageLoader
import com.qx.orbit.bili.presentation.ui.components.WearLoadingIndicator
import com.qx.orbit.bili.data.model.EmotePackage
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.ui.components.ImagePickerScreen
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import java.io.File
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Add
import top.yukonga.miuix.kmp.icon.extended.Edit

/**
 * 私信发送界面。
 *
 * 版式与评论区「发布评论」那套完全一致：标题、圆角输入框 + 发送圆钮、
 * 常驻的表情 Pager（每页一个系列、每行三个、颜文字一行一个）、底部页码条。
 * 区别只在数据源（私信表情包）和发送回调。
 */
@Composable
fun PrivateChatComposer(
    visible: Boolean,
    userName: String,
    isSending: Boolean,
    packages: List<EmotePackage>,
    onSend: (String, List<File>) -> Unit,
    onClose: () -> Unit
) {
    if (!visible) return

    var text by remember { mutableStateOf(TextFieldValue("")) }
    var selectedImages by remember { mutableStateOf<List<File>>(emptyList()) }
    var showImagePicker by remember { mutableStateOf(false) }
    var isFocused by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(false) }
    var dialogView by remember { mutableStateOf<android.view.View?>(null) }
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current

    fun hideKeyboard() {
        focusManager.clearFocus()
        dialogView?.let { v ->
            val imm = v.context.getSystemService(InputMethodManager::class.java)
            imm?.hideSoftInputFromWindow(v.windowToken, 0)
        }
    }

    LaunchedEffect(Unit) {
        text = TextFieldValue("")
        selectedImages = emptyList()
        sent = false
    }

    // 发送失败（isSending 落回 false、页面没关）时把锁打开，允许再发一次
    LaunchedEffect(isSending) {
        if (!isSending) sent = false
    }

    Dialog(
        onDismissRequest = {
            if (isFocused) hideKeyboard() else onClose()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val listState = rememberTransformingLazyColumnState()
        val pagerState = rememberPagerState(pageCount = { packages.size })
        val focusRequester = remember { FocusRequester() }
        val transformationSpec = rememberTransformationSpec()
        val isRound = LocalScreenRound.current
        val currentView = LocalView.current
        SideEffect { dialogView = currentView }

        LaunchedEffect(Unit) {
            delay(300)
            runCatching { focusRequester.requestFocus() }
        }

        // 翻系列时把焦点拉回外层列表，表冠滚的才是页面而不是输入框
        LaunchedEffect(pagerState.currentPage) {
            delay(100)
            runCatching { focusRequester.requestFocus() }
        }

        MiuixScaffold(
            scrollState = listState,
            modifier = Modifier.focusRequester(focusRequester)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                TransformingLazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 24.dp, bottom = 24.dp, start = 16.dp, end = 16.dp),
                    rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState),
                    overscrollEffect = null,
                ) {
                    item {
                        ListHeader(
                            modifier = Modifier
                                .fillMaxWidth()
                                .adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                        ) {
                            Text(
                                text = if (userName.isBlank()) "发送私信" else "私信 $userName",
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    item {
                        ReplyInputLayout(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            OutlinedTextField(
                                value = text,
                                onValueChange = { text = it },
                                placeholder = {
                                    Text(
                                        "输入消息",
                                        color = Color(0xFF999999)
                                    )
                                },
                                singleLine = false,
                                maxLines = 5,
                                shape = RoundedCornerShape(24.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    focusedBorderColor = MaterialTheme.colorScheme.background,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.background
                                ),
                                modifier = Modifier
                                    .onFocusChanged { isFocused = it.isFocused }
                                    .onPreRotaryScrollEvent {
                                        hideKeyboard()
                                        false
                                    },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { hideKeyboard() }),
                                visualTransformation = { annotated ->
                                    // 与评论页一致的着色：表情键、图片占位、链接标蓝
                                    val rich = buildAnnotatedString {
                                        val raw = annotated.text
                                        var last = 0
                                        for (match in EMOTE_TOKEN.findAll(raw)) {
                                            if (match.range.first > last) {
                                                append(raw.substring(last, match.range.first))
                                            }
                                            val token = match.value
                                            if (token == IMAGE_TEXT) {
                                                withStyle(SpanStyle(color = ComposerLinkColor)) {
                                                    append(token)
                                                }
                                            } else {
                                                withStyle(SpanStyle(color = ComposerEmoteColor)) {
                                                    append(token)
                                                }
                                            }
                                            last = match.range.last + 1
                                        }
                                        if (last < raw.length) append(raw.substring(last))
                                    }
                                    androidx.compose.ui.text.input.TransformedText(
                                        rich,
                                        androidx.compose.ui.text.input.OffsetMapping.Identity
                                    )
                                }
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FilledIconButton(
                                    onClick = { showImagePicker = true },
                                    modifier = Modifier.size(48.dp),
                                    colors = IconButtonDefaults.iconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    shapes = IconButtonDefaults.animatedShapes()
                                ) {
                                    Icon(
                                        imageVector = MiuixIcons.Regular.Add,
                                        contentDescription = "Select Image",
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                FilledIconButton(
                                    onClick = {
                                        val value = text.text.replace(IMAGE_CHAR.toString(), "").trim()
                                        if ((value.isNotEmpty() || selectedImages.isNotEmpty()) &&
                                            !isSending && !sent
                                        ) {
                                            sent = true
                                            hideKeyboard()
                                            onSend(value, selectedImages)
                                        }
                                    },
                                    modifier = Modifier.size(48.dp),
                                    colors = IconButtonDefaults.iconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    shapes = IconButtonDefaults.animatedShapes()
                                ) {
                                    if (isSending) {
                                        WearLoadingIndicator(size = 24.dp, strokeWidth = 2.dp)
                                    } else {
                                        Icon(
                                            imageVector = MiuixIcons.Regular.Edit,
                                            contentDescription = "Send Message",
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        AnimatedContent(
                            targetState = packages,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(300)) togetherWith
                                        fadeOut(animationSpec = tween(150))
                            },
                            label = "EmotePanel"
                        ) { current ->
                            if (current.isEmpty()) {
                                Text(
                                    "暂无表情包",
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    textAlign = TextAlign.Center
                                )
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .wrapContentHeight()
                                ) {
                                    Text(
                                        text = current[pagerState.currentPage.coerceIn(0, current.lastIndex)].text,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        textAlign = TextAlign.Center
                                    )

                                    HorizontalPager(
                                        state = pagerState,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .wrapContentHeight()
                                    ) { page ->
                                        val pkg = current[page.coerceIn(0, current.lastIndex)]
                                        val chunkSize = if (isTextPackage(pkg)) 1 else 3
                                        val chunked = pkg.emotes.chunked(chunkSize)

                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp, vertical = 8.dp)
                                        ) {
                                            chunked.forEach { rowItems ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 4.dp),
                                                    horizontalArrangement = Arrangement.SpaceEvenly
                                                ) {
                                                    rowItems.forEach { emote ->
                                                        val insert = {
                                                            // 与评论页一致：在光标处插入，可连续插入、可重复
                                                            val token =
                                                                if (emote.textOnly) emote.name
                                                                else "[${emote.name}]"
                                                            val currentText = text.text
                                                            val selection = text.selection
                                                            val newText = currentText.substring(
                                                                0,
                                                                selection.min
                                                            ) + token + currentText.substring(selection.max)
                                                            val cursor = selection.min + token.length
                                                            text = TextFieldValue(
                                                                newText,
                                                                TextRange(cursor)
                                                            )
                                                        }
                                                        if (isTextPackage(pkg) || emote.textOnly || emote.url.isBlank()) {
                                                            Text(
                                                                text = emote.name,
                                                                color = MaterialTheme.colorScheme.onSurface,
                                                                style = MaterialTheme.typography.titleMedium,
                                                                modifier = Modifier
                                                                    .height(40.dp)
                                                                    .clip(RoundedCornerShape(4.dp))
                                                                    .clickable { insert() }
                                                                    .padding(4.dp),
                                                                textAlign = TextAlign.Center
                                                            )
                                                        } else {
                                                            AsyncImage(
                                                                model = emote.url.replace("http://", "https://"),
                                                                contentDescription = emote.name,
                                                                contentScale = ContentScale.Fit,
                                                                modifier = Modifier
                                                                    .size(40.dp)
                                                                    .clip(RoundedCornerShape(4.dp))
                                                                    .clickable { insert() }
                                                                    .padding(4.dp)
                                                            )
                                                        }
                                                    }
                                                    repeat(chunkSize - rowItems.size) {
                                                        Spacer(modifier = Modifier.size(40.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(48.dp))
                    }
                }

                if (packages.isNotEmpty()) {
                    HorizontalPageIndicator(
                        pagerState = pagerState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 8.dp)
                    )
                }
            }
        }

        // 预热表情图，翻页时不闪白。
        // 只热前 3 个包、每包前 12 张 —— 之前是把所有包的所有表情一次性 enqueue，
        // 表情包多的账号上千张图，反复进出私信会把 Coil 缓存和内存顶爆。
        LaunchedEffect(packages) {
            if (packages.isEmpty()) return@LaunchedEffect
            delay(400)
            val loader = context.imageLoader
            packages.asSequence()
                .filterNot { isTextPackage(it) }
                .take(3)
                .forEach { pkg ->
                    pkg.emotes.asSequence()
                        .filter { it.url.isNotBlank() }
                        .take(12)
                        .forEach { emote ->
                            loader.enqueue(
                                coil.request.ImageRequest.Builder(context)
                                    .data(emote.url.replace("http://", "https://"))
                                    .build()
                            )
                        }
                }
        }
    }

    if (showImagePicker) {
        Dialog(
            onDismissRequest = { showImagePicker = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            ImagePickerScreen(
                onImagesSelected = { files ->
                    selectedImages = (selectedImages + files).distinctBy { it.absolutePath }
                    val append = String(CharArray(files.size) { IMAGE_CHAR })
                    val newText = text.text + append
                    text = TextFieldValue(newText, TextRange(newText.length))
                    showImagePicker = false
                },
                onBack = { showImagePicker = false }
            )
        }
    }
}

private val EMOTE_TOKEN = "\\[[^]]+]".toRegex()
private val ComposerEmoteColor = androidx.compose.ui.graphics.Color(0xFF7FB2FF)
private val ComposerLinkColor = androidx.compose.ui.graphics.Color(0xFF277AF7)

private fun isTextPackage(pkg: EmotePackage): Boolean =
    pkg.type == 4 || pkg.text.contains("颜文字")
