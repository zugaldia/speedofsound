package com.zugaldia.speedofsound.core.plugins.asr

import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class VozCodecTest {

    @Test
    fun `input is a big-endian sample count, samples, and sample rate`() {
        val expected = ByteBuffer.allocate(20).putInt(2).putFloat(0.5f).putFloat(-1f).putDouble(16000.0).array()
        assertContentEquals(expected, VozCodec.encodeInput(floatArrayOf(0.5f, -1f), 16000))
    }

    @Test
    fun `text is decoded as UTF-8 and the word timings after it are ignored`() {
        val text = "¿Qué tal?".encodeToByteArray()
        val payload = ByteBuffer.allocate(4 + text.size + 4).putInt(text.size).put(text).putInt(0).array()
        assertEquals("¿Qué tal?", VozCodec.decodeText(payload))
    }
}
