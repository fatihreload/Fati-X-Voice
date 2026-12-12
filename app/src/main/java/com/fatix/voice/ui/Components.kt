package com.fatix.voice.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fatix.voice.tts.ErrorKind
import com.fatix.voice.tts.TtsException

@Composable
fun LogoMark(logoSize: Dp = 40.dp, animate: Boolean = false) {
    val t = rememberInfiniteTransition(label = "logo")
    val a by t.animateFloat(0.55f, 1f, infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "bars")
    val heights = listOf(.35f, .6f, .9f, .6f, .35f)
    val colors = listOf(Blue, Cyan, Purple, Cyan, Blue)
    Canvas(Modifier.size(logoSize)) {
        val w = this.size.width
        val h = this.size.height
        val bw = w * 0.14f
        val gap = (w - bw * 5) / 4f
        heights.forEachIndexed { i, f ->
            val k = if (animate && i % 2 == 0) a else 1f
            val bh = h * f * k
            drawRoundRect(colors[i], Offset(i * (bw + gap), (h - bh) / 2), Size(bw, bh), CornerRadius(bw / 2))
        }
    }
}

@Composable
fun GradientButton(
    text: String, icon: ImageVector, onClick: () -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, label = "press")
    Button(
        onClick = onClick, enabled = enabled, interactionSource = src,
        modifier = modifier.height(56.dp).scale(scale),
        shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, disabledContainerColor = Color.Transparent)
    ) {
        Box(
            Modifier.fillMaxSize().background(
                if (enabled) BrandBrush else SolidColor(Color(0xFF2A3355)), RoundedCornerShape(18.dp)
            ),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, null, tint = Color.White)
                Text(text, color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun Picker(
    prefix: String, valueLabel: String, options: List<Pair<String, String>>,
    onSelect: (String) -> Unit, modifier: Modifier = Modifier
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text("$prefix: $valueLabel", maxLines = 1)
        }
        DropdownMenu(open, { open = false }) {
            options.forEach { (label, key) ->
                DropdownMenuItem(text = { Text(label) }, onClick = { open = false; onSelect(key) })
            }
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.secondary)
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(subtitle, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ErrorCard(e: TtsException, onConfigure: () -> Unit, onInstallData: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Warning, null, tint = MaterialTheme.colorScheme.error)
                Text(e.message ?: "Terjadi kesalahan", color = MaterialTheme.colorScheme.onErrorContainer)
            }
            when (e.kind) {
                ErrorKind.NEEDS_ONLINE_CONFIG -> TextButton(onConfigure) { Text("Buka pengaturan layanan online") }
                ErrorKind.NEEDS_VOICE_DATA -> TextButton(onInstallData) { Text("Pasang data suara offline") }
                else -> {}
            }
        }
    }
}
