package com.qx.orbit.bili.util

import android.content.Context
import android.os.Environment
import com.qx.orbit.bili.R
import java.io.File

/**
 * 存储空间统计 / 清理。
 *
 * 全部是同步的文件遍历，调用方自己切 IO 线程 —— 这里不主动开协程，
 * 免得 UI 层拿不到"算完了"的回调。
 */
object StorageManager {

    /** 用户主动下载的视频：不计入缓存，一键清理不会动它。 */
    const val KEY_VIDEO = "video"

    /** 一个可展示、可清理的条目。 */
    data class Bucket(
        val key: String,
        val title: String,
        val description: String,
        val size: Long,
        /** 左侧那枚图标，和设置页的图标底座同一套画风。 */
        val iconRes: Int,
        /** 清理时删哪些目录 / 文件。 */
        val targets: List<File>
    )

    data class Snapshot(
        val buckets: List<Bucket>,
        val totalCache: Long,
        val appSize: Long,
        val dataSize: Long,
        val freeSpace: Long
    )

    // ---------------------------------------------------------------- 路径

    /** Coil 的磁盘缓存目录，在 OrbitApp 里写死成 cacheDir/image_cache。 */
    fun imageCacheDir(context: Context): File = File(context.cacheDir, "image_cache")

    /** 下载的视频目录（跟 VideoDownloadManager.getDownloadDir 保持一致）。 */
    fun videoDir(context: Context): File {
        val cacheLocation = SharedPreferencesUtil.getString("cache_location", "internal")
        return if (cacheLocation == "external") {
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "Orbit")
        } else {
            val mediaDir = context.externalMediaDirs?.firstOrNull()
            if (mediaDir != null) File(mediaDir, "Video")
            else File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "Video")
        }
    }

    /** 应用自己的一般性临时目录（cacheDir 下除图片外的所有东西：网络临时文件、日志等）。 */
    fun tempDir(context: Context): File = File(context.cacheDir, "tmp")

    // ---------------------------------------------------------------- 统计

    fun snapshot(context: Context): Snapshot {
        val imageDir = imageCacheDir(context)
        val videoDir = videoDir(context)
        val tmpDir = context.cacheDir
        val updateDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "update")

        // 图片缓存
        val imageSize = sizeOf(imageDir)

        // 视频缓存：只算「已下载」的内容，按子目录各自统计
        val videoSize = sizeOf(videoDir)

        // 临时缓存 = 整个 cacheDir 减去图片缓存目录
        val cacheTotal = sizeOf(context.cacheDir)
        val tempSize = (cacheTotal - imageSize).coerceAtLeast(0L)

        // 覆盖安装包下载残留
        val updateSize = sizeOf(updateDir)

        // 应用本体（APK + dex + 资源）
        val apkSize = runCatching {
            File(context.applicationInfo.sourceDir).length()
        }.getOrDefault(0L).coerceAtLeast(0L)

        // 用户数据（数据库、SharedPreferences 等），和视频目录可能重叠，取大者
        val dataSize = sizeOf(context.filesDir)

        val buckets = listOf(
            Bucket(
                key = "image",
                title = "图片缓存",
                description = "封面、头像、动态图",
                size = imageSize,
                iconRes = R.drawable.ic_bucket_image,
                targets = listOf(imageDir)
            ),
            Bucket(
                key = "temp",
                title = "临时缓存",
                description = "网页、接口与播放临时文件",
                size = tempSize,
                iconRes = R.drawable.ic_bucket_temp,
                targets = context.cacheDir.listFiles()
                    ?.filter { it.name != "image_cache" }
                    .orEmpty()
            ),
            Bucket(
                key = "update",
                title = "安装包残留",
                description = "已下载的更新包",
                size = updateSize,
                iconRes = R.drawable.ic_bucket_update,
                targets = listOf(updateDir)
            ),
            Bucket(
                key = KEY_VIDEO,
                title = "已下载视频",
                description = "缓存的视频与弹幕",
                size = videoSize,
                iconRes = R.drawable.ic_bucket_video,
                targets = listOf(videoDir)
            )
        )

        // 「可清理空间」只算真正意义上的缓存，不算用户主动下载的视频
        val clearableCache = imageSize + tempSize + updateSize

        val stat = android.os.StatFs(context.filesDir.absolutePath)
        val freeSpace = stat.availableBytes

        return Snapshot(
            buckets = buckets,
            totalCache = clearableCache,
            appSize = apkSize,
            dataSize = dataSize.coerceAtLeast(videoSize.coerceAtLeast(0L)),
            freeSpace = freeSpace
        )
    }

    // ---------------------------------------------------------------- 清理

    /** 删掉 [bucket] 里列出的所有内容，返回释放的字节数。 */
    fun clear(bucket: Bucket): Long {
        val before = bucket.size
        bucket.targets.forEach { deleteRecursively(it) }
        return before
    }

    /**
     * 只清缓存类（图片 / 临时 / 安装包），不碰下载的视频。
     * 返回释放字节数。
     */
    fun clearAllCache(context: Context, snapshot: Snapshot): Long {
        return snapshot.buckets
            .filter { it.key != KEY_VIDEO }
            .sumOf { clear(it) }
    }

    private fun deleteRecursively(file: File?) {
        if (file == null || !file.exists()) return
        runCatching {
            if (file.isDirectory) file.listFiles()?.forEach { deleteRecursively(it) }
            file.delete()
        }
    }

    private fun sizeOf(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        return runCatching {
            if (dir.isFile) dir.length()
            else dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }.getOrDefault(0L)
    }

    // ---------------------------------------------------------------- 格式化

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        if (kb < 1) return "$bytes B"
        val mb = kb / 1024.0
        if (mb < 1) return String.format("%.0f KB", kb)
        val gb = mb / 1024.0
        if (gb < 1) return String.format("%.1f MB", mb)
        return String.format("%.2f GB", gb)
    }
}
