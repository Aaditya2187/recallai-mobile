package ai.recallai.core.llm

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Documented fallback if LEAP fails on device (wire llama.cpp + Gemma 2B quant in a follow-up).
 */
class LlamaGemmaEngine : LlmEngine {
    override suspend fun ensureLoaded(onProgress: ((Float) -> Unit)?) {
        error("Llama/Gemma fallback not bundled in v0.1 — use LEAP or see README troubleshooting")
    }

    override fun generate(systemPrompt: String, userPrompt: String): Flow<String> = flow {
        error("Llama/Gemma fallback not implemented")
    }

    override suspend fun release() = Unit
}
