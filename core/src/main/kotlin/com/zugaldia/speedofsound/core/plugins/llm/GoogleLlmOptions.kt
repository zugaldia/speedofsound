package com.zugaldia.speedofsound.core.plugins.llm

import com.google.genai.types.ThinkingLevel
import com.zugaldia.speedofsound.core.models.text.TextModel

// The API lists models with this prefix, and accepts them with or without it.
private const val GOOGLE_MODEL_PREFIX = "models/"

const val DEFAULT_LLM_GOOGLE_MODEL_ID = "gemini-3.5-flash-lite"

val SUPPORTED_GOOGLE_TEXT_MODELS = mapOf(
    "gemini-helium" to TextModel(
        id = "gemini-helium",
        name = "Gemini Helium",
        provider = LlmProvider.GOOGLE
    ),
    "gemini-3.5-flash-lite" to TextModel(
        id = "gemini-3.5-flash-lite",
        name = "Gemini 3.5 Flash Lite",
        provider = LlmProvider.GOOGLE
    ),
)

/**
 * Models that support the MINIMAL thinking level, any other model rejects it with an error.
 * Refs: https://aistudio.google.com/docs/thinking
 */
private val MINIMAL_THINKING_MODELS = setOf(
    "gemini-helium",
    "gemini-4-helium",
    "gemini-3.6-flash",
    "gemini-3.5-flash",
    "gemini-3.5-flash-lite",
    "gemini-3.1-flash-lite",
)

/**
 * Returns the lowest thinking level the model supports (thinking can't be fully turned off).
 */
internal fun lowestGoogleThinkingLevel(modelId: String): ThinkingLevel.Known =
    if (modelId.removePrefix(GOOGLE_MODEL_PREFIX) in MINIMAL_THINKING_MODELS) {
        ThinkingLevel.Known.MINIMAL
    } else {
        ThinkingLevel.Known.LOW
    }

data class GoogleLlmOptions(
    override val baseUrl: String? = null,
    override val apiKey: String? = null,
    override val modelId: String = DEFAULT_LLM_GOOGLE_MODEL_ID,
    override val disableThinking: Boolean = false,
) : LlmPluginOptions {
    companion object {
        val Default = GoogleLlmOptions()
    }
}
