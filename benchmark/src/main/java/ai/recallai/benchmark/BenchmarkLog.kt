package ai.recallai.benchmark

import android.app.ActivityManager
import android.content.Context
import android.os.Debug
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StatEntry(
    val category: String,
    val label: String,
    val detail: String,
    val timestampMs: Long,
) {
    fun formattedTime(): String =
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(timestampMs))
}

object BenchmarkLog {
    /** Single tag — search Logcat for "RecallAI" (no special filter needed). */
    private const val TAG = "RecallAI"
    private const val MAX_ENTRIES = 40

    private val _events = MutableStateFlow<List<StatEntry>>(emptyList())
    val events: StateFlow<List<StatEntry>> = _events.asStateFlow()

    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun metricsFile(context: Context): File = File(context.filesDir, "metrics.log")

    fun logMemory(context: Context, label: String) {
        val rt = Runtime.getRuntime()
        val usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)
        val nativeMb = Debug.getNativeHeapAllocatedSize() / (1024 * 1024)
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        val availMb = info.availMem / (1024 * 1024)
        val detail = "heap ${usedMb}MB · native ${nativeMb}MB · free ${availMb}MB"
        write(context, "memory", label, detail)
    }

    fun logTiming(label: String, wallMs: Long, extra: String = "") {
        val detail = buildString {
            append("${wallMs}ms")
            if (extra.isNotBlank()) append(" · $extra")
        }
        write(null, "timing", label, detail)
    }

    fun logMetric(category: String, label: String, detail: String) {
        write(null, category, label, detail)
    }

    /** Instantly verifies in-app stats + Logcat — no recording needed. */
    fun logTestPing(context: Context) {
        write(context, "timing", "test_ping", "42ms · metrics pipeline OK")
    }

    fun clear() {
        _events.value = emptyList()
    }

    fun readMetricsFile(context: Context): String {
        val file = metricsFile(context)
        return if (file.exists()) file.readText() else ""
    }

    private fun write(context: Context?, category: String, label: String, detail: String) {
        Log.i(TAG, "[Bench] $label $detail")
        record(category, label, detail)
        (context ?: appContext)?.let { appendToFile(it, label, detail) }
    }

    private fun record(category: String, label: String, detail: String) {
        val entry = StatEntry(category, label, detail, System.currentTimeMillis())
        _events.value = (listOf(entry) + _events.value).take(MAX_ENTRIES)
    }

    private fun appendToFile(context: Context, label: String, detail: String) {
        try {
            val line = "${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}  $label  $detail\n"
            metricsFile(context).appendText(line)
        } catch (e: Exception) {
            Log.w(TAG, "Could not write metrics file", e)
        }
    }
}
