package com.qx.orbit.bili.util

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import com.qx.orbit.bili.presentation.crash.CrashActivity
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

/**
 * 全局崩溃捕获。
 *
 * 任何线程抛出未捕获异常时，把现场整理成一段可读文本，然后拉起
 * [CrashActivity]（跑在 `:crash` 独立进程里）展示。主进程随即结束，
 * 这样系统不会再补一个「应用已停止运行」的系统弹窗。
 *
 * 用独立进程的原因很直接：崩溃后主进程处于不可信状态，任何 View / Compose
 * 都可能再次抛异常；换一个干净进程画崩溃页，才能保证用户一定看得到原因。
 */
object CrashHandler {

    /** 崩溃文本通过 Intent 传给崩溃页 */
    const val EXTRA_REPORT = "crash_report"

    private const val CRASH_DIR = "crash"
    private const val LAST_REPORT_FILE = "last_crash.txt"

    /** 堆栈最多留这么多字符，再长就截断，避免 Intent 超过 Binder 限制 */
    private const val MAX_STACK_CHARS = 12_000

    /**
     * 安装捕获器。只在主进程调用一次；`:crash` 进程里再装会形成「崩溃页崩溃 → 再拉崩溃页」的死循环。
     */
    fun install(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()

        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            val shown = runCatching { showCrash(appContext, thread, error) }.isSuccess
            if (shown) {
                Process.killProcess(Process.myPid())
                exitProcess(10)
            } else {
                // 连崩溃页都没拉起来，交回系统默认处理，至少还能留下 tombstone
                previous?.uncaughtException(thread, error)
            }
        }
    }

    /** 读取上一次崩溃的文本，崩溃页在没拿到 Intent 参数时兜底用。 */
    fun readLastReport(context: Context): String? = runCatching {
        File(File(context.filesDir, CRASH_DIR), LAST_REPORT_FILE)
            .takeIf { it.exists() }
            ?.readText()
            ?.takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun showCrash(context: Context, thread: Thread, error: Throwable) {
        val report = buildReport(context, thread, error)
        runCatching { saveReport(context, report) }

        val intent = Intent(context, CrashActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
            putExtra(EXTRA_REPORT, report)
        }
        context.startActivity(intent)

        // 给 :crash 进程一点启动时间。主进程立刻死掉的话，新 Activity 可能来不及挂上。
        runCatching { Thread.sleep(700) }
    }

    private fun buildReport(context: Context, thread: Thread, error: Throwable): String {
        val version = runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
            "${info.versionName} ($code)"
        }.getOrDefault("未知")

        val rawStack = StringWriter().also { writer ->
            error.printStackTrace(PrintWriter(writer))
        }.toString()

        val stack = if (rawStack.length > MAX_STACK_CHARS) {
            rawStack.take(MAX_STACK_CHARS) + "\n…（堆栈过长，后面已截断）"
        } else {
            rawStack
        }

        return buildString {
            appendLine("时间：${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())}")
            appendLine("版本：$version")
            appendLine("设备：${Build.MANUFACTURER} ${Build.MODEL} / Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("线程：${thread.name}")
            appendLine()
            append(stack)
        }
    }

    private fun saveReport(context: Context, report: String) {
        val dir = File(context.filesDir, CRASH_DIR).apply { mkdirs() }
        File(dir, LAST_REPORT_FILE).writeText(report)
    }
}
