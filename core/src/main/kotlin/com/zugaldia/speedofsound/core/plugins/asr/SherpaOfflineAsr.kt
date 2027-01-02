package com.zugaldia.speedofsound.core.plugins.asr

import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineStream
import com.zugaldia.speedofsound.core.Language
import com.zugaldia.speedofsound.core.audio.AudioManager
import com.zugaldia.speedofsound.core.models.voice.ModelManager
import com.zugaldia.speedofsound.core.models.voice.VoiceModel
import java.nio.file.Path

/**
 * Abstract base class for Sherpa ONNX offline ASR plugins.
 *
 * Handles the common recognizer lifecycle (create, language switch, transcribe, close)
 * while delegating the model-specific OfflineModelConfig setup to subclasses.
 */
@Suppress("TooManyFunctions")
abstract class SherpaOfflineAsr<Options : AsrPluginOptions>(
    initialOptions: Options,
) : AsrPlugin<Options>(initialOptions = initialOptions) {

    companion object {
        // Ideally, we use "cuda" for faster inference whenever available (Sherpa fallbacks to CPU if CUDA is not
        // available). However, it seems that the official JAR files do not include this support. Assuming we can
        // access the GPU from the sandboxed environment, we need a build of Sherpa with -DSHERPA_ONNX_ENABLE_GPU=ON.
        // The next step is to make it work outside Flatpak/Snap (CLI), then we can tackle the sandboxes.
        const val PROVIDER = "cpu"

        // ONNX Runtime defaults to one thread per physical core, while availableProcessors() counts logical ones, so we
        // use half of those: https://onnxruntime.ai/docs/performance/tune-performance/threading.html
        // The minimum keeps CPUs without SMT from getting too few threads. The maximum is empirical: on a
        // 16-core/32-thread CPU, Parakeet v3 is about twice as slow with 32 threads as with 8.
        private const val MIN_THREADS = 4
        private const val MAX_THREADS = 8

        internal fun numThreads(logicalCpus: Int = Runtime.getRuntime().availableProcessors()): Int =
            (logicalCpus / 2).coerceIn(minOf(MIN_THREADS, logicalCpus), MAX_THREADS)
    }

    private var recognizer: OfflineRecognizer? = null
    private var recognizerLanguage: Language? = null

    /**
     * Returns the supported model registry for this plugin.
     */
    protected abstract fun supportedModels(): Map<String, VoiceModel>

    /**
     * Applies the model-specific configuration (e.g. Whisper, Canary, Transducer) to the
     * [OfflineModelConfig.Builder].
     *
     * Subclasses should extract the component paths they need from [model] and [modelPath],
     * call the appropriate setter (e.g. `setWhisper`, `setCanary`, `setTransducer`) on the builder,
     * and return the resulting builder.
     */
    protected abstract fun applyModelSpecificConfig(
        builder: OfflineModelConfig.Builder,
        model: VoiceModel,
        modelPath: Path,
        language: Language,
    ): OfflineModelConfig.Builder

    /**
     * Returns the path to the tokens file, by convention the last model component.
     * Override for models that don't use one.
     */
    protected open fun tokensPath(model: VoiceModel, modelPath: Path): String =
        modelPath.resolve(model.components.last().name).toString()

    /**
     * Called before decoding each stream. Override for models that take options (e.g. language) per stream.
     */
    protected open fun configureStream(stream: OfflineStream, language: Language) {
        // Default: no-op
    }

    /**
     * Called before the recognizer is created. Override for any pre-creation setup
     * such as extracting bundled models.
     */
    protected open fun onBeforeCreateRecognizer(modelManager: ModelManager) {
        // Default: no-op
    }

    override fun enable() {
        super.enable()
        createRecognizer()
    }

    private fun createRecognizer() {
        val modelManager = ModelManager()
        onBeforeCreateRecognizer(modelManager)

        val model = supportedModels()[currentOptions.modelId]
        if (model == null || !modelManager.isModelDownloaded(currentOptions.modelId)) {
            val reason = if (model == null) "not found" else "not downloaded"
            throw IllegalStateException("Model ${currentOptions.modelId} $reason.")
        }

        val modelPath = modelManager.getModelPath(currentOptions.modelId)

        val modelConfigBuilder = applyModelSpecificConfig(
            OfflineModelConfig.builder(),
            model,
            modelPath,
            currentOptions.language,
        )

        val modelConfig = modelConfigBuilder
            .setTokens(tokensPath(model, modelPath))
            .setNumThreads(numThreads())
            .setProvider(PROVIDER)
            .setDebug(currentOptions.enableDebug)
            .build()

        val config = OfflineRecognizerConfig.builder()
            .setOfflineModelConfig(modelConfig)
            .setDecodingMethod("greedy_search")
            .build()

        recognizer = OfflineRecognizer(config)
        recognizerLanguage = currentOptions.language
        log.info("Recognizer created: ${model.id}/${recognizerLanguage?.iso2}")
    }

    private fun ensureRecognizerLanguage() {
        if (currentOptions.language != recognizerLanguage) {
            log.info("Language changed, reinitializing.")
            recognizer?.release()
            createRecognizer()
        }
    }

    override fun transcribe(request: AsrRequest): Result<AsrResponse> = runCatching {
        ensureRecognizerLanguage()
        val currentRecognizer = recognizer ?: error("Recognizer not initialized, plugin must be enabled first")
        val stream = currentRecognizer.createStream()
        try {
            log.info("Transcribing with ${currentOptions.modelId}/$recognizerLanguage")
            configureStream(stream, currentOptions.language)
            val floatArray = AudioManager.convertPcm16ToFloat(request.audioData)
            stream.acceptWaveform(floatArray, request.audioInfo.sampleRate)
            currentRecognizer.decode(stream)
            val text = currentRecognizer.getResult(stream).text
            AsrResponse(text)
        } finally {
            stream.release()
            log.info("Transcription completed.")
        }
    }

    private fun closeRecognizer() {
        recognizer?.release()
        recognizer = null
        recognizerLanguage = null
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
