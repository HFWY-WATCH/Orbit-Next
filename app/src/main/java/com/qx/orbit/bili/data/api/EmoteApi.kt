package com.qx.orbit.bili.data.api

import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import com.qx.orbit.bili.data.model.ApiResponse
import com.qx.orbit.bili.data.remote.GsonConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object EmoteApi {
    const val BUSINESS_REPLY = "reply"
    const val BUSINESS_DYNAMIC = "dynamic"

    private val api by lazy { BiliApiService.create() }

    data class Emote(
        @SerializedName("id") val id: Int = 0,
        @SerializedName("package_id") val packageId: Int = 0,
        @SerializedName("text") val name: String = "",
        @SerializedName("url") val url: String = "",
        @SerializedName("type") val type: Int = 0,
        @SerializedName("emoticon_unique") val emoticonUnique: String = "",
        @SerializedName("meta") val meta: EmoteMeta? = null
    ) {
        data class EmoteMeta(
            @SerializedName("size") val size: Int = 1,
            @SerializedName("alias") val alias: String? = null
        )
    }

    data class EmotePackage(
        @SerializedName("id") val id: Int = 0,
        @SerializedName("text") val text: String = "",
        @SerializedName("url") val url: String = "",
        @SerializedName("type") val type: Int = 0,
        @SerializedName("attr") val attr: Int = 0,
        @SerializedName("emote") val emotes: List<Emote> = emptyList(),
        @SerializedName("meta") val meta: PackageMeta? = null,
        @SerializedName("flags") val flags: PackageFlags? = null
    ) {
        data class PackageMeta(
            @SerializedName("size") val size: Int = 1,
            @SerializedName("item_id") val itemId: Int = -1
        )
        data class PackageFlags(
            @SerializedName("permanent") val permanent: Boolean = false
        )
    }

    data class EmotePanelData(
        @SerializedName("packages") val packages: List<EmotePackage>? = null
    )

    /** 当前账号的表情面板（评论输入页用，行为保持原样，不要动） */
    suspend fun getEmotes(business: String): List<EmotePackage> = withContext(Dispatchers.IO) {
        when (val resp = api.getEmotes(business)) {
            is com.qx.orbit.bili.data.remote.Result.Success -> {
                val type = TypeToken.getParameterized(ApiResponse::class.java, EmotePanelData::class.java).type
                val parsed: ApiResponse<EmotePanelData>? = GsonConfig.gson.fromJson(resp.data, type)
                parsed?.data?.packages ?: emptyList()
            }
            is com.qx.orbit.bili.data.remote.Result.Error -> emptyList()
        }
    }

    /** 官方基础表情包 id：1=小黄脸，2～12 是各专题包 */
    private val BASE_PACKAGE_IDS = "1,2,3,4,5,6,7,8,9,10,11,12"

    /**
     * 按 id 拉官方基础表情包，只给私信那套内置表情用。
     * 面板接口在部分登录态下会返回 packages=null，这个接口更稳。
     */
    suspend fun getOfficialPackages(business: String): List<EmotePackage> =
        withContext(Dispatchers.IO) { packageByIds(business) }

    private suspend fun packageByIds(business: String): List<EmotePackage> {
        val resp = runCatching { api.getEmotePackage(business, BASE_PACKAGE_IDS) }.getOrNull()
            ?: return emptyList()
        if (resp !is com.qx.orbit.bili.data.remote.Result.Success) return emptyList()
        val type = TypeToken.getParameterized(ApiResponse::class.java, EmotePanelData::class.java).type
        val parsed: ApiResponse<EmotePanelData>? = runCatching<ApiResponse<EmotePanelData>?> {
            GsonConfig.gson.fromJson<ApiResponse<EmotePanelData>>(resp.data, type)
        }.getOrNull()
        return parsed?.data?.packages.orEmpty()
            .filter { it.emotes.isNotEmpty() }
            // 每个包里只留能正常显示的（有的包整包都是需要购买的隐藏款）
            .map { pkg ->
                pkg.copy(emotes = pkg.emotes.filter { it.url.isNotBlank() || it.type == 4 })
            }
            .filter { it.emotes.isNotEmpty() }
    }
}
