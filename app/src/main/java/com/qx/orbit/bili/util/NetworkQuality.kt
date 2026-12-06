package com.qx.orbit.bili.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * 「按网络自动切换画质」。
 *
 * 手表常见的场景是：家里 / 公司连着 WiFi，路上走流量。同一套清晰度两边都不合适 ——
 * WiFi 下想直接 1080p，流量下宁可 360p 省点电和流量。
 *
 * 所以存两套值，播放时按当前网络取一套：
 *   - `play_qn_wifi`    —— WiFi 下用的
 *   - `play_qn_cellular` —— 移动网络下用的
 *   - `play_qn_split`   —— 总开关，默认关，关掉时两边都走 `play_qn`（老逻辑）
 *
 * 两套值都可以是 [FOLLOW_DEFAULT]（-1），表示这一档不单独设置、跟随全局的 `play_qn`。
 * 这是从哔哩终端那套「默认画质 / 移动数据画质 / Wi-Fi 画质」搬过来的语义：
 * 不想折腾的人只改默认档，想细调的人再给流量 / WiFi 各指一档。
 *
 * 判定规则很简单也很保守：只有明确拿到 `TRANSPORT_WIFI` / `TRANSPORT_ETHERNET` 才算 WiFi，
 * 其它一律按流量算。因为手表上还有「蓝牙共享网络」这种走 BT 的情况，把它当流量更安全。
 */
object NetworkQuality {

    const val KEY_SPLIT_ENABLED = "play_qn_split"
    const val KEY_WIFI_QN = "play_qn_wifi"
    const val KEY_CELLULAR_QN = "play_qn_cellular"
    const val KEY_LEGACY_QN = "play_qn"

    const val DEFAULT_QN = 16

    /** 这一档跟随全局默认画质（哔哩终端里的「继承默认」） */
    const val FOLLOW_DEFAULT = -1

    /** 三档网络类型，只为日志和提示用。 */
    enum class Kind { WIFI, CELLULAR, OFFLINE }

    fun currentKind(context: Context?): Kind {
        if (context == null) return Kind.CELLULAR
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return Kind.CELLULAR
            val network = cm.activeNetwork ?: return Kind.OFFLINE
            val caps = cm.getNetworkCapabilities(network) ?: return Kind.OFFLINE
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Kind.WIFI
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> Kind.WIFI
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Kind.CELLULAR
                // 蓝牙 / VPN 之类拿不准的，一律按流量处理，避免误判成 WiFi 后拉高画质
                else -> Kind.CELLULAR
            }
        } catch (_: Throwable) {
            Kind.CELLULAR
        }
    }

    /** 关闭分流时返回 null，调用方继续走老逻辑即可。 */
    fun splitQnIfEnabled(context: Context?): Int? {
        if (!SharedPreferencesUtil.getBoolean(KEY_SPLIT_ENABLED, false)) return null
        val stored = when (currentKind(context)) {
            Kind.WIFI -> SharedPreferencesUtil.getInt(KEY_WIFI_QN, 64)
            // 离线时虽然播不了，但取什么值都无所谓，按流量档走
            Kind.CELLULAR, Kind.OFFLINE -> SharedPreferencesUtil.getInt(KEY_CELLULAR_QN, DEFAULT_QN)
        }
        // -1 = 这一档跟随默认，交给调用方回落到 play_qn
        return if (stored >= 0) stored else null
    }

    /** 播放取画质的统一入口：开了分流就按网络取，没开就用全局值。 */
    fun effectiveQn(context: Context?): Int {
        return splitQnIfEnabled(context) ?: SharedPreferencesUtil.getInt(KEY_LEGACY_QN, DEFAULT_QN)
    }

    fun label(qn: Int): String = when (qn) {
        FOLLOW_DEFAULT -> "跟随默认"
        0 -> "自动"
        6 -> "240p"
        16 -> "360p"
        32 -> "480p"
        64 -> "720p"
        74 -> "720p60"
        80 -> "1080p"
        112 -> "1080p+"
        116 -> "1080p60"
        120 -> "4K"
        else -> "${qn}P"
    }

    fun splitEnabled(): Boolean = SharedPreferencesUtil.getBoolean(KEY_SPLIT_ENABLED, false)

    fun setSplitEnabled(enabled: Boolean) {
        SharedPreferencesUtil.putBoolean(KEY_SPLIT_ENABLED, enabled)
    }
}
