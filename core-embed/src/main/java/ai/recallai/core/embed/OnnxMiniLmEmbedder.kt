package ai.recallai.core.embed

import ai.recallai.core.store.EmbeddingCodec
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.util.Log
import java.io.File
import java.nio.FloatBuffer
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
        val opts = OrtSession.SessionOptions().apply {
            val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
            setIntraOpNumThreads(threads)
            setInterOpNumThreads(1)
            Log.i(TAG, "ONNX Runtime: CPU threads=$threads")
        }
        session = env.createSession(modelFile.absolutePath, opts)
        inputNames = session.inputNames.toSet()
        val lines = vocabFile.readLines()
        vocab = lines.mapIndexed { i, w -> w to i }.toMap()
        unkId = vocab.entries.find { it.key.contains("UNK") }?.value ?: 100
    }

    fun embed(text: String): FloatArray = embedAll(listOf(text)).first()

    /** Batch inference — much faster than one ONNX run per segment during ingest. */
    fun embedAll(texts: List<String>, batchSize: Int = 8): List<FloatArray> {
        if (texts.isEmpty()) return emptyList()
        val out = ArrayList<FloatArray>(texts.size)
        for (chunk in texts.chunked(batchSize)) {
            out.addAll(runInference(chunk))
        }
        return out
    }

    private fun runInference(texts: List<String>): List<FloatArray> {
        val encoded = texts.map { tokenize(it) }
        val batch = texts.size
        val tensors = mutableListOf<OnnxTensor>()
        try {
            val inputs = buildInputs(encoded, MAX_LEN.toLong(), batch)
            inputs.values.forEach { tensors.add(it) }
            session.run(inputs).use { result ->
                val tensor = result[0] as OnnxTensor
                return meanPoolBatch(tensor, encoded)
            }
        } finally {
            tensors.forEach { it.close() }
        }
    }

    private fun meanPoolBatch(tensor: OnnxTensor, encoded: List<EncodedInput>): List<FloatArray> {
        val shape = tensor.info.shape
        val buffer = tensor.floatBuffer.duplicate()
        val dim = EmbeddingCodec.DIM

        return when (shape.size) {
            3 -> {
                val batch = shape[0].toInt()
                val seq = shape[1].toInt()
                val hidden = shape[2].toInt()
                require(hidden == dim) { "Expected hidden=$dim, got $hidden" }
                require(batch == encoded.size) { "Batch size mismatch: $batch vs ${encoded.size}" }
                (0 until batch).map { b ->
                    val slice = buffer.duplicate().apply {
                        position(b * seq * hidden)
                    }
                    meanPoolFromBuffer(slice, seq, hidden, encoded[b].attentionMask)
                }
            }
            2 -> {
                val seq = shape[0].toInt()
                val hidden = shape[1].toInt()
                require(encoded.size == 1) { "Expected single input for 2D output" }
                listOf(meanPoolFromBuffer(buffer, seq, hidden, encoded[0].attentionMask))
            }
            else -> error("Unexpected ONNX output shape: ${shape.contentToString()}")
        }
    }

    private fun meanPoolFromBuffer(
        buffer: FloatBuffer,
        seqLen: Int,
        dim: Int,
        mask: LongArray,
    ): FloatArray {
        val out = FloatArray(dim)
        var count = 0
        for (t in 0 until seqLen) {
            if (mask.getOrNull(t) != 1L) continue
            count++
            val offset = t * dim
            for (d in 0 until dim) {
                out[d] += buffer.get(offset + d)
            }
        }
        if (count > 0) for (d in out.indices) out[d] /= count
        normalize(out)
        return out
    }

    private fun buildInputs(
        encoded: List<EncodedInput>,
        seqLen: Long,
        batch: Int,
    ): Map<String, OnnxTensor> {
        val shape = longArrayOf(batch.toLong(), seqLen)
        val ids = LongArray(batch * MAX_LEN)
        val masks = LongArray(batch * MAX_LEN)
        val typeIds = LongArray(batch * MAX_LEN)
        encoded.forEachIndexed { b, enc ->
            val offset = b * MAX_LEN
            for (i in 0 until MAX_LEN) {
                ids[offset + i] = enc.inputIds[i]
                masks[offset + i] = enc.attentionMask[i]
                typeIds[offset + i] = enc.tokenTypeIds[i]
            }
        }
        val inputs = mutableMapOf<String, OnnxTensor>()
        if ("input_ids" in inputNames) {
            inputs["input_ids"] = OnnxTensor.createTensor(env, LongBuffer.wrap(ids), shape)
        }
        if ("attention_mask" in inputNames) {
            inputs["attention_mask"] = OnnxTensor.createTensor(env, LongBuffer.wrap(masks), shape)
        }
        if ("token_type_ids" in inputNames) {
            inputs["token_type_ids"] = OnnxTensor.createTensor(env, LongBuffer.wrap(typeIds), shape)
        }
        require(inputs.isNotEmpty()) { "ONNX model has no recognized inputs: $inputNames" }
        return inputs
    }

    private fun tokenize(text: String): EncodedInput {
        val words = text.lowercase().trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val tokens = mutableListOf<Long>()
        tokens.add(vocab["[CLS]"]?.toLong() ?: 101L)
        for (word in words) {
            val id = vocab[word]?.toLong() ?: unkId.toLong()
            tokens.add(id)
        }
        tokens.add(vocab["[SEP]"]?.toLong() ?: 102L)
        val ids = LongArray(MAX_LEN) { 0L }
        val mask = LongArray(MAX_LEN) { 0L }
        val typeIds = LongArray(MAX_LEN) { 0L }
        val len = minOf(tokens.size, MAX_LEN)
        for (i in 0 until len) {
            ids[i] = tokens[i]
            mask[i] = 1L
            typeIds[i] = 0L
        }
        return EncodedInput(ids, mask, typeIds)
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

    companion object {
        private const val TAG = "RecallAI-Embed"
        private const val MAX_LEN = 128
    }
}
