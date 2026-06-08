package ai.recallai.core.diarize

import ai.recallai.core.stt.TranscriptSegment

/**
 * Optional sherpa-onnx diarization hook (disabled by default in BuildConfig).
 * Week-1 ships with generic "Speaker" labels from [IngestPipeline].
 */
object SpeakerDiarizer {
    val enabled: Boolean = BuildConfig.ENABLE_DIARIZATION

    fun alignSpeakers(
        textSegments: List<TranscriptSegment>,
        @Suppress("UNUSED_PARAMETER") wavPath: String,
    ): List<TranscriptSegment> = textSegments
}
