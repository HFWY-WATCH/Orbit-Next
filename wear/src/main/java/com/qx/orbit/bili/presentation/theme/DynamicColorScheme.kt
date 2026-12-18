package com.qx.orbit.bili.presentation.theme

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.ColorScheme
import com.materialkolor.hct.Hct
import com.materialkolor.quantize.QuantizerCelebi
import com.materialkolor.scheme.SchemeTonalSpot
import com.materialkolor.score.Score
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object ActiveDynamicTheme {
    private var inner by mutableStateOf<ColorScheme?>(null)

    /**
     * 页面级「按封面图取色」的色板。
     *
     * 彩蛋模式（4 月 1 日全绿）生效时这里返回 null，让页面退回 OrbitTheme
     * 提供的全局绿色主题，避免详情页把自己的封面色又盖上去。
     */
    var colorScheme: ColorScheme?
        // miuix 重构版：全局固定 miuix 深色色板，页面级的封面取色 / 彩蛋换色一律不再生效。
        get() = null
        set(value) {
            inner = value
        }
}

fun extractSeedColorFromBitmap(bitmap: Bitmap): Int? {
    return try {
        // 1. 获取图片的像素数组
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)

        // 2. 量化像素并评分，提取出最具代表性的“种子色” (Seed Color Int)
        val quantizerResult = QuantizerCelebi.quantize(pixels, 128)
        Score.score(quantizerResult).firstOrNull()
    } catch (e: Exception) {
        null
    }
}

fun generateWearColorSchemeFromSeed(seedColorInt: Int, fallbackColor: ColorScheme): ColorScheme {
    // miuix 重构版：全局固定 miuix 色板，详情页不再按封面 / 头像取色，直接回退全局色板。
    return fallbackColor
}
