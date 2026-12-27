package com.zugaldia.speedofsound.core.plugins.asr

import com.zugaldia.speedofsound.core.Language
import com.zugaldia.speedofsound.core.models.voice.VoiceModel
import com.zugaldia.speedofsound.core.plugins.AppPluginOptions
import com.zugaldia.speedofsound.core.plugins.SelectableProvider
import kotlinx.serialization.Serializable

/**
 * Supported ASR providers.
 *
 * @param displayName Human-readable name for the provider
 * @param isLocallyManaged Whether the provider uses models managed in the model library
 */
@Serializable
enum class AsrProvider(
    override val displayName: String,
    val isLocallyManaged: Boolean
) : SelectableProvider {
    OPENAI("OpenAI", isLocallyManaged = false),
    SHERPA_CANARY("Canary (Local)", isLocallyManaged = true),
    SHERPA_PARAKEET("Parakeet (Local)", isLocallyManaged = true),
    SHERPA_WHISPER("Whisper (Local)", isLocallyManaged = true),
    VOZ("Voz (Local)", isLocallyManaged = true);

    companion object {
        /**
         * Returns only providers that are not locally managed (i.e., custom/remote providers).
         * Locally managed providers will be configured in the model library page.
         */
        fun getCustomProviders(): List<AsrProvider> = entries.filter { !it.isLocallyManaged }
    }
}

/**
 * Base interface for ASR plugin options.
 * All implementations must override these common fields with their specific defaults.
 */
interface AsrPluginOptions : AppPluginOptions {
    val modelId: String
    val language: Language
    val enableDebug: Boolean
}

/**
 * Maps an AsrProvider to the corresponding plugin ID.
 */
fun pluginIdForProvider(provider: AsrProvider): String = when (provider) {
    AsrProvider.OPENAI -> OpenAiAsr.ID
    AsrProvider.SHERPA_CANARY -> SherpaCanaryAsr.ID
    AsrProvider.SHERPA_PARAKEET -> SherpaParakeetAsr.ID
    AsrProvider.SHERPA_WHISPER -> SherpaWhisperAsr.ID
    AsrProvider.VOZ -> VozAsr.ID
}

/**
 * Whether the provider can run on this machine. Voz needs a native library that isn't part of the application.
 */
fun isProviderAvailable(provider: AsrProvider): Boolean = provider != AsrProvider.VOZ || VozNative.isAvailable()

/**
 * Returns the supported voice models for the given ASR provider.
 *
 * @param provider the ASR provider
 * @return a map of model IDs to VoiceModel objects
 */
fun getModelsForProvider(provider: AsrProvider): Map<String, VoiceModel> {
    return when (provider) {
        AsrProvider.OPENAI -> SUPPORTED_OPENAI_ASR_MODELS
        AsrProvider.SHERPA_CANARY -> SUPPORTED_SHERPA_CANARY_ASR_MODELS
        AsrProvider.SHERPA_PARAKEET -> SUPPORTED_SHERPA_PARAKEET_ASR_MODELS
        AsrProvider.SHERPA_WHISPER -> SUPPORTED_SHERPA_WHISPER_ASR_MODELS
        AsrProvider.VOZ -> SUPPORTED_VOZ_ASR_MODELS
    }
}
