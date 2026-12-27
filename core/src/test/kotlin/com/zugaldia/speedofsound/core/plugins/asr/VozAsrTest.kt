package com.zugaldia.speedofsound.core.plugins.asr

import com.zugaldia.speedofsound.core.audio.AudioManager
import com.zugaldia.speedofsound.core.models.voice.ModelManager
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertTrue

/**
 * Runs the real model. Skipped unless both the native library and the model are installed.
 */
class VozAsrTest {

    @Test
    fun `transcribes audio, survives a restart, and fails cleanly when disabled`() {
        assumeTrue(isProviderAvailable(AsrProvider.VOZ), "Voz library not installed")
        assumeTrue(ModelManager().isModelDownloaded(DEFAULT_ASR_VOZ_MODEL_ID), "Voz model not downloaded")

        val resource = javaClass.getResource("/jfk.wav") ?: error("Test resource /jfk.wav not found")
        val (audioData, audioInfo) = AudioManager.loadFromWav(Path.of(resource.toURI()))
        val request = AsrRequest(audioData, audioInfo)

        val asr = VozAsr()
        repeat(2) {
            asr.enable()
            val text = asr.transcribe(request).getOrThrow().text
            assertContains(text, "ask not what your country can do for you", ignoreCase = true)
            assertTrue(asr.transcribe(AsrRequest(ByteArray(0))).isFailure)
            asr.disable()
        }

        assertTrue(asr.transcribe(request).isFailure)
        asr.shutdown()
    }
}
