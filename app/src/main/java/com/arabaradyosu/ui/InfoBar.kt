package com.arabaradyosu.ui

import android.app.Application
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.arabaradyosu.data.InfoRepository
import com.arabaradyosu.data.SettingsStore
import com.arabaradyosu.data.Quote
import com.arabaradyosu.data.Weather
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class InfoViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = InfoRepository(app)

    private val _weather = MutableStateFlow<Weather?>(null)
    val weather: StateFlow<Weather?> = _weather.asStateFlow()
    private val _quotes = MutableStateFlow<List<Quote>>(emptyList())
    val quotes: StateFlow<List<Quote>> = _quotes.asStateFlow()
    private val _news = MutableStateFlow<List<String>>(emptyList())
    val news: StateFlow<List<String>> = _news.asStateFlow()
    private val _newsFailed = MutableStateFlow(false)
    val newsFailed: StateFlow<Boolean> = _newsFailed.asStateFlow()

    private var weatherJob: Job? = null

    init {
        refreshWeather()
        viewModelScope.launch {
            while (isActive) {
                runCatching { repo.quotes() }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { _quotes.value = it }
                delay(if (_quotes.value.isEmpty()) 30_000L else 3 * 60_000L)
            }
        }
        viewModelScope.launch {
            while (isActive) {
                val result = runCatching { repo.headlines() }.getOrNull()
                if (!result.isNullOrEmpty()) {
                    _news.value = result
                    _newsFailed.value = false
                } else if (_news.value.isEmpty()) {
                    _newsFailed.value = true
                }
                delay(if (_news.value.isEmpty()) 60_000L else 10 * 60_000L)
            }
        }
    }

    /** Konum izni verildiğinde yeniden çağrılır. */
    fun refreshWeather() {
        weatherJob?.cancel()
        weatherJob = viewModelScope.launch {
            while (isActive) {
                runCatching { repo.weather() }.getOrNull()?.let { _weather.value = it }
                delay(if (_weather.value == null) 60_000L else 15 * 60_000L)
            }
        }
    }
}

private val Lcd: Color @Composable get() = LocalRadioTheme.current.lcdText
private val LcdDim: Color @Composable get() = LocalRadioTheme.current.lcdDim
private val Up = Color(0xFF4CD964)
private val Down = Color(0xFFFF5A4F)
private val Amber = Color(0xFFFFB300)

/** Üst bilgi çubuğu: solda hava durumu ve konum, ortada saat ve tarih, sağda kurlar. */
@Composable
fun TopInfoBar(info: InfoViewModel, compact: Boolean) {
    val context = LocalContext.current
    val weather by info.weather.collectAsStateWithLifecycle()
    val quotes by info.quotes.collectAsStateWithLifecycle()
    val settings by remember { SettingsStore.get(context) }.collectAsStateWithLifecycle()
    val theme = LocalRadioTheme.current
    if (!settings.showHome && !settings.showWeather && !settings.showClock && !settings.showRates) return
    val h = if (compact) 60.dp else 68.dp

    Row(
        Modifier
            .fillMaxWidth()
            .height(h)
            .background(Brush.verticalGradient(theme.bar))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Android ana ekranına dönüş
        if (settings.showHome) Box(
            Modifier
                .size(if (compact) 44.dp else 48.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(theme.knob))
                .border(2.dp, Color(0xFF15161A), CircleShape)
                .clickable {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_MAIN)
                                .addCategory(Intent.CATEGORY_HOME)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Home,
                contentDescription = "Ana ekran",
                tint = theme.knobIcon,
                modifier = Modifier.size(if (compact) 26.dp else 28.dp),
            )
        }
        if (settings.showHome) Spacer(Modifier.width(12.dp))

        // Sol: hava durumu
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            val w = weather
            if (!settings.showWeather) {
                // gizli
            } else if (w == null) {
                Text("Hava durumu…", color = Color(0xFFA9AFB8), fontSize = 13.sp)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(w.emoji, fontSize = if (compact) 18.sp else 22.sp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "${w.tempC}°C",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (compact) 18.sp else 22.sp,
                    )
                    if (!compact && w.description.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                        Text(w.description, color = Color(0xFFA9AFB8), fontSize = 12.sp, maxLines = 1)
                    }
                }
                if (w.place.isNotBlank()) {
                    Text(
                        "📍 " + w.place,
                        color = Color(0xFFCFD3D9),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Orta: saat ve tarih
        if (settings.showClock) Clock(Modifier.weight(1f), compact) else Spacer(Modifier.weight(1f))

        // Sağ: değişen kur kutusu
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            if (settings.showRates) RatesBox(quotes, compact)
        }
    }
}

@Composable
private fun Clock(modifier: Modifier, compact: Boolean) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000L - now % 1_000L)
        }
    }
    val tr = remember { Locale("tr", "TR") }
    val timeFmt = remember { SimpleDateFormat("HH:mm", tr) }
    val dateFmt = remember { SimpleDateFormat("d MMMM yyyy, EEEE", tr) }
    val date = Date(now)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(
            timeFmt.format(date),
            color = Lcd,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 32.sp else 38.sp,
            lineHeight = if (compact) 34.sp else 40.sp,
        )
        Text(
            dateFmt.format(date),
            color = LcdDim,
            fontSize = 12.sp,
            lineHeight = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun RatesBox(quotes: List<Quote>, compact: Boolean) {
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(quotes.size) {
        while (quotes.isNotEmpty()) {
            delay(4_000L)
            index = (index + 1) % quotes.size
        }
    }
    Box(
        Modifier
            .widthIn(min = 150.dp, max = 230.dp)
            .height(if (compact) 42.dp else 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(LocalRadioTheme.current.lcdBg)
            .border(1.dp, LocalRadioTheme.current.border.last(), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (quotes.isEmpty()) {
            Text("Kurlar yükleniyor…", color = LcdDim, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
        } else {
            val q = quotes[index % quotes.size]
            AnimatedContent(
                targetState = q,
                transitionSpec = {
                    (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut())
                },
                label = "rates",
            ) { item ->
                Column {
                    Text(
                        item.label, color = LcdDim, fontSize = 10.sp, lineHeight = 11.sp,
                        fontFamily = FontFamily.Monospace, maxLines = 1,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            item.value,
                            color = Lcd,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 15.sp else 17.sp,
                            lineHeight = if (compact) 17.sp else 19.sp,
                            maxLines = 1,
                        )
                        item.changePct?.let { ch ->
                            Spacer(Modifier.width(6.dp))
                            Text(
                                (if (ch >= 0) "▲" else "▼") + "%" + String.format(Locale("tr", "TR"), "%.2f", abs(ch)),
                                color = if (ch >= 0) Up else Down,
                                fontSize = 11.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Altta kayan yazı: Anadolu Ajansı gündem başlıkları. */
@Composable
fun NewsTicker(info: InfoViewModel) {
    val news by info.news.collectAsStateWithLifecycle()
    val failed by info.newsFailed.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val settings by remember { SettingsStore.get(context) }.collectAsStateWithLifecycle()
    if (!settings.showNews) return
    Row(
        Modifier
            .fillMaxWidth()
            .height(34.dp)
            .background(Color(0xFF0D0E10)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .background(Color(0xFFC62828))
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("AA GÜNDEM", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        Spacer(Modifier.width(10.dp))
        val text = if (news.isEmpty()) {
            if (failed) "Haberler alınamadı, bir dakika içinde yeniden denenecek…" else "Haberler yükleniyor…"
        } else news.joinToString("     ●     ")
        Text(
            text,
            color = Color(0xFFECEEF1),
            fontSize = 14.sp,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .weight(1f)
                .basicMarquee(
                    iterations = Int.MAX_VALUE,
                    repeatDelayMillis = 0,
                    initialDelayMillis = 500,
                    velocity = 55.dp,
                ),
        )
    }
}
