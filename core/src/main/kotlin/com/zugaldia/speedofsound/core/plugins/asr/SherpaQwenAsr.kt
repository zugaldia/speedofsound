package com.zugaldia.speedofsound.core.plugins.asr

import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineQwen3AsrModelConfig
import com.k2fsa.sherpa.onnx.OfflineStream
import com.zugaldia.speedofsound.core.Language
import com.zugaldia.speedofsound.core.models.voice.VoiceModel
import java.nio.file.Path

internal const val QWEN_TOKENIZER_DIR = "tokenizer"

class SherpaQwenAsr(
    options: SherpaQwenAsrOptions = SherpaQwenAsrOptions(),
) : SherpaOfflineAsr<SherpaQwenAsrOptions>(initialOptions = options) {
    override val id: String = ID

    companion object {
        const val ID = "ASR_SHERPA_QWEN"

        // Prompt, audio, and generated text share this budget, and Sherpa cuts whatever doesn't fit. Its default (512)
        // leaves little room for text after 30 seconds of audio, which alone takes about 390 tokens.
        private const val MAX_TOTAL_TOKENS = 1024

        // The default in the Java bindings (128) truncates the text of a 30-second recording with fast speech
        private const val MAX_NEW_TOKENS = 512

        /**
         * Returns the name Qwen uses for [language], or null if the model doesn't support it.
         * Qwen expects plain English language names that sometimes differ from our ISO 639 ones, so we map them here.
         */
        internal fun qwenLanguageName(language: Language): String? = when (language) {
            !in SUPPORTED_SHERPA_QWEN_ASR_MODELS.getValue(DEFAULT_ASR_SHERPA_QWEN_MODEL_ID).languages -> null
            Language.MODERN_GREEK -> "Greek"
            Language.TAGALOG -> "Filipino"
            else -> language.name
        }
    }

    override fun supportedModels(): Map<String, VoiceModel> = SUPPORTED_SHERPA_QWEN_ASR_MODELS

    // Qwen reads its vocabulary from the tokenizer directory instead of a tokens file
    override fun tokensPath(model: VoiceModel, modelPath: Path): String = ""

    override fun applyModelSpecificConfig(
        builder: OfflineModelConfig.Builder,
        model: VoiceModel,
        modelPath: Path,
        language: Language,
    ): OfflineModelConfig.Builder {
        val qwen = OfflineQwen3AsrModelConfig.builder()
            .setConvFrontend(modelPath.resolve(model.components[0].name).toString())
            .setEncoder(modelPath.resolve(model.components[1].name).toString())
            .setDecoder(modelPath.resolve(model.components[2].name).toString())
            .setTokenizer(modelPath.resolve(QWEN_TOKENIZER_DIR).toString())
            .setMaxTotalLen(MAX_TOTAL_TOKENS)
            .setMaxNewTokens(MAX_NEW_TOKENS)
            .build()
        return builder.setQwen3Asr(qwen)
    }

    override fun configureStream(stream: OfflineStream, language: Language) {
        // Without the option, the model detects the language by itself
        qwenLanguageName(language)?.let { stream.setOption("language", it) }
    }
}
