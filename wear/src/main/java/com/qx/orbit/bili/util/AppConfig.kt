package com.qx.orbit.bili.util

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class ScreenMode(val value: Int) {
    AUTO(0), ROUND(1), SQUARE(2)
}

object AppConfig {
    private const val PREFS_NAME = "orbit_config"
    private const val KEY_SCREEN_MODE = "screen_mode"
    private const val KEY_DPI_SCALE = "dpi_scale"
    private const val KEY_SYSTEM_BACK_ONLY = "system_back_only"
    private const val KEY_THEME_PRESET = "theme_preset"
    private const val KEY_THEME_SEED = "theme_seed"
    private const val KEY_EASTER_EGG = "easter_egg_enabled"
    private const val KEY_ANNOUNCE_TOKEN = "announce_repo_token"
    private const val KEY_CLIENT_ID = "announce_client_id"
    private const val KEY_TOAST_DURATION_MS = "toast_duration_ms"
    private const val KEY_SETTINGS_ICONS = "settings_icons_enabled"
    private const val KEY_PLAYER_KEY_COUNT = "player_key_count"
    private const val KEY_CUSTOM_BG = "custom_bg_path"
    private const val KEY_BG_MASK = "bg_mask_strength"
    private const val KEY_TRANSLATE_PROVIDER = "translate_provider"
    private const val KEY_TRANSLATE_LANG = "translate_target_lang"

    /** 当前代码对应的上游 Orbit 版本（PianoEthan/Orbit） */
    const val UPSTREAM_VERSION = "0.6.0-Alpha"

    /** 公告 / 更新信息所在仓库 */
    const val REPO_OWNER = "hefengwanye"
    const val REPO_NAME = "orbit-next"
    const val REPO_BRANCH = "master"
    /** 公告文件 */
    const val ANNOUNCE_FILE = "announcements.json"
    /**
     * 公告站 API。公告现在优先从这里读（MD3 风格网页 + 给客户端用的 JSON），
     * 站点回源 Gitee 仓库；站点挂了才直接读仓库，保证不会突然一条公告都没有。
     * 链接里的 sharecode 是访问凭据，请求时不能丢。
     */
    const val ANNOUNCEMENTS_URL =
        "https://ad53ca0dac6887413.app.workbuddy.host/api/announcements?sharecode=URJSVHCGY6"
    /** 版本 / 更新信息文件 */
    const val RELEASE_FILE = "release.json"

    var screenMode by mutableStateOf(ScreenMode.AUTO)
    var dpiScale by mutableFloatStateOf(1.0f)

    /** 当前主题预设 id（见 ThemePresets），"default" 表示原生粉主题 */
    var themePreset by mutableStateOf(ThemePresets.DEFAULT_ID)
    /** 自定义主题的种子色（ARGB）；0 表示没有自定义色 */
    var themeSeed by mutableStateOf(0)
    /** 彩蛋模式开关（每年 4 月 1 日全绿） */
    var easterEggEnabled by mutableStateOf(true)
    /** 彩蛋是否正在生效（供 Compose 观察，由 refreshEasterEgg 刷新） */
    var easterEggActive by mutableStateOf(false)
        private set

    /** 评论翻译来源，见 [TRANSLATE_PROVIDER_BILI] / [TRANSLATE_PROVIDER_MICROSOFT] */
    var translateProvider by mutableIntStateOf(DEFAULT_TRANSLATE_PROVIDER)
        private set

    /** 译文目标语言（存 [TranslateLanguage.msCode]） */
    var translateTargetLang by mutableStateOf(DEFAULT_TRANSLATE_LANG)
        private set

    /**
     * 自定义背景的遮罩强度：0 为原图直出，1 为全黑。
     *
     * 背景图要铺在推荐、动态、评论、搜索、设置等几乎每一页，原图直出时浅色照片
     * 会让白字糊掉，所以默认留一点薄遮罩（0.25），在实验室里可以自己调。
     */
    var backgroundMaskStrength by mutableFloatStateOf(DEFAULT_BG_MASK)
        private set

    /** RoundToast 显示时长（毫秒），实验室里可调 */
    var toastDurationMs by mutableFloatStateOf(DEFAULT_TOAST_DURATION_MS.toFloat())
        private set

    /**
     * 设置项图标：实验室里的开关。
     *
     * 打开后设置里的每个入口都显示一枚图标 + 一句简介（图标取自哔哩终端），
     * 关掉就回到纯文字的紧凑列表。默认关 —— 圆表盘上文字列表更省地方，
     * 想要「看得懂每项是干什么的」再去实验室打开。
     */
    var settingsIconsEnabled by mutableStateOf(false)
        private set

    /**
     * 自定义背景图片的本地路径，空串表示跟随主题默认底色。
     *
     * 图片拷贝在 app 私有目录（files/background），不依赖相册权限；
     * 卸载重装会被清掉，[init] 里会校验一次，文件没了就当没设过。
     *
     * 只有**菜单及二级菜单**页面透出这张图：播放器、登录、看图、个人主页
     * 这类沉浸页面照旧铺自己的底色。
     */
    var customBackgroundPath by mutableStateOf("")
        private set

    /** 自定义背景目录：app 私有 files/background */
    fun backgroundDir(context: Context): java.io.File =
        java.io.File(context.filesDir, "background").apply { mkdirs() }

    /** 把选中的图片复制进私有目录并立即生效，返回新路径；失败返回 null。 */
    fun setCustomBackground(context: Context, source: java.io.File): String? {
        val target = java.io.File(backgroundDir(context), "custom_bg_${System.currentTimeMillis()}.jpg")
        val copied = runCatching { source.copyTo(target, overwrite = true) }.isSuccess
        if (!copied) return null
        // 旧图一起删掉，防止越换越占空间
        customBackgroundPath.takeIf { it.isNotBlank() }?.let {
            runCatching { java.io.File(it).takeIf { old -> old.exists() && old != target }?.delete() }
        }
        customBackgroundPath = target.absolutePath
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_CUSTOM_BG, customBackgroundPath)
            .apply()
        return customBackgroundPath
    }

    /** 恢复默认：记住的路径和文件一起清掉。 */
    fun clearCustomBackground(context: Context) {
        customBackgroundPath.takeIf { it.isNotBlank() }?.let {
            runCatching { java.io.File(it).delete() }
        }
        customBackgroundPath = ""
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .remove(KEY_CUSTOM_BG)
            .apply()
    }

    /**
     * 播放器控制键显示几颗：4 或 6。
     *
     * 4 键 = 只留左右各上下两颗（老版本的四角布局），画面最干净；
     * 6 键 = 左右各三颗，中间那两颗可以自己映射功能。
     * 只在渲染时过滤，槽位配置本身不丢，切回 6 键中间两颗还在。
     */
    var playerKeyCount by mutableIntStateOf(DEFAULT_PLAYER_KEY_COUNT)
        private set

    /** RoundToast 默认显示时长 */
    const val DEFAULT_TOAST_DURATION_MS = 2000

    /** 自定义背景默认遮罩：薄薄一层，亮图上也读得清白字 */
    const val DEFAULT_BG_MASK = 0.25f
    /** RoundToast 可调范围 */
    const val MIN_TOAST_DURATION_MS = 500
    const val MAX_TOAST_DURATION_MS = 6000

    /** 播放器按键数量：4（经典四键）/ 6（全能六键） */
    const val PLAYER_KEY_COUNT_CLASSIC = 4
    const val PLAYER_KEY_COUNT_FULL = 6
    const val DEFAULT_PLAYER_KEY_COUNT = PLAYER_KEY_COUNT_FULL

    // ------------------------------------------------------------------
    // 评论翻译
    // ------------------------------------------------------------------

    /** 翻译来源：B 站官方 gRPC 接口 */
    const val TRANSLATE_PROVIDER_BILI = 0
    /** 翻译来源：微软翻译（Bing 网页版同一条链路，自动检测源语言） */
    const val TRANSLATE_PROVIDER_MICROSOFT = 1

    /**
     * 默认走微软：官方接口只对「外文 → 中文」这类跨语言组合返回译文，
     * 中文评论翻中文一律是空结果，且部分网络下 gRPC 会被拦。
     */
    const val DEFAULT_TRANSLATE_PROVIDER = TRANSLATE_PROVIDER_MICROSOFT

    /**
     * 一条目标语言。两套代码各记一份：
     *  - [biliCode] 给 B 站 gRPC 的 `x-bili-locale-bin`；
     *  - [msCode] 给微软翻译的 `to` 参数（BCP-47）。
     */
    data class TranslateLanguage(
        val label: String,
        val biliCode: String,
        val msCode: String
    )

    val TRANSLATE_LANGUAGES: List<TranslateLanguage> = listOf(
        TranslateLanguage("简体中文", "zh", "zh-Hans"),
        TranslateLanguage("繁体中文", "zh-Hant", "zh-Hant"),
        TranslateLanguage("英语", "en", "en"),
        TranslateLanguage("日语", "ja", "ja"),
        TranslateLanguage("韩语", "ko", "ko"),
        TranslateLanguage("俄语", "ru", "ru"),
        TranslateLanguage("法语", "fr", "fr"),
        TranslateLanguage("德语", "de", "de"),
        TranslateLanguage("西班牙语", "es", "es"),
        TranslateLanguage("葡萄牙语", "pt", "pt"),
        TranslateLanguage("意大利语", "it", "it"),
        TranslateLanguage("泰语", "th", "th"),
        TranslateLanguage("越南语", "vi", "vi"),
        TranslateLanguage("阿拉伯语", "ar", "ar")
    )

    const val DEFAULT_TRANSLATE_LANG = "zh-Hans"

    /** 彩蛋锁定色：4 月 1 日把整套主题换成绿色 */
    const val EASTER_EGG_SEED = 0xFF2ECC40.toInt()
    private const val EASTER_EGG_MONTH = 4
    private const val EASTER_EGG_DAY = 1
    var systemBackOnly by mutableStateOf(false)
        private set

    /** 发布者令牌（Gitee 个人访问令牌，仅公告台用到，留空只能同步） */
    var repoToken: String = ""
        private set

    /** 本机匿名标识，用于记录「已读」状态 */
    var clientId: String = ""
        private set

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getInt(KEY_SCREEN_MODE, ScreenMode.AUTO.value)
        screenMode = ScreenMode.entries.find { it.value == saved } ?: ScreenMode.AUTO
        dpiScale = prefs.getFloat(KEY_DPI_SCALE, 1.0f)
        systemBackOnly = prefs.getBoolean(KEY_SYSTEM_BACK_ONLY, false)
        themePreset = prefs.getString(KEY_THEME_PRESET, ThemePresets.DEFAULT_ID) ?: ThemePresets.DEFAULT_ID
        themeSeed = prefs.getInt(KEY_THEME_SEED, 0)
        easterEggEnabled = prefs.getBoolean(KEY_EASTER_EGG, true)
        refreshEasterEgg()
        toastDurationMs = prefs.getFloat(KEY_TOAST_DURATION_MS, DEFAULT_TOAST_DURATION_MS.toFloat())
        settingsIconsEnabled = prefs.getBoolean(KEY_SETTINGS_ICONS, false)
        playerKeyCount = prefs.getInt(KEY_PLAYER_KEY_COUNT, DEFAULT_PLAYER_KEY_COUNT)
            .takeIf { it == PLAYER_KEY_COUNT_CLASSIC || it == PLAYER_KEY_COUNT_FULL }
            ?: DEFAULT_PLAYER_KEY_COUNT
        repoToken = prefs.getString(KEY_ANNOUNCE_TOKEN, "").orEmpty()
        // 背景图存在私有目录，卸载重装会被清掉；这里校验一次，文件没了就当没设过
        customBackgroundPath = prefs.getString(KEY_CUSTOM_BG, "").orEmpty()
            .takeIf { it.isNotBlank() && java.io.File(it).exists() }
            .orEmpty()
        backgroundMaskStrength = prefs.getFloat(KEY_BG_MASK, DEFAULT_BG_MASK).coerceIn(0f, 1f)
        translateProvider = prefs.getInt(KEY_TRANSLATE_PROVIDER, DEFAULT_TRANSLATE_PROVIDER)
            .takeIf { it == TRANSLATE_PROVIDER_BILI || it == TRANSLATE_PROVIDER_MICROSOFT }
            ?: DEFAULT_TRANSLATE_PROVIDER
        translateTargetLang = prefs.getString(KEY_TRANSLATE_LANG, DEFAULT_TRANSLATE_LANG)
            .takeIf { code -> TRANSLATE_LANGUAGES.any { it.msCode == code } }
            ?: DEFAULT_TRANSLATE_LANG
        clientId = prefs.getString(KEY_CLIENT_ID, null) ?: java.util.UUID.randomUUID().toString().also {
            prefs.edit().putString(KEY_CLIENT_ID, it).apply()
        }
    }

    fun saveSystemBackOnly(context: Context, enabled: Boolean) {
        systemBackOnly = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_SYSTEM_BACK_ONLY, enabled)
            .apply()
    }

    fun saveRepoToken(context: Context, token: String) {
        repoToken = token.trim()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().apply {
            putString(KEY_ANNOUNCE_TOKEN, repoToken)
            apply()
        }
    }

    /** 按当前日期重算彩蛋状态；启动时和回到前台时都要调一次 */
    fun refreshEasterEgg(now: java.util.Calendar = java.util.Calendar.getInstance()) {
        easterEggActive = easterEggEnabled &&
            now.get(java.util.Calendar.MONTH) == EASTER_EGG_MONTH - 1 &&
            now.get(java.util.Calendar.DAY_OF_MONTH) == EASTER_EGG_DAY
    }

    /** 当前应使用的种子色：彩蛋优先，其次自定义/预设 */
    fun effectiveThemeSeed(): Int = if (easterEggActive) EASTER_EGG_SEED else themeSeed

    /** 保存主题选择：presetId 是预设 id，seed 为 0 表示该预设使用自带颜色 */
    fun saveTheme(context: Context, presetId: String, seed: Int) {
        themePreset = presetId
        themeSeed = seed
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().apply {
            putString(KEY_THEME_PRESET, presetId)
            putInt(KEY_THEME_SEED, seed)
            apply()
        }
    }

    fun saveEasterEggEnabled(context: Context, enabled: Boolean) {
        easterEggEnabled = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().apply {
            putBoolean(KEY_EASTER_EGG, enabled)
            apply()
        }
        refreshEasterEgg()
    }

    fun saveScreenMode(context: Context, mode: ScreenMode) {
        screenMode = mode
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().apply {
            putInt(KEY_SCREEN_MODE, mode.value)
            apply()
        }
    }

    fun saveDpiScale(context: Context, scale: Float) {
        dpiScale = scale
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().apply {
            putFloat(KEY_DPI_SCALE, scale)
            apply()
        }
    }

    /** 拖动时只改内存值，背景立刻跟着变淡变浓；松手再落盘。 */
    fun previewBackgroundMask(strength: Float) {
        backgroundMaskStrength = strength.coerceIn(0f, 1f)
    }

    /** 记住背景遮罩强度（0~1）。 */
    fun saveBackgroundMask(context: Context, strength: Float) {
        val value = strength.coerceIn(0f, 1f)
        backgroundMaskStrength = value
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().apply {
            putFloat(KEY_BG_MASK, value)
            apply()
        }
    }

    /** 拖动过程中只更新内存值，避免频繁写盘。 */
    fun previewToastDuration(durationMs: Int) {
        toastDurationMs = durationMs.coerceIn(MIN_TOAST_DURATION_MS, MAX_TOAST_DURATION_MS).toFloat()
    }

    /** 调整 RoundToast 显示时长（毫秒）。 */
    fun saveToastDuration(context: Context, durationMs: Int) {
        val value = durationMs.coerceIn(MIN_TOAST_DURATION_MS, MAX_TOAST_DURATION_MS)
        toastDurationMs = value.toFloat()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().apply {
            putFloat(KEY_TOAST_DURATION_MS, value.toFloat())
            apply()
        }
    }

    /** 设置项是否显示图标 + 简介（实验室开关）。 */
    fun saveSettingsIcons(context: Context, enabled: Boolean) {
        settingsIconsEnabled = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().apply {
            putBoolean(KEY_SETTINGS_ICONS, enabled)
            apply()
        }
    }

    /** 当前目标语言对象；存的值不认识时回退简体中文。 */
    fun translateLanguage(): TranslateLanguage =
        TRANSLATE_LANGUAGES.firstOrNull { it.msCode == translateTargetLang }
            ?: TRANSLATE_LANGUAGES.first()

    /** 翻译来源的展示名。 */
    fun translateProviderLabel(): String = when (translateProvider) {
        TRANSLATE_PROVIDER_BILI -> "B 站官方"
        else -> "微软翻译"
    }

    /** 保存翻译来源。 */
    fun saveTranslateProvider(context: Context, provider: Int) {
        val value = if (provider == TRANSLATE_PROVIDER_BILI) {
            TRANSLATE_PROVIDER_BILI
        } else {
            TRANSLATE_PROVIDER_MICROSOFT
        }
        translateProvider = value
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().apply {
            putInt(KEY_TRANSLATE_PROVIDER, value)
            apply()
        }
    }

    /** 保存译文目标语言（传 [TranslateLanguage.msCode]）。 */
    fun saveTranslateTargetLang(context: Context, msCode: String) {
        val value = TRANSLATE_LANGUAGES.firstOrNull { it.msCode == msCode }?.msCode
            ?: DEFAULT_TRANSLATE_LANG
        translateTargetLang = value
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().apply {
            putString(KEY_TRANSLATE_LANG, value)
            apply()
        }
    }

    /** 播放器控制键数量：4 = 经典四键，6 = 全能六键。 */
    fun savePlayerKeyCount(context: Context, count: Int) {
        val value = if (count == PLAYER_KEY_COUNT_CLASSIC) PLAYER_KEY_COUNT_CLASSIC else PLAYER_KEY_COUNT_FULL
        playerKeyCount = value
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().apply {
            putInt(KEY_PLAYER_KEY_COUNT, value)
            apply()
        }
    }

}
