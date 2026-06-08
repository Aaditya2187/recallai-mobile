package ai.recallai.core.embed

import ai.recallai.core.store.EmbeddingCodec
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.io.File
import java.nio.LongBuffer
import kotlin.math.sqrt

/**
 * Embeds text using all-MiniLM-L6-v2 ONNX (384-d).
 * Expects model.onnx plus vocab.txt (from HuggingFace sentence-transformers export).
 */
class OnnxMiniLmEmbedder(
    private val modelFile: File,
    private val vocabFile: File,
) {
    private val env = OrtEnvironment.getEnvironment()
    private val session: OrtSession
    private val vocab: Map<String, Int>
    private val unkId: Int
    private val inputNames: Set<String>

    init {
        session = env.createSession(modelFile.absolutePath, OrtSession.SessionOptions())
        inputNames = session.inputNames.toSet()
        val lines = vocabFile.readLines()
        vocab = lines.mapIndexed { i, w -> w to i }.toMap()
        unkId = vocab.entries.find { it.key.contains("UNK") }?.value ?: 100
    }

    fun embed(text: String): FloatArray {
        val encoded = tokenize(text)
        val shape = longArrayOf(1, encoded.inputIds.size.toLong())
        val tensors = mutableListOf<OnnxTensor>()
        try {
            val inputs = mutableMapOf<String, OnnxTensor>()
            if ("input_ids" in inputNames) {
                inputs["input_ids"] = createLongTensor(encoded.inputIds, shape).also { tensors.add(it) }
            }
            if ("attention_mask" in inputNames) {
                inputs["attention_mask"] = createLongTensor(encoded.attentionMask, shape).also { tensors.add(it) }
            }
            if ("token_type_ids" in inputNames) {
                inputs["token_type_ids"] = createLongTensor(encoded.tokenTypeIds, shape).also { tensors.add(it) }
            }
            require(inputs.isNotEmpty()) { "ONNX model has no recognized inputs: $inputNames" }
            session.run(inputs).use { result ->
                val tensor = result[0].value
                return meanPool(tensor, encoded.attentionMask)
            }
        } finally {
            tensors.forEach { it.close() }
        }
    }

    private fun createLongTensor(data: LongArray, shape: LongArray): OnnxTensor =
        OnnxTensor.createTensor(env, LongBuffer.wrap(data), shape)

    private fun tokenize(text: String): EncodedInput {
        val words = text.lowercase().trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val tokens = mutableListOf<Long>()
        tokens.add(vocab["[CLS]"]?.toLong() ?: 101L)
        for (word in words) {
            val id = vocab[word]?.toLong() ?: unkId.toLong()
            tokens.add(id)
        }
        tokens.add(vocab["[SEP]"]?.toLong() ?: 102L)
        val maxLen = 128
        val ids = LongArray(maxLen) { 0L }
        val mask = LongArray(maxLen) { 0L }
        val typeIds = LongArray(maxLen) { 0L }
        val len = minOf(tokens.size, maxLen)
        for (i in 0 until len) {
            ids[i] = tokens[i]
            mask[i] = 1L
            typeIds[i] = 0L
        }
        return EncodedInput(ids, mask, typeIds)
    }

    @Suppress("UNCHECKED_CAST")
    private fun meanPool(output: Any?, mask: LongArray): FloatArray {
        val arr = output as? Array<Array<FloatArray>> ?: error("Unexpected ONNX output")
        val seq = arr[0]
        val dim = EmbeddingCodec.DIM
        val out = FloatArray(dim)
        var count = 0
        for (t in seq.indices) {
            if (mask.getOrNull(t) == 1L) {
                count++
                for (d in 0 until dim) out[d] += seq[t][d]
            }
        }
        if (count > 0) for (d in out.indices) out[d] /= count
        normalize(out)
        return out
    }

    private fun normalize(v: FloatArray) {
        var n = 0f
        for (x in v) n += x * x
        n = sqrt(n)
        if (n > 0f) for (i in v.indices) v[i] /= n
    }

    fun close() {
        session.close()
    }

    private data class EncodedInput(
        val inputIds: LongArray,
        val attentionMask: LongArray,
        val tokenTypeIds: LongArray,
    )
}
