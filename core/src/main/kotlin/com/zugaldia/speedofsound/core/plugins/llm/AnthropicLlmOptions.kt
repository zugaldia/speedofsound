package com.zugaldia.speedofsound.core.plugins.llm

import com.anthropic.models.messages.Model
import com.zugaldia.speedofsound.core.models.text.TextModel

val DEFAULT_LLM_ANTHROPIC_MODEL_ID = Model.CLAUDE_HAIKU_5_5.asString()

val SUPPORTED_ANTHROPIC_TEXT_MODELS = mapOf(
    Model.CLAUDE_OPUS_5_6.asString() to TextModel(
        id = Model.CLAUDE_OPUS_5_6.asString(),
        name = "Claude Opus 5.6",
        provider = LlmProvider.ANTHROPIC
    ),
    Model.CLAUDE_SONNET_5_6.asString() to TextModel(
        id = Model.CLAUDE_SONNET_5_6.asString(),
        name = "Claude Sonnet 5.6",
        provider = LlmProvider.ANTHROPIC
    ),
    Model.CLAUDE_HAIKU_5_5.asString() to TextModel(
        id = Model.CLAUDE_HAIKU_5_5.asString(),
        name = "Claude Haiku 5.5",
        provider = LlmProvider.ANTHROPIC
    ),
)

/**
 * Models that reject requests to disable thinking: all Fable and Mythos, and Opus and Sonnet since 5.5.
 * Refs: https://platform.claude.com/docs/en/build-with-claude/thinking/turn-off
 */
private val ALWAYS_THINKING_MODELS = Regex("claude-(fable|mythos)-.*|claude-(opus|sonnet)-5-[5-9](-.*)?")

/**
 * Whether thinking can be turned off. Otherwise, it can only be minimized with a low effort.
 */
internal fun canDisableAnthropicThinking(modelId: String): Boolean = !ALWAYS_THINKING_MODELS.matches(modelId)

data class AnthropicLlmOptions(
    override val baseUrl: String? = null,
    override val apiKey: String? = null,
    override val modelId: String = DEFAULT_LLM_ANTHROPIC_MODEL_ID,
    override val disableThinking: Boolean = false,
    val maxTokens: Long = 4096L, // Includes thinking tokens, which newer models use by default
) : LlmPluginOptions {
    companion object {
        val Default = AnthropicLlmOptions()
    }
}
