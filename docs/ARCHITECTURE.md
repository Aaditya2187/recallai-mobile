# RecallAI Mobile — architecture

## Data flow

```
Record (16kHz WAV)
    → whisper.cpp JNI (segments + timestamps)
    → [optional] sherpa diarization (feature flag off in v0.1)
    → ONNX MiniLM embeddings per segment
    → SQLite (memories, segments, segment_embeddings)

Ask Neo
    → embed query (MiniLM)
    → cosine search over all segments (semantic-first, no tag gates)
    → LEAP Conversation with RAG prompt
    → streaming answer + source list with memory titles
```

## Modules

| Module | Responsibility |
|--------|----------------|
| `app` | Compose UI, `RecallApplication`, ViewModel |
| `core-stt` | whisper.cpp JNI (`WhisperEngine`) |
| `core-audio` | `WavRecorder` |
| `core-embed` | `OnnxMiniLmEmbedder` |
| `core-llm` | `LeapLlmEngine` implements `LlmEngine` |
| `core-store` | Room DB, `EmbeddingCodec` |
| `core-rag` | `IngestPipeline`, `SemanticSearch`, `AskPipeline` |
| `core-diarize` | Stub; `ENABLE_DIARIZATION=false` |
| `models` | `model_manifest.json`, `AssetDownloader` |
| `benchmark` | `BenchmarkLog` |

## LEAP SDK integration

- Dependency: `ai.liquid.leap:leap-sdk` + `leap-model-downloader` 0.10.7+
- `LeapLlmEngine.loadModel()` → `createConversation(systemPrompt)` → `generateResponse(user)`
- KV cache: enable in a future pass via `ModelLoadingOptions.cacheOptions`
- `@Generatable` enrichment: v0.1.1 (titles/tags/summaries)

## RAM strategy

1. Load Whisper only during ingest; `release()` after segments stored.
2. Load LEAP for Ask (and enrich when added).
3. Avoid holding Whisper + LFM simultaneously at peak.

## Downloads

- **Custom:** Whisper + MiniLM via `AssetDownloader` + `model_manifest.json`
- **LEAP:** `LeapModelDownloader` on first Ask

Total on disk ≈ 1.3–2.2 GB depending on LFM quant.
