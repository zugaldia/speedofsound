package com.zugaldia.speedofsound.core.plugins.asr

import com.zugaldia.speedofsound.core.Language
import com.zugaldia.speedofsound.core.SHERPA_ONNX_ASR_MODELS_URL
import com.zugaldia.speedofsound.core.models.voice.VoiceModel
import com.zugaldia.speedofsound.core.models.voice.VoiceModelFile

val SUPPORTED_SHERPA_PARAKEET_ASR_MODELS = mapOf(
    DEFAULT_ASR_SHERPA_PARAKEET_MODEL_ID to VoiceModel(
        id = DEFAULT_ASR_SHERPA_PARAKEET_MODEL_ID,
        name = "Parakeet TDT 0.6B (25 EU languages)",
        provider = AsrProvider.SHERPA_PARAKEET,
        dataSizeMegabytes = 640L,
        archiveFile = VoiceModelFile(
            name = "sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8",
            url = "$SHERPA_ONNX_ASR_MODELS_URL/sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8.tar.bz2",
            sha256sum = "45894326b0394a80b928be7f80dad937e94275acd0ebbd8de356c95f4d539f9d"
        ),
        components = listOf(
            VoiceModelFile(name = "encoder.int8.onnx"),
            VoiceModelFile(name = "decoder.int8.onnx"),
            VoiceModelFile(name = "joiner.int8.onnx"),
            VoiceModelFile(name = "tokens.txt")
        ),
        externalData = listOf(VoiceModelFile(name = "encoder.int8.weights")),
        languages = listOf(
            Language.BULGARIAN,
            Language.CROATIAN,
            Language.CZECH,
            Language.DANISH,
            Language.DUTCH,
            Language.ENGLISH,
            Language.ESTONIAN,
            Language.FINNISH,
            Language.FRENCH,
            Language.GERMAN,
            Language.MODERN_GREEK,
            Language.HUNGARIAN,
            Language.ITALIAN,
            Language.LATVIAN,
            Language.LITHUANIAN,
            Language.MALTESE,
            Language.POLISH,
            Language.PORTUGUESE,
            Language.ROMANIAN,
            Language.RUSSIAN,
            Language.SLOVAK,
            Language.SLOVENIAN,
            Language.SPANISH,
            Language.SWEDISH,
            Language.UKRAINIAN,
        ),
    ),
    "sherpa-onnx-nemo-parakeet-tdt-0.6b-v2-int8" to VoiceModel(
        id = "sherpa-onnx-nemo-parakeet-tdt-0.6b-v2-int8",
        name = "Parakeet TDT 0.6B v2 (English only)",
        provider = AsrProvider.SHERPA_PARAKEET,
        dataSizeMegabytes = 631L,
        archiveFile = VoiceModelFile(
            name = "sherpa-onnx-nemo-parakeet-tdt-0.6b-v2-int8",
            url = "$SHERPA_ONNX_ASR_MODELS_URL/sherpa-onnx-nemo-parakeet-tdt-0.6b-v2-int8.tar.bz2",
            sha256sum = "32138e576b4f074155bb3c51f3a7c242c741948b5fce2c6e670cfbf43ccd4775"
        ),
        components = listOf(
            VoiceModelFile(name = "encoder.int8.onnx"),
            VoiceModelFile(name = "decoder.int8.onnx"),
            VoiceModelFile(name = "joiner.int8.onnx"),
            VoiceModelFile(name = "tokens.txt")
        ),
        externalData = listOf(VoiceModelFile(name = "encoder.int8.weights")),
        languages = listOf(Language.ENGLISH),
    ),
    "sherpa-onnx-nemo-parakeet-tdt_ctc-0.6b-ja-35000-int8" to VoiceModel(
        id = "sherpa-onnx-nemo-parakeet-tdt_ctc-0.6b-ja-35000-int8",
        name = "Parakeet TDT-CTC 0.6B (Japanese only)",
        provider = AsrProvider.SHERPA_PARAKEET,
        dataSizeMegabytes = 626L,
        archiveFile = VoiceModelFile(
            name = "sherpa-onnx-nemo-parakeet-tdt_ctc-0.6b-ja-35000-int8",
            url = "$SHERPA_ONNX_ASR_MODELS_URL/sherpa-onnx-nemo-parakeet-tdt_ctc-0.6b-ja-35000-int8.tar.bz2",
            sha256sum = "13ee279abd77f397022a67d0f80ce6a28ce22c60e95c94dbf60b5d13ca948a1c"
        ),
        components = listOf(
            VoiceModelFile(name = "model.int8.onnx"),
            VoiceModelFile(name = "tokens.txt"),
        ),
        externalData = listOf(VoiceModelFile(name = "model.int8.weights")),
        languages = listOf(Language.JAPANESE),
    ),
    "sherpa-onnx-nemo-parakeet_tdt_transducer_110m-en-36000" to VoiceModel(
        id = "sherpa-onnx-nemo-parakeet_tdt_transducer_110m-en-36000",
        name = "Parakeet TDT 110M (English only)",
        provider = AsrProvider.SHERPA_PARAKEET,
        dataSizeMegabytes = 456L,
        archiveFile = VoiceModelFile(
            name = "sherpa-onnx-nemo-parakeet_tdt_transducer_110m-en-36000",
            url = "$SHERPA_ONNX_ASR_MODELS_URL/sherpa-onnx-nemo-parakeet_tdt_transducer_110m-en-36000.tar.bz2",
            sha256sum = "20358a9587ce150a87afd7aa4984ee7aebb1e35c154fc38a6639a3ed9b6adbb6"
        ),
        components = listOf(
            VoiceModelFile(name = "encoder.onnx"),
            VoiceModelFile(name = "decoder.onnx"),
            VoiceModelFile(name = "joiner.onnx"),
            VoiceModelFile(name = "tokens.txt")
        ),
        languages = listOf(Language.ENGLISH),
    ),
    "sherpa-onnx-nemo-parakeet_tdt_transducer_110m-en-36000-int8" to VoiceModel(
        id = "sherpa-onnx-nemo-parakeet_tdt_transducer_110m-en-36000-int8",
        name = "Parakeet TDT 110M (English only, compact)",
        provider = AsrProvider.SHERPA_PARAKEET,
        dataSizeMegabytes = 130L,
        archiveFile = VoiceModelFile(
            name = "sherpa-onnx-nemo-parakeet_tdt_transducer_110m-en-36000-int8",
            url = "$SHERPA_ONNX_ASR_MODELS_URL/sherpa-onnx-nemo-parakeet_tdt_transducer_110m-en-36000-int8.tar.bz2",
            sha256sum = "f628312e9fdf8686374cb01a69425c41732529d540860311f16f37cbc32cfe9b"
        ),
        components = listOf(
            VoiceModelFile(name = "encoder.int8.onnx"),
            VoiceModelFile(name = "decoder.int8.onnx"),
            VoiceModelFile(name = "joiner.int8.onnx"),
            VoiceModelFile(name = "tokens.txt")
        ),
        languages = listOf(Language.ENGLISH),
    )
)
