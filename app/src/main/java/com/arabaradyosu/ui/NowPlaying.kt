package com.arabaradyosu.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.pm.PackageManager

/** Çalan şarkının ve sanatçının adını, üzerinde hareket eden ses dalgalarıyla gösteren tam ekran. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NowPlayingScreen(
    ui: UiState,
    compact: Boolean,
    onClose: () -> Unit,
    onPlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    val t = LocalRadioTheme.current
    val context = LocalContext.current
    var permVersion by remember { mutableIntStateOf(0) }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permVersion++ }
    val hasMic = remember(permVersion) {
        context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    val playing = ui.isPlaying
    val levels = rememberAudioLevels(active = playing, bars = if (compact) 40 else 32, permissionVersion = permVersion)

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(t.face.first(), t.appBg)))
    ) {
        IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
            Icon(Icons.Filled.Close, contentDescription = "Kapat", tint = t.onBg)
        }

        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = if (compact) 8.dp else 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                (ui.current?.name ?: "").uppercase(),
                color = t.lcdDim,
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                maxLines = 1,
            )
            Spacer(Modifier.height(if (compact) 4.dp else 10.dp))
            Text(
                ui.songTitle ?: (if (playing) "Canlı yayın" else "Durdu"),
                color = t.lcdText,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 28.sp else 34.sp,
                lineHeight = if (compact) 32.sp else 40.sp,
                maxLines = 1,
                textAlign = TextAlign.Center,
                modifier = Modifier.basicMarquee(),
            )
            Text(
                ui.songArtist ?: (ui.current?.name ?: ""),
                color = t.onBg,
                fontSize = if (compact) 18.sp else 22.sp,
                maxLines = 1,
                textAlign = TextAlign.Center,
                modifier = Modifier.basicMarquee(),
            )
            Spacer(Modifier.height(if (compact) 8.dp else 20.dp))

            WaveBars(
                levels = levels,
                top = t.accentLight,
                bottom = t.accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = true)
                    .padding(vertical = 4.dp),
            )

            if (!hasMic) {
                TextButton(onClick = { askMic.launch(Manifest.permission.RECORD_AUDIO) }) {
                    Text(
                        "Gerçek ses dalgaları için mikrofon izni verin (ses kaydedilmez)",
                        color = t.onBgDim,
                        fontSize = 12.sp,
                    )
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(top = if (compact) 4.dp else 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ThemedKnob(Icons.Filled.SkipPrevious, "Önceki istasyon", if (compact) 54 else 64, onPrev)
                Spacer(Modifier.width(24.dp))
                ThemedKnob(
                    if (ui.isPlaying || ui.isBuffering) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    if (ui.isPlaying) "Durdur" else "Çal",
                    if (compact) 66 else 80, onPlay, highlight = true,
                )
                Spacer(Modifier.width(24.dp))
                ThemedKnob(Icons.Filled.SkipNext, "Sonraki istasyon", if (compact) 54 else 64, onNext)
            }
        }
    }
}
