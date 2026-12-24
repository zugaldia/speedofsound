package com.zugaldia.speedofsound.core.plugins.llm

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.models.messages.MessageCreateParams
import com.anthropic.models.messages.OutputConfig
import com.anthropic.models.messages.ThinkingConfigDisabled
import com.zugaldia.speedofsound.core.LOCAL_API_KEY_PLACEHOLDER
import com.zugaldia.speedofsound.core.models.text.TextModel
import com.zugaldia.speedofsound.core.plugins.director.DEFAULT_LLM_TIMEOUT_MS
import java.time.Duration

class AnthropicLlm(
    options: AnthropicLlmOptions = AnthropicLlmOptions.Default,
) : LlmPlugin<AnthropicLlmOptions>(options) {
    override val id: String = ID

    private var client: AnthropicClient? = null

    companion object {
        const val ID = "LLM_ANTHROPIC"
        private const val API_KEY_HEADER = "X-Api-Key"
    }

    override fun updateOptions(options: AnthropicLlmOptions) {
        super.updateOptions(options)
        if (client != null) { rebuildClient() } // Only rebuild if already enabled
    }

    override fun enable() {
        super.enable()
        rebuildClient()
    }

    private fun rebuildClient() {
        closeClient()
        val builder = AnthropicOkHttpClient.builder().timeout(Duration.ofMillis(DEFAULT_LLM_TIMEOUT_MS))
        currentOptions.baseUrl?.let { builder.baseUrl(it) }

        if (currentOptions.baseUrl.isNullOrEmpty()) {
            currentOptions.apiKey?.let { builder.apiKey(it) }
        } else {
            // Since v3, the SDK sends API keys as "Authorization: Bearer". Anthropic accepts both headers, but
            // compatible endpoints may only read "X-Api-Key", so we set it explicitly. For local endpoints, the key is
            // required but ignored. Refs: https://docs.ollama.com/api/anthropic-compatibility
            builder.putHeader(API_KEY_HEADER, currentOptions.apiKey ?: LOCAL_API_KEY_PLACEHOLDER)
        }

        client = builder.build()
    }

    private fun closeClient() {
        client?.let { existingClient ->
            runCatching { existingClient.close() }
                .onFailure { log.warn("Failed to close Anthropic client: ${it.message}") }
        }
        client = null
    }

    override fun generate(request: LlmRequest): Result<LlmResponse> = runCatching {
        val currentClient = client ?: error("Client not initialized, plugin must be enabled first")
        val paramsBuilder = MessageCreateParams.builder()
            .maxTokens(currentOptions.maxTokens)
            .addUserMessage(request.text)
            .model(currentOptions.modelId)
        if (currentOptions.disableThinking) {
            if (canDisableAnthropicThinking(currentOptions.modelId)) {
                paramsBuilder.thinking(ThinkingConfigDisabled.builder().build())
            } else {
                paramsBuilder.outputConfig(OutputConfig.builder().effort(OutputConfig.Effort.LOW).build())
            }
        }

        log.info("Sending request to ${currentOptions.modelId} (thinking disabled: ${currentOptions.disableThinking})")
        val params = paramsBuilder.build()
        val message = currentClient.messages().create(params)
        val responseText = message.content()
            .mapNotNull { block -> block.text().orElse(null)?.text() }
            .joinToString("")

        LlmResponse(text = responseText)
    }

    override fun listModels(): Result<List<TextModel>> = runCatching {
        val currentClient = client ?: error("Client not initialized, plugin must be enabled first")

        log.info("Fetching available models from Anthropic endpoint")
        val models = mutableListOf<TextModel>()
        currentClient.models().list().autoPager().forEach { model ->
            models.add(TextModel(id = model.id(), name = model.displayName(), provider = LlmProvider.ANTHROPIC))
        }

        log.info("Retrieved ${models.size} models from Anthropic: ${models.joinToString { it.name }}")
        models
    }

    override fun disable() {
        super.disable()
        closeClient()
    }

    override fun shutdown() {
        closeClient()
        super.shutdown()
    }
}
