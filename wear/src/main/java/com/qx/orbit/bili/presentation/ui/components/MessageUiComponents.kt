package com.qx.orbit.bili.presentation.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import java.io.File
import coil.request.ImageRequest
import com.qx.orbit.bili.data.model.Emote
import com.qx.orbit.bili.data.model.MessageCard
import com.qx.orbit.bili.data.model.PrivateMessage
import com.qx.orbit.bili.data.model.PrivateMsgSession
import com.qx.orbit.bili.data.model.UserInfo
import com.qx.orbit.bili.data.model.displayText
import com.qx.orbit.bili.data.model.imageUrl
import com.qx.orbit.bili.data.model.previewText
import com.qx.orbit.bili.presentation.util.extractMessageEmotes
import com.qx.orbit.bili.presentation.util.parseRichText
import com.qx.orbit.bili.util.fixCoverUrl
import com.qx.orbit.bili.util.biliImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.platform.LocalContext

/**
 * 私信会话行。
 *
 * 高度刻意做成 56dp：滑动露出的官方 [androidx.wear.compose.material3.PrimaryActionButton]
 * 固定 48dp，而 SwipeToReveal 会把内容与按钮放在同一行里比较居中，
 * 卡片只有 54dp 时会出现「按钮比头像高、上下各露一截」的错位观感。
 * 统一 56dp 后，头像 36dp 与按钮 48dp 在同一行里都是垂直居中的，视觉才齐。
 */
@Composable
fun PrivateSessionCard(
    session: PrivateMsgSession,
    user: UserInfo?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null,
    emotes: Map<String, Emote> = emptyMap(),
    /** 开启后摘要只显示「···」，公共场合防偷窥。 */
    hideContent: Boolean = false
) {
    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(SESSION_ROW_HEIGHT),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        transformation = transformation,
        colors = CardDefaults.cardColors(
            containerColor = if (session.unread > 0) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
            contentColor = if (session.unread > 0) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )
    ) {
        // fillMaxHeight + CenterVertically：让头像、文字、角标都以整行中线对齐，
        // 不跟着内容行高上下漂
        Row(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            UserAvatar(
                avatarUrl = user?.avatar.orEmpty(),
                officialRole = user?.official ?: 0,
                modifier = Modifier.size(36.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = user?.name?.ifBlank { null } ?: "用户 ${session.talkerUid}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val previewColor = if (session.unread > 0) {
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.74f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                if (hideContent) {
                    // 隐藏内容时连表情都不解析，免得「[微笑]」这种名字把消息漏出去
                    Text(
                        text = "···",
                        style = MaterialTheme.typography.labelSmall,
                        color = previewColor,
                        maxLines = 1
                    )
                } else if (emotes.isNotEmpty()) {
                    val (previewText, previewInline) = parseRichText(session.previewText(), emotes)
                    Text(
                        text = previewText,
                        inlineContent = previewInline,
                        style = MaterialTheme.typography.labelSmall,
                        color = previewColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = session.previewText(),
                        style = MaterialTheme.typography.labelSmall,
                        color = previewColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (session.unread > 0) {
                UnreadBadge(session.unread)
            }
        }
    }
}

@Composable
fun NotificationMessageCard(
    message: MessageCard,
    onClick: () -> Unit,
    onUserClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null,
    emotes: Map<String, Emote> = emptyMap()
    contentMaxLines: Int = 4
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(10.dp),
        transformation = transformation,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (message.user.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    message.user.take(3).forEach { user ->
                        UserAvatar(
                            avatarUrl = user.avatar,
                            officialRole = user.official,
                            onClick = { onUserClick(user.mid) },
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        text = message.user.joinToString("、") { it.name }.ifBlank { "哔哩哔哩用户" } +
                            if (message.replyBatch?.multipleUsers == true) "等人" else "",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
 
 
 
 
 
 
 
 
 
 
 
 
m
e
s
s
a
g
e
.
r
e
p
l
y
B
a
t
c
h
?
.
l
e
t
 
{
 
b
a
t
c
h
 
-
>


 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
T
e
x
t
(


 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
t
e
x
t
 
=
 
i
f
 
(
b
a
t
c
h
.
c
o
u
n
t
 
>
 
1
)
 
"
查
看
全
部
 
$
{
b
a
t
c
h
.
c
o
u
n
t
}
 
条
回
复
"
 
e
l
s
e
 
"
查
看
本
批
回
复
"
,


 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
s
t
y
l
e
 
=
 
M
a
t
e
r
i
a
l
T
h
e
m
e
.
t
y
p
o
g
r
a
p
h
y
.
l
a
b
e
l
M
e
d
i
u
m
,


 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
c
o
l
o
r
 
=
 
M
a
t
e
r
i
a
l
T
h
e
m
e
.
c
o
l
o
r
S
c
h
e
m
e
.
p
r
i
m
a
r
y


 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
)


 
 
 
 
 
 
 
 
 
 
 
 
}


 
 
 
 
 
 
 
 
 
 
 
 
i
f
 
(
e
m
o
t
e
s
.
i
s
N
o
t
E
m
p
t
y
(
)
 
&
&
 
m
e
s
s
a
g
e
.
c
o
n
t
e
n
t
.
c
o
n
t
a
i
n
s
(
'
[
'
)
)
 
{


 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
v
a
l
 
(
c
o
n
t
e
n
t
T
e
x
t
,
 
c
o
n
t
e
n
t
I
n
l
i
n
e
)
 
=
 
p
a
r
s
e
R
i
c
h
T
e
x
t
(
m
e
s
s
a
g
e
.
c
o
n
t
e
n
t
,
 
e
m
o
t
e
s
)


 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
T
e
x
t
(


 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
t
e
x
t
 
=
 
c
o
n
t
e
n
t
T
e
x
t
,


 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
i
n
l
i
n
e
C
o
n
t
e
n
t
 
=
 
c
o
n
t
e
n
t
I
n
l
i
n
e
,


 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
s
t
y
l
e
 
=
 
M
a
t
e
r
i
a
l
T
h
e
m
e
.
t
y
p
o
g
r
a
p
h
y
.
b
o
d
y
S
m
a
l
l
,


 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
c
o
l
o
r
 
=
 
M
a
t
e
r
i
a
l
T
h
e
m
e
.
c
o
l
o
r
S
c
h
e
m
e
.
o
n
S
u
r
f
a
c
e
,


 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
m
a
x
L
i
n
e
s
 
=
 
c
o
n
t
e
n
t
M
a
x
L
i
n
e
s
,


 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
o
v
e
r
f
l
o
w
 
=
 
T
e
x
t
O
v
e
r
f
l
o
w
.
E
l
l
i
p
s
i
s


 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
)


 
 
 
 
 
 
 
 
 
 
 
 
}
 
e
l
s
e
 
{


 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
T
e
x
t
(


 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
t
e
x
t
 
=
 
m
e
s
s
a
g
e
.
c
o
n
t
e
n
t
,


 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
s
t
y
l
e
 
=
 
M
a
t
e
r
i
a
l
T
h
e
m
e
.
t
y
p
o
g
r
a
p
h
y
.
b
o
d
y
S
m
a
l
l
,


 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
c
o
l
o
r
 
=
 
M
a
t
e
r
i
a
l
T
h
e
m
e
.
c
o
l
o
r
S
c
h
e
m
e
.
o
n
S
u
r
f
a
c
e
,


 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
m
a
x
L
i
n
e
s
 
=
 
c
o
n
t
e
n
t
M
a
x
L
i
n
e
s
,


 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
o
v
e
r
f
l
o
w
 
=
 
T
e
x
t
O
v
e
r
f
l
o
w
.
E
l
l
i
p
s
i
s


 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
 
)


 
 
 
 
 
 
 
 
 
 
 
 
}
            if (message.targetTitle.isNotBlank() || message.targetImage.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (message.targetImage.isNotBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(message.targetImage.fixCoverUrl())
                                .crossfade(true)
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(36.dp).clip(MaterialTheme.shapes.small)
                        )
                    }
                    Text(
                        text = message.targetTitle.ifBlank { "查看相关内容" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            val time = formatMessageTime(message.timeStamp, message.timeDesc)
            if (time.isNotBlank()) {
                Text(
                    text = time,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                )
            }
        }
    }
}

@Composable
fun PrivateMessageBubble(
    message: PrivateMessage,
    isMine: Boolean,
    maxWidth: Dp,
    modifier: Modifier = Modifier,
    emotes: Map<String, Emote> = emptyMap(),
    onImageClick: ((String) -> Unit)? = null,
    onLongClick: (() -> Unit)? = null
) {
    if (message.type == PrivateMessage.TYPE_RETRACT || message.type == PrivateMessage.TYPE_SYSTEM) {
        Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Text(
                text = message.displayText(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .widthIn(max = maxWidth)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            )
        }
        return
    }

    val bubbleColor = if (isMine) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val contentColor = if (isMine) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val bubbleShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (isMine) 18.dp else 6.dp,
        bottomEnd = if (isMine) 6.dp else 18.dp
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        // 自己发的靠右、对方的靠左
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = maxWidth)
                .alpha(if (message.isPending) 0.68f else 1f)
                .clip(bubbleShape)
                .background(bubbleColor)
                .then(
                    if (onLongClick != null) {
                        Modifier.combinedClickable(onClick = {}, onLongClick = { onLongClick() })
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            val imageUrl = message.imageUrl()
            // 纯表情消息：优先用表情表渲染成小图，认不出再退回原来的图片方式。
            // 这样不管对方发的是图片型表情还是「[名称]」文本型表情，都能显示出图来。
            val emoteOnly = if (emotes.isNotEmpty() && message.type != PrivateMessage.TYPE_PIC) {
                extractMessageEmotes(message.displayText(), emotes, imageUrl.takeIf { it.isNotBlank() })
            } else {
                null
            }
            if (emoteOnly != null) {
                FlowRow(
                    modifier = Modifier.widthIn(max = maxWidth),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    emoteOnly.forEach { emote ->
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(emote.url.replace("http://", "https://"))
                                .crossfade(true)
                                .build(),
                            contentDescription = emote.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatMessageTime(message.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor.copy(alpha = 0.64f)
                    )
                    if (message.isPending) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "发送中",
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor.copy(alpha = 0.64f)
                        )
                    }
                }
                return@Column
            }
            if (imageUrl.isNotBlank()) {
                val fixedImageUrl = imageUrl.fixCoverUrl()
                // 表情消息按小图显示，别撑成一整张 92dp 的大图
                val isFace = message.type == PrivateMessage.TYPE_FACE
                // 本地刚选完还没传出去的图是 file:// 开头，交给 Coil 直接读文件；
                // 拿不到本地文件、又不是网络图时，退回文字占位，避免出现一个空气泡
                val localFile = if (fixedImageUrl.startsWith("file://")) {
                    runCatching {
                        File(android.net.Uri.parse(fixedImageUrl).path.orEmpty())
                    }.getOrNull()?.takeIf { it.isFile }
                } else {
                    null
                }
                val isRemote = fixedImageUrl.startsWith("http://") ||
                    fixedImageUrl.startsWith("https://") ||
                    fixedImageUrl.startsWith("//")
                if (localFile != null || isRemote) {
                    // 按图片真实宽高比撑开。以前固定 fillMaxWidth x 92dp + Crop，
                    // 横图被压成一条、竖图只留中间一截，看起来就像糊了。
                    // 加载中用 1.2 兜底，拿到 intrinsicSize 后自动贴合；比例限制在 0.8~2.0，
                    // 极端长图仍然裁切，但不至于占满一屏。
                    SubcomposeAsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(
                                localFile ?: if (isFace) fixedImageUrl else fixedImageUrl.biliImage(1080)
                            )
                            .crossfade(true)
                            .build(),
                        contentDescription = message.displayText(),
                        contentScale = if (isFace) ContentScale.Fit else ContentScale.Crop,
                        modifier = Modifier
                            .then(
                                if (isFace) Modifier.size(64.dp).align(Alignment.CenterHorizontally)
                                else Modifier.fillMaxWidth()
                            )
                            .clip(MaterialTheme.shapes.medium)
                            .then(
                                when {
                                    onImageClick != null && onLongClick != null -> Modifier.combinedClickable(
                                        onClick = { onImageClick(fixedImageUrl) },
                                        onLongClick = { onLongClick() }
                                    )
                                    onImageClick != null -> Modifier.clickable { onImageClick(fixedImageUrl) }
                                    else -> Modifier
                                }
                            )
                    ) {
                        if (isFace) {
                            SubcomposeAsyncImageContent()
                        } else {
                            val intrinsic = painter.intrinsicSize
                            val ratio = if (intrinsic.isSpecified &&
                                intrinsic.width > 0f && intrinsic.height > 0f
                            ) {
                                (intrinsic.width / intrinsic.height).coerceIn(0.8f, 2.0f)
                            } else {
                                1.2f
                            }
                            SubcomposeAsyncImageContent(
                                modifier = Modifier.fillMaxWidth().aspectRatio(ratio)
                            )
                        }
                    }
                } else {
                    Text(
                        text = message.displayText(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor.copy(alpha = 0.72f)
                    )
                }
            } else if (message.type == PrivateMessage.TYPE_PIC || message.type == PrivateMessage.TYPE_FACE) {
                // 图片地址缺失或已失效：显示文字占位，不要留空
                Text(
                    text = message.displayText(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor.copy(alpha = 0.72f)
                )
            }
            if (message.type != PrivateMessage.TYPE_PIC && message.type != PrivateMessage.TYPE_FACE) {
                val body = message.displayText()
                if (emotes.isNotEmpty() && body.contains('[')) {
                    val (bodyText, bodyInline) = parseRichText(body, emotes)
                    Text(
                        text = bodyText,
                        inlineContent = bodyInline,
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor
                    )
                } else {
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatMessageTime(message.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.64f)
                )
                if (message.isPending) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "发送中",
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor.copy(alpha = 0.64f)
                    )
                }
            }
        }
    }
}

/** 私信会话行固定高度，和滑动露出的 48dp 操作按钮对齐（见 [PrivateSessionCard] 注释）。 */
val SESSION_ROW_HEIGHT = 56.dp

@Composable
fun UnreadBadge(count: Int, modifier: Modifier = Modifier) {
    Text(
        text = if (count > 99) "99+" else count.toString(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onError,
        textAlign = TextAlign.Center,
        modifier = modifier
            .defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.error)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    )
}

fun formatMessageTime(timestamp: Long, fallback: String = ""): String {
    if (timestamp <= 0L) return fallback
    val format = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
    return format.format(Date(timestamp * 1000L))
}
