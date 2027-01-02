package com.zugaldia.speedofsound.cli

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.path
import com.zugaldia.speedofsound.core.Language
import com.zugaldia.speedofsound.core.audio.AudioInfo
import com.zugaldia.speedofsound.core.audio.AudioManager
import com.zugaldia.speedofsound.core.desktop.settings.DEFAULT_LANGUAGE
import com.zugaldia.speedofsound.core.desktop.settings.SUPPORTED_LOCAL_ASR_MODELS
import com.zugaldia.speedofsound.core.plugins.asr.AsrProvider
import com.zugaldia.speedofsound.core.plugins.asr.DEFAULT_ASR_SHERPA_WHISPER_MODEL_ID
import com.zugaldia.speedofsound.core.plugins.asr.AsrPlugin
import com.zugaldia.speedofsound.core.plugins.asr.AsrRequest
import com.zugaldia.speedofsound.core.plugins.asr.SherpaCanaryAsr
import com.zugaldia.speedofsound.core.plugins.asr.SherpaCanaryAsrOptions
import com.zugaldia.speedofsound.core.plugins.asr.SherpaParakeetAsr
import com.zugaldia.speedofsound.core.plugins.asr.SherpaParakeetAsrOptions
import com.zugaldia.speedofsound.core.plugins.asr.SherpaQwenAsr
import com.zugaldia.speedofsound.core.plugins.asr.SherpaQwenAsrOptions
import com.zugaldia.speedofsound.core.plugins.asr.SherpaWhisperAsr
import com.zugaldia.speedofsound.core.plugins.asr.OpenAiAsr
import com.zugaldia.speedofsound.core.plugins.asr.SherpaWhisperAsrOptions
import com.zugaldia.speedofsound.core.plugins.asr.OpenAiAsrOptions
import com.zugaldia.speedofsound.cli.plugins.asr.OnnxWhisperAsr
import com.zugaldia.speedofsound.cli.plugins.asr.OnnxWhisperAsrOptions
import org.slf4j.LoggerFactory
import java.nio.file.Path

class AsrCommand : CliktCommand(name = "asr") {
    override val printHelpOnEmptyArgs = true
    private val logger = LoggerFactory.getLogger(AsrCommand::class.java)

    private val inputFile: Path by argument(
        name = "wav",
        help = "Path to the WAV file to transcribe"
    ).path(mustExist = true, canBeDir = false, mustBeReadable = true)

    private val modelId: String by option(
        "--model", "-m",
        help = "Model ID to use for transcription"
    ).default(DEFAULT_ASR_SHERPA_WHISPER_MODEL_ID)

    private val languageCode: String by option(
        "--language", "-l",
        help = "Language code (ISO 639-1, e.g., 'en', 'es', 'fr')"
    ).default(DEFAULT_LANGUAGE.iso2)

    private val provider: String by option(
        "--provider", "-p",
        help = "ASR provider to use (onnx, sherpa, or openai)"
    ).default("sherpa")

    private val apiKey: String? by option(
        "--api-key",
        help = "API key for OpenAI ASR provider"
    )

    private val baseUrl: String? by option(
        "--base-url",
        help = "Base URL for OpenAI-compatible API endpoint (e.g., for local vLLM server)"
    )

    override fun run() {
        logger.info("Loading audio file: $inputFile")
        val (audioData, audioInfo) = AudioManager.loadFromWav(inputFile)
        logger.info("Audio file loaded: sample rate = ${audioInfo.sampleRate} Hz, ${audioData.size} bytes")

        // Find the language from the language code
        val language = Language.all.find { it.iso2 == languageCode }
            ?: throw IllegalArgumentException("Unknown language code: $languageCode")

        logger.info("Using provider: $provider, model: $modelId, language: ${language.name} ($languageCode)")
        val asr: AsrPlugin<*> = when (provider.lowercase()) {
            "onnx" -> OnnxWhisperAsr(OnnxWhisperAsrOptions())
            "sherpa" -> {
                val voiceModel = SUPPORTED_LOCAL_ASR_MODELS[modelId]
                when (voiceModel?.provider) {
                    AsrProvider.SHERPA_CANARY ->
                        SherpaCanaryAsr(SherpaCanaryAsrOptions(modelId = modelId, language = language))
                    AsrProvider.SHERPA_PARAKEET ->
                        SherpaParakeetAsr(SherpaParakeetAsrOptions(modelId = modelId, language = language))
                    AsrProvider.SHERPA_QWEN ->
                        SherpaQwenAsr(SherpaQwenAsrOptions(modelId = modelId, language = language))
                    else ->
                        SherpaWhisperAsr(SherpaWhisperAsrOptions(modelId = modelId, language = language))
                }
            }
            "openai" -> OpenAiAsr(OpenAiAsrOptions(
                baseUrl = baseUrl,
                apiKey = apiKey,
                modelId = modelId,
                language = language
            ))
            else -> throw IllegalArgumentException("Unknown provider: $provider. Use 'onnx', 'sherpa', or 'openai'.")
        }

        asr.initialize()
        asr.enable()

        logger.info("Transcribing audio.")
        val result = asr.transcribe(AsrRequest(audioData, audioInfo))
        result.onSuccess { response ->
            println(response.text)
        }.onFailure { error ->
            logger.error("Transcription failed: ${error.message}", error)
        }

        asr.disable()
        asr.shutdown()
    }
}
