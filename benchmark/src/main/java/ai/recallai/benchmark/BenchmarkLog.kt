package ai.recallai.benchmark

import android.app.ActivityManager
import android.content.Context
import android.os.Debug
import android.util.Log

object BenchmarkLog {
    private const val TAG = "RecallAI-Bench"

    fun logMemory(context: Context, label: String) {
        val rt = Runtime.getRuntime()
        val usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)
        val nativeMb = Debug.getNativeHeapAllocatedSize() / (1024 * 1024)
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        Log.i(
            TAG,
            "$label heap=${usedMb}MB native=${nativeMb}MB avail=${info.availMem / (1024 * 1024)}MB",
        )
    }

    fun logTiming(label: String, wallMs: Long, extra: String = "") {
        Log.i(TAG, "$label ${wallMs}ms $extra")
    }
}
