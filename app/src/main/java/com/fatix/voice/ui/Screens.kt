package com.fatix.voice.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fatix.voice.MainViewModel
import com.fatix.voice.Tab
import com.fatix.voice.data.HistoryItem
import com.fatix.voice.tts.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun tabIcon(t: Tab) = when (t) {
    Tab.HOME -> Icons.Filled.Home
    Tab.VOICES -> Icons.Filled.RecordVoiceOver
    Tab.HISTORY -> Icons.Filled.History
    Tab.DOCS -> Icons.Filled.Description
    Tab.SETTINGS -> Icons.Filled.Settings
}

@Composable
fun AppRoot(vm: MainViewModel) {
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(vm.notice) {
        vm.notice?.let { snack.showSnackbar(it); vm.notice = null }
    }
    LaunchedEffect(Unit) { vm.refreshOfflineVoices() }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                Tab.values().forEach { t ->
                    NavigationBarItem(
                        selected = vm.tab == t, onClick = { vm.tab = t },
                        icon = { Icon(tabIcon(t), null) }, label = { Text(t.label, maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).statusBarsPadding().fillMaxSize()) {
            Crossfade(vm.tab, label = "tab") { t ->
                when (t) {
                    Tab.HOME -> HomeScreen(vm)
                    Tab.VOICES -> VoicesScreen(vm)
                    Tab.HISTORY -> HistoryScreen(vm)
                    Tab.DOCS -> DocsScreen(vm)
                    Tab.SETTINGS -> SettingsScreen(vm)
                }
            }
        }
    }
}

// ============================ BERANDA ============================
@Composable
fun HomeScreen(vm: MainViewModel) {
    val s by vm.settings.collectAsState()
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val export = rememberExporter(vm)
    var showTune by remember { mutableStateOf(false) }
    val voiceLabel = vm.resolveVoice(s)?.label ?: "Suara bawaan perangkat"

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LogoMark(64.dp, vm.busy)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Fati-X Voice", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Teks menjadi suara natural", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(s.mode == Mode.ONLINE, { vm.setMode(Mode.ONLINE) }, { Text("Online (AI)") },
                leadingIcon = { Icon(Icons.Filled.Cloud, null, Modifier.size(18.dp)) })
            FilterChip(s.mode == Mode.OFFLINE, { vm.setMode(Mode.OFFLINE) }, { Text("Offline") },
                leadingIcon = { Icon(Icons.Filled.CloudOff, null, Modifier.size(18.dp)) })
        }
        if (s.mode == Mode.ONLINE) {
            Text(
                "Mode Online mengirim teks Anda ke penyedia suara (Google Cloud Text-to-Speech atau proxy Anda) untuk diproses. Kuota gratis terbatas.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Picker("Bahasa", Catalog.languages.first { it.tag == s.lang }.label,
                Catalog.languages.map { it.label to it.tag }, { vm.setLang(it) }, Modifier.weight(1f))
            OutlinedButton({ showTune = true }) { Icon(Icons.Filled.Tune, null); Spacer(Modifier.width(6.dp)); Text("Atur") }
        }
        OutlinedButton({ vm.tab = Tab.VOICES }, Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.RecordVoiceOver, null); Spacer(Modifier.width(8.dp))
            Text("Suara: $voiceLabel", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        OutlinedTextField(
            value = vm.text, onValueChange = { vm.text = it.take(MAX_CHARS) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 170.dp),
            placeholder = { Text("Ketik atau tempel teks di sini…") },
            supportingText = { Text("${vm.text.length} / $MAX_CHARS karakter") }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ clipboard.getText()?.text?.let { vm.text = (vm.text + it).take(MAX_CHARS) } }) {
                Icon(Icons.Filled.ContentPaste, null); Spacer(Modifier.width(6.dp)); Text("Tempel")
            }
            OutlinedButton({ vm.text = ""; vm.error = null }, enabled = vm.text.isNotEmpty()) {
                Icon(Icons.Filled.Clear, null); Spacer(Modifier.width(6.dp)); Text("Hapus semua")
            }
        }

        vm.error?.let { ErrorCard(it, onConfigure = { vm.tab = Tab.SETTINGS }, onInstallData = { installVoiceData(ctx) }) }

        if (vm.busy) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(vm.progress, Modifier.weight(1f))
                    TextButton(vm::cancel) { Text("Batal") }
                }
            }
        } else {
            GradientButton("Ubah Menjadi Suara", Icons.Filled.GraphicEq, vm::convert, Modifier.fillMaxWidth())
        }

        PlayerCard(vm, export)
    }

    if (showTune) VoiceTuneDialog(vm) { showTune = false }
}

@Composable
fun VoiceTuneDialog(vm: MainViewModel, onClose: () -> Unit) {
    val s by vm.settings.collectAsState()
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClose) { Text("Selesai") } },
        title = { Text("Pengaturan suara") },
        text = { Column { TuneSliders(vm, s) } }
    )
}

@Composable
fun TuneSliders(vm: MainViewModel, s: AppSettings) {
    Text("Kecepatan: ${"%.2f".format(s.speed)}x")
    Slider(s.speed, { v -> vm.update { it.copy(speed = v) } }, valueRange = 0.5f..2f)
    Text("Pitch: ${"%.2f".format(s.pitch)}")
    Slider(s.pitch, { v -> vm.update { it.copy(pitch = v) } }, valueRange = 0.5f..2f)
    Text("Volume: ${s.volume}%")
    Slider(s.volume.toFloat(), { v -> vm.update { it.copy(volume = v.toInt()) }; vm.applyVolume() }, valueRange = 0f..100f)
}

@Composable
fun PlayerCard(vm: MainViewModel, export: (HistoryItem, Boolean) -> Unit) {
    val item = vm.current
    val ctx = LocalContext.current
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (item == null) {
                EmptyState(Icons.Filled.GraphicEq, "Belum ada audio", "Hasil konversi akan muncul di sini dan bisa langsung diputar.")
            } else {
                Text(item.voiceName, fontWeight = FontWeight.SemiBold)
                Text(item.text, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val dur = vm.durMs.coerceAtLeast(1L)
                var drag by remember { mutableStateOf<Float?>(null) }
                Slider(
                    value = drag ?: (vm.posMs.toFloat() / dur).coerceIn(0f, 1f),
                    onValueChange = { drag = it },
                    onValueChangeFinished = { drag?.let { vm.seekTo((it * dur).toLong()) }; drag = null }
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(fmtTime(vm.posMs), style = MaterialTheme.typography.labelMedium)
                    Text("Durasi ${fmtTime(vm.durMs)}", style = MaterialTheme.typography.labelMedium)
                }
                val label = when {
                    vm.playing -> "Jeda"
                    vm.posMs > 300 && vm.posMs < vm.durMs - 300 -> "Lanjutkan"
                    else -> "Putar"
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(vm::togglePlay) {
                        Icon(if (vm.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, null)
                        Spacer(Modifier.width(6.dp)); Text(label)
                    }
                    OutlinedButton(vm::stop) { Icon(Icons.Filled.Stop, null); Spacer(Modifier.width(4.dp)); Text("Stop") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ export(item, false) }) { Icon(Icons.Filled.Save, null); Spacer(Modifier.width(6.dp)); Text("WAV") }
                    OutlinedButton({ export(item, true) }) { Icon(Icons.Filled.Save, null); Spacer(Modifier.width(6.dp)); Text("M4A") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ shareAudio(ctx, item) }) { Icon(Icons.Filled.Share, null); Spacer(Modifier.width(6.dp)); Text("Bagikan") }
                }
            }
        }
    }
}

// ============================ SUARA ============================
@Composable
fun VoicesScreen(vm: MainViewModel) {
    val s by vm.settings.collectAsState()
    LaunchedEffect(s.lang, s.mode) { if (s.mode == Mode.OFFLINE) vm.refreshOfflineVoices() }
    val voices = if (s.mode == Mode.ONLINE) Catalog.onlineVoices.filter { it.lang == s.lang } else vm.offlineVoices
    val selected = vm.resolveVoice(s)?.id

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Pilihan Suara", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(s.mode == Mode.ONLINE, { vm.setMode(Mode.ONLINE) }, { Text("Online (AI)") })
            FilterChip(s.mode == Mode.OFFLINE, { vm.setMode(Mode.OFFLINE) }, { Text("Offline") })
        }
        Picker("Bahasa", Catalog.languages.first { it.tag == s.lang }.label,
            Catalog.languages.map { it.label to it.tag }, { vm.setLang(it) }, Modifier.fillMaxWidth())
        when {
            s.mode == Mode.OFFLINE && vm.voicesLoading ->
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            voices.isEmpty() -> EmptyState(
                Icons.Filled.RecordVoiceOver, "Tidak ada suara",
                vm.voicesError ?: if (s.mode == Mode.OFFLINE)
                    "Belum ada suara offline terpasang untuk bahasa ini. Pasang data suara di pengaturan TTS perangkat."
                else "Belum ada suara online untuk bahasa ini."
            )
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(voices, key = { it.id }) { v ->
                    val sel = v.id == selected
                    Card(
                        Modifier.fillMaxWidth().clickable { vm.selectVoice(v) },
                        colors = CardDefaults.cardColors(
                            containerColor = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(v.label, fontWeight = FontWeight.SemiBold)
                                Text("${v.gender} · ${v.lang}", style = MaterialTheme.typography.bodySmall)
                            }
                            if (vm.previewing == v.id) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                            else IconButton({ vm.preview(v) }) { Icon(Icons.Filled.PlayArrow, "Pratinjau") }
                            if (sel) Icon(Icons.Filled.CheckCircle, "Dipilih", tint = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }
        }
    }
}

// ============================ RIWAYAT ============================
@Composable
fun HistoryScreen(vm: MainViewModel) {
    val items by vm.history.collectAsState()
    val ctx = LocalContext.current
    val export = rememberExporter(vm)
    var confirmAll by remember { mutableStateOf(false) }
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")) }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Riwayat", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (!items.isNullOrEmpty()) TextButton({ confirmAll = true }) { Text("Hapus semua") }
        }
        val list = items
        when {
            list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            list.isEmpty() -> EmptyState(Icons.Filled.History, "Riwayat kosong", "Hasil konversi Anda akan tersimpan di sini.")
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list, key = { it.id }) { h ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(fmt.format(Date(h.createdAt)), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            Text(h.voiceName, fontWeight = FontWeight.SemiBold)
                            Text(h.text, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Durasi ${fmtTime(h.durationMs)}", style = MaterialTheme.typography.bodySmall)
                            Row {
                                IconButton({ vm.play(h); vm.tab = Tab.HOME }) { Icon(Icons.Filled.PlayArrow, "Putar") }
                                IconButton({ shareAudio(ctx, h) }) { Icon(Icons.Filled.Share, "Bagikan") }
                                IconButton({ export(h, false) }) { Icon(Icons.Filled.Save, "Simpan WAV") }
                                TextButton({ export(h, true) }) { Text("M4A") }
                                IconButton({ vm.delete(h) }) { Icon(Icons.Filled.Delete, "Hapus") }
                            }
                        }
                    }
                }
            }
        }
    }
    if (confirmAll) AlertDialog(
        onDismissRequest = { confirmAll = false },
        title = { Text("Hapus seluruh riwayat?") },
        text = { Text("Semua riwayat dan file audio di penyimpanan aplikasi akan dihapus permanen.") },
        confirmButton = { TextButton({ confirmAll = false; vm.clearAll() }) { Text("Hapus") } },
        dismissButton = { TextButton({ confirmAll = false }) { Text("Batal") } }
    )
}

// ============================ DOKUMEN ============================
@Composable
fun DocsScreen(vm: MainViewModel) {
    val txt = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> u?.let { vm.importDoc(it, false) } }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> u?.let { vm.importDoc(it, true) } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Dokumen", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Impor file TXT atau PDF (yang berisi teks), lalu ubah menjadi suara.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ txt.launch(arrayOf("text/plain")) }, enabled = !vm.docBusy) { Icon(Icons.Filled.Description, null); Spacer(Modifier.width(6.dp)); Text("Impor TXT") }
            Button({ pdf.launch(arrayOf("application/pdf")) }, enabled = !vm.docBusy) { Icon(Icons.Filled.PictureAsPdf, null); Spacer(Modifier.width(6.dp)); Text("Impor PDF") }
        }
        if (vm.docBusy) Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp); Spacer(Modifier.width(10.dp)); Text("Mengekstrak teks…")
        }
        vm.docError?.let {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Text(it, Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
        if (vm.docText.isEmpty() && !vm.docBusy && vm.docError == null) {
            EmptyState(Icons.Filled.Description, "Belum ada dokumen", "Pilih file TXT atau PDF untuk mulai.")
        }
        if (vm.docText.isNotEmpty()) {
            Text("${vm.docName} · ${vm.docText.length} karakter", fontWeight = FontWeight.SemiBold)
            OutlinedTextField(vm.docText, {}, readOnly = true, modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ vm.text = vm.docText; vm.tab = Tab.HOME }) { Text("Masukkan ke editor") }
                Button({ vm.text = vm.docText; vm.tab = Tab.HOME; vm.convert() }) { Text("Ubah jadi suara") }
            }
        }
    }
}

// ============================ PENGATURAN ============================
@Composable
fun SettingsScreen(vm: MainViewModel) {
    val s by vm.settings.collectAsState()
    val ctx = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    var showKey by remember { mutableStateOf(false) }
    val items by vm.history.collectAsState()
    LaunchedEffect(items) { vm.refreshInfo() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Pengaturan", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        SectionCard("Mode suara") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(s.mode == Mode.ONLINE, { vm.setMode(Mode.ONLINE) }, { Text("Online (AI)") })
                FilterChip(s.mode == Mode.OFFLINE, { vm.setMode(Mode.OFFLINE) }, { Text("Offline") })
            }
            Picker("Bahasa", Catalog.languages.first { it.tag == s.lang }.label,
                Catalog.languages.map { it.label to it.tag }, { vm.setLang(it) }, Modifier.fillMaxWidth())
        }
        SectionCard("Audio") { TuneSliders(vm, s) }

        SectionCard("Layanan online (Google Cloud TTS)") {
            Text(
                "Isi API Key Anda sendiri, atau URL proxy yang menyimpan kunci di server. Kunci hanya disimpan di perangkat ini dan tidak ada di kode aplikasi. " +
                    "Teks dikirim ke penyedia hanya saat mode Online dipakai. Kuota gratis terbatas dan mengikuti kebijakan penyedia.",
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedTextField(
                s.apiKey, { v -> vm.update { it.copy(apiKey = v.trim()) } }, label = { Text("API Key") }, singleLine = true,
                visualTransformation = if (showKey) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = { TextButton({ showKey = !showKey }) { Text(if (showKey) "Sembunyi" else "Lihat") } },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                s.baseUrl, { v -> vm.update { it.copy(baseUrl = v.trim().ifBlank { GOOGLE_URL }) } },
                label = { Text("URL layanan / proxy") }, singleLine = true, modifier = Modifier.fillMaxWidth()
            )
        }

        SectionCard("Mesin offline") {
            Text(vm.engineInfo.ifBlank { "Memeriksa mesin TTS…" })
            Text("Kualitas offline bergantung pada mesin dan data suara di perangkat, dan umumnya tidak setara suara AI online.", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ openTtsSettings(ctx) }) { Text("Pengaturan TTS") }
                OutlinedButton({ installVoiceData(ctx) }) { Text("Pasang data suara") }
            }
        }

        SectionCard("Tema") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Gelap", "Terang", "Sistem").forEachIndexed { i, l ->
                    FilterChip(s.theme == i, { vm.update { it.copy(theme = i) } }, { Text(l) })
                }
            }
        }

        SectionCard("Penyimpanan") {
            Text("Audio tersimpan: ${vm.storageText} (${items?.size ?: 0} file)")
            OutlinedButton({ confirm = true }) { Icon(Icons.Filled.Delete, null); Spacer(Modifier.width(6.dp)); Text("Hapus semua riwayat & audio") }
        }

        SectionCard("Tentang") {
            Text("Fati-X Voice 1.0.0 · com.fatix.voice")
            Text("Text to Speech online (AI) dan offline. Ekspor WAV dan M4A.", style = MaterialTheme.typography.bodySmall)
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Hapus semua data?") },
        text = { Text("Riwayat dan seluruh file audio akan dihapus permanen.") },
        confirmButton = { TextButton({ confirm = false; vm.clearAll() }) { Text("Hapus") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Batal") } }
    )
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.secondary)
            content()
        }
    }
}
