package com.zugaldia.speedofsound.core.plugins.asr

import com.zugaldia.speedofsound.core.models.voice.VoiceModel
import com.zugaldia.speedofsound.core.models.voice.VoiceModelFile

// The commit behind the v0.7.0 tag, the revision that Desert Ant SDK 7.1.1 expects (see scripts/build-voz.sh).
private const val VOZ_MODEL_URL =
    "https://huggingface.co/desert-ant-labs/voz/resolve/d015da5b0c76f07a0f96d25c0001e8ffb3348491"

val SUPPORTED_VOZ_ASR_MODELS = mapOf(
    DEFAULT_ASR_VOZ_MODEL_ID to VoiceModel(
        id = DEFAULT_ASR_VOZ_MODEL_ID,
        name = "Voz",
        provider = AsrProvider.VOZ,
        dataSizeMegabytes = 399L,
        // The encoder is 97% of the download. It goes last so its progress is what the user sees.
        components = listOf(
            VoiceModelFile(
                name = "meta.json",
                url = "$VOZ_MODEL_URL/meta.json",
                sha256sum = "2b5fa951d70cbbab49fccf31836521be8305d0d9557b9bedf45cc8dcdc61b53b"
            ),
            VoiceModelFile(
                name = "vocab.json",
                url = "$VOZ_MODEL_URL/vocab.json",
                sha256sum = "3eb2f73e8853dce5156c2ed97c0b1bb84eb4ebd201eb1761d15977fc1ea31490"
            ),
            VoiceModelFile(
                name = "embedding.f16",
                url = "$VOZ_MODEL_URL/embedding.f16",
                sha256sum = "07163e5f6f8a68f9ffeed7a8ff770c68098c2db216232321912188bd614b9a72"
            ),
            VoiceModelFile(
                name = "ant/encoder.antk",
                url = "$VOZ_MODEL_URL/ant/encoder.antk",
                sha256sum = "7def8b0981dbbfa4ba1c6390d014184f4de27c03a4c0b722920fd0539c8be58f"
            ),
        ),
        languages = PARAKEET_V3_LANGUAGES,
    )
)
