package ai.recallai.core.llm

import android.util.Log

internal object LeapNativeBootstrap {
    @Volatile
    private var ready = false

    fun ensureLoaded() {
        if (ready) return
        synchronized(this) {
            if (ready) return
            System.loadLibrary("c++_shared")
            listOf(
                "ggml-base",
                "ggml-cpu",
                "ggml",
                "omp",
                "inference_engine_llamacpp_backend",
                "inference_engine_jni",
            ).forEach { lib ->
                try {
                    System.loadLibrary(lib)
                } catch (e: UnsatisfiedLinkError) {
                    if (lib == "ggml-cpu") {
                        Log.w(TAG, "libggml-cpu.so missing; LEAP may load a cpu variant")
                    } else {
                        throw e
                    }
                }
            }
            ready = true
            Log.i(TAG, "LEAP native stack preloaded")
        }
    }

    private const val TAG = "LeapNativeBootstrap"
}
