package com.zugaldia.speedofsound.core.plugins.asr

import com.zugaldia.speedofsound.core.plugins.AppPlugin

// Sherpa ONNX offline Whisper recognizer has a hard 30-second limit, longer audio is truncated
const val DEFAULT_MAX_RECORDING_DURATION_MS = 30_000L

/**
 * Base class for ASR plugins.
 *
 * Provides a common interface for different ASR implementations (Sherpa ONNX, ONNX Runtime).
 */
abstract class AsrPlugin<Options : AsrPluginOptions>(initialOptions: Options) : AppPlugin<Options>(initialOptions) {
    /**
     * Longest recording this plugin should receive. The director stops the recording when it reaches this limit.
     */
    open val maxRecordingDurationMs: Long = DEFAULT_MAX_RECORDING_DURATION_MS

    abstract fun transcribe(request: AsrRequest): Result<AsrResponse>
}
