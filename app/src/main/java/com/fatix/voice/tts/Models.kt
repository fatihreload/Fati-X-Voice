package com.fatix.voice.tts

import android.content.Context
import com.fatix.voice.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

const val MAX_CHARS = 50_000
const val GOOGLE_URL = "https://texttospeech.googleapis.com/"

enum class Mode { ONLINE, OFFLINE }
enum class ErrorKind { GENERIC, NEEDS_ONLINE_CONFIG, NEEDS_VOICE_DATA }

class TtsException(message: String, val kind: ErrorKind = ErrorKind.GENERIC) : Exception(message)

data class VoiceInfo(val id: String, val label: String, val lang: String, val gender: String)
data class Language(val tag: String, val label: String)

object Catalog {
    val languages = listOf(
        Language("id-ID", "Indonesia"),
        Language("en-US", "English (AS)"),
        Language("en-GB", "English (Inggris)"),
        Language("ms-MY", "Melayu"),
        Language("ja-JP", "Jepang")
    )

    private fun v(id: String, name: String, gender: String) =
        VoiceInfo(id, name, id.substring(0, 5), gender)

    /** Katalog suara Google Cloud Text-to-Speech (WaveNet/Neural2). Ketersediaan mengikuti katalog Google. */
    val onlineVoices = listOf(
        v("id-ID-Wavenet-A", "Ayu · WaveNet", "Wanita"),
        v("id-ID-Wavenet-B", "Bagas · WaveNet", "Pria"),
        v("id-ID-Wavenet-C", "Candra · WaveNet", "Pria"),
        v("id-ID-Wavenet-D", "Dewi · WaveNet", "Wanita"),
        v("en-US-Neural2-F", "Emma · Neural2", "Wanita"),
        v("en-US-Neural2-D", "Liam · Neural2", "Pria"),
        v("en-GB-Neural2-A", "Olivia · Neural2", "Wanita"),
        v("en-GB-Neural2-B", "Oliver · Neural2", "Pria"),
        v("ms-MY-Wavenet-A", "Aisyah · WaveNet", "Wanita"),
        v("ms-MY-Wavenet-B", "Hafiz · WaveNet", "Pria"),
        v("ja-JP-Neural2-B", "Sakura · Neural2", "Wanita"),
        v("ja-JP-Neural2-C", "Haruto · Neural2", "Pria")
    )

    fun sample(lang: String) = when (lang.take(2)) {
        "id" -> "Halo, saya Fati-X Voice. Senang bertemu dengan Anda."
        "ms" -> "Halo, saya Fati-X Voice. Selamat berkenalan."
        "ja" -> "こんにちは、ファティエックス ボイスです。"
        else -> "Hello, this is Fati-X Voice. Nice to meet you."
    }
}

data class AppSettings(
    val mode: Mode = if (BuildConfig.DEFAULT_PROXY_URL.isNotBlank()) Mode.ONLINE else Mode.OFFLINE,
    val lang: String = "id-ID",
    val onlineVoice: String = "id-ID-Wavenet-A",
    val offlineVoice: String = "",
    val speed: Float = 1f,
    val pitch: Float = 1f,
    val volume: Int = 100,
    val theme: Int = 0, // 0 gelap, 1 terang, 2 ikuti sistem
    val apiKey: String = "",
    /** Suara pilihan per bahasa dan mode, kunci "MODE:lang" -> id suara. */
    val voices: Map<String, String> = emptyMap(),
    val baseUrl: String = BuildConfig.DEFAULT_PROXY_URL.ifBlank { GOOGLE_URL }
)

class SettingsStore(ctx: Context) {
    private val sp = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _flow = MutableStateFlow(load())
    val flow: StateFlow<AppSettings> = _flow.asStateFlow()

    private fun load(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            mode = runCatching { Mode.valueOf(sp.getString("mode", d.mode.name)!!) }.getOrDefault(d.mode),
            lang = sp.getString("lang", d.lang)!!,
            onlineVoice = sp.getString("onlineVoice", d.onlineVoice)!!,
            offlineVoice = sp.getString("offlineVoice", d.offlineVoice)!!,
            speed = sp.getFloat("speed", d.speed),
            pitch = sp.getFloat("pitch", d.pitch),
            volume = sp.getInt("volume", d.volume),
            theme = sp.getInt("theme", d.theme),
            apiKey = sp.getString("apiKey", d.apiKey)!!,
            voices = (sp.getString("voices", "") ?: "").split(';').mapNotNull { e -> e.split('=', limit = 2).takeIf { it.size == 2 && it[0].isNotBlank() }?.let { it[0] to it[1] } }.toMap(),
            baseUrl = sp.getString("baseUrl", d.baseUrl)!!.ifBlank { d.baseUrl }
        )
    }

    @Synchronized
    fun update(f: (AppSettings) -> AppSettings) {
        val n = f(_flow.value)
        _flow.value = n
        sp.edit()
            .putString("mode", n.mode.name).putString("lang", n.lang)
            .putString("onlineVoice", n.onlineVoice).putString("offlineVoice", n.offlineVoice)
            .putFloat("speed", n.speed).putFloat("pitch", n.pitch).putInt("volume", n.volume)
            .putInt("theme", n.theme).putString("apiKey", n.apiKey)
            .putString("voices", n.voices.entries.joinToString(";") { "${it.key}=${it.value}" }).putString("baseUrl", n.baseUrl)
            .apply()
    }
}
