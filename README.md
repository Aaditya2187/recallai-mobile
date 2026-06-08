# RecallAI Mobile

Android-only, fully **offline** conversation memory: record audio, transcribe with **whisper.cpp**, index with **ONNX MiniLM**, ask questions with **Liquid LEAP SDK** (LFM).

No backend. No cloud inference after models are downloaded.

## Architecture

| Layer | Technology |
|--------|------------|
| UI | Kotlin + Jetpack Compose |
| STT | whisper.cpp (JNI), open weights — **not** OpenAI API |
| Embeddings | ONNX Runtime + all-MiniLM-L6-v2 (384-d) |
| Vector search | SQLite + cosine similarity (sqlite-vec ready) |
| LLM | [Liquid LEAP SDK](https://docs.liquid.ai/deployment/on-device/sdk/overview) `LFM2.5-1.2B-Instruct` |
| Diarization | Optional sherpa-onnx (disabled in v0.1) |

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Requirements

- Android Studio Ladybug+ / AGP 8.13+
- **Physical device**, arm64-v8a, 8GB+ RAM recommended
- minSdk 31
- NDK for whisper.cpp native build

## Build

1. Clone with submodules: `git clone --recurse-submodules <repo>`
2. Open `recallai-mobile` in Android Studio
3. Build **debug** APK: `:app:assembleDebug`
4. Install on device

## First run

1. **Setup** tab → **Download models** (~600MB Whisper + MiniLM)
2. **Whisper gate test** — transcribes bundled `jfk.wav`, prints RTF to logcat (`RecallAI-STT`)
3. **Record** tab → record & ingest (max 60s)
4. **Ask Neo** — first ask triggers LEAP model download (~1–1.5GB additional)

## Airplane mode demo

1. Complete all downloads on Wi‑Fi
2. Enable airplane mode
3. Record a short conversation
4. Ask a question about what was said
5. Verify answer cites on-device segments

## Benchmarks (measure on your arm64 device, airplane mode)

| Metric | How to capture | Your device |
|--------|----------------|-------------|
| STT RTF | Whisper gate test → logcat `RecallAI-STT` | _TBD_ |
| Ingest E2E | Record → Stop & ingest → `IngestPipeline` log | _TBD_ |
| Ask TTFT | Ask Neo → `RecallAI-Bench` `ask_ttft` | _TBD_ |
| Ask total | `RecallAI-Bench` `ask_total` | _TBD_ |
| Peak RSS | `RecallAI-Bench` `ingest_*` / `before_stt` | _TBD_ |
| On-disk models | `files/models/` + LEAP cache dir | _TBD_ |
| APK size | release `app-release.apk` | _TBD_ |

Log tags: `RecallAI-Bench`, `RecallAI-STT`

## Troubleshooting

- **LEAP `loadModel` fails:** swap `LeapLlmEngine` for `LlamaGemmaEngine` in `RecallApplication` (requires wiring llama.cpp + Gemma quant — documented fallback only in v0.1).
- **Whisper gate:** ensure `ggml-base-q5_1.bin` downloaded; bundled `samples/jfk.wav` used for RTF smoke test.
- **Emulator:** use a physical arm64 device (8GB+ RAM) for LEAP and NDK STT.

## Model files (not in APK)

| File | Source |
|------|--------|
| `ggml-base-q5_1.bin` | HuggingFace whisper.cpp |
| `model.onnx`, `vocab.txt` | sentence-transformers/all-MiniLM-L6-v2 |
| LFM GGUF | LEAP Model Library via SDK |

## whisper.cpp

Submodule: `third_party/whisper.cpp`. **Do not fork** whisper internals — only JNI in `core-stt`.

## Related

Cloud prototype: [pipeline](../pipeline) (FastAPI + Neo web).

## License

MIT — see LICENSE. Third-party models have their own licenses (OpenAI Whisper weights, LEAP/LFM, etc.).
