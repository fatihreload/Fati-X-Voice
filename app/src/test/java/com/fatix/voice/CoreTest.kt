package com.fatix.voice

import com.fatix.voice.tts.TextChunker
import com.fatix.voice.tts.WavUtil
import org.junit.Assert.*
import org.junit.Test

class CoreTest {
    @Test fun chunkerRespectsMaxAndKeepsContent() {
        val text = (1..400).joinToString(" ") { "Ini kalimat nomor $it." }
        val parts = TextChunker.split(text, 300)
        assertTrue(parts.size > 1)
        assertTrue(parts.all { it.length <= 300 })
        assertEquals(text.filter { !it.isWhitespace() }, parts.joinToString("").filter { !it.isWhitespace() })
    }

    @Test fun chunkerHandlesEmptyAndPunctuationOnly() {
        assertTrue(TextChunker.split("   ").isEmpty())
        assertTrue(TextChunker.split("...").isEmpty())
    }

    @Test fun chunkerSplitsLongSentenceWithoutPunctuation() {
        val parts = TextChunker.split("kata ".repeat(1000), 500)
        assertTrue(parts.all { it.length <= 500 })
    }

    @Test fun wavMergeAndParseRoundTrip() {
        val a = WavUtil.Pcm(24000, 1, 16, ByteArray(48000) { 1 })
        val b = WavUtil.Pcm(24000, 1, 16, ByteArray(24000) { 2 })
        val merged = WavUtil.parse(WavUtil.merge(listOf(a, b)))!!
        assertEquals(72000, merged.data.size)
        assertEquals(24000, merged.sampleRate)
        assertEquals(1500L, WavUtil.durationMs(merged))
    }

    @Test fun parseRejectsGarbage() {
        assertNull(WavUtil.parse(ByteArray(10)))
    }
}
