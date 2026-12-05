package com.carmedia.player.core.util

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Logcat + a small rotating file log in app-private storage, so the Diagnostics report can be
 * exported from a head unit that has no ADB. Offline only; nothing leaves the device.
 */
object AppLog {
    private const val MAX_BYTES = 1_000_000L
    private const val FILE = "app.log"
    private const val FILE_OLD = "app.log.1"

    @Volatile private var dir: File? = null
    private val executor = Executors.newSingleThreadExecutor { r -> Thread(r, "AppLog").apply { isDaemon = true } }

    // Only touched on the single executor thread.
    private val timeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    fun init(context: Context) {
        dir = File(context.filesDir, "logs").apply { mkdirs() }
    }

    fun d(tag: String, msg: String) = write(Log.DEBUG, 'D', tag, msg, null)
    fun i(tag: String, msg: String) = write(Log.INFO, 'I', tag, msg, null)
    fun w(tag: String, msg: String, t: Throwable? = null) = write(Log.WARN, 'W', tag, msg, t)
    fun e(tag: String, msg: String, t: Throwable? = null) = write(Log.ERROR, 'E', tag, msg, t)

    /** Last [maxChars] characters of the log (previous + current file). Call off the main thread. */
    fun readTail(maxChars: Int = 64_000): String {
        val d = dir ?: return ""
        val text = buildString {
            File(d, FILE_OLD).takeIf { it.exists() }?.let { append(it.readText()) }
            File(d, FILE).takeIf { it.exists() }?.let { append(it.readText()) }
        }
        return if (text.length <= maxChars) text else text.takeLast(maxChars)
    }

    private fun write(priority: Int, level: Char, tag: String, msg: String, t: Throwable?) {
        Log.println(priority, "CMP/$tag", if (t == null) msg else msg + "\n" + Log.getStackTraceString(t))
        val d = dir ?: return
        val time = System.currentTimeMillis()
        executor.execute {
            runCatching {
                val file = File(d, FILE)
                if (file.length() > MAX_BYTES) file.renameTo(File(d, FILE_OLD))
                val stack = t?.let { "\n" + Log.getStackTraceString(it) } ?: ""
                file.appendText("${timeFormat.format(Date(time))} $level/$tag: $msg$stack\n")
            }
        }
    }
}
