package com.zugaldia.speedofsound.core.plugins.asr

import com.zugaldia.speedofsound.core.Language
import com.zugaldia.speedofsound.core.desktop.settings.DEFAULT_LANGUAGE

const val DEFAULT_ASR_SHERPA_QWEN_MODEL_ID = "sherpa-onnx-qwen3-asr-0.6B-int8-2026-03-25"

/**
 * Options for configuring the Sherpa Qwen ASR plugin.
 */
data class SherpaQwenAsrOptions(
    override val modelId: String = DEFAULT_ASR_SHERPA_QWEN_MODEL_ID,
    override val language: Language = DEFAULT_LANGUAGE,
    override val enableDebug: Boolean = false,
) : AsrPluginOptions
