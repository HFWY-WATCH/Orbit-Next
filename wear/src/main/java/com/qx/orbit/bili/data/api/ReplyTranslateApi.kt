package com.qx.orbit.bili.data.api

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * 评论翻译：B 站官方的 `bilibili.main.community.reply.v1.Reply/TranslateReply`。
 *
 * 这是 App 评论区「翻译」按钮背后的同一条链路，游客可用，不需要登录态与 wbi 签名，
 * 也不需要额外的 protobuf / gRPC 依赖 —— unary 调用本质就是
 * 「HTTP/2 POST + 5 字节帧头 + 一段 protobuf」，这里手写编解码。
 *
 * 请求：
 * ```
 * TranslateReplyReq { int64 type = 1; int64 oid = 2; repeated int64 rpids = 3; }
 * ```
 * type 是评论区主题类型（视频 1、专栏 12、动态 17…），oid 对视频来说是 **aid**。
 *
 * 响应：
 * ```
 * TranslateReplyResp { map<int64, ReplyInfo> translated_replies = 1; }
 * ReplyInfo.translated_content = 17 -> Content.message = 1
 * ```
 *
 * 注意：源语言与目标语言相同时服务端返回 200 + 空结果，这不是错误，UI 按「无需翻译」处理。
 */
object ReplyTranslateApi {

    private const val URL =
        "https://grpc.biliapi.net/bilibili.main.community.reply.v1.Reply/TranslateReply"

    private val mediaType = "application/grpc".toMediaType()

    /**
     * 单独建一个精简客户端：共享的 [com.qx.orbit.bili.data.remote.HttpClient] 挂了
     * 签名、Cookie、风控拦截器，那些拦截器会去读 JSON body，套在 gRPC 二进制上会误判。
     */
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    /**
     * 翻译单条评论。
     *
     * @param type 评论区主题类型（[ReplyApi.REPLY_TYPE_VIDEO] 等），<=0 时按视频处理
     * @param oid  主题 id，视频传 aid
     * @param rpid 评论 id
     * @param language 目标语言，默认简体中文
     * @return 译文；无需翻译 / 不可译 / 网络失败都返回 null
     */
    suspend fun translate(
        type: Int,
        oid: Long,
        rpid: Long,
        language: String = "zh"
    ): String? = withContext(Dispatchers.IO) {
        if (oid <= 0L || rpid <= 0L) return@withContext null
        try {
            val body = encodeRequest(if (type > 0) type else 1, oid, longArrayOf(rpid))
            val frame = ByteArray(5 + body.size)
            frame[0] = 0
            frame[1] = (body.size ushr 24).toByte()
            frame[2] = (body.size ushr 16).toByte()
            frame[3] = (body.size ushr 8).toByte()
            frame[4] = body.size.toByte()
            body.copyInto(frame, 5)

            val request = Request.Builder()
                .url(URL)
                .post(frame.toRequestBody(mediaType))
                .header("te", "trailers")
                .header("user-agent", "grpc-java-okhttp/1.60.0")
                .header("grpc-accept-encoding", "identity")
                .header("x-bili-locale-bin", localeHeader(language))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                // trailers-only 的业务错误：HTTP 200、body 为空，错误码在头里
                val grpcStatus = response.header("grpc-status")
                if (grpcStatus != null && grpcStatus != "0") return@withContext null
                val raw = response.body.bytes()
                if (raw.isEmpty()) return@withContext null
                parseFrames(raw)[rpid]
            }
        } catch (_: IOException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    // ------------------------------------------------------------------
    // 编码
    // ------------------------------------------------------------------

    private fun encodeRequest(type: Int, oid: Long, rpids: LongArray): ByteArray {
        val out = ByteArrayOutputStream(32)
        writeTag(out, 1, WIRE_VARINT)
        writeVarint(out, type.toLong())
        writeTag(out, 2, WIRE_VARINT)
        writeVarint(out, oid)

        // proto3 的 repeated int64 默认 packed：先拼 varint，再整体作为一个 length-delimited 字段
        val packed = ByteArrayOutputStream(rpids.size * 5)
        for (rpid in rpids) writeVarint(packed, rpid)
        val packedBytes = packed.toByteArray()
        writeTag(out, 3, WIRE_LENGTH_DELIMITED)
        writeVarint(out, packedBytes.size.toLong())
        out.write(packedBytes)
        return out.toByteArray()
    }

    /** `Locale { LocaleIds { language = "zh" } }` 的 base64，决定翻译成什么语言。 */
    private fun localeHeader(language: String): String {
        val lang = language.lowercase().ifEmpty { "en" }.toByteArray(Charsets.UTF_8)
        val ids = ByteArrayOutputStream()
        writeTag(ids, 1, WIRE_LENGTH_DELIMITED)
        writeVarint(ids, lang.size.toLong())
        ids.write(lang)

        val locale = ByteArrayOutputStream()
        writeTag(locale, 1, WIRE_LENGTH_DELIMITED)
        writeVarint(locale, ids.size().toLong())
        ids.writeTo(locale)
        return Base64.encodeToString(locale.toByteArray(), Base64.NO_WRAP)
    }

    private fun writeTag(out: ByteArrayOutputStream, fieldNumber: Int, wireType: Int) {
        writeVarint(out, (fieldNumber.toLong() shl 3) or wireType.toLong())
    }

    private fun writeVarint(out: ByteArrayOutputStream, value: Long) {
        var v = value
        while ((v and 0x7FL.inv()) != 0L) {
            out.write(((v and 0x7F) or 0x80).toInt())
            v = v ushr 7
        }
        out.write(v.toInt())
    }

    // ------------------------------------------------------------------
    // 解码
    // ------------------------------------------------------------------

    private fun parseFrames(raw: ByteArray): Map<Long, String> {
        val out = LinkedHashMap<Long, String>()
        var index = 0
        while (index + 5 <= raw.size) {
            if (raw[index].toInt() != 0) throw IOException("响应被压缩，无法解析")
            val length = ((raw[index + 1].toInt() and 0xFF) shl 24) or
                    ((raw[index + 2].toInt() and 0xFF) shl 16) or
                    ((raw[index + 3].toInt() and 0xFF) shl 8) or
                    (raw[index + 4].toInt() and 0xFF)
            val start = index + 5
            if (start + length > raw.size) throw IOException("响应帧长度越界")
            out.putAll(parseResponse(raw.copyOfRange(start, start + length)))
            index = start + length
        }
        return out
    }

    private fun parseResponse(payload: ByteArray): Map<Long, String> {
        val out = LinkedHashMap<Long, String>()
        val reader = ProtoReader(payload)
        while (!reader.atEnd()) {
            val tag = reader.readVarint()
            val field = (tag ushr 3).toInt()
            val wire = (tag and 0x7L).toInt()
            if (field == 1 && wire == WIRE_LENGTH_DELIMITED) {
                val entry = ProtoReader(reader.readBytes())
                var rpid: Long? = null
                var text: String? = null
                while (!entry.atEnd()) {
                    val entryTag = entry.readVarint()
                    val entryField = (entryTag ushr 3).toInt()
                    val entryWire = (entryTag and 0x7L).toInt()
                    when {
                        entryField == 1 && entryWire == WIRE_VARINT -> rpid = entry.readVarint()
                        entryField == 2 && entryWire == WIRE_LENGTH_DELIMITED ->
                            text = readReplyInfo(entry.readBytes())
                        else -> entry.skip(entryWire)
                    }
                }
                if (rpid != null && !text.isNullOrEmpty()) out[rpid] = text
            } else {
                reader.skip(wire)
            }
        }
        return out
    }

    /** 在 ReplyInfo 里找 `translated_content`（field 17）→ `Content.message`（field 1）。 */
    private fun readReplyInfo(bytes: ByteArray): String? {
        val reader = ProtoReader(bytes)
        while (!reader.atEnd()) {
            val tag = reader.readVarint()
            val field = (tag ushr 3).toInt()
            val wire = (tag and 0x7L).toInt()
            if (field == 17 && wire == WIRE_LENGTH_DELIMITED) {
                val content = ProtoReader(reader.readBytes())
                while (!content.atEnd()) {
                    val contentTag = content.readVarint()
                    val contentField = (contentTag ushr 3).toInt()
                    val contentWire = (contentTag and 0x7L).toInt()
                    if (contentField == 1 && contentWire == WIRE_LENGTH_DELIMITED) {
                        return String(content.readBytes(), Charsets.UTF_8)
                    }
                    content.skip(contentWire)
                }
            } else {
                reader.skip(wire)
            }
        }
        return null
    }

    private class ProtoReader(
        private val buffer: ByteArray,
        private var position: Int = 0
    ) {
        fun atEnd(): Boolean = position >= buffer.size

        fun readVarint(): Long {
            var result = 0L
            var shift = 0
            while (true) {
                if (position >= buffer.size) throw IOException("protobuf 数据被截断")
                val byte = buffer[position++].toInt() and 0xFF
                result = result or ((byte and 0x7F).toLong() shl shift)
                if (byte and 0x80 == 0) return result
                shift += 7
                if (shift > 63) throw IOException("varint 超过 64 位")
            }
        }

        fun readBytes(): ByteArray {
            val length = readVarint()
            if (length < 0 || position + length > buffer.size) throw IOException("长度越界")
            val end = position + length.toInt()
            val out = buffer.copyOfRange(position, end)
            position = end
            return out
        }

        fun skip(wireType: Int) {
            when (wireType) {
                WIRE_VARINT -> readVarint()
                WIRE_FIXED64 -> position += 8
                WIRE_LENGTH_DELIMITED -> position += readVarint().toInt()
                WIRE_FIXED32 -> position += 4
                else -> throw IOException("不支持的 wire type $wireType")
            }
            if (position > buffer.size) throw IOException("protobuf 数据被截断")
        }
    }

    private const val WIRE_VARINT = 0
    private const val WIRE_FIXED64 = 1
    private const val WIRE_LENGTH_DELIMITED = 2
    private const val WIRE_FIXED32 = 5
}
