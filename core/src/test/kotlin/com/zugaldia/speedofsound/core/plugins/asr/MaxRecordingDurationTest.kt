package com.zugaldia.speedofsound.core.plugins.asr

import kotlin.test.Test
import kotlin.test.assertEquals

class MaxRecordingDurationTest {

    @Test
    fun `each provider has its own recording limit`() {
        assertEquals(30_000L, SherpaWhisperAsr().maxRecordingDurationMs)
        assertEquals(30_000L, SherpaCanaryAsr().maxRecordingDurationMs)
        assertEquals(30_000L, SherpaQwenAsr().maxRecordingDurationMs)
        assertEquals(30_000L, OpenAiAsr().maxRecordingDurationMs)
        assertEquals(120_000L, SherpaParakeetAsr().maxRecordingDurationMs)
    }
}
