package ai.recallai

import android.app.Application
import ai.recallai.core.embed.OnnxMiniLmEmbedder
import ai.recallai.core.llm.LeapLlmEngine
import ai.recallai.core.llm.LlmEngine
import ai.recallai.core.rag.AskPipeline
import ai.recallai.core.rag.IngestPipeline
import ai.recallai.core.rag.MemoryEmbeddingIndexer
import ai.recallai.core.rag.SemanticSearch
import ai.recallai.core.stt.WhisperEngine
import ai.recallai.core.store.MemoryStore
import ai.recallai.core.store.RecallDatabase
import ai.recallai.benchmark.BenchmarkLog
import ai.recallai.models.AssetDownloader
import androidx.room.Room
import java.io.File

class RecallApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        try {
            System.loadLibrary("c++_shared")
        } catch (e: UnsatisfiedLinkError) {
            android.util.Log.w("RecallApplication", "libc++_shared early preload skipped", e)
        }
        container = AppContainer(this)
        BenchmarkLog.init(this)
    }
}

class AppContainer(app: Application) {
    private val context = app.applicationContext
    val assetDownloader = AssetDownloader(context)
    val db: RecallDatabase = Room.databaseBuilder(context, RecallDatabase::class.java, "recall.db")
        .fallbackToDestructiveMigration()
        .build()
    val memoryStore = MemoryStore(db)

    val whisper = WhisperEngine()
    private var embedder: OnnxMiniLmEmbedder? = null
    val llm: LlmEngine = LeapLlmEngine(app)

    fun whisperModelPath(): File = assetDownloader.pathFor("ggml-base-q5_1.bin")

    fun ensureEmbedder(): OnnxMiniLmEmbedder {
        embedder?.let { return it }
        val model = assetDownloader.pathFor("model.onnx")
        val vocab = assetDownloader.pathFor("vocab.txt")
        return OnnxMiniLmEmbedder(model, vocab).also { embedder = it }
    }

    fun ingestPipeline(): IngestPipeline {
        whisper.loadModel(whisperModelPath().absolutePath)
        return IngestPipeline(db, whisper, ensureEmbedder())
    }

    fun memoryEmbeddingIndexer(): MemoryEmbeddingIndexer =
        MemoryEmbeddingIndexer(db, ensureEmbedder())

    fun askPipeline(): AskPipeline {
        val search = SemanticSearch(db, ensureEmbedder())
        return AskPipeline(search, llm, db)
    }

    fun releaseWhisper() {
        whisper.release()
    }

    fun releaseEmbedder() {
        embedder?.close()
        embedder = null
    }

    /** Free STT/embedding RAM before loading the ~1GB LEAP model. */
    fun releaseModelsBeforeLlm() {
        releaseWhisper()
        releaseEmbedder()
    }

    /** Remove partial LEAP downloads after an interrupted install (screen off / app killed). */
    fun clearLeapDownloadCache() {
        listOf(
            File(context.cacheDir, "leap_models"),
            File(context.filesDir, "leap_models"),
            File(context.cacheDir, "leap"),
        ).forEach { dir ->
            if (dir.exists()) {
                dir.deleteRecursively()
                android.util.Log.i("RecallApplication", "Cleared LEAP cache: ${dir.absolutePath}")
            }
        }
    }

    val recordingsDir: File = File(context.filesDir, "recordings").apply { mkdirs() }
}
