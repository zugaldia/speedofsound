package com.zugaldia.speedofsound.core.plugins.asr

import kotlin.test.Test
import kotlin.test.assertEquals

class SherpaThreadCountTest {

    @Test
    fun `thread count is half the logical CPUs within limits`() {
        val expected = mapOf(1 to 1, 2 to 2, 4 to 4, 6 to 4, 8 to 4, 12 to 6, 16 to 8, 32 to 8)
        assertEquals(expected, expected.mapValues { (logicalCpus, _) -> SherpaOfflineAsr.numThreads(logicalCpus) })
    }
}
