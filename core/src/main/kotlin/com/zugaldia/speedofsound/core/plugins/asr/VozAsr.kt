package com.zugaldia.speedofsound.core.plugins.asr

import com.zugaldia.speedofsound.core.audio.AudioManager
import com.zugaldia.speedofsound.core.models.voice.ModelManager

/**
 * ASR plugin for Voz, Desert Ant Labs' build of Parakeet TDT 0.6B v3. It runs in the Desert Ant SDK instead of
 * Sherpa ONNX, and needs a native library that we build separately (see [VozNative]).
 *
 * The model works out the language on its own, so the language option has no effect.
 */
class VozAsr(options: VozAsrOptions = VozAsrOptions()) : AsrPlugin<VozAsrOptions>(initialOptions = options) {
    override val id: String = ID

    // The SDK splits long audio into windows, so this is only a safeguard against forgotten recordings
    override val maxRecordingDurationMs: Long = MAX_RECORDING_DURATION_MS

    @Volatile
    private var recognizer: VozNative.Recognizer? = null

    companion object {
        const val ID = "ASR_VOZ"
        private const val MAX_RECORDING_DURATION_MS = 300_000L // 5 minutes
    }

    override fun enable() {
        super.enable()
        closeRecognizer()
        val modelManager = ModelManager()
        check(modelManager.isModelDownloaded(currentOptions.modelId)) {
            "Model ${currentOptions.modelId} not downloaded."
        }

        recognizer = VozNative.create(modelManager.getModelPath(currentOptions.modelId))
        log.info("Recognizer created: ${currentOptions.modelId}")
    }

    override fun transcribe(request: AsrRequest): Result<AsrResponse> = runCatching {
        val currentRecognizer = recognizer ?: error("Recognizer not initialized, plugin must be enabled first")
        log.info("Transcribing with ${currentOptions.modelId}")
        val samples = AudioManager.convertPcm16ToFloat(request.audioData)
        AsrResponse(currentRecognizer.transcribe(samples, request.audioInfo.sampleRate))
    }

    private fun closeRecognizer() {
        recognizer?.close()
        recognizer = null
    }

    override fun disable() {
        super.disable()
        closeRecognizer()
    }

    override fun shutdown() {
        closeRecognizer()
        super.shutdown()
    }
}
