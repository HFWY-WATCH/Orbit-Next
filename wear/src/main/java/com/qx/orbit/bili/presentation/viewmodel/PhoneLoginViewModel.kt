package com.qx.orbit.bili.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qx.orbit.bili.data.api.CaptchaInfo
import com.qx.orbit.bili.data.api.CaptchaResult
import com.qx.orbit.bili.data.api.LoginOutcome
import com.qx.orbit.bili.data.api.PassportLoginApi
import com.qx.orbit.bili.data.api.RiskCaptcha
import com.qx.orbit.bili.data.api.SmsOutcome
import com.qx.orbit.bili.data.api.UserInfoApi
import com.qx.orbit.bili.data.remote.CookieManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class PhoneLoginState {
    object Idle : PhoneLoginState()
    object Loading : PhoneLoginState()

    data class Failed(
        val message: String,
        val needCaptcha: Boolean = false
    ) : PhoneLoginState()

    object Success : PhoneLoginState()

    /** 短信已发出，等用户填验证码。 */
    object SmsSent : PhoneLoginState()

    /** 需要先过极验滑块（登录、发码都会走到这里）。 */
    data class NeedGeetest(
        val captcha: CaptchaInfo,
        val message: String = "请先完成人机验证"
    ) : PhoneLoginState()

    /** 登录环境被判定有风险，需要手机号验证。 */
    data class RiskVerify(
        val hint: String,
        val codeSent: Boolean = false
    ) : PhoneLoginState()
}

/**
 * 手机号登录：支持「密码」和「短信验证码」两种方式，全部原生界面。
 *
 * B 站现在**任何一次**密码/短信登录都必须先过极验（否则统一返回 -105），
 * 所以流程被拆成两步：
 * 1. 先取一组极验参数（`/x/passport-login/captcha`）→ 弹滑块；
 * 2. 滑块通过后带着 validate/seccode 再提交，号码/密码不合法时才会得到真正的业务错误。
 *
 * 如果登录返回 `status=2`（异地/新设备风控），自动转入 safecenter 手机号验证流程：
 * 取风险极验参数 → 弹滑块 → 发短信 → 校验验证码 → 交换 Cookie。
 */
class PhoneLoginViewModel : ViewModel() {

    private val _state = MutableStateFlow<PhoneLoginState>(PhoneLoginState.Idle)
    val state: StateFlow<PhoneLoginState> = _state.asStateFlow()

    /** 短信重发倒计时（秒）。 */
    private val _cooldown = MutableStateFlow(0)
    val cooldown: StateFlow<Int> = _cooldown.asStateFlow()

    /** 等滑块通过与哪一步有关，通过后按这里继续。 */
    private sealed class Pending {
        data class Password(val phone: String, val password: String) : Pending()
        data class SendSms(val phone: String) : Pending()
        data class RiskSms(val tmpToken: String, val requestId: String) : Pending()
    }

    private var pending: Pending? = null

    /** 短信登录要用的 captcha_key（发码成功时拿到）。 */
    private var smsCaptchaKey: String? = null

    // 风险验证流程
    private var riskTmpToken: String = ""
    private var riskRequestId: String = ""
    private var riskCaptcha: RiskCaptcha? = null
    private var riskCaptchaKey: String = ""

    // ===== 密码登录 =====

    fun login(phone: String, password: String) {
        if (_state.value is PhoneLoginState.Loading) return
        val tel = phone.filter { it.isDigit() }
        if (tel.length != 11) {
            _state.value = PhoneLoginState.Failed("请输入 11 位手机号码")
            return
        }
        if (password.isBlank()) {
            _state.value = PhoneLoginState.Failed("请输入密码")
            return
        }
        _state.value = PhoneLoginState.Loading
        viewModelScope.launch {
            val captcha = PassportLoginApi.fetchCaptcha()
            if (captcha == null) {
                submitPassword(tel, password, null)
            } else {
                pending = Pending.Password(tel, password)
                _state.value = PhoneLoginState.NeedGeetest(captcha)
            }
        }
    }

    private suspend fun submitPassword(tel: String, password: String, captcha: CaptchaResult?) {
        _state.value = PhoneLoginState.Loading
        val outcome = runCatching { PassportLoginApi.loginByPassword(tel, password, captcha) }
            .getOrElse { err ->
                _state.value = PhoneLoginState.Failed(
                    "登录出错：${err.message?.takeIf { it.isNotBlank() } ?: "网络异常，请重试"}"
                )
                return
            }
        when (outcome) {
            is LoginOutcome.Ok -> finishLogin(outcome.cookies)
            is LoginOutcome.NeedCaptcha -> {
                pending = Pending.Password(tel, password)
                _state.value = PhoneLoginState.NeedGeetest(outcome.captcha, outcome.message)
            }

            is LoginOutcome.NeedRiskVerify -> startRiskVerify(outcome)
            is LoginOutcome.Fail -> _state.value = PhoneLoginState.Failed(outcome.message)
        }
    }

    // ===== 短信验证码登录 =====

    fun sendSms(phone: String) {
        if (_state.value is PhoneLoginState.Loading) return
        val tel = phone.filter { it.isDigit() }
        if (tel.length != 11) {
            _state.value = PhoneLoginState.Failed("请输入 11 位手机号码")
            return
        }
        _state.value = PhoneLoginState.Loading
        viewModelScope.launch {
            val captcha = PassportLoginApi.fetchCaptcha()
            if (captcha == null) {
                sendSmsWith(tel, null)
            } else {
                pending = Pending.SendSms(tel)
                _state.value = PhoneLoginState.NeedGeetest(captcha)
            }
        }
    }

    private suspend fun sendSmsWith(tel: String, captcha: CaptchaResult?) {
        _state.value = PhoneLoginState.Loading
        // 任何异常都要落到 Failed：以前抛出去会让协程中断，界面一直停在 Loading，
        // 用户看到的就是「点了发送，没反应也没提示」。
        val outcome = runCatching { PassportLoginApi.sendSms(tel, captcha) }
            .getOrElse { err ->
                _state.value = PhoneLoginState.Failed(
                    "发送验证码出错：${err.message?.takeIf { it.isNotBlank() } ?: "网络异常，请重试"}"
                )
                return
            }
        when (outcome) {
            is SmsOutcome.Sent -> {
                smsCaptchaKey = outcome.captchaKey
                _state.value = PhoneLoginState.SmsSent
                startCooldown()
            }

            is SmsOutcome.NeedCaptcha -> {
                pending = Pending.SendSms(tel)
                _state.value = PhoneLoginState.NeedGeetest(outcome.captcha, outcome.message)
            }

            is SmsOutcome.Fail -> _state.value = PhoneLoginState.Failed(outcome.message)
        }
    }

    fun loginWithSms(phone: String, code: String) {
        if (_state.value is PhoneLoginState.Loading) return
        val tel = phone.filter { it.isDigit() }
        if (tel.length != 11) {
            _state.value = PhoneLoginState.Failed("请输入 11 位手机号码")
            return
        }
        if (code.length < 4) {
            _state.value = PhoneLoginState.Failed("请输入短信验证码")
            return
        }
        val key = smsCaptchaKey
        if (key.isNullOrBlank()) {
            _state.value = PhoneLoginState.Failed("请先获取短信验证码")
            return
        }
        _state.value = PhoneLoginState.Loading
        viewModelScope.launch {
            when (val outcome = PassportLoginApi.loginBySms(tel, code, key)) {
                is LoginOutcome.Ok -> finishLogin(outcome.cookies)
                is LoginOutcome.NeedCaptcha -> {
                    smsCaptchaKey = null
                    _state.value = PhoneLoginState.NeedGeetest(outcome.captcha, "验证已过期，请重新获取验证码")
                }

                is LoginOutcome.NeedRiskVerify -> startRiskVerify(outcome)
                is LoginOutcome.Fail -> _state.value = PhoneLoginState.Failed(outcome.message)
            }
        }
    }

    // ===== 滑块回调 =====

    /** 滑块通过：按挂起的动作继续执行。 */
    fun onGeetestPassed(result: CaptchaResult) {
        val action = pending ?: run {
            _state.value = PhoneLoginState.Failed("验证状态已失效，请重试")
            return
        }
        pending = null
        _state.value = PhoneLoginState.Loading
        viewModelScope.launch {
            when (action) {
                is Pending.Password -> submitPassword(action.phone, action.password, result)
                is Pending.SendSms -> sendSmsWith(action.phone, result)
                is Pending.RiskSms -> sendRiskSmsWith(action.tmpToken, action.requestId, result)
            }
        }
    }

    fun cancelGeetest() {
        pending = null
        _state.value = PhoneLoginState.Failed("已取消人机验证，请重新尝试")
    }

    /**
     * 人机验证失败，把具体原因带到登录页。
     *
     * 极验会回 `captcha not found`：说明 B 站下发的这组 gt/challenge 已经失效
     * （过期、被重复提交、或者同一挑战已在别处通过）。这种情况重试一次往往就好，
     * 所以文案要明确告诉用户「再点一次」，而不是干巴巴地报错。
     */
    fun onGeetestFailed(reason: String) {
        pending = null
        val message = when {
            reason.contains("captcha not found", ignoreCase = true) ->
                "人机验证已失效（captcha not found），请重新点击登录以获取新的验证"
            reason.contains("timeout", ignoreCase = true) ->
                "人机验证已超时，请重试"
            reason.contains("加载失败", ignoreCase = true) ->
                reason + "，也可以改用扫码登录"
            else -> reason
        }
        _state.value = PhoneLoginState.Failed(message)
    }

    // ===== 风险验证（safecenter） =====

    private fun startRiskVerify(outcome: LoginOutcome.NeedRiskVerify) {
        riskTmpToken = outcome.tmpToken
        riskRequestId = outcome.requestId
        riskCaptchaKey = ""
        smsCaptchaKey = null
        _state.value = PhoneLoginState.RiskVerify(outcome.hint)
    }

    /** 风险验证里点「发送验证码」：先拿风险极验参数再弹滑块。 */
    fun sendRiskSms() {
        if (_state.value is PhoneLoginState.Loading) return
        _state.value = PhoneLoginState.Loading
        viewModelScope.launch {
            val info = PassportLoginApi.fetchRiskCaptcha()
            if (info == null) {
                _state.value = PhoneLoginState.Failed("获取验证参数失败，请稍后重试或改用扫码登录")
                return@launch
            }
            riskCaptcha = info
            pending = Pending.RiskSms(riskTmpToken, riskRequestId)
            _state.value = PhoneLoginState.NeedGeetest(info.toCaptchaInfo(), "请完成验证后发送短信")
        }
    }

    private suspend fun sendRiskSmsWith(tmpToken: String, requestId: String, result: CaptchaResult) {
        val info = riskCaptcha
        if (info == null) {
            _state.value = PhoneLoginState.Failed("验证参数已过期，请重试")
            return
        }
        _state.value = PhoneLoginState.Loading
        riskTmpToken = tmpToken
        riskRequestId = requestId
        when (val outcome = PassportLoginApi.sendRiskSms(tmpToken, info, result)) {
            is SmsOutcome.Sent -> {
                riskCaptchaKey = outcome.captchaKey
                _state.value = PhoneLoginState.RiskVerify(
                    hint = "本次登录环境存在风险，请输入收到的短信验证码",
                    codeSent = true
                )
                startCooldown()
            }

            is SmsOutcome.NeedCaptcha -> {
                pending = Pending.RiskSms(tmpToken, requestId)
                _state.value = PhoneLoginState.NeedGeetest(outcome.captcha, outcome.message)
            }

            is SmsOutcome.Fail -> _state.value = PhoneLoginState.Failed(outcome.message)
        }
    }

    /** 提交风险验证的短信验证码。 */
    fun submitRiskCode(code: String) {
        if (_state.value is PhoneLoginState.Loading) return
        if (code.length < 4) {
            _state.value = PhoneLoginState.Failed("请输入短信验证码")
            return
        }
        if (riskCaptchaKey.isBlank()) {
            _state.value = PhoneLoginState.Failed("请先获取短信验证码")
            return
        }
        _state.value = PhoneLoginState.Loading
        viewModelScope.launch {
            val verify = PassportLoginApi.verifyRiskSms(
                tmpToken = riskTmpToken,
                requestId = riskRequestId,
                captchaKey = riskCaptchaKey,
                code = code
            )
            if (verify.isFailure) {
                _state.value = PhoneLoginState.Failed(
                    verify.exceptionOrNull()?.message ?: "验证失败，请重试"
                )
                return@launch
            }
            val exchange = verify.getOrNull().orEmpty()
            when (val outcome = PassportLoginApi.exchangeCookie(exchange)) {
                is LoginOutcome.Ok -> finishLogin(outcome.cookies)
                is LoginOutcome.Fail -> _state.value = PhoneLoginState.Failed(outcome.message)
                else -> _state.value = PhoneLoginState.Failed("登录失败，请改用扫码登录")
            }
        }
    }

    // ===== 公共 =====

    private suspend fun finishLogin(cookies: Map<String, String>) {
        cookies.forEach { (key, value) -> CookieManager.putCookie(key, value) }
        val nav = runCatching { UserInfoApi.getNavInfo() }.getOrNull()
        if (nav != null && nav.isLogin && nav.mid > 0L) {
            CookieManager.saveCurrentAccount(
                mid = nav.mid,
                name = nav.uname.orEmpty(),
                avatarUrl = nav.face.orEmpty()
            )
            _state.value = PhoneLoginState.Success
        } else {
            CookieManager.clearCookie()
            _state.value = PhoneLoginState.Failed("登录凭证校验失败，请改用扫码登录")
        }
    }

    private fun startCooldown() {
        viewModelScope.launch {
            _cooldown.value = 60
            while (_cooldown.value > 0) {
                kotlinx.coroutines.delay(1000)
                _cooldown.value = (_cooldown.value - 1).coerceAtLeast(0)
            }
        }
    }

    fun clearError() {
        if (_state.value is PhoneLoginState.Failed || _state.value is PhoneLoginState.SmsSent) {
            _state.value = PhoneLoginState.Idle
        }
    }

    /** 界面主动清空状态（比如切回手机号步骤）。 */
    fun toIdle() {
        pending = null
        if (_state.value !is PhoneLoginState.Loading) _state.value = PhoneLoginState.Idle
    }

    /** 退出风险验证。 */
    fun cancelRiskVerify() {
        riskCaptchaKey = ""
        riskCaptcha = null
        _state.value = PhoneLoginState.Idle
    }
}
