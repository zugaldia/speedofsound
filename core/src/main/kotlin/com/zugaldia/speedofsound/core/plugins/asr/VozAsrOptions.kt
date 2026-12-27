package com.zugaldia.speedofsound.core.plugins.asr

import com.zugaldia.speedofsound.core.Language
import com.zugaldia.speedofsound.core.desktop.settings.DEFAULT_LANGUAGE

const val DEFAULT_ASR_VOZ_MODEL_ID = "desert-ant-voz-v0.7.0"

/**
 * Options for configuring the Voz ASR plugin.
 */
data class VozAsrOptions(
    override val modelId: String = DEFAULT_ASR_VOZ_MODEL_ID,
    override val language: Language = DEFAULT_LANGUAGE,
    override val enableDebug: Boolean = false,
) : AsrPluginOptions
