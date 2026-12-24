package com.zugaldia.speedofsound.core.plugins.llm

import com.google.genai.types.ThinkingLevel
import com.openai.models.ReasoningEffort
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ThinkingSupportTest {
    @Test
    fun `Anthropic models that can disable thinking`() {
        listOf("claude-haiku-5-5", "claude-opus-5", "claude-sonnet-5", "claude-sonnet-4-6", "claude-opus-4-5-20251101")
            .forEach { assertTrue(canDisableAnthropicThinking(it), it) }
        listOf("claude-opus-5-6", "claude-sonnet-5-6", "claude-sonnet-5-5", "claude-fable-5")
            .forEach { assertFalse(canDisableAnthropicThinking(it), it) }
    }

    @Test
    fun `Google lowest thinking level`() {
        listOf("gemini-3.5-flash-lite", "gemini-helium", "models/gemini-helium")
            .forEach { assertEquals(ThinkingLevel.Known.MINIMAL, lowestGoogleThinkingLevel(it), it) }
        listOf("gemini-3.8-flash", "gemini-4-carbon", "models/gemini-4-hydrogen")
            .forEach { assertEquals(ThinkingLevel.Known.LOW, lowestGoogleThinkingLevel(it), it) }
    }

    @Test
    fun `OpenAI lowest reasoning effort`() {
        listOf("gpt-6-luna", "gpt-6.1-terra", "gpt-6-sol", "gpt-5.4-mini", "llama3")
            .forEach { assertEquals(ReasoningEffort.NONE, lowestOpenAiReasoningEffort(it), it) }
        listOf("gpt-6.2-sol", "gpt-6.1-sol", "gpt-6-astra", "gpt-6.3-astra")
            .forEach { assertEquals(ReasoningEffort.LOW, lowestOpenAiReasoningEffort(it), it) }
    }
}
