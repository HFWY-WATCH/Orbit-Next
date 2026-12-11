package com.qx.orbit.bili.data.api

import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import com.qx.orbit.bili.data.model.ApiResponse
import com.qx.orbit.bili.data.remote.BilibiliApiException
import com.qx.orbit.bili.data.remote.GsonConfig
import com.qx.orbit.bili.data.remote.Result
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 黑名单接口。
 *
 * 注意：`x/relation/tag?tagid=0` 返回的是「默认关注分组」，也就是已关注的用户，
 * 并非黑名单。真正的黑名单是 `x/relation/blacks`，返回 data.list + data.count。
 * 0.5.24.11.7 误用了前者，导致黑名单页显示的都是关注列表里的人。
 */
object BlacklistApi {

    const val PAGE_SIZE = 20

    data class BlacklistPage(
        val users: List<BlacklistUser>,
        /** 服务端返回的总数，拿不到时为 -1 */
        val total: Int = -1
    )

    data class BlacklistUser(
        val mid: Long,
        val name: String,
        val avatar: String,
        val sign: String = ""
    )

    private val api by lazy { BiliApiService.create() }

    internal data class BlacklistData(
        @SerializedName("list") val list: List<BlacklistItem>? = null,
        @SerializedName("count") val count: Int = 0
    )

    internal data class BlacklistItem(
        @SerializedName("mid") val mid: Long = 0,
        @SerializedName("uname") val uname: String? = null,
        @SerializedName("face") val face: String? = null,
        @SerializedName("sign") val sign: String? = null
    )

    suspend fun getPage(page: Int, pageSize: Int = PAGE_SIZE): BlacklistPage = withContext(Dispatchers.IO) {
        when (val resp = api.getBlacklist(pn = page, ps = pageSize)) {
            is Result.Success -> {
                val type = object : TypeToken<ApiResponse<BlacklistData>>() {}.type
                val parsed: ApiResponse<BlacklistData>? = GsonConfig.gson.fromJson(resp.data, type)
                if (parsed == null || !parsed.isSuccess) {
                    throw BilibiliApiException(parsed?.code ?: -1, parsed?.message ?: "加载黑名单失败")
                }
                BlacklistPage(
                    users = parsed.data?.list.orEmpty().map {
                        BlacklistUser(
                            mid = it.mid,
                            name = it.uname.orEmpty(),
                            avatar = it.face.orEmpty(),
                            sign = it.sign.orEmpty()
                        )
                    },
                    total = parsed.data?.count ?: -1
                )
            }
            is Result.Error -> throw resp.exception
        }
    }
}
