package com.fatix.voice

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.room.Room
import com.fatix.voice.data.AppDb
import com.fatix.voice.data.HistoryItem
import com.fatix.voice.tts.*
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import java.io.File

enum class Tab(val label: String) { HOME("Beranda"), VOICES("Suara"), HISTORY("Riwayat"), DOCS("Dokumen"), SETTINGS("Pengaturan") }

class MainViewModel(private val app: Application) : AndroidViewModel(app) {
    private val store = SettingsStore(app)
    val settings: StateFlow<AppSettings> = store.flow
    private val db = Room.databaseBuilder(app, AppDb::class.java, "fatix.db").build()
    private val repo = TtsRepository(app, db) { store.flow.value }

    /** null = sedang memuat */
    val history: StateFlow<List<HistoryItem>?> =
        db.dao().all().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    var tab by mutableStateOf(Tab.HOME)
    var text by mutableStateOf("")
    var busy by mutableStateOf(false)
    var progress by mutableStateOf("")
    var error by mutableStateOf<TtsException?>(null)
    var notice by mutableStateOf<String?>(null)

    var current by mutableStateOf<HistoryItem?>(null)
    var playing by mutableStateOf(false)
    var posMs by mutableStateOf(0L)
    var durMs by mutableStateOf(0L)

    var offlineVoices by mutableStateOf<List<VoiceInfo>>(emptyList())
    var voicesLoading by mutableStateOf(false)
    var voicesError by mutableStateOf<String?>(null)
    var previewing by mutableStateOf<String?>(null)

    var docText by mutableStateOf("")
    var docName by mutableStateOf("")
    var docBusy by mutableStateOf(false)
    var docError by mutableStateOf<String?>(null)

    var storageText by mutableStateOf("")
    var engineInfo by mutableStateOf("")

    private val player = ExoPlayer.Builder(app).build()
    private val previewPlayer = ExoPlayer.Builder(app).build()
    private var job: Job? = null

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
        })
        viewModelScope.launch {
            while (isActive) {
                delay(200)
                if (player.playbackState != Player.STATE_IDLE) {
                    posMs = player.currentPosition
                    val d = player.duration
                    if (d > 0) durMs = d
                }
            }
        }
    }

    // ---------- pengaturan ----------
    fun resolveVoice(s: AppSettings): VoiceInfo? =
        if (s.mode == Mode.ONLINE) {
            Catalog.onlineVoices.firstOrNull { it.id == s.onlineVoice && it.lang == s.lang }
                ?: Catalog.onlineVoices.firstOrNull { it.lang == s.lang }
        } else if (s.offlineVoice.isNotBlank()) {
            offlineVoices.firstOrNull { it.id == s.offlineVoice }
                ?: VoiceInfo(s.offlineVoice, s.offlineVoice, s.lang, "Perangkat")
        } else null

    fun setMode(m: Mode) { store.update { it.copy(mode = m) }; if (m == Mode.OFFLINE) refreshOfflineVoices() }
    fun setLang(tag: String) {
        store.update {
            it.copy(
                lang = tag,
                onlineVoice = it.voices["ONLINE:$tag"] ?: Catalog.onlineVoices.firstOrNull { v -> v.lang == tag }?.id ?: "",
                offlineVoice = it.voices["OFFLINE:$tag"] ?: ""
            )
        }
        refreshOfflineVoices()
    }
    fun selectVoice(v: VoiceInfo) {
        store.update {
            val key = "${it.mode.name}:${it.lang}"
            val base = if (it.mode == Mode.ONLINE) it.copy(onlineVoice = v.id) else it.copy(offlineVoice = v.id)
            base.copy(voices = it.voices + (key to v.id))
        }
    }
    fun update(f: (AppSettings) -> AppSettings) = store.update(f)

    fun refreshOfflineVoices() {
        viewModelScope.launch {
            voicesLoading = true; voicesError = null
            try {
                offlineVoices = repo.offline.voices(settings.value.lang)
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                offlineVoices = emptyList(); voicesError = e.message
            } finally { voicesLoading = false }
        }
    }

    fun refreshInfo() {
        viewModelScope.launch {
            storageText = repo.storageBytes().let { "%.2f MB".format(it / 1048576.0) }
            engineInfo = try { repo.offline.engineInfo() } catch (e: Exception) { "Mesin TTS tidak tersedia" }
        }
    }

    // ---------- konversi ----------
    fun convert() {
        val t = text.trim()
        error = null
        if (t.isEmpty()) { error = TtsException("Teks masih kosong. Ketik, tempel, atau impor teks terlebih dahulu."); return }
        if (t.length > MAX_CHARS) { error = TtsException("Teks terlalu panjang (maks $MAX_CHARS karakter)."); return }
        val s = settings.value
        job = viewModelScope.launch {
            busy = true; progress = "Memulai…"
            try {
                val item = repo.convertAndSave(t, s, resolveVoice(s)) { i, n -> progress = "Memproses bagian $i dari $n…" }
                play(item)
            } catch (e: CancellationException) { throw e
            } catch (e: TtsException) { error = e
            } catch (e: Exception) { error = TtsException("Terjadi kesalahan: ${e.message ?: e.javaClass.simpleName}") }
            finally { busy = false }
        }
    }

    fun cancel() { job?.cancel(); busy = false }

    fun preview(v: VoiceInfo) {
        if (previewing != null) return
        viewModelScope.launch {
            previewing = v.id
            try {
                player.pause()
                val f = repo.previewFile(Catalog.sample(v.lang), settings.value, v)
                previewPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(f)))
                previewPlayer.prepare()
                previewPlayer.volume = settings.value.volume / 100f
                previewPlayer.play()
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { notice = e.message ?: "Pratinjau gagal." }
            finally { previewing = null }
        }
    }

    // ---------- pemutar ----------
    fun play(item: HistoryItem) {
        val f = File(item.filePath)
        if (!f.exists()) { notice = "File audio tidak ditemukan."; return }
        previewPlayer.pause()
        current = item
        player.setMediaItem(MediaItem.fromUri(Uri.fromFile(f)))
        player.prepare()
        player.volume = settings.value.volume / 100f
        durMs = item.durationMs; posMs = 0
        player.play()
    }

    fun togglePlay() {
        if (current == null) return
        if (player.isPlaying) { player.pause(); return }
        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
        player.volume = settings.value.volume / 100f
        player.play()
    }

    fun stop() { player.pause(); player.seekTo(0); posMs = 0 }
    fun seekTo(ms: Long) { player.seekTo(ms); posMs = ms }
    fun applyVolume() { player.volume = settings.value.volume / 100f }

    // ---------- file ----------
    fun export(item: HistoryItem, uri: Uri, m4a: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            val tmp = File(app.cacheDir, "export_${System.nanoTime()}.m4a")
            try {
                val src = if (m4a) { AacEncoder.encodeToM4a(File(item.filePath), tmp); tmp } else File(item.filePath)
                app.contentResolver.openOutputStream(uri)?.use { o -> src.inputStream().use { it.copyTo(o) } }
                notice = if (m4a) "Audio M4A berhasil disimpan." else "Audio WAV berhasil disimpan."
            } catch (e: Exception) { notice = "Gagal menyimpan: ${e.message}" }
            finally { tmp.delete() }
        }
    }

    fun delete(item: HistoryItem) {
        if (current?.id == item.id) { player.stop(); player.clearMediaItems(); current = null }
        viewModelScope.launch(Dispatchers.IO) { File(item.filePath).delete(); db.dao().delete(item) }
    }

    fun clearAll() {
        player.stop(); player.clearMediaItems(); current = null
        viewModelScope.launch { repo.deleteAll(); refreshInfo(); notice = "Riwayat dan audio dihapus." }
    }

    fun importDoc(uri: Uri, pdf: Boolean) {
        viewModelScope.launch {
            docBusy = true; docError = null
            try {
                val (name, content) = withContext(Dispatchers.IO) {
                    val n = app.contentResolver.query(uri, null, null, null, null)?.use { c ->
                        val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (c.moveToFirst() && i >= 0) c.getString(i) else null
                    } ?: "dokumen"
                    val raw = app.contentResolver.openInputStream(uri)?.use { ins ->
                        if (pdf) {
                            PDFBoxResourceLoader.init(app)
                            PDDocument.load(ins).use { PDFTextStripper().getText(it) }
                        } else ins.readBytes().toString(Charsets.UTF_8)
                    } ?: throw IllegalStateException("File tidak dapat dibuka")
                    n to raw.trim()
                }
                if (content.isBlank()) {
                    docError = if (pdf) "Tidak ada teks yang dapat diekstrak. PDF hasil pindaian (gambar) tidak didukung." else "File kosong."
                } else {
                    docName = name
                    docText = content.take(MAX_CHARS)
                    if (content.length > MAX_CHARS) notice = "Teks dipotong sampai $MAX_CHARS karakter."
                }
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { docError = "Gagal membaca dokumen: ${e.message ?: e.javaClass.simpleName}" }
            finally { docBusy = false }
        }
    }

    override fun onCleared() {
        player.release(); previewPlayer.release(); repo.offline.shutdown(); db.close()
    }
}
