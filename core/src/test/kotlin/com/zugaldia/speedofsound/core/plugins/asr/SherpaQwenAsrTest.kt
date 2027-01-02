package com.zugaldia.speedofsound.core.plugins.asr

import com.zugaldia.speedofsound.core.Language
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SherpaQwenAsrTest {

    @Test
    fun `languages use the names Qwen expects`() {
        assertEquals("English", SherpaQwenAsr.qwenLanguageName(Language.ENGLISH))
        assertEquals("Greek", SherpaQwenAsr.qwenLanguageName(Language.MODERN_GREEK))
        assertEquals("Filipino", SherpaQwenAsr.qwenLanguageName(Language.TAGALOG))
    }

    @Test
    fun `unsupported languages fall back to auto-detection`() {
        assertNull(SherpaQwenAsr.qwenLanguageName(Language.UKRAINIAN))
    }
}
