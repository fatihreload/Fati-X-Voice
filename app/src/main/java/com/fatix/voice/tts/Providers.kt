package com.fatix.voice.tts

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.ln

/** Kontrak provider TTS. Menghasilkan WAV PCM untuk satu potongan teks. */
interface TtsProvider {
    suspend fun synthesize(text: String, lang: String, voice: VoiceInfo?, speed: Float, pitch: Float): ByteArray
}

// ---------------- ONLINE: Google Cloud Text-to-Speech (REST) ----------------

data class SynthRequest(val input: Input, val voice: VoiceSel, val audioConfig: AudioCfg) {
    data class Input(val text: String)
    data class VoiceSel(val languageCode: String, val name: String?)
    data class AudioCfg(
        val audioEncoding: String, val sampleRateHertz: Int,
        val speakingRate: Double, val pitch: Double
    )
}

data class SynthResponse(val audioContent: String?)

interface GoogleTtsApi {
    @POST("v1/text:synthesize")
    suspend fun synthesize(@Query("key") key: String?, @Body body: SynthRequest): SynthResponse
}

class GoogleCloudProvider(
    private val client: OkHttpClient,
    private val settings: () -> AppSettings
) : TtsProvider {

    override suspend fun synthesize(
        text: String, lang: String, voice: VoiceInfo?, speed: Float, pitch: Float
    ): ByteArray {
        val s = settings()
        if (s.apiKey.isBlank() && s.baseUrl.trim() == GOOGLE_URL) {
            throw TtsException(
                "Layanan online belum dikonfigurasi. Buka Pengaturan, lalu isi API Key Google Cloud " +
                    "Text-to-Speech atau URL proxy Anda.", ErrorKind.NEEDS_ONLINE_CONFIG
            )
        }
        val base = s.baseUrl.trim().let { if (it.endsWith("/")) it else "$it/" }
        val api = try {
            Retrofit.Builder().baseUrl(base).client(client)
                .addConverterFactory(GsonConverterFactory.create()).build()
                .create(GoogleTtsApi::class.java)
        } catch (e: IllegalArgumentException) {
            throw TtsException("URL layanan tidak valid: $base", ErrorKind.NEEDS_ONLINE_CONFIG)
        }
        val semitones = (12.0 * ln(pitch.toDouble()) / ln(2.0)).coerceIn(-20.0, 20.0)
        val req = SynthRequest(
            SynthRequest.Input(text),
            SynthRequest.VoiceSel(voice?.lang ?: lang, voice?.id),
            SynthRequest.AudioCfg("LINEAR16", 24000, speed.toDouble().coerceIn(0.25, 4.0), semitones)
        )
        try {
            val r = api.synthesize(s.apiKey.ifBlank { null }, req)
            val b64 = r.audioContent ?: throw TtsException("Server tidak mengembalikan audio.")
            return Base64.decode(b64, Base64.DEFAULT)
        } catch (e: HttpException) {
            throw TtsException(
                when (e.code()) {
                    400 -> "Permintaan ditolak (400). Periksa suara/bahasa yang dipilih."
                    401, 403 -> "API Key tidak valid, atau Text-to-Speech API belum diaktifkan (${e.code()})."
                    429 -> "Kuota layanan online habis atau terlalu banyak permintaan (429). Coba lagi nanti atau gunakan mode Offline."
                    else -> "Server mengembalikan error ${e.code()}."
                },
                if (e.code() == 401 || e.code() == 403) ErrorKind.NEEDS_ONLINE_CONFIG else ErrorKind.GENERIC
            )
        } catch (e: IOException) {
            throw TtsException("Tidak ada koneksi internet atau server tidak dapat dijangkau. Coba mode Offline.")
        }
    }
}

// ---------------- OFFLINE: Android TextToSpeech ----------------

class AndroidTtsProvider(private val ctx: Context) : TtsProvider {
    private var tts: TextToSpeech? = null

    private suspend fun engine(): TextToSpeech = withContext(Dispatchers.Main.immediate) {
        tts ?: suspendCancellableCoroutine<TextToSpeech> { c ->
            val ref = arrayOfNulls<TextToSpeech>(1)
            ref[0] = TextToSpeech(ctx.applicationContext) { status ->
                val t = ref[0]
                if (status == TextToSpeech.SUCCESS && t != null) {
                    tts = t
                    if (c.isActive) c.resume(t)
                } else if (c.isActive) {
                    c.resumeWithException(
                        TtsException("Mesin Text-to-Speech Android tidak tersedia. Pasang/aktifkan mesin TTS di pengaturan perangkat.", ErrorKind.NEEDS_VOICE_DATA)
                    )
                }
            }
        }
    }

    suspend fun voices(lang: String): List<VoiceInfo> {
        val e = engine()
        val loc = Locale.forLanguageTag(lang)
        return withContext(Dispatchers.Main.immediate) {
            (runCatching { e.voices }.getOrNull() ?: emptySet())
                .filter { it.locale.language == loc.language && !it.isNetworkConnectionRequired && !it.features.contains("notInstalled") }
                .sortedBy { it.name }
                .mapIndexed { i, v ->
                    VoiceInfo(v.name, "Suara ${i + 1} · ${v.locale.displayCountry.ifBlank { v.locale.language }} · ${v.name}", lang, "Perangkat")
                }
        }
    }

    suspend fun engineInfo(): String {
        val e = engine()
        return withContext(Dispatchers.Main.immediate) {
            val names = runCatching { e.engines.joinToString { it.label } }.getOrDefault("-")
            "Mesin: $names"
        }
    }

    override suspend fun synthesize(text: String, lang: String, voice: VoiceInfo?, speed: Float, pitch: Float): ByteArray {
        val e = engine()
        val file = File.createTempFile("tts", ".wav", ctx.cacheDir)
        try {
            withContext(Dispatchers.Main.immediate) {
                val chosen = voice?.let { v -> runCatching { e.voices }.getOrNull()?.firstOrNull { it.name == v.id } }
                if (chosen != null) {
                    e.setVoice(chosen)
                } else {
                    val r = e.setLanguage(Locale.forLanguageTag(lang))
                    if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                        throw TtsException(
                            "Paket suara offline untuk bahasa ini belum terpasang di perangkat. Pasang data suara terlebih dahulu.",
                            ErrorKind.NEEDS_VOICE_DATA
                        )
                    }
                }
                e.setSpeechRate(speed)
                e.setPitch(pitch)
            }
            synthToFile(e, text, file)
            val bytes = file.readBytes()
            if (bytes.size <= 44) throw TtsException("Mesin TTS tidak menghasilkan audio. Periksa data suara bahasa ini.", ErrorKind.NEEDS_VOICE_DATA)
            return bytes
        } finally {
            file.delete()
        }
    }

    private suspend fun synthToFile(e: TextToSpeech, text: String, file: File) =
        withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine<Unit> { c ->
                val id = UUID.randomUUID().toString()
                e.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        if (utteranceId == id && c.isActive) c.resume(Unit)
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (utteranceId == id && c.isActive) c.resumeWithException(TtsException("Mesin TTS gagal membuat audio."))
                    }
                    override fun onError(utteranceId: String?, errorCode: Int) {
                        if (utteranceId == id && c.isActive) c.resumeWithException(TtsException("Mesin TTS gagal membuat audio (kode $errorCode)."))
                    }
                })
                val r = e.synthesizeToFile(text, Bundle(), file, id)
                if (r != TextToSpeech.SUCCESS && c.isActive) c.resumeWithException(TtsException("Mesin TTS menolak permintaan."))
            }
        }

    fun shutdown() {
        tts?.shutdown(); tts = null
    }
}
