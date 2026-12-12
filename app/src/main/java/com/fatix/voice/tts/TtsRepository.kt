package com.fatix.voice.tts

import android.content.Context
import com.fatix.voice.data.AppDb
import com.fatix.voice.data.HistoryItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

class TtsRepository(
    private val app: Context,
    private val db: AppDb,
    private val settings: () -> AppSettings
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    val offline = AndroidTtsProvider(app)
    private val online = GoogleCloudProvider(client, settings)

    val audioDir: File get() = File(app.filesDir, "audio").apply { mkdirs() }

    /** Pecah teks -> sintesis per bagian -> gabung berurutan menjadi satu WAV. */
    private suspend fun synthesize(
        text: String, s: AppSettings, voice: VoiceInfo?, onProgress: (Int, Int) -> Unit
    ): WavUtil.Pcm {
        val provider: TtsProvider = if (s.mode == Mode.ONLINE) online else offline
        val chunks = TextChunker.split(text)
        if (chunks.isEmpty()) throw TtsException("Tidak ada teks yang dapat diucapkan.")
        val parts = ArrayList<WavUtil.Pcm>()
        chunks.forEachIndexed { i, c ->
            onProgress(i + 1, chunks.size)
            val wav = provider.synthesize(c, s.lang, voice, s.speed, s.pitch)
            parts += WavUtil.parse(wav) ?: throw TtsException("Format audio dari mesin TTS tidak dikenali.")
        }
        return WavUtil.parse(WavUtil.merge(parts))!!
    }

    suspend fun convertAndSave(
        text: String, s: AppSettings, voice: VoiceInfo?, onProgress: (Int, Int) -> Unit
    ): HistoryItem = withContext(Dispatchers.IO) {
        val pcm = synthesize(text, s, voice, onProgress)
        val now = System.currentTimeMillis()
        val file = File(audioDir, "fatix_$now.wav")
        file.writeBytes(WavUtil.build(pcm))
        val modeLabel = if (s.mode == Mode.ONLINE) "Online" else "Offline"
        val item = HistoryItem(
            createdAt = now, text = text,
            voiceName = "$modeLabel · ${voice?.label ?: "Suara bawaan (${s.lang})"}",
            mode = s.mode.name, filePath = file.absolutePath, durationMs = WavUtil.durationMs(pcm)
        )
        item.copy(id = db.dao().insert(item))
    }

    suspend fun previewFile(text: String, s: AppSettings, voice: VoiceInfo): File = withContext(Dispatchers.IO) {
        app.cacheDir.listFiles { f -> f.name.startsWith("preview_") }?.forEach { it.delete() }
        val pcm = synthesize(text, s.copy(lang = voice.lang), voice) { _, _ -> }
        File(app.cacheDir, "preview_${System.nanoTime()}.wav").also { it.writeBytes(WavUtil.build(pcm)) }
    }

    suspend fun deleteAll() = withContext(Dispatchers.IO) {
        audioDir.listFiles()?.forEach { it.delete() }
        db.dao().clear()
    }

    suspend fun storageBytes(): Long = withContext(Dispatchers.IO) {
        audioDir.listFiles()?.sumOf { it.length() } ?: 0L
    }
}
