package com.zugaldia.speedofsound.core.plugins.asr

import com.zugaldia.speedofsound.core.Language
import com.zugaldia.speedofsound.core.SHERPA_ONNX_ASR_MODELS_URL
import com.zugaldia.speedofsound.core.models.voice.VoiceModel
import com.zugaldia.speedofsound.core.models.voice.VoiceModelFile

val SUPPORTED_SHERPA_QWEN_ASR_MODELS = mapOf(
    DEFAULT_ASR_SHERPA_QWEN_MODEL_ID to VoiceModel(
        id = DEFAULT_ASR_SHERPA_QWEN_MODEL_ID,
        name = "Qwen3-ASR 0.6B (Multilingual)",
        provider = AsrProvider.SHERPA_QWEN,
        dataSizeMegabytes = 987L,
        archiveFile = VoiceModelFile(
            name = "sherpa-onnx-qwen3-asr-0.6B-int8-2026-03-25",
            url = "$SHERPA_ONNX_ASR_MODELS_URL/sherpa-onnx-qwen3-asr-0.6B-int8-2026-03-25.tar.bz2",
            sha256sum = "393f8a14e2f5fb96746aaab342997a40641001fbd5bf9592a080a8329178ee96"
        ),
        components = listOf(
            VoiceModelFile(name = "conv_frontend.onnx"),
            VoiceModelFile(name = "encoder.int8.onnx"),
            VoiceModelFile(name = "decoder.int8.onnx"),
            VoiceModelFile(name = "$QWEN_TOKENIZER_DIR/vocab.json"),
            VoiceModelFile(name = "$QWEN_TOKENIZER_DIR/merges.txt"),
            VoiceModelFile(name = "$QWEN_TOKENIZER_DIR/tokenizer_config.json")
        ),
        // The model also supports Cantonese, which has no ISO 639-1 code and so no Language entry
        languages = listOf(
            Language.CHINESE, Language.ENGLISH, Language.ARABIC, Language.GERMAN,
            Language.FRENCH, Language.SPANISH, Language.PORTUGUESE, Language.INDONESIAN,
            Language.ITALIAN, Language.KOREAN, Language.RUSSIAN, Language.THAI,
            Language.VIETNAMESE, Language.JAPANESE, Language.TURKISH, Language.HINDI,
            Language.MALAY, Language.DUTCH, Language.SWEDISH, Language.DANISH,
            Language.FINNISH, Language.POLISH, Language.CZECH, Language.TAGALOG,
            Language.PERSIAN, Language.MODERN_GREEK, Language.HUNGARIAN, Language.MACEDONIAN,
            Language.ROMANIAN,
        ),
    )
)
