package com.zugaldia.speedofsound.core.plugins.llm

import com.openai.models.ChatModel
import com.openai.models.ReasoningEffort
import com.zugaldia.speedofsound.core.models.text.TextModel

val DEFAULT_LLM_OPENAI_MODEL_ID = ChatModel.GPT_6_LUNA.asString()

val SUPPORTED_OPENAI_TEXT_MODELS = mapOf(
    ChatModel.GPT_6_2_SOL.asString() to TextModel(
        id = ChatModel.GPT_6_2_SOL.asString(),
        name = "GPT 6.2 Sol",
        provider = LlmProvider.OPENAI
    ),
    ChatModel.GPT_6_1_TERRA.asString() to TextModel(
        id = ChatModel.GPT_6_1_TERRA.asString(),
        name = "GPT 6.1 Terra",
        provider = LlmProvider.OPENAI
    ),
    ChatModel.GPT_6_LUNA.asString() to TextModel(
        id = ChatModel.GPT_6_LUNA.asString(),
        name = "GPT 6 Luna",
        provider = LlmProvider.OPENAI
    ),
)

/**
 * Models that reject the NONE reasoning effort: all GPT 6 Astra, and Sol since 6.1.
 * Refs: https://developers.openai.com/api/docs/models
 */
private val ALWAYS_REASONING_MODELS = Regex("""gpt-6(\.\d+)?-astra.*|gpt-6\.\d+-sol.*""")

/**
 * Returns the lowest reasoning effort the model supports.
 */
internal fun lowestOpenAiReasoningEffort(modelId: String): ReasoningEffort =
    if (ALWAYS_REASONING_MODELS.matches(modelId)) ReasoningEffort.LOW else ReasoningEffort.NONE

data class OpenAiLlmOptions(
    override val baseUrl: String? = null,
    override val apiKey: String? = null,
    override val modelId: String = DEFAULT_LLM_OPENAI_MODEL_ID,
    override val disableThinking: Boolean = false,
) : LlmPluginOptions {
    companion object {
        val Default = OpenAiLlmOptions()
    }
}
