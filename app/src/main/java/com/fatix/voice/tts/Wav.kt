package com.fatix.voice.tts

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object WavUtil {
    class Pcm(val sampleRate: Int, val channels: Int, val bits: Int, val data: ByteArray)

    private fun le16(b: ByteArray, o: Int) = (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8)
    private fun le32(b: ByteArray, o: Int) = le16(b, o) or (le16(b, o + 2) shl 16)

    /** Membaca WAV PCM dengan menelusuri chunk (tidak mengandalkan header 44 byte). */
    fun parse(b: ByteArray): Pcm? {
        if (b.size < 12 || String(b, 0, 4, Charsets.US_ASCII) != "RIFF") return null
        var pos = 12
        var sr = 0; var ch = 0; var bits = 0
        while (pos + 8 <= b.size) {
            val id = String(b, pos, 4, Charsets.US_ASCII)
            val size = le32(b, pos + 4)
            val start = pos + 8
            if (id == "fmt " && start + 16 <= b.size) {
                ch = le16(b, start + 2); sr = le32(b, start + 4); bits = le16(b, start + 14)
            } else if (id == "data") {
                val end = if (size < 0 || start + size > b.size) b.size else start + size
                if (sr <= 0 || ch <= 0 || bits <= 0) return null
                return Pcm(sr, ch, bits, b.copyOfRange(start, end))
            }
            if (size < 0) return null
            pos = start + size + (size and 1)
        }
        return null
    }

    fun build(p: Pcm): ByteArray {
        val byteRate = p.sampleRate * p.channels * p.bits / 8
        val out = ByteArrayOutputStream(44 + p.data.size)
        val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        h.put("RIFF".toByteArray()).putInt(36 + p.data.size).put("WAVE".toByteArray())
        h.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(p.channels.toShort())
        h.putInt(p.sampleRate).putInt(byteRate).putShort((p.channels * p.bits / 8).toShort()).putShort(p.bits.toShort())
        h.put("data".toByteArray()).putInt(p.data.size)
        out.write(h.array()); out.write(p.data)
        return out.toByteArray()
    }

    /** Menggabungkan beberapa potongan audio berurutan menjadi satu WAV. */
    fun merge(parts: List<Pcm>): ByteArray {
        require(parts.isNotEmpty())
        val f = parts.first()
        val all = ByteArrayOutputStream()
        parts.forEach {
            if (it.sampleRate != f.sampleRate || it.channels != f.channels || it.bits != f.bits)
                throw TtsException("Format audio antar potongan tidak sama.")
            all.write(it.data)
        }
        return build(Pcm(f.sampleRate, f.channels, f.bits, all.toByteArray()))
    }

    fun durationMs(p: Pcm): Long {
        val bytesPerSec = p.sampleRate.toLong() * p.channels * p.bits / 8
        return if (bytesPerSec == 0L) 0 else p.data.size * 1000L / bytesPerSec
    }
}

object TextChunker {
    /** Membagi teks panjang per kalimat dengan batas [max] karakter per bagian. */
    fun split(text: String, max: Int = 1200): List<String> {
        val clean = text.replace("\r", "").trim()
        if (clean.isEmpty()) return emptyList()
        val sentences = ArrayList<String>()
        val sb = StringBuilder()
        for (ch in clean) {
            sb.append(ch)
            if (ch == '.' || ch == '!' || ch == '?' || ch == '\n' || ch == '。') {
                sentences += sb.toString(); sb.setLength(0)
            }
        }
        if (sb.isNotBlank()) sentences += sb.toString()

        val out = ArrayList<String>()
        val cur = StringBuilder()
        fun flush() {
            val t = cur.toString().trim()
            if (t.isNotEmpty()) out += t
            cur.setLength(0)
        }
        for (s in sentences.flatMap { hardSplit(it, max) }) {
            if (cur.length + s.length > max) flush()
            cur.append(s)
        }
        flush()
        return out.filter { c -> c.any { it.isLetterOrDigit() } }
    }

    private fun hardSplit(s: String, max: Int): List<String> {
        if (s.length <= max) return listOf(s)
        val r = ArrayList<String>()
        var rest = s
        while (rest.length > max) {
            var cut = rest.lastIndexOf(' ', max)
            if (cut <= 0) cut = max
            r += rest.substring(0, cut)
            rest = rest.substring(cut)
        }
        if (rest.isNotEmpty()) r += rest
        return r
    }
}
