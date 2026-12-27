package com.arabaradyosu.ui

import android.Manifest
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arabaradyosu.player.RadioService
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Çalan sesin frekans seviyeleri (0..1). Mikrofon izni varsa Android'in Visualizer
 * aracıyla gerçek ses dalgalarını okur (ses kaydedilmez); izin yoksa müziğe benzeyen
 * süslü bir hareket gösterir.
 */
@Composable
fun rememberAudioLevels(active: Boolean, bars: Int, permissionVersion: Int = 0): FloatArray {
    val context = LocalContext.current
    val sessionId by RadioService.audioSessionId.collectAsStateWithLifecycle()
    val levels: MutableState<FloatArray> = remember(bars) { mutableStateOf(FloatArray(bars)) }
    val hasPermission = remember(permissionVersion) {
        context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    var realWorks by remember { mutableStateOf(false) }

    DisposableEffect(active, sessionId, hasPermission, bars) {
        var viz: Visualizer? = null
        realWorks = false
        if (active && hasPermission && sessionId > 0) {
            viz = runCatching {
                Visualizer(sessionId).apply {
                    captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(1024)
                    setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(v: Visualizer?, waveform: ByteArray?, samplingRate: Int) {}
                        override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, samplingRate: Int) {
                            if (fft == null) return
                            levels.value = fftToBars(fft, levels.value, bars)
                        }
                    }, (Visualizer.getMaxCaptureRate() / 2).coerceAtLeast(10_000), false, true)
                    enabled = true
                }
            }.getOrNull()
            realWorks = viz != null
        }
        onDispose {
            runCatching { viz?.enabled = false }
            runCatching { viz?.release() }
        }
    }

    // Yedek: gerçek veri yoksa yumuşak, müziğe benzer bir hareket.
    LaunchedEffect(active, realWorks, bars) {
        if (realWorks) return@LaunchedEffect
        var t = 0f
        while (true) {
            val old = levels.value
            levels.value = if (!active) {
                FloatArray(bars) { old.getOrElse(it) { 0f } * 0.8f }
            } else {
                t += 0.12f
                FloatArray(bars) { i ->
                    val base = 0.35f + 0.3f * sin(t + i * 0.45f) + 0.2f * sin(t * 1.7f + i * 0.9f)
                    val target = (base + Random.nextFloat() * 0.25f).coerceIn(0.05f, 1f)
                    old.getOrElse(i) { 0f } * 0.6f + target * 0.4f
                }
            }
            delay(60)
        }
    }
    return levels.value
}

private fun fftToBars(fft: ByteArray, previous: FloatArray, bars: Int): FloatArray {
    val n = fft.size / 2
    val out = FloatArray(bars)
    for (b in 0 until bars) {
        // Logaritmik bantlar: bas tarafta dar, tizde geniş.
        val start = (2.0.pow(b.toDouble() / bars * log2(n.toDouble()))).toInt().coerceIn(1, n - 1)
        val end = (2.0.pow((b + 1).toDouble() / bars * log2(n.toDouble()))).toInt().coerceIn(start + 1, n)
        var sum = 0.0
        for (k in start until end) {
            val re = fft[2 * k].toDouble()
            val im = fft[2 * k + 1].toDouble()
            sum += hypot(re, im)
        }
        val mag = sum / (end - start)
        val db = 20 * log10(mag + 1)
        val level = (db / 42.0).toFloat().coerceIn(0f, 1f)
        val prev = previous.getOrElse(b) { 0f }
        out[b] = if (level > prev) level else prev * 0.82f + level * 0.18f
    }
    return out
}

private fun log2(x: Double) = kotlin.math.ln(x) / kotlin.math.ln(2.0)

/** Ortadan yukarı ve aşağı uzanan ses dalgası çubukları. */
@Composable
fun WaveBars(levels: FloatArray, top: Color, bottom: Color, modifier: Modifier = Modifier, mirror: Boolean = true) {
    Canvas(modifier) {
        val count = levels.size
        if (count == 0) return@Canvas
        val gap = size.width / count * 0.28f
        val w = size.width / count - gap
        val brush = Brush.verticalGradient(listOf(top, bottom, top))
        for (i in 0 until count) {
            val lv = levels[i].coerceIn(0.03f, 1f)
            val x = i * (w + gap) + gap / 2
            if (mirror) {
                val h = lv * size.height
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(x, (size.height - h) / 2),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(w / 2, w / 2),
                )
            } else {
                val h = lv * size.height
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(top, bottom)),
                    topLeft = Offset(x, size.height - h),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(w / 3, w / 3),
                )
            }
        }
    }
}
