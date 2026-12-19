package com.qx.orbit.bili.presentation

import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.qx.orbit.bili.presentation.viewmodel.PhoneLoginState
import com.qx.orbit.bili.presentation.viewmodel.PhoneLoginViewModel
import com.qx.orbit.bili.data.api.CaptchaInfo
import com.qx.orbit.bili.data.api.CaptchaResult
import com.qx.orbit.bili.presentation.ui.components.GeetestDialog
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.wear.compose.foundation.pager.HorizontalPager
import androidx.wear.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.foundation.rotary.rotaryScrollable
import com.qx.orbit.bili.presentation.miuix.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.qx.orbit.bili.presentation.miuix.Button
import androidx.wear.compose.material3.ButtonDefaults
import com.qx.orbit.bili.presentation.miuix.CompactButton
import com.qx.orbit.bili.presentation.miuix.EdgeButton
import com.qx.orbit.bili.presentation.miuix.MiuixScaffold
import androidx.wear.compose.material3.EdgeButtonSize
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.qx.orbit.bili.presentation.miuix.FilledIconButton
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import com.qx.orbit.bili.presentation.ui.components.WearLoadingIndicator
import com.qx.orbit.bili.data.api.LoginApi
import com.qx.orbit.bili.presentation.viewmodel.HdQrCodeLoginViewModel
import com.qx.orbit.bili.presentation.viewmodel.HdQrStatus
import com.qx.orbit.bili.presentation.viewmodel.LoginState
import com.qx.orbit.bili.presentation.viewmodel.LoginViewModel
import com.qx.orbit.bili.util.SharedPreferencesUtil
import com.qx.orbit.bili.presentation.miuix.HorizontalPageIndicator
import androidx.wear.compose.material3.Icon
import com.qx.orbit.bili.presentation.miuix.ListHeader
import com.google.gson.Gson
import com.qx.orbit.bili.data.remote.CookieManager
import com.qx.orbit.bili.presentation.viewmodel.HdQrCodeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import coil.compose.AsyncImage
import com.qx.orbit.bili.R
import com.qx.orbit.bili.data.api.UserInfoApi
import com.qx.orbit.bili.presentation.theme.BiliPink
import kotlin.time.Duration.Companion.seconds
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.icon.extended.Forward
import top.yukonga.miuix.kmp.icon.extended.Hide
import top.yukonga.miuix.kmp.icon.extended.Ok
import top.yukonga.miuix.kmp.icon.extended.Show

/**
 * 单页登录界面（路由版）：HD 扫码 | 手机号 | Cookie 导入
 *
 * 真正的 UI 抽在 [LoginPager] 里 —— 首启引导也要用这套登录界面，
 * 但引导页跑在 Dialog 里、没有 NavController，所以不能把导航写死在组件内。
 */
@Composable
fun LoginScreen(
    navController: NavController,
    webLoginViewModel: LoginViewModel = viewModel(),
    hdLoginViewModel: HdQrCodeLoginViewModel = viewModel(),
    phoneLoginViewModel: PhoneLoginViewModel = viewModel(),
    onLoginSuccess: () -> Unit = {},
) {
    LoginPager(
        webLoginViewModel = webLoginViewModel,
        hdLoginViewModel = hdLoginViewModel,
        phoneLoginViewModel = phoneLoginViewModel,
        onLoginSuccess = {
            onLoginSuccess()
            navController.popBackStack()
        }
    )
}

/**
 * 登录界面本体：三页横向滑动 —— 扫码 / 手机号 / Cookie，底部页面指示器。
 *
 * [onSkip] 非空时多给一个「不登录，继续」的出口，首启引导用它放行，
 * 普通登录路由传 null，行为和以前完全一致。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LoginPager(
    webLoginViewModel: LoginViewModel = viewModel(),
    hdLoginViewModel: HdQrCodeLoginViewModel = viewModel(),
    phoneLoginViewModel: PhoneLoginViewModel = viewModel(),
    onLoginSuccess: () -> Unit,
    onSkip: (() -> Unit)? = null,
) {
    val webState by webLoginViewModel.state.collectAsState()
    val hdState by hdLoginViewModel.uiState.collectAsState()
    val phoneState by phoneLoginViewModel.state.collectAsState()
    val phoneCooldown by phoneLoginViewModel.cooldown.collectAsState()
    val useHdQrCode = remember { SharedPreferencesUtil.getBoolean("use_hd_qr_code", true) }
    var loginCompleted by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        CookieManager.beginAccountLogin()
        onDispose {
            if (!loginCompleted) {
                CookieManager.cancelAccountLogin()
            }
        }
    }

    val finishLogin: () -> Unit = {
        loginCompleted = true
        onLoginSuccess()
    }

    val pagerState = rememberPagerState(pageCount = { 3 })
    val coroutineScope = rememberCoroutineScope()
    // 表冠翻页：Pager 用官方的 snapBehavior，滚轮一格翻一页，带吸附和触觉反馈。
    // 自己手搓 onRotaryScrollEvent 也能翻，但没有 snap，滚起来是一格一格抖的。
    val rotaryFocus = remember { FocusRequester() }
    val pagerRotaryBehavior = RotaryScrollableDefaults.snapBehavior(pagerState)
    LaunchedEffect(Unit) {
        runCatching { rotaryFocus.requestFocus() }
    }

    MiuixScaffold(
        edgeButton = {
            // 底部只有一个「不登录，继续」时，按引导页第 1 页的样式固定为 EdgeButton
            if (onSkip != null) {
                EdgeButton(
                    onClick = onSkip,
                    buttonSize = EdgeButtonSize.Small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        iconColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text("不登录，继续", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
    ) { contentPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (onSkip != null) contentPadding.calculateBottomPadding() else 0.dp)
                .focusRequester(rotaryFocus)
                .focusable()
                .rotaryScrollable(
                    behavior = pagerRotaryBehavior,
                    focusRequester = rotaryFocus,
                    reverseDirection = false
                ),
        ) {
            HorizontalPager(
                state = pagerState,
                // 底部留出页面指示器的高度，否则最后一行内容会被压在下面
                modifier = Modifier.fillMaxSize().padding(bottom = 20.dp),
            ) { page ->
                when (page) {
                    0 -> {
                        if (useHdQrCode) {
                            HdQrPage(hdState, hdLoginViewModel, onLoginSuccess = {
                                finishLogin()
                            })
                        } else {
                            WebQrPage(webState, webLoginViewModel, onLoginSuccess = {
                                finishLogin()
                            })
                        }
                    }
                    1 -> PhoneLoginPage(
                        state = phoneState,
                        cooldown = phoneCooldown,
                        onLogin = { phone, password -> phoneLoginViewModel.login(phone, password) },
                        onSendSms = { phone -> phoneLoginViewModel.sendSms(phone) },
                        onGeetestPassed = { result -> phoneLoginViewModel.onGeetestPassed(result) },
                        onCancelGeetest = { phoneLoginViewModel.cancelGeetest() },
                        onGeetestFailed = { reason -> phoneLoginViewModel.onGeetestFailed(reason) },
                        onLoginSms = { phone, code -> phoneLoginViewModel.loginWithSms(phone, code) },
                        onSendRiskSms = { phoneLoginViewModel.sendRiskSms() },
                        onSubmitRiskCode = { code -> phoneLoginViewModel.submitRiskCode(code) },
                        onCancelRiskVerify = { phoneLoginViewModel.cancelRiskVerify() },
                        onClearError = { phoneLoginViewModel.clearError() },
                        onSwitchToQr = {
                            coroutineScope.launch { pagerState.animateScrollToPage(0) }
                        },
                        onLoginSuccess = { finishLogin() }
                    )
                    2 -> CookieImportPage(onLoginSuccess = {
                        finishLogin()
                    })
                }
            }
            HorizontalPageIndicator(
                pagerState = pagerState,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
            )
        }
    }
}

// ── Web QR ──

@Composable
private fun WebQrPage(state: LoginState, vm: LoginViewModel, onLoginSuccess: () -> Unit) {
    LaunchedEffect(Unit) {
        if (state is LoginState.Initial) vm.startLogin()
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            when (state) {
                is LoginState.Initial, is LoginState.LoadingQRCode -> {
                    WearLoadingIndicator(size = 40.dp)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("正在获取二维码", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
                is LoginState.QRCodeReady -> {
                    QrContent(state.qrImage, state.message)
                }
                is LoginState.Error -> {
                    ErrorContent(state.error) { vm.startLogin() }
                }
                is LoginState.Success -> {
                    SuccessContent(onDone = onLoginSuccess)
                }
            }
        }
    }
}

// ── HD QR ──

@Composable
private fun HdQrPage(state: HdQrCodeState, vm: HdQrCodeLoginViewModel, onLoginSuccess: () -> Unit) {
    LaunchedEffect(Unit) {
        if (state.status == HdQrStatus.REQUESTING) vm.requestQrCode()
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            when (state.status) {
                HdQrStatus.REQUESTING -> {
                    WearLoadingIndicator(size = 40.dp)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("正在获取二维码", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                HdQrStatus.WAITING -> {
                    QrContent(
                        qrImage = state.qrCodeUrl?.let { LoginApi.generateQRCodeBitmap(it, 300) },
                        message = "使用哔哩哔哩 App 扫码",
                    )
                }
                HdQrStatus.SCANNED -> {
                    Box(modifier = Modifier.size(100.dp), contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(50)).background(BiliPink),
                            contentAlignment = Alignment.Center,
                        ) { Icon(MiuixIcons.Regular.Ok, "Scanned", tint = Color.White) }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("请在手机上确认登录", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = BiliPink, textAlign = TextAlign.Center)
                }
                HdQrStatus.EXPIRED -> ErrorContent("二维码已过期") { vm.requestQrCode() }
                HdQrStatus.ERROR -> ErrorContent(state.error ?: "加载失败") { vm.requestQrCode() }
                HdQrStatus.LOGIN_SUCCESS -> SuccessContent(onDone = onLoginSuccess)
            }
        }
    }
}

// ── 手机号登录（原生，不跳网页） ──

/**
 * 手机号登录：支持「密码」与「短信验证码」两种方式，全部原生界面，不打开网页。
 *
 * 验证码方式被风控拦下时会弹出极验滑块（只有滑块这一步用 WebView 渲染，其余全原生），
 * 通过后自动重发并继续登录。
 */
@Composable
private fun PhoneLoginPage(
    state: PhoneLoginState,
    cooldown: Int,
    onLogin: (String, String) -> Unit,
    onSendSms: (String) -> Unit,
    onGeetestPassed: (CaptchaResult) -> Unit,
    onCancelGeetest: () -> Unit,
    onGeetestFailed: (String) -> Unit,
    onLoginSms: (String, String) -> Unit,
    onSendRiskSms: () -> Unit,
    onSubmitRiskCode: (String) -> Unit,
    onCancelRiskVerify: () -> Unit,
    onClearError: () -> Unit,
    onSwitchToQr: () -> Unit,
    onLoginSuccess: () -> Unit
) {
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var smsCode by remember { mutableStateOf("") }
    var useSms by remember { mutableStateOf(false) }   // false=密码登录，true=验证码登录
    var step by remember { mutableStateOf(1) }         // 1 手机号，2 密码/验证码
    var showPassword by remember { mutableStateOf(false) }
    var geetest by remember { mutableStateOf<CaptchaInfo?>(null) }
    // 风险验证（safecenter）流程：滑块弹过之后仍停留在验证码页
    var riskMode by remember { mutableStateOf(false) }
    var riskCode by remember { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current

    if (state is PhoneLoginState.Success) {
        SuccessContent(onDone = onLoginSuccess)
        return
    }

    // 后端要求人机验证时弹出滑块（密码、发码、风险验证共用这一个弹窗）
    LaunchedEffect(state) {
        when (state) {
            is PhoneLoginState.NeedGeetest -> geetest = state.captcha
            is PhoneLoginState.RiskVerify -> riskMode = true
            else -> Unit
        }
    }
    // 短信发出后自动进入填验证码这一步
    LaunchedEffect(state) {
        if (state is PhoneLoginState.SmsSent) {
            step = 2
            onClearError()
        }
    }

    val submit = {
        if (state !is PhoneLoginState.Loading) {
            keyboardController?.hide()
            if (useSms) onLoginSms(phone, smsCode) else onLogin(phone, password)
        }
    }

    geetest?.let { captcha ->
        GeetestDialog(
            captcha = captcha,
            onSuccess = { result ->
                geetest = null
                onGeetestPassed(result)
            },
            onFailed = { reason ->
                geetest = null
                onGeetestFailed(reason)
            },
            onCancel = {
                geetest = null
                onCancelGeetest()
            }
        )
    }

    if (riskMode) {
        RiskVerifyPage(
            state = state,
            cooldown = cooldown,
            code = riskCode,
            onCodeChange = { value ->
                riskCode = value.filter { it.isDigit() }.take(6)
                onClearError()
            },
            onSendSms = {
                keyboardController?.hide()
                onClearError()
                onSendRiskSms()
            },
            onSubmit = {
                keyboardController?.hide()
                onSubmitRiskCode(riskCode)
            },
            onExit = {
                riskMode = false
                riskCode = ""
                onCancelRiskVerify()
            }
        )
        return
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            ListHeader {
                Text(
                    text = if (step == 1) "手机号登录" else if (useSms) "输入验证码" else "输入密码",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (step == 1) {
                // 登录方式切换
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ModeChip("密码", selected = !useSms) {
                        if (!useSms) return@ModeChip
                        useSms = false
                        onClearError()
                    }
                    Spacer(Modifier.width(6.dp))
                    ModeChip("验证码", selected = useSms) {
                        if (useSms) return@ModeChip
                        useSms = true
                        onClearError()
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = phone,
                    onValueChange = { value ->
                        phone = value.filter { it.isDigit() }.take(11)
                        onClearError()
                    },
                    placeholder = {
                        Text("+86 手机号", color = MaterialTheme.colorScheme.outline, maxLines = 1)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(50.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedBorderColor = MaterialTheme.colorScheme.background,
                        unfocusedBorderColor = MaterialTheme.colorScheme.background
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(onNext = {
                        if (phone.length == 11) {
                            keyboardController?.hide()
                            step = 2
                        }
                    }),
                    modifier = Modifier.fillMaxWidth()
                )

                if (state is PhoneLoginState.Failed) {
                    Spacer(modifier = Modifier.height(4.dp))
                    ErrorHint(
                        message = state.message,
                        needCaptcha = state.needCaptcha,
                        onSwitchToQr = onSwitchToQr
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                FilledIconButton(
                    onClick = {
                        keyboardController?.hide()
                        step = 2
                    },
                    modifier = Modifier.size(IconButtonDefaults.DefaultButtonSize),
                    enabled = phone.length == 11 && state !is PhoneLoginState.Loading,
                    shapes = IconButtonDefaults.animatedShapes(),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = MiuixIcons.Regular.Forward,
                        contentDescription = "下一步",
                        modifier = Modifier.size(24.dp)
                    )
                }
            } else {
                Text(
                    text = "+86 $phone",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))

                if (useSms) {
                    OutlinedTextField(
                        value = smsCode,
                        onValueChange = { value ->
                            smsCode = value.filter { it.isDigit() }.take(6)
                            onClearError()
                        },
                        placeholder = {
                            Text("短信验证码", color = MaterialTheme.colorScheme.outline, maxLines = 1)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(50.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.background,
                            unfocusedBorderColor = MaterialTheme.colorScheme.background
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.NumberPassword,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    // 发送 / 重发验证码
                    Text(
                        text = if (cooldown > 0) "${cooldown}s 后可重发" else "发送验证码",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (cooldown > 0 || state is PhoneLoginState.Loading)
                            MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = cooldown == 0 && state !is PhoneLoginState.Loading) {
                                keyboardController?.hide()
                                onClearError()
                                onSendSms(phone)
                            }
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                    )
                } else {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; onClearError() },
                        placeholder = {
                            Text("密码", color = MaterialTheme.colorScheme.outline, maxLines = 1)
                        },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None
                        else PasswordVisualTransformation(),
                        trailingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { showPassword = !showPassword },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (showPassword) MiuixIcons.Regular.Hide else MiuixIcons.Regular.Show,
                                    contentDescription = if (showPassword) "隐藏密码" else "显示密码",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        shape = RoundedCornerShape(50.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedBorderColor = MaterialTheme.colorScheme.background,
                            unfocusedBorderColor = MaterialTheme.colorScheme.background
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (state is PhoneLoginState.Failed) {
                    Spacer(modifier = Modifier.height(4.dp))
                    ErrorHint(
                        message = state.message,
                        needCaptcha = state.needCaptcha,
                        onSwitchToQr = onSwitchToQr
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledIconButton(
                        onClick = {
                            if (state !is PhoneLoginState.Loading) {
                                keyboardController?.hide()
                                onClearError()
                                step = 1
                            }
                        },
                        modifier = Modifier.size(IconButtonDefaults.DefaultButtonSize),
                        shapes = IconButtonDefaults.animatedShapes(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Regular.Back,
                            contentDescription = "返回",
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    FilledIconButton(
                        onClick = { submit() },
                        modifier = Modifier.size(IconButtonDefaults.DefaultButtonSize),
                        enabled = (if (useSms) smsCode.length >= 4 else password.isNotBlank()) &&
                            state !is PhoneLoginState.Loading,
                        shapes = IconButtonDefaults.animatedShapes(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        if (state is PhoneLoginState.Loading) {
                            WearLoadingIndicator(size = 20.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(
                                imageVector = MiuixIcons.Regular.Ok,
                                contentDescription = "登录",
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 登录环境风险验证页（safecenter）。
 *
 * 密码/验证码登录命中「本次登录环境存在风险」时进到这里：
 * 先发短信（这一步也要过极验），再输入验证码，用交换码换 Cookie 完成登录。
 */
@Composable
private fun RiskVerifyPage(
    state: PhoneLoginState,
    cooldown: Int,
    code: String,
    onCodeChange: (String) -> Unit,
    onSendSms: () -> Unit,
    onSubmit: () -> Unit,
    onExit: () -> Unit
) {
    val riskState = state as? PhoneLoginState.RiskVerify
    val hint = riskState?.hint ?: "本次登录环境存在风险，需要短信验证"
    val codeSent = riskState?.codeSent == true
    val loading = state is PhoneLoginState.Loading

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            ListHeader {
                Text(
                    text = "安全验证",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = hint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))

            OutlinedTextField(
                value = code,
                onValueChange = onCodeChange,
                placeholder = {
                    Text("短信验证码", color = MaterialTheme.colorScheme.outline, maxLines = 1)
                },
                singleLine = true,
                shape = RoundedCornerShape(50.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    focusedBorderColor = MaterialTheme.colorScheme.background,
                    unfocusedBorderColor = MaterialTheme.colorScheme.background
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.NumberPassword,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = when {
                    cooldown > 0 -> "${cooldown}s 后可重发"
                    codeSent -> "重新发送验证码"
                    else -> "发送验证码"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (cooldown > 0 || loading) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = cooldown == 0 && !loading) { onSendSms() }
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            )

            if (state is PhoneLoginState.Failed) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFF5C5C),
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledIconButton(
                    onClick = onExit,
                    modifier = Modifier.size(IconButtonDefaults.DefaultButtonSize),
                    shapes = IconButtonDefaults.animatedShapes(),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        imageVector = MiuixIcons.Regular.Back,
                        contentDescription = "返回",
                        modifier = Modifier.size(24.dp)
                    )
                }
                FilledIconButton(
                    onClick = onSubmit,
                    modifier = Modifier.size(IconButtonDefaults.DefaultButtonSize),
                    enabled = code.length >= 4 && !loading,
                    shapes = IconButtonDefaults.animatedShapes(),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    if (loading) {
                        WearLoadingIndicator(size = 20.dp, color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Icon(
                            imageVector = MiuixIcons.Regular.Ok,
                            contentDescription = "验证",
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

/** 密码 / 验证码 切换小胶囊。 */
@Composable
private fun ModeChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceContainer
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/** 错误提示；被风控时额外给一个切到扫码的入口。 */
@Composable
private fun ErrorHint(message: String, needCaptcha: Boolean, onSwitchToQr: () -> Unit) {
    Text(
        text = message,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.error,
        textAlign = TextAlign.Center
    )
    if (needCaptcha) {
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "点这里改用扫码登录",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable { onSwitchToQr() }
                .padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}


// ── Cookie 导入 ──

@Composable
private fun CookieImportPage(onLoginSuccess: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var isSuccess by remember { mutableStateOf(false) }
    var isChecking by remember { mutableStateOf(false) }
    val keyboardController = LocalSoftwareKeyboardController.current

    val coroutineScope = rememberCoroutineScope()

    val performImport = {
        if (!isChecking) {
            keyboardController?.hide()
            isChecking = true
            coroutineScope.launch {
                try {
                    val data = Gson().fromJson(text, CookieImportData::class.java)
                    requireNotNull(data.cookies) { "缺少 cookies" }
                    data.cookies.forEach { CookieManager.putCookie(it.name, it.value) }
                    val navInfo = UserInfoApi.getNavInfo()
                    if (navInfo != null && navInfo.isLogin) {
                        isSuccess = true
                    } else {
                        CookieManager.clearCookie()
                        error = "Cookie 无效或已过期"
                    }
                } catch (e: Exception) {
                    error = e.message ?: "解析失败"
                } finally {
                    isChecking = false
                }
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (isSuccess) {
                SuccessContent(onDone = { onLoginSuccess() })
            } else {
                ListHeader() {
                    Text(text = "Cookie 导入", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface) }
                if (error != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(error!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                }
                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; error = null },
                    placeholder = {
                        Text("粘贴 cookie JSON", color = MaterialTheme.colorScheme.outline, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(50.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedBorderColor = MaterialTheme.colorScheme.background,
                        unfocusedBorderColor = MaterialTheme.colorScheme.background
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { performImport() }),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                FilledIconButton(
                    onClick = { performImport() },
                    modifier = Modifier.size(IconButtonDefaults.DefaultButtonSize),
                    enabled = text.isNotBlank() && error == null && !isChecking,
                    shapes = IconButtonDefaults.animatedShapes(),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    if (isChecking) {
                        WearLoadingIndicator()
                    } else {
                        Icon(imageVector = MiuixIcons.Regular.Ok, contentDescription = "导入")
                    }
                }
            }
        }
    }
}

// ── 共用组件 ──

@Composable
private fun QrContent(qrImage: android.graphics.Bitmap?, message: String) {
    val isScanned = message.contains("已扫码") || message.contains("手机上")

    Text("扫码登录", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    Spacer(modifier = Modifier.height(6.dp))

    if (isScanned) {
        Box(modifier = Modifier.size(100.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(50)).background(BiliPink),
                contentAlignment = Alignment.Center,
            ) { Icon(MiuixIcons.Regular.Ok, "Scanned", tint = Color.White) }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(message, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = BiliPink, textAlign = TextAlign.Center)
    } else {
        Box(modifier = Modifier.size(140.dp).clip(RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
            if (qrImage != null) {
                Image(bitmap = qrImage.asImageBitmap(), contentDescription = "QR Code", modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)))
            } else {
                WearLoadingIndicator(size = 24.dp, color = BiliPink, strokeWidth = 2.dp)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(message, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ErrorContent(error: String, onRetry: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onRetry() },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(R.drawable.bili_2233_fail),
                contentDescription = "Error",
                modifier = Modifier.fillMaxWidth().offset(y = (-15).dp)
            )
            Text(
                text = "加载失败，点击重试",
                modifier = Modifier.fillMaxWidth().offset(y = (-10).dp),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun SuccessContent(onDone: () -> Unit) {
    var navInfo by remember { mutableStateOf<UserInfoApi.NavInfoData?>(null) }
    var imageLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        navInfo = UserInfoApi.getNavInfo()
        navInfo?.takeIf { it.isLogin && it.mid > 0L }?.let { info ->
            CookieManager.saveCurrentAccount(
                mid = info.mid,
                name = info.uname.orEmpty(),
                avatarUrl = info.face.orEmpty(),
            )
        }
    }
    
    LaunchedEffect(navInfo, imageLoaded) {
        if (navInfo != null) {
            if (navInfo!!.face == null || imageLoaded) {
                delay(3.seconds)
                onDone()
            }
        }
    }

    if (navInfo == null) {
        WearLoadingIndicator(size = 40.dp)
        Spacer(modifier = Modifier.height(16.dp))
        Text("正在加载信息", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    } else {
        if (navInfo?.face != null) {
            AsyncImage(
                model = navInfo!!.face,
                contentDescription = "Avatar",
                modifier = Modifier.size(64.dp).clip(CircleShape),
                onSuccess = { imageLoaded = true },
                onError = { imageLoaded = true }
            )
        } else {
            Box(
                modifier = Modifier.size(64.dp).clip(CircleShape).background(BiliPink),
                contentAlignment = Alignment.Center
            ) {}
        }
        Spacer(modifier = Modifier.height(12.dp))
        if (!navInfo?.uname.isNullOrBlank()) {
            Text(
                text = "欢迎回来，\n${navInfo!!.uname}",
                color = BiliPink,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                // 两行文案要占满可用宽度，Centered 对齐才有「水平居中」的效果；
                // 之前这里宽度是 wrapContent，长名字会被挤到左边
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Text(
                text = "登录成功",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "将自动跳转主页",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private data class CookieImportData(
    val cookies: List<CookieImportItem>? = null,
)
private data class CookieImportItem(
    val name: String = "",
    val value: String = "",
)
