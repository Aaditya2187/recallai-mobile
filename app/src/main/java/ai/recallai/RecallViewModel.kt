package ai.recallai

import android.app.Application
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import android.Manifest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ai.recallai.benchmark.BenchmarkLog
import ai.recallai.benchmark.StatEntry
import ai.recallai.core.rag.MemoryTagGenerator
import ai.recallai.core.audio.WavRecorder
import ai.recallai.core.store.entity.SegmentEntity
import ai.recallai.models.ModelManifestParser
import ai.recallai.ui.SummaryFormatter
import ai.recallai.ui.SummarySection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MemoryUi(
    val id: String,
    val title: String,
    val createdAt: Long,
    val formattedDate: String,
    val transcriptPreview: String,
    val summaryPreview: String,
    val tags: List<String>,
    val segmentCount: Int,
    val hasAiSummary: Boolean,
)

data class SegmentUi(
    val startMs: Long,
    val speaker: String,
    val text: String,
)

data class MemoryDetailUi(
    val id: String,
    val title: String,
    val formattedDate: String,
    val tags: List<String>,
    val summarySections: List<SummarySection>,
    val summaryText: String?,
    val transcript: String,
    val segments: List<SegmentUi>,
    val hasLlmSummary: Boolean,
)

class RecallViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as RecallApplication).container
    private val manifestRaw = app.assets.open("model_manifest.json").bufferedReader().readText()
    private val manifest = ModelManifestParser.parse(manifestRaw)

    private val _modelsReady = MutableStateFlow(false)
    val modelsReady: StateFlow<Boolean> = _modelsReady.asStateFlow()

    private val _downloadProgress = MutableStateFlow(0f)
    val downloadProgress: StateFlow<Float> = _downloadProgress.asStateFlow()

    private val _memories = MutableStateFlow<List<MemoryUi>>(emptyList())
    val memories: StateFlow<List<MemoryUi>> = _memories.asStateFlow()

    private val _status = MutableStateFlow("")
    val status: StateFlow<String> = _status.asStateFlow()

    private val _askAnswer = MutableStateFlow("")
    val askAnswer: StateFlow<String> = _askAnswer.asStateFlow()

    private val _askSources = MutableStateFlow<List<String>>(emptyList())
    val askSources: StateFlow<List<String>> = _askSources.asStateFlow()

    private val _isAsking = MutableStateFlow(false)
    val isAsking: StateFlow<Boolean> = _isAsking.asStateFlow()

    val stats: StateFlow<List<StatEntry>> = BenchmarkLog.events

    private val _pendingAskQuery = MutableStateFlow("")
    val pendingAskQuery: StateFlow<String> = _pendingAskQuery.asStateFlow()

    private val _memoryDetail = MutableStateFlow<MemoryDetailUi?>(null)
    val memoryDetail: StateFlow<MemoryDetailUi?> = _memoryDetail.asStateFlow()

    private val _isSummarizing = MutableStateFlow(false)
    val isSummarizing: StateFlow<Boolean> = _isSummarizing.asStateFlow()

    private val recorder = WavRecorder(maxDurationMs = 60_000)
    private var recordingFile: File? = null
    private var recordingJob: kotlinx.coroutines.Job? = null

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _isIngesting = MutableStateFlow(false)
    val isIngesting: StateFlow<Boolean> = _isIngesting.asStateFlow()

    private val _openMemoriesTab = MutableStateFlow(false)
    val openMemoriesTab: StateFlow<Boolean> = _openMemoriesTab.asStateFlow()

    fun consumeOpenMemoriesTab() {
        _openMemoriesTab.value = false
    }

    init {
        _modelsReady.value = container.assetDownloader.isReady(manifest)
        viewModelScope.launch(Dispatchers.IO) {
            container.memoryStore.cleanupOrphanMemories()
            refreshMemories()
        }
    }

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            getApplication(),
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

    fun refreshMemories() {
        viewModelScope.launch { refreshMemoriesNow() }
    }

    private suspend fun refreshMemoriesNow() {
        val rows = withContext(Dispatchers.IO) { container.db.memoryDao().listAll() }
        val ui = withContext(Dispatchers.IO) {
            rows.map { m ->
                val segments = container.db.segmentDao().byMemory(m.id)
                val transcript = segments.joinToString(" ") { it.text.trim() }.trim()
                val summarySections = SummaryFormatter.parse(m.summary)
                MemoryUi(
                    id = m.id,
                    title = m.title,
                    createdAt = m.createdAt,
                    formattedDate = formatDate(m.createdAt),
                    transcriptPreview = transcript.take(160),
                    summaryPreview = summarySections.firstOrNull()
                        ?.paragraphs?.firstOrNull()
                        ?.take(120) ?: m.summary?.take(120) ?: "",
                    tags = parseTags(m.tagsJson),
                    segmentCount = segments.size,
                    hasAiSummary = !m.summary.isNullOrBlank(),
                )
            }
        }
        _memories.value = ui
        _memoryDetail.value?.id?.let { openMemoryDetail(it) }
    }

    fun openMemoryDetail(memoryId: String) {
        viewModelScope.launch {
            val m = container.db.memoryDao().getById(memoryId) ?: return@launch
            val segments = container.db.segmentDao().byMemory(memoryId)
            val summarySections = SummaryFormatter.parse(m.summary)
            _memoryDetail.value = MemoryDetailUi(
                id = m.id,
                title = m.title,
                formattedDate = formatDate(m.createdAt),
                tags = parseTags(m.tagsJson),
                summarySections = summarySections,
                summaryText = m.summary?.trim()?.takeIf { it.isNotBlank() },
                transcript = segments.joinToString("\n\n") { it.text.trim() }.trim(),
                segments = segments.map { it.toUi() },
                hasLlmSummary = !m.summary.isNullOrBlank(),
            )
        }
    }

    fun closeMemoryDetail() {
        _memoryDetail.value = null
    }

    fun summarizeMemory(memoryId: String) {
        if (_isSummarizing.value) return
        viewModelScope.launch {
            _isSummarizing.value = true
            _status.value = "Preparing Neo model (first time downloads ~1GB on Wi‑Fi)…"
            try {
                runSummarize(memoryId, clearCacheFirst = false)
                refreshMemoriesNow()
                openMemoryDetail(memoryId)
                _status.value = "Summary ready — scroll down on memory detail"
            } catch (e: Throwable) {
                val msg = e.message.orEmpty()
                val retriable = msg.contains("dlopen", ignoreCase = true) ||
                    msg.contains("ZIP archive corrupted", ignoreCase = true) ||
                    msg.contains("model loading", ignoreCase = true) ||
                    msg.contains("Engine", ignoreCase = true) ||
                    msg.contains("inference_engine", ignoreCase = true)
                if (retriable) {
                    try {
                        _status.value = "Retrying Neo setup (cleared interrupted download)…"
                        runSummarize(memoryId, clearCacheFirst = true)
                        refreshMemoriesNow()
                        openMemoryDetail(memoryId)
                        _status.value = "Summary ready — scroll down on memory detail"
                        return@launch
                    } catch (retry: Throwable) {
                        Log.e(TAG, "summarize retry", retry)
                        _status.value = "Summary failed: ${ErrorFormatter.summary(retry)}"
                        return@launch
                    }
                }
                _status.value = "Summary failed: ${ErrorFormatter.summary(e)}"
                Log.e(TAG, "summarize", e)
            } finally {
                _isSummarizing.value = false
            }
        }
    }

    private suspend fun runSummarize(memoryId: String, clearCacheFirst: Boolean) {
                withContext(Dispatchers.IO) {
                    if (clearCacheFirst) {
                        container.llm.release()
                        container.clearLeapDownloadCache()
                    }
                    container.releaseModelsBeforeLlm()
                    container.llm.ensureLoaded { fraction ->
                        val pct = (fraction * 100).toInt()
                        _status.value = "Downloading/loading Neo model… $pct%"
                    }
                    ai.recallai.core.llm.MemoryEnricher(container.llm, container.db).enrich(memoryId)
                    container.memoryEmbeddingIndexer().indexMemory(memoryId)
                }
    }

    fun downloadModels(wifiOnly: Boolean = false) {
        viewModelScope.launch {
            _status.value = "Downloading models (~600MB for STT+embeddings; LEAP LFM separate)…"
            try {
                container.assetDownloader.downloadAll(manifest, wifiOnly = wifiOnly) { p ->
                    _downloadProgress.value = p.fraction.coerceIn(0f, 1f)
                }
                _modelsReady.value = true
                _status.value = "Core models ready. Load LEAP from Ask screen."
            } catch (e: Exception) {
                _status.value = "Download failed: ${e.message}"
                Log.e(TAG, "download", e)
            }
        }
    }

    fun runWhisperGateTest() {
        viewModelScope.launch {
            _status.value = "Whisper gate test…"
            try {
                val model = container.whisperModelPath()
                if (!model.exists()) {
                    _status.value = "Whisper model missing. Download models or adb push ggml-base-q5_1.bin"
                    return@launch
                }
                val wav = copyAssetWav("samples/jfk.wav")
                container.whisper.loadModel(model.absolutePath)
                BenchmarkLog.logMemory(getApplication(), "before_stt")
                val segs = withContext(Dispatchers.Default) {
                    container.whisper.transcribeWav(wav)
                }
                container.releaseWhisper()
                val text = segs.joinToString(" ") { it.text }
                Log.i(TAG, "WHISPER_GATE transcript: $text")
                BenchmarkLog.logMetric("stt", "whisper_gate", "${segs.size} segments — see RecallAI-STT for RTF")
                _status.value = "Gate OK — ${segs.size} segments. See Stats below or logcat RecallAI-STT"
            } catch (e: Exception) {
                _status.value = "Whisper gate failed: ${e.message}"
                Log.e(TAG, "gate", e)
            }
        }
    }

    fun startRecording() {
        if (!_modelsReady.value) {
            _status.value = "Download models first"
            return
        }
        if (_isRecording.value || _isIngesting.value) return
        if (!hasMicPermission()) {
            _status.value = "Microphone permission required — allow it in Settings → RecallAI"
            return
        }
        val out = File(
            container.recordingsDir,
            "rec_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.wav",
        )
        recordingFile = out
        _isRecording.value = true
        _status.value = "Recording… tap Stop when done (max 60s)"
        recordingJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                recorder.recordToFile(out)
            } catch (e: Exception) {
                Log.e(TAG, "record", e)
                withContext(Dispatchers.Main) {
                    _isRecording.value = false
                    _status.value = "Recording failed: ${e.message ?: "check microphone permission"}"
                }
            }
        }
    }

    fun stopRecordingAndIngest() {
        if (_isIngesting.value) return
        viewModelScope.launch {
            if (!_isRecording.value) {
                _status.value = "Tap Record first"
                return@launch
            }
            recorder.requestStop()
            recordingJob?.join()
            recordingJob = null
            _isRecording.value = false
            val out = recordingFile ?: run {
                _status.value = "No recording file — try Record again"
                return@launch
            }
            if (!out.exists() || out.length() <= 44) {
                _status.value = "Recording empty — allow microphone and speak while recording"
                return@launch
            }
            _isIngesting.value = true
            try {
                _status.value = "Starting ingest…"
                BenchmarkLog.logMemory(getApplication(), "ingest_start")
                val id = withContext(Dispatchers.Default) {
                    val pipeline = container.ingestPipeline()
                    val memoryId = pipeline.ingest(
                        wavFile = out,
                        onProgress = { phase ->
                            viewModelScope.launch(Dispatchers.Main.immediate) {
                                _status.value = phase
                            }
                        },
                        onTranscriptReady = {
                            refreshMemoriesNow()
                            withContext(Dispatchers.Main.immediate) {
                                _status.value = "Transcript saved — open Memories tab"
                                _openMemoriesTab.value = true
                            }
                        },
                    )
                    container.releaseWhisper()
                    memoryId
                }
                BenchmarkLog.logMemory(getApplication(), "ingest_end")
                refreshMemoriesNow()
                _status.value = "Memory saved (${_memories.value.size} total) — see Memories tab"
                _openMemoriesTab.value = true
                enrichTitleAsync(id)
            } catch (e: CancellationException) {
                _status.value = "Ingest interrupted — check Memories tab anyway"
                refreshMemoriesNow()
                throw e
            } catch (e: Exception) {
                _status.value = "Ingest issue: ${e.message ?: e.javaClass.simpleName} — check Memories tab"
                Log.e(TAG, "ingest", e)
                refreshMemoriesNow()
            } finally {
                _isIngesting.value = false
            }
        }
    }

    fun queueAskQuery(query: String) {
        _pendingAskQuery.value = query
    }

    fun consumePendingAskQuery(): String {
        val q = _pendingAskQuery.value
        _pendingAskQuery.value = ""
        return q
    }

    fun askAboutMemory(title: String) {
        queueAskQuery("Summarize my recording titled \"$title\". Only use that recording.")
    }

    fun ask(query: String) {
        if (_isAsking.value || query.isBlank()) return
        viewModelScope.launch {
            _isAsking.value = true
            _askAnswer.value = ""
            _askSources.value = emptyList()
            _status.value = "Searching recordings…"
            try {
                val t0 = System.currentTimeMillis()
                var firstToken = true
                val hits = withContext(Dispatchers.IO) {
                    container.memoryEmbeddingIndexer().backfillMissing()
                    container.askPipeline().search(query).hits
                }
                container.releaseEmbedder()
                _status.value = "Loading Neo model…"
                withContext(Dispatchers.IO) {
                    container.releaseWhisper()
                    container.llm.ensureLoaded { fraction ->
                        val pct = (fraction * 100).toInt()
                        _status.value = "Loading Neo model… $pct%"
                    }
                    container.askPipeline().generateStream(query, hits).collect { partial ->
                        withContext(Dispatchers.Main) {
                            if (firstToken && partial.answer.isNotEmpty()) {
                                BenchmarkLog.logTiming("ask_ttft", System.currentTimeMillis() - t0)
                                firstToken = false
                            }
                            _askAnswer.value = partial.answer
                            _askSources.value = partial.sources.map { hit ->
                                hit.segment.text.trim().take(140)
                            }
                        }
                    }
                }
                BenchmarkLog.logTiming("ask_total", System.currentTimeMillis() - t0)
                _status.value = "Done"
            } catch (e: Throwable) {
                _status.value = "Ask failed: ${ErrorFormatter.summary(e)}"
                Log.e(TAG, "ask", e)
            } finally {
                _isAsking.value = false
            }
        }
    }

    fun clearStats() {
        BenchmarkLog.clear()
    }

    fun emitTestMetric() {
        BenchmarkLog.logTestPing(getApplication())
        _status.value = "Test metric logged — Logcat search: RecallAI"
    }

    fun metricsFilePath(): String =
        BenchmarkLog.metricsFile(getApplication()).absolutePath

    fun freeStorageBytes(): Long {
        return getApplication<Application>().filesDir.usableSpace
    }

    private fun copyAssetWav(assetPath: String): File {
        val app = getApplication<Application>()
        val out = File(app.cacheDir, "jfk.wav")
        app.assets.open(assetPath).use { input ->
            out.outputStream().use { output -> input.copyTo(output) }
        }
        return out
    }

    private fun enrichTitleAsync(memoryId: String) {
        if (!container.llm.isLoaded()) {
            Log.d(TAG, "Memory $memoryId titled offline; LEAP title runs after first Ask Neo use")
            return
        }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    container.releaseWhisper()
                    container.releaseEmbedder()
                    val updated = ai.recallai.core.llm.MemoryEnricher(container.llm, container.db)
                        .generateTitleOnly(memoryId)
                    if (updated) {
                        container.memoryEmbeddingIndexer().indexMemory(memoryId)
                    }
                }
                refreshMemoriesNow()
                if (_memoryDetail.value?.id == memoryId) {
                    openMemoryDetail(memoryId)
                }
            } catch (e: Exception) {
                Log.w(TAG, "LLM title skipped for $memoryId — using offline title", e)
            }
        }
    }

    private fun parseTags(json: String?): List<String> =
        json?.trim()?.removeSurrounding("[", "]")
            ?.split(",")
            ?.map { it.trim().removeSurrounding("\"") }
            ?.filter { it.isNotEmpty() && !MemoryTagGenerator.isPlaceholder(it) }
            ?: emptyList()

    private fun formatDate(ms: Long): String =
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date(ms))

    private fun SegmentEntity.toUi() = SegmentUi(startMs = startMs, speaker = speaker, text = text)

    companion object {
        private const val TAG = "RecallViewModel"
    }
}
