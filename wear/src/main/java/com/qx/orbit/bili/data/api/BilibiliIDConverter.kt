package com.qx.orbit.bili.data.api

object BilibiliIDConverter {
    private const val XOR_CODE = 23442827791579L
    private const val MASK_CODE = 2251799813685247L
    private const val MAX_AID = 1L shl 51
    private const val BASE = 58L
    private const val DATA = "FcwAPNKTMug3GV5Lj7EJnHpWsx4tb8haYeviqBz6rkCy12mUSDQX9RdoZf"

    /**
     * 统一 BV 号写法。
     *
     * 评论区里手打的 BV 号经常是 `bv1xx411c7mD` 这种小写前缀，而 `x/web-interface/view`
     * 对 `bv` 开头的大小写敏感，会直接返回 -400，表现就是「点进去解析不到视频」。
     * 这里只把前缀两位规范成 `BV`，后面的校验位一个字符都不能动；
     * 同时截掉可能粘在后面的标点，避免拼进导航路由。
     */
    fun normalizeBvid(raw: String): String {
        val cleaned = raw.trim().takeWhile { it.isLetterOrDigit() }
        if (cleaned.length < 3) return cleaned
        return if ((cleaned[0] == 'b' || cleaned[0] == 'B') && (cleaned[1] == 'v' || cleaned[1] == 'V')) {
            "BV" + cleaned.substring(2)
        } else {
            cleaned
        }
    }

    fun bvToAid(bv: String): Long {
        val normalized = normalizeBvid(bv)
        if (!normalized.startsWith("BV1") || normalized.length < 12) return 0L
        val bvidArr = normalized.toCharArray()
        
        val temp1 = bvidArr[3]
        bvidArr[3] = bvidArr[9]
        bvidArr[9] = temp1

        val temp2 = bvidArr[4]
        bvidArr[4] = bvidArr[7]
        bvidArr[7] = temp2

        var tmp = 0L
        for (i in 3 until bvidArr.size) {
            val idx = DATA.indexOf(bvidArr[i])
            if (idx != -1) {
                tmp = tmp * BASE + idx
            }
        }
        return (tmp and MASK_CODE) xor XOR_CODE
    }

    fun aidToBv(aid: Long): String {
        val bytes = charArrayOf('B', 'V', '1', '0', '0', '0', '0', '0', '0', '0', '0', '0')
        var bvIndex = bytes.size - 1
        var tmp = (MAX_AID or aid) xor XOR_CODE
        while (tmp > 0) {
            bytes[bvIndex] = DATA[(tmp % BASE).toInt()]
            tmp /= BASE
            bvIndex--
        }
        
        val temp1 = bytes[3]
        bytes[3] = bytes[9]
        bytes[9] = temp1

        val temp2 = bytes[4]
        bytes[4] = bytes[7]
        bytes[7] = temp2

        return String(bytes)
    }
}
