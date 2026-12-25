package com.qx.orbit.bili.presentation.about

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.EdgeButton
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.runtime.Composable
import com.qx.orbit.bili.BuildConfig
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.ScreenScaffoldDefaults.contentPadding
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TitleCard
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.compose.foundation.text.ClickableText
import com.qx.orbit.bili.R
import com.qx.orbit.bili.core.api.OrbitContributorId
import com.qx.orbit.bili.core.api.orbitContributors
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.ui.components.RoundToast
import com.qx.orbit.bili.presentation.ui.components.WysAlertDialog
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.presentation.util.parseRichText
import com.qx.orbit.bili.presentation.announce.CheckUpdateButton
import com.qx.orbit.bili.presentation.settings.SettingIconBadge
import com.qx.orbit.bili.data.announce.AnnouncementRepository
import com.qx.orbit.bili.util.AppConfig
import androidx.compose.runtime.collectAsState
import androidx.wear.compose.material3.SurfaceTransformation


@Composable
fun AboutScreen(navController: NavController) {
    var showLicense by rememberSaveable { mutableStateOf(false) }
    if (showLicense) OpenSourceLicenseDialog { showLicense = false }
    val context = LocalContext.current
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    var showBrowserError by remember { mutableStateOf(false) }
    val isRound = LocalScreenRound.current
    var showDonationDialog by remember { mutableStateOf(false) }
    // 二创作者条目点开的说明弹窗：标题是成员名，正文是分工，避免只有一段无标题的正文。
    var memberInfo by remember { mutableStateOf<Pair<String, String>?>(null) }
    ScreenScaffold(
        scrollState = listState,
        contentPadding = contentPadding
    ) { it ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = it,
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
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
                    Text(text = stringResource(R.string.about_software), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.W700)
                }
            }

            // 应用图标和名称
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { if (isRound) { with(transformationSpec) { applyContainerTransformation(scrollProgress) } } }
                        .adaptiveTransformedHeight(this, transformationSpec),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.orbit),
                        contentDescription = "App Icon",
                        modifier = Modifier
                            .size(80.dp)
                    )
                }
            }
            item {
                Column(
                    modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { if (isRound) { with(transformationSpec) { applyContainerTransformation(scrollProgress) } } }
                    .adaptiveTransformedHeight(this, transformationSpec),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(text = stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.W700)
                    // 版本信息同一行：左框是上游源码版本，右框是当前应用版本，点任意一个都计入解锁次数
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, start = 12.dp, end = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VersionBox(
                            caption = "上游源码",
                            version = AppConfig.UPSTREAM_VERSION,
                            onClick = { },
                            modifier = Modifier.weight(1f)
                        )
                        VersionBox(
                            caption = "当前应用",
                            version = BuildConfig.VERSION_NAME,
                            onClick = { },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = Build.MODEL,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            item { Spacer(modifier = Modifier.height(8.dp).adaptiveTransformedHeight(this, transformationSpec)) }

            // 简介
            item {
                val uriHandler = LocalUriHandler.current
                val clipboardManager = LocalClipboardManager.current
                val descText = stringResource(R.string.about_description)
                val (annotatedDesc, _) = parseRichText(descText, emptyMap())
                fun openUrl(url: String) {
                    try {
                        uriHandler.openUri(url)
                    } catch (_: Exception) {
                        clipboardManager.setText(AnnotatedString(url))
                        RoundToast.show(context, "链接已复制到剪贴板")
                    }
                }
                TitleCard(
                    onClick = { },
                    title = { Text(stringResource(R.string.software_intro)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                ) {
                    ClickableText(
                        text = annotatedDesc,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        onClick = { offset ->
                            annotatedDesc.getStringAnnotations(tag = "URL", start = offset, end = offset)
                                .firstOrNull()?.let { openUrl(it.item) }
                            annotatedDesc.getStringAnnotations(tag = "VIDEO", start = offset, end = offset)
                                .firstOrNull()?.let { openUrl(it.item) }
                        }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp).adaptiveTransformedHeight(this, transformationSpec)) }

            // 检查更新（Gitee 仓库：AI Orbit）
            // 两个按钮各自独立成 item：以前塞在同一个 Column 里、只在外层做了变形，
            // 圆屏上下边缘滚动时它们不会跟着缩小，而是直接被切掉。
            item {
                CheckUpdateButton(
                    onClick = { navController.navigate("update") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                )
            }

            item {
                val annCount by AnnouncementRepository.items.collectAsState()
                val unreadCount = AnnouncementRepository.unread.collectAsState().value.size
                Button(
                    onClick = { navController.navigate("announcements") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    icon = {
                        // 图标跟随「设置项图标」开关，带圆形底座跟设置条目一致；
                        // 直接复用菜单里那个 Campaign，跟菜单里的公告图标一模一样
                        if (AppConfig.settingsIconsEnabled) {
                            SettingIconBadge(imageVector = Icons.Default.Campaign)
                        }
                    },
                    label = { Text("公告") },
                    secondaryLabel = {
                        Text(
                            text = if (unreadCount > 0) "有 $unreadCount 条未读" else "共 ${annCount.size} 条",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                )
            }

            // 协议入口放在公告下面：声明（GPL-3.0 开源 + AI 辅助制作）+ 用户协议
            item {
                Button(
                    onClick = { navController.navigate("license_gpl") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    icon = {
                        if (AppConfig.settingsIconsEnabled) {
                            SettingIconBadge(imageVector = Icons.Default.Code)
                        }
                    },
                    label = { Text("GPL-3.0 声明") },
                    secondaryLabel = {
                        Text(
                            text = "GPL-3.0 协议开源 · AI 辅助制作",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            item {
                Button(
                    onClick = { navController.navigate("license_user_agreement") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    icon = {
                        if (AppConfig.settingsIconsEnabled) {
                            SettingIconBadge(imageVector = Icons.Default.Description)
                        }
                    },
                    label = { Text("用户协议") },
                    secondaryLabel = {
                        Text(
                            text = "Orbit 用户协议与声明",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            item { Spacer(modifier = Modifier.height(8.dp).adaptiveTransformedHeight(this, transformationSpec)) }

            // 原作者 / 开发人员名单：头像 + 名字 + 角色，点开是「支持开发」弹窗
            item {
                Text(
                    text = "开发人员名单",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier
                        .padding(bottom = 4.dp)
                        .graphicsLayer { if (isRound) { with(transformationSpec) { applyContainerTransformation(scrollProgress) } } }
                        .adaptiveTransformedHeight(this, transformationSpec)
                )
            }

            items(orbitContributors) { contributor ->
                val iconRes = when (contributor.id) {
                    OrbitContributorId.QINXIAN -> R.drawable.qinxian
                    OrbitContributorId.IAM_RJ -> R.drawable.iam_rj
                    OrbitContributorId.YOUSHEN2 -> R.drawable.contributor_youshen2
                    OrbitContributorId.HAICHUAN_WANG1 -> R.drawable.contributor_haichuan_wang1
                    OrbitContributorId.RECHOILLES -> R.drawable.contributor_rechoilles
                    OrbitContributorId.GFHDHYTGHD -> R.drawable.contributor_gfhdhytghd
                    OrbitContributorId.STAR_ZER0 -> R.drawable.contributor_star_zer0
                    OrbitContributorId.TY -> R.drawable.contributor_ty
                }
                Button(
                    onClick = { showDonationDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                        secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    icon = {
                        Image(
                            painter = painterResource(id = iconRes),
                            contentDescription = contributor.displayName,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    },
                    label = {
                        Text(
                            text = contributor.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    secondaryLabel = {
                        Text(
                            text = contributor.role.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
            item(key = "cnwearoverlay") {
                TitleCard(
                    onClick = { showLicense = true },
                    title = { Text("开源许可证") },
                    modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                ) {
                    Text(
                        text = "CN Wear Overlay · Apache-2.0 WITH LLVM-exception\nRoboto Flex · SIL OFL 1.1",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // 捐赠按钮
            item {
                Button(
                    onClick = { showDonationDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    icon = {
                        Icon(Icons.Default.Coffee, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                    },
                    label = {
                        Text(
                            text = "支持开发",
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                )
            }
            // 二创作者
            item {
                Text(
                    text = "二创作者",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier
                        .padding(top = 10.dp, bottom = 4.dp)
                        .graphicsLayer { if (isRound) { with(transformationSpec) { applyContainerTransformation(scrollProgress) } } }
                        .adaptiveTransformedHeight(this, transformationSpec)
                )
            }

            // 两个成员各自一条 item，onClick 明确绑定本人，不再走 items() 的泛型 lambda。
            item {
                CreatorCard(
                    name = "鹤枫万叶",
                    iconRes = R.drawable.hefengwanye,
                    desc = "发起者",
                    // 纯展示条目：点了不弹任何东西
                    onClick = { },
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                )
            }
            item {
                CreatorCard(
                    name = "DeepSeek Harness",
                    iconRes = R.drawable.deepseek,
                    desc = "辅助",
                    onClick = { memberInfo = "DeepSeek Harness" to DEEPSEEK_MEMBER_NOTE },
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                )
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
        DonationDialog(
            show = showDonationDialog,
            onDismissRequest = { showDonationDialog = false },
            onConfirm = { showDonationDialog = false }
        )
        memberInfo?.let { (name, intro) ->
            WysAlertDialog(
                show = true,
                onDismissRequest = { memberInfo = null },
                onConfirm = { memberInfo = null },
                title = name,
                content = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        intro.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            )
        }
    }
}

/**
 * 点「DeepSeek Harness」弹出的正文。
 * 角色说明就不写了，这条彩蛋是发起者指定的原文。
 */
private const val DEEPSEEK_MEMBER_NOTE = "我才不是大肥鱼！"

/** 「二创作者」条目：头像 + 名字 + 角色，点击弹出带标题的说明窗口。 */
@Composable
private fun CreatorCard(
    name: String,
    iconRes: Int,
    desc: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        transformation = transformation,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.primary,
            secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        icon = {
            Image(
                painter = painterResource(id = iconRes),
                contentDescription = name,
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        },
        label = {
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        secondaryLabel = {
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    )
}

/** 关于页版本号小方框：上面一行说明文字，下面一行版本号，整体可点击。 */
@Composable
private fun VersionBox(
    caption: String,
    version: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = caption,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = version,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun OpenSourceLicenseDialog(onDismiss: () -> Unit) {
    val assets = LocalContext.current.assets
    val paragraphs = remember(assets) {
        listOf(
            "CN Wear Overlay 1.2.2 · Star_ZER0" to "licenses/cnwearoverlay/LICENSE.txt",
            "Roboto Flex · SIL Open Font License 1.1" to "licenses/robotoflex/OFL.txt"
        ).flatMap { (title, path) ->
            listOf(title) + assets.open(path).bufferedReader().use { it.readText() }
                .trim().split("\n\n").map { paragraph -> paragraph.lineSequence().joinToString(" ") { it.trim() } }
        }
    }
    AlertDialog(
        visible = true,
        onDismissRequest = onDismiss,
        title = { Text("开源许可证") },
        edgeButton = { EdgeButton(onClick = onDismiss) { Text("返回") } },
    ) {
        paragraphs.forEach { paragraph ->
            item { Text(paragraph, style = MaterialTheme.typography.bodySmall) }
        }
    }
}
