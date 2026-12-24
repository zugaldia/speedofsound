package com.zugaldia.speedofsound.core.plugins.llm

import com.google.genai.Client
import com.google.genai.types.GenerateContentConfig
import com.google.genai.types.HttpOptions
import com.google.genai.types.HttpRetryOptions
import com.google.genai.types.ListModelsConfig
import com.google.genai.types.ThinkingConfig
import com.google.genai.types.ThinkingLevel
import com.zugaldia.speedofsound.core.models.text.TextModel
import com.zugaldia.speedofsound.core.plugins.director.DEFAULT_LLM_TIMEOUT_MS

class GoogleLlm(
    options: GoogleLlmOptions = GoogleLlmOptions.Default,
) : LlmPlugin<GoogleLlmOptions>(options) {
    override val id: String = ID

    private var client: Client? = null

    companion object {
        const val ID = "LLM_GOOGLE"

        // The timeout applies to each attempt, not to the whole call. The SDK default (5 attempts with exponential
        // backoff) could block the pipeline for much longer than the LLM timeout.
        private const val MAX_ATTEMPTS = 2
    }

    override fun updateOptions(options: GoogleLlmOptions) {
        super.updateOptions(options)
        if (client != null) { rebuildClient() } // Only rebuild if already enabled
    }

    override fun enable() {
        super.enable()
        rebuildClient()
    }

    private fun closeClient() {
        client?.let { existingClient ->
            runCatching { existingClient.close() }
                .onFailure { log.warn("Failed to close Google client: ${it.message}") }
        }
        client = null
    }

    private fun rebuildClient() {
        closeClient()
        val httpOptions = HttpOptions.builder()
            .timeout(DEFAULT_LLM_TIMEOUT_MS.toInt())
            .retryOptions(HttpRetryOptions.builder().attempts(MAX_ATTEMPTS).build())
            .build()
        val builder = Client.builder().httpOptions(httpOptions)
        currentOptions.apiKey?.let { builder.apiKey(it) }
        client = builder.build()
    }

    override fun generate(request: LlmRequest): Result<LlmResponse> = runCatching {
        val currentClient = client ?: error("Client not initialized, plugin must be enabled first")
        val config = if (currentOptions.disableThinking) {
            val thinkingLevel = ThinkingLevel(lowestGoogleThinkingLevel(currentOptions.modelId))
            GenerateContentConfig.builder().thinkingConfig(
                ThinkingConfig.builder().thinkingLevel(thinkingLevel).build()
            ).build()
        } else {
            null
        }

        log.info("Sending request to ${currentOptions.modelId} (thinking disabled: ${currentOptions.disableThinking})")
        val response = currentClient.models.generateContent(currentOptions.modelId, request.text, config)
        LlmResponse(text = response.text() ?: "")
    }

    override fun listModels(): Result<List<TextModel>> = runCatching {
        val currentClient = client ?: error("Client not initialized, plugin must be enabled first")

        log.info("Fetching available models from Google endpoint")
        val models = mutableListOf<TextModel>()
        currentClient.models.list(ListModelsConfig.builder().build()).forEach { model ->
            val name = model.name().orElse(null)
            val displayName = model.displayName().orElse(null) ?: name
            if (name != null && displayName != null) {
                models.add(TextModel(id = name, name = displayName, provider = LlmProvider.GOOGLE))
            }
        }

        log.info("Retrieved ${models.size} models from Google: ${models.joinToString { it.name }}")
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
