package com.arabaradyosu.ui

import android.app.TimePickerDialog
import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.arabaradyosu.alarm.AlarmSettings
import com.arabaradyosu.data.SettingsStore
import com.arabaradyosu.data.Station
import kotlinx.coroutines.delay
import kotlin.math.abs

// Renkler seçili temadan gelir (Ayarlar › Arayüz).
private val LcdBg: Color @Composable get() = LocalRadioTheme.current.lcdBg
private val LcdText: Color @Composable get() = LocalRadioTheme.current.lcdText
private val LcdDim: Color @Composable get() = LocalRadioTheme.current.lcdDim
private val Amber: Color @Composable get() = LocalRadioTheme.current.accent
private const val PRESET_COUNT = 8

@Composable
fun RadioScreen(vm: MainViewModel, contentPadding: PaddingValues, compact: Boolean = false) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val settings by remember { SettingsStore.get(context) }.collectAsStateWithLifecycle()
    var showNowPlaying by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    var showAlarm by remember { mutableStateOf(false) }

    // Uyku sayacının kalan süresini güncel tutmak için.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            vm.refreshSleep()
            delay(20_000)
        }
    }

    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val face: @Composable (Modifier) -> Unit = { mod ->
        RadioFace(
            ui = ui,
            now = now,
            onPlay = vm::togglePlay,
            onPrev = { vm.skip(-1) },
            onNext = { vm.skip(1) },
            onSleep = { showSleep = true },
            onAlarm = { showAlarm = true },
            onPreset = vm::play,
            onLcd = { showNowPlaying = true },
            showDial = settings.showDial,
            showWaves = settings.showWaves,
            modifier = mod,
            compact = compact && landscape,
        )
    }

    if (landscape) {
        // Telefon tutucuda yan dururken: solda radyo paneli, sağda istasyon listesi.
        Row(
            Modifier
                .fillMaxSize()
                .padding(contentPadding)
        ) {
            face(
                Modifier
                    .weight(1.15f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
            )
            Column(Modifier.weight(1f)) { StationSection(ui, vm, compact) }
        }
    } else {
        Column(
            Modifier
                .fillMaxSize()
                .padding(contentPadding)
        ) {
            face(Modifier)
            StationSection(ui, vm, compact)
        }
    }

    if (showNowPlaying) {
        NowPlayingScreen(
            ui = ui,
            compact = compact && landscape,
            onClose = { showNowPlaying = false },
            onPlay = vm::togglePlay,
            onPrev = { vm.skip(-1) },
            onNext = { vm.skip(1) },
        )
    }

    if (showSleep) {
        SleepDialog(
            active = ui.sleepEnd > now,
            onPick = { vm.setSleepTimer(it); showSleep = false },
            onDismiss = { showSleep = false },
        )
    }
    if (showAlarm) {
        AlarmDialog(
            current = ui.alarm,
            playingStation = ui.current,
            onSave = { vm.saveAlarm(it); showAlarm = false },
            onDismiss = { showAlarm = false },
        )
    }
}

@Composable
private fun StationSection(ui: UiState, vm: MainViewModel, compact: Boolean) {
    TabRow(
        selectedTabIndex = ui.tab.ordinal,
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = Amber,
    ) {
        Tab(
            selected = ui.tab == Tab.FAVORITES,
            onClick = { vm.setTab(Tab.FAVORITES) },
            text = { Text("Favoriler (${ui.favorites.size})", maxLines = 1) },
        )
        Tab(
            selected = ui.tab == Tab.ALL,
            onClick = { vm.setTab(Tab.ALL) },
            text = { Text("İstasyonlar", maxLines = 1) },
        )
        Tab(
            selected = ui.tab == Tab.YOUTUBE,
            onClick = { vm.setTab(Tab.YOUTUBE) },
            text = { Text("YouTube", maxLines = 1) },
        )
        Tab(
            selected = ui.tab == Tab.SETTINGS,
            onClick = { vm.setTab(Tab.SETTINGS) },
            text = { Text("Ayarlar", maxLines = 1) },
        )
    }

    if (ui.tab == Tab.SETTINGS) {
        SettingsPanel()
        return
    }
    if (ui.tab == Tab.YOUTUBE) {
        YouTubePanel(
            radioPlaying = ui.isPlaying || ui.isBuffering,
            compact = compact,
            onStartPlaying = vm::stopRadio,
        )
        return
    }

    if (ui.tab == Tab.ALL || ui.favorites.size > 8) {
        OutlinedTextField(
            value = ui.query,
            onValueChange = vm::setQuery,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            singleLine = true,
            placeholder = { Text("İstasyon veya tür ara", maxLines = 1) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (ui.query.isNotEmpty()) {
                    IconButton(onClick = { vm.setQuery("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Temizle")
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        )
    }

    Box(Modifier.fillMaxSize()) {
        val list = ui.visibleStations
        when {
            ui.tab == Tab.ALL && ui.loading && ui.stations.isEmpty() ->
                CircularProgressIndicator(Modifier.align(Alignment.Center), color = Amber)

            ui.tab == Tab.ALL && ui.listError != null -> Column(
                Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(ui.listError ?: "", color = MaterialTheme.colorScheme.onBackground)
                Spacer(Modifier.height(12.dp))
                Button(onClick = vm::refresh) {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Tekrar dene")
                }
            }

            list.isEmpty() -> Text(
                if (ui.tab == Tab.FAVORITES && ui.query.isEmpty())
                    "Henüz favori yok.\n\"Tüm İstasyonlar\" sekmesinden bir istasyonun yanındaki yıldıza dokunun. İlk $PRESET_COUNT favori radyonun hafıza tuşlarına atanır."
                else "Sonuç bulunamadı.",
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            else -> LazyColumn(Modifier.fillMaxSize()) {
                items(list, key = { it.id }) { st ->
                    StationRow(
                        station = st,
                        isCurrent = st.id == ui.current?.id,
                        isPlaying = st.id == ui.current?.id && (ui.isPlaying || ui.isBuffering),
                        isFavorite = ui.isFavorite(st),
                        onClick = { vm.play(st) },
                        onFavorite = { vm.toggleFavorite(st) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RadioFace(
    ui: UiState,
    now: Long,
    onPlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSleep: () -> Unit,
    onAlarm: () -> Unit,
    onPreset: (Station) -> Unit,
    onLcd: () -> Unit,
    showDial: Boolean,
    showWaves: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val theme = LocalRadioTheme.current
    Column(
        modifier
            .fillMaxWidth()
            .padding(if (compact) 8.dp else 12.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(theme.face))
            .border(2.dp, Brush.verticalGradient(theme.border), RoundedCornerShape(18.dp))
            .padding(14.dp),
    ) {
        // LCD ekran (dokununca "Şimdi çalıyor" ekranı açılır)
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(LcdBg)
                .border(1.dp, Color.Black, RoundedCornerShape(8.dp))
                .clickable(onClick = onLcd)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(
                text = (ui.current?.name ?: "ARABA RADYOSU").uppercase(),
                color = LcdText,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                maxLines = 1,
                modifier = Modifier.basicMarquee(),
            )
            val status = when {
                ui.isBuffering -> "BAĞLANIYOR…"
                ui.isPlaying -> "▶ " + (ui.nowPlaying?.uppercase() ?: "CANLI YAYIN")
                ui.playError -> "YAYIN AÇILAMADI"
                ui.current == null -> "BİR İSTASYON SEÇİN"
                else -> "■ DURDU"
            }
            Text(
                text = status,
                color = LcdDim,
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                maxLines = 1,
                modifier = Modifier.basicMarquee(),
            )
            val extras = buildList {
                if (ui.sleepEnd > now) add("UYKU ${((ui.sleepEnd - now) / 60_000L) + 1} DK")
                if (ui.alarm.enabled && ui.alarm.station != null) add("ALARM %02d:%02d".format(ui.alarm.hour, ui.alarm.minute))
                ui.current?.takeIf { it.bitrate > 0 }?.let { add("${it.bitrate} KBPS") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    extras.joinToString("  ·  "),
                    color = LcdDim,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                if (showWaves && (ui.isPlaying || ui.isBuffering)) {
                    val levels = rememberAudioLevels(active = ui.isPlaying, bars = 16)
                    WaveBars(
                        levels = levels,
                        top = LcdText,
                        bottom = LcdDim,
                        mirror = false,
                        modifier = Modifier
                            .width(96.dp)
                            .height(18.dp),
                    )
                }
            }
        }

        if (!compact && showDial) {
            Spacer(Modifier.height(10.dp))
            FrequencyDial(ui.current?.id)
        }
        Spacer(Modifier.height(if (compact) 8.dp else 12.dp))

        // Kontrol tuşları
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ThemedKnob(Icons.Filled.Bedtime, "Uyku zamanlayıcısı", if (compact) 46 else 58, onSleep, active = ui.sleepEnd > now)
            ThemedKnob(Icons.Filled.SkipPrevious, "Önceki istasyon", if (compact) 54 else 68, onPrev)
            ThemedKnob(
                if (ui.isPlaying || ui.isBuffering) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                if (ui.isPlaying) "Durdur" else "Çal",
                if (compact) 66 else 88, onPlay, highlight = true,
            )
            ThemedKnob(Icons.Filled.SkipNext, "Sonraki istasyon", if (compact) 54 else 68, onNext)
            ThemedKnob(Icons.Filled.Alarm, "Radyo alarmı", if (compact) 46 else 58, onAlarm, active = ui.alarm.enabled)
        }

        Spacer(Modifier.height(if (compact) 8.dp else 12.dp))

        // Hafıza tuşları: ilk 8 favori, iki sıra halinde
        for (rowIdx in 0 until PRESET_COUNT / 4) {
            if (rowIdx > 0) Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (col in 0 until 4) {
                    val i = rowIdx * 4 + col
                    val st = ui.favorites.getOrNull(i)
                    val selected = st != null && st.id == ui.current?.id
                    Box(
                        Modifier
                            .weight(1f)
                            .height(if (compact) 50.dp else 60.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                Brush.verticalGradient(
                                    if (selected) listOf(theme.accent, theme.accentDark)
                                    else theme.preset
                                )
                            )
                            .border(1.dp, Color(0xFF15161A), RoundedCornerShape(8.dp))
                            .clickable(enabled = st != null) { st?.let(onPreset) }
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                    ) {
                        Text(
                            "${i + 1}",
                            fontWeight = FontWeight.Bold,
                            color = theme.presetText.copy(alpha = if (st == null) 0.45f else 0.7f),
                            fontSize = 11.sp,
                            lineHeight = 12.sp,
                            modifier = Modifier.align(Alignment.TopStart),
                        )
                        Text(
                            st?.name ?: "—",
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color(0xFF1C1D20) else theme.presetText.copy(alpha = if (st == null) 0.45f else 1f),
                            fontSize = if (compact) 13.sp else 14.sp,
                            lineHeight = if (compact) 15.sp else 16.sp,
                            maxLines = if (compact) 1 else 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(top = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FrequencyDial(stationId: String?) {
    // Gerçek frekans bilinmediği için her istasyona sabit bir ibre konumu verilir.
    val target = stationId?.let { (abs(it.hashCode()) % 1000) / 1000f } ?: 0.5f
    val pos by animateFloatAsState(target, animationSpec = tween(700), label = "needle")
    val theme = LocalRadioTheme.current
    val ink = theme.dialInk
    val needle = theme.needle
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(Brush.verticalGradient(theme.dial))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(22.dp)
        ) {
            val ticks = 40
            for (i in 0..ticks) {
                val x = size.width * i / ticks
                val long = i % 5 == 0
                drawLine(
                    ink,
                    Offset(x, size.height),
                    Offset(x, if (long) 0f else size.height * 0.5f),
                    strokeWidth = if (long) 3f else 1.5f,
                )
            }
            val nx = size.width * pos
            drawLine(needle, Offset(nx, -4f), Offset(nx, size.height + 4f), strokeWidth = 6f)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("88", "92", "96", "100", "104", "108").forEach {
                Text(it, fontSize = 10.sp, color = ink, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ThemedKnob(
    icon: ImageVector,
    label: String,
    sizeDp: Int,
    onClick: () -> Unit,
    highlight: Boolean = false,
    active: Boolean = false,
) {
    val theme = LocalRadioTheme.current
    Box(
        Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    if (highlight) listOf(theme.accentLight, theme.accent, theme.accentDark)
                    else theme.knob
                )
            )
            .border(2.dp, Color(0xFF15161A), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = when {
                active -> Color(0xFFD84315)
                highlight -> Color(0xFF1C1D20)
                else -> theme.knobIcon
            },
            modifier = Modifier.size((sizeDp * 0.52f).dp),
        )
    }
}

@Composable
private fun StationRow(
    station: Station,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onFavorite: () -> Unit,
) {
    val radioPainter = rememberVectorPainter(Icons.Filled.Radio)
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (isCurrent) Color(0x22FFB300) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = station.favicon.ifBlank { null },
            contentDescription = null,
            placeholder = radioPainter,
            error = radioPainter,
            fallback = radioPainter,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF2A2D33))
                .padding(4.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                station.name,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                color = if (isCurrent) Amber else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val sub = listOfNotNull(
                if (isPlaying) "Çalıyor" else null,
                station.shortTags.ifBlank { null },
                if (station.bitrate > 0) "${station.bitrate} kbps" else null,
            ).joinToString(" · ")
            if (sub.isNotEmpty()) {
                Text(
                    sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onFavorite) {
            Icon(
                if (isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                contentDescription = if (isFavorite) "Favorilerden çıkar" else "Favorilere ekle",
                tint = if (isFavorite) Amber else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SleepDialog(active: Boolean, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Uyku zamanlayıcısı") },
        text = {
            Column {
                Text("Radyo bu süre sonunda kendiliğinden kapanır.")
                Spacer(Modifier.height(8.dp))
                listOf(15, 30, 45, 60, 90, 120).forEach { m ->
                    TextButton(onClick = { onPick(m) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (m < 60) "$m dakika" else if (m % 60 == 0) "${m / 60} saat" else "${m / 60} saat ${m % 60} dakika")
                    }
                }
            }
        },
        confirmButton = {
            if (active) TextButton(onClick = { onPick(0) }) { Text("Zamanlayıcıyı kapat") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}

@Composable
private fun AlarmDialog(
    current: AlarmSettings,
    playingStation: Station?,
    onSave: (AlarmSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(current.enabled || current.station == null) }
    var hour by remember { mutableStateOf(current.hour) }
    var minute by remember { mutableStateOf(current.minute) }
    var station by remember { mutableStateOf(current.station ?: playingStation) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Radyo alarmı") },
        text = {
            Column {
                Text("Her gün seçtiğiniz saatte istasyon çalmaya başlar.")
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Alarm açık", Modifier.weight(1f))
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        TimePickerDialog(context, { _, h, m -> hour = h; minute = m }, hour, minute, true).show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("%02d:%02d".format(hour, minute), fontSize = 28.sp, fontFamily = FontFamily.Monospace)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "İstasyon: " + (station?.name ?: "önce bir istasyon çalın"),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (playingStation != null && playingStation.id != station?.id) {
                    TextButton(onClick = { station = playingStation }) {
                        Text("Şu an seçili istasyonu kullan: ${playingStation.name}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = station != null || !enabled,
                onClick = { onSave(AlarmSettings(enabled && station != null, hour, minute, station)) },
            ) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}
