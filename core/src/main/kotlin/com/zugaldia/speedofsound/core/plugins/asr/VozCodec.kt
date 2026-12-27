package com.zugaldia.speedofsound.core.plugins.asr

import java.nio.ByteBuffer

/**
 * Encodes and decodes the payloads that cross the Voz C ABI. Everything is big-endian, and strings are a 32-bit
 * UTF-8 byte count followed by the bytes.
 */
internal object VozCodec {
    /**
     * Input payload: sample count, samples (mono), and sample rate as a double.
     */
    fun encodeInput(samples: FloatArray, sampleRate: Int): ByteArray {
        val buffer = ByteBuffer.allocate(Int.SIZE_BYTES + samples.size * Float.SIZE_BYTES + Double.SIZE_BYTES)
        buffer.putInt(samples.size)
        samples.forEach { buffer.putFloat(it) }
        buffer.putDouble(sampleRate.toDouble())
        return buffer.array()
    }

    /**
     * Result payload: the transcript, followed by word timings that we don't use.
     */
    fun decodeText(payload: ByteArray): String {
        val buffer = ByteBuffer.wrap(payload)
        val text = ByteArray(buffer.getInt())
        buffer.get(text)
        return text.decodeToString()
    }
}
