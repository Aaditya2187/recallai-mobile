package ai.recallai.core.llm

import kotlinx.coroutines.flow.Flow

interface LlmEngine {
    fun isLoaded(): Boolean = false

    suspend fun ensureLoaded(onProgress: ((Float) -> Unit)? = null)
    fun generate(systemPrompt: String, userPrompt: String): Flow<String>
    suspend fun release()
}
