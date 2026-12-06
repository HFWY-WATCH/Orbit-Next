package com.qx.orbit.bili.data.announce

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.qx.orbit.bili.BuildConfig
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 应用内更新：从 GitHub Releases 获取版本信息，下载 APK 并校验。
 *
 * 校验策略（任意一项不通过即拒绝安装）：
 *  1. sha256 与 release 里的 .sha256 附件不一致 → 拒绝（没有附件时跳过这一项）
 *  2. 下载包签名与当前安装包签名不一致 → 拒绝（防止被替换成盗版包）
 *
 * 下载支持断点续传：写 `<ver>.apk.part`，暂停后保留，恢复时用 `Range` 续上。
 * 镜像站不一定支持 Range，返回 200 时自动重头下，不会把文件拼坏。
 */
object UpdateApi {
    private const val TAG = "UpdateApi"

    data class DownloadedApk(val file: File, val release: ReleaseInfo)

    /** 一次检查的结果：版本信息 + 数据来源 + 检查时间（毫秒）。 */
    data class CheckResult(
        val info: ReleaseInfo,
        val source: String,
        val checkedAt: Long = System.currentTimeMillis()
    )

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private const val UA = "Orbit-Next-Android"

    /** 拉取最新版本（GitHub Releases 优先，失败回退 update.json）。 */
    suspend fun fetchLatest(): Result<CheckResult> = withContext(Dispatchers.IO) {
        GitHubRelease.fetchLatest().map { result ->
            CheckResult(result.info, result.source, result.checkedAt)
        }
    }

    /**
     * 判断远端是否比本地新。
     *
     * 两个维度任一更大即算新版本：
     *  - Code 更大 → 更新（正常路径）
     *  - Code 相同但 Name 更大 → 也算更新（兜住忘改 code 的发版）
     */
    fun isNewer(info: ReleaseInfo): Boolean {
        val newerByCode = info.versionCode > 0 && info.versionCode > BuildConfig.VERSION_CODE
        val localName = BuildConfig.VERSION_NAME.baseVersion()
        val remoteName = info.versionName.baseVersion()
        val newerByName = remoteName.isNotBlank() && compareVersion(remoteName, localName) > 0
        return newerByCode || newerByName
    }

    /** 去掉 -full / -lite / +build 这类后缀，只留 x.y.z。 */
    private fun String.baseVersion(): String =
        substringBefore('-').substringBefore('+').trim()

    fun compareVersion(a: String, b: String): Int {
        fun tokenize(v: String) = v.split(Regex("[^0-9A-Za-z]+")).filter { it.isNotBlank() }
        val left = tokenize(a)
        val right = tokenize(b)
        for (i in 0 until maxOf(left.size, right.size)) {
            val l = left.getOrNull(i) ?: "0"
            val r = right.getOrNull(i) ?: "0"
            val ln = l.toLongOrNull()
            val rn = r.toLongOrNull()
            val cmp = if (ln != null && rn != null) ln.compareTo(rn) else l.compareTo(r, ignoreCase = true)
            if (cmp != 0) return cmp
        }
        return 0
    }

    /** 当前设备架构对应的 ABI 名称。 */
    fun deviceAbi(): String = when {
        Build.SUPPORTED_ABIS.any { it.contains("arm64") } -> "arm64-v8a"
        Build.SUPPORTED_ABIS.any { it.contains("armeabi-v7a") || it.contains("armeabi") } -> "armeabi-v7a"
        else -> "universal"
    }

    /** 下载中转站：`.part` 是未完成的文件，暂停后保留，继续时接着写。 */
    fun partFile(context: Context, versionName: String): File {
        val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "update").apply { mkdirs() }
        return File(dir, "orbit-next-${versionName.ifBlank { "latest" }}.apk.part")
    }

    /** 已下载的字节数，用于暂停后续传。 */
    fun downloadedBytes(context: Context, versionName: String): Long =
        runCatching { partFile(context, versionName).length() }.getOrDefault(0L)

    /**
     * 下载（可续传）。
     *
     * @param url 已经选好的下载地址（官方或某个镜像）
     * @param onProgress (已下载总字节, 总字节)；总字节未知时为 -1
     */
    suspend fun download(
        context: Context,
        info: ReleaseInfo,
        url: String,
        onProgress: (downloaded: Long, total: Long) -> Unit
    ): Result<DownloadedApk> = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext Result.failure(Exception("没有可用的下载地址"))

        val part = partFile(context, info.versionName)
        val target = File(part.absolutePath.removeSuffix(".part"))
        if (target.exists()) target.delete()

        var already = if (part.exists()) part.length() else 0L
        // 记录的长度比远端整包还大，说明文件是坏的，直接重来
        if (already > 0 && info.apkSize in 1 until already) {
            part.delete()
            already = 0L
        }

        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", UA)
                .apply { if (already > 0) header("Range", "bytes=$already-") }
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}")
                }
                // 206 = 服务器接受续传；200 = 不支持 Range，只能从头写
                val resuming = response.code == 206
                if (!resuming) {
                    already = 0L
                    part.delete()
                }
                val bodyLength = response.body.contentLength().takeIf { it > 0 } ?: -1L
                val total = if (bodyLength > 0) already + bodyLength else info.apkSize

                var written = already
                response.body.byteStream().use { input ->
                    part.appendBytes(resuming = resuming) { output ->
                        val buffer = ByteArray(64 * 1024)
                        var lastReport = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            written += read
                            val now = System.currentTimeMillis()
                            if (now - lastReport > 200) {
                                lastReport = now
                                onProgress(written, total)
                            }
                        }
                    }
                }
                onProgress(written, total)
                if (total > 0 && written < total) {
                    throw IOException("下载不完整（$written/$total）")
                }
            }
        } catch (e: Exception) {
            // 主动取消（暂停）会抛 CancellationException，必须原样抛出去，
            // 否则协程的取消语义会被吞掉，暂停之后状态还会被写回「下载中」。
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.w(TAG, "下载中断: ${e.message}")
            return@withContext Result.failure(e)
        }

        if (part.length() < 1024) {
            return@withContext Result.failure(Exception("下载内容异常，请重试"))
        }

        if (info.sha256.isNotBlank()) {
            val actual = sha256(part)
            if (!actual.equals(info.sha256, ignoreCase = true)) {
                part.delete()
                return@withContext Result.failure(Exception("安装包校验失败（sha256 不匹配）"))
            }
        }

        if (!verifySignature(context, part)) {
            part.delete()
            return@withContext Result.failure(Exception("安装包签名与当前应用不一致，已拒绝安装"))
        }

        if (!part.renameTo(target)) {
            part.copyTo(target, overwrite = true)
            part.delete()
        }
        Result.success(DownloadedApk(target, info))
    }

    /** 追加写；[resuming] 为 false 时先清空重写。 */
    private inline fun File.appendBytes(resuming: Boolean, block: (java.io.OutputStream) -> Unit) {
        // FileOutputStream(file, append) —— append=false 时自动 truncate
        java.io.FileOutputStream(this, resuming).use { stream ->
            java.io.BufferedOutputStream(stream).use { output -> block(output) }
        }
    }

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** 校验下载包的签名与已安装应用是否一致。 */
    private fun verifySignature(context: Context, apk: File): Boolean {
        return runCatching {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= 28) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
            val archive = pm.getPackageArchiveInfo(apk.absolutePath, flags) ?: return false
            val installed = pm.getPackageInfo(context.packageName, flags) ?: return false
            val archiveSigners = if (Build.VERSION.SDK_INT >= 28) {
                archive.signingInfo?.apkContentsSigners?.map { it.toCharsString() }
            } else {
                @Suppress("DEPRECATION")
                archive.signatures?.map { it.toCharsString() }
            }.orEmpty()
            val installedSigners = if (Build.VERSION.SDK_INT >= 28) {
                installed.signingInfo?.apkContentsSigners?.map { it.toCharsString() }
            } else {
                @Suppress("DEPRECATION")
                installed.signatures?.map { it.toCharsString() }
            }.orEmpty()
            archiveSigners.isNotEmpty() && archiveSigners.any { it in installedSigners }
        }.getOrDefault(false)
    }

    fun formatSize(bytes: Long): String = when {
        bytes <= 0 -> "--"
        bytes < 1024 * 1024 -> "%.0f KB".format(bytes / 1024f)
        else -> "%.1f MB".format(bytes / 1024f / 1024f)
    }
}
