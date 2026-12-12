package com.fatix.voice.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.content.FileProvider
import com.fatix.voice.MainViewModel
import com.fatix.voice.data.HistoryItem
import java.io.File

fun fmtTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

fun shareAudio(ctx: Context, item: HistoryItem) {
    val f = File(item.filePath)
    if (!f.exists()) return
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
    val i = Intent(Intent.ACTION_SEND).apply {
        type = "audio/wav"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    ctx.startActivity(Intent.createChooser(i, "Bagikan audio"))
}

fun openTtsSettings(ctx: Context) {
    try {
        ctx.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        ctx.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

fun installVoiceData(ctx: Context) {
    try {
        ctx.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        openTtsSettings(ctx)
    }
}

@Composable
fun rememberExporter(vm: MainViewModel): (HistoryItem, Boolean) -> Unit {
    var pending by remember { mutableStateOf<HistoryItem?>(null) }
    val wav = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/wav")) { uri ->
        val p = pending
        if (uri != null && p != null) vm.export(p, uri, false)
        pending = null
    }
    val m4a = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/mp4")) { uri ->
        val p = pending
        if (uri != null && p != null) vm.export(p, uri, true)
        pending = null
    }
    return { item, isM4a ->
        pending = item
        if (isM4a) m4a.launch("fatix_voice_${item.createdAt}.m4a") else wav.launch("fatix_voice_${item.createdAt}.wav")
    }
}
