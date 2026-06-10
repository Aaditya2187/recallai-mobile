package ai.recallai.core.llm

import android.app.Application
import android.util.Log
import ai.liquid.leap.Conversation
import ai.liquid.leap.ModelRunner
import ai.liquid.leap.downloader.LeapModelDownloader
import ai.liquid.leap.downloader.LeapModelDownloaderNotificationConfig
import ai.liquid.leap.message.MessageResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

class LeapLlmEngine(
    private val application: Application,
    private val modelName: String = "LFM2.5-1.2B-Instruct",
    private val quantizationType: String = "Q4_K_M",
) : LlmEngine {
    private val downloader = LeapModelDownloader(
        application,
        notificationConfig = LeapModelDownloaderNotificationConfig.build {
            notificationTitleDownloading = "RecallAI — downloading Neo model"
            notificationTitleDownloaded = "RecallAI — Neo model ready"
        },
    )
    private var modelRunner: ModelRunner? = null

    override fun isLoaded(): Boolean = modelRunner != null

    override suspend fun ensureLoaded(onProgress: ((Float) -> Unit)?) {
        withContext(Dispatchers.IO) {
            if (modelRunner != null) return@withContext
            LeapNativeBootstrap.ensureLoaded()
            Log.i(TAG, "Loading LEAP $modelName ($quantizationType) …")
            try {
                modelRunner = downloader.loadModel(
                    modelName = modelName,
                    quantizationType = quantizationType,
                    options = null,
                    forceDownload = false,
                    forceLocal = true,
                    progress = { p ->
                        val fraction = p.progress.coerceIn(0f, 1f)
                        Log.d(TAG, "LEAP progress ${(fraction * 100).toInt()}%")
                        onProgress?.invoke(fraction)
                    },
                )
                Log.i(TAG, "LEAP ready")
            } catch (e: Exception) {
                Log.e(TAG, "LEAP load failed", e)
                modelRunner = null
                throw e
            }
        }
    }

    override fun generate(systemPrompt: String, userPrompt: String): Flow<String> = flow {
        val runner = modelRunner ?: error("LEAP model not loaded")
        try {
            val conversation: Conversation = runner.createConversation(systemPrompt = systemPrompt)
            conversation.generateResponse(userPrompt).collect { response ->
                when (response) {
                    is MessageResponse.Chunk -> emit(response.text)
                    is MessageResponse.ReasoningChunk -> Unit
                    else -> Unit
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "LEAP generate failed (system=${systemPrompt.take(40)}…)", e)
            throw e
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun release() {
        withContext(Dispatchers.IO) {
            try {
                modelRunner?.unload()
            } catch (e: Exception) {
                Log.w(TAG, "LEAP unload failed", e)
            } finally {
                modelRunner = null
            }
        }
    }

    companion object {
        private const val TAG = "LeapLlmEngine"
    }
}
