package com.arabaradyosu.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arabaradyosu.data.AppSettings
import com.arabaradyosu.data.SettingsStore

@Composable
fun SettingsPanel() {
    val context = LocalContext.current
    val s by remember { SettingsStore.get(context) }.collectAsStateWithLifecycle()
    val t = LocalRadioTheme.current
    fun set(change: (AppSettings) -> AppSettings) = SettingsStore.update(context, change)
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp)) {
        item { Header("Arayüz") }
        item {
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(RadioThemes) { i, theme ->
                    ThemeCard(theme, selected = s.theme == i) { set { it.copy(theme = i) } }
                }
            }
        }

        item { Header("Ekranda gösterilenler") }
        item { Toggle("Hava durumu ve konum", s.showWeather) { v -> set { it.copy(showWeather = v) } } }
        item { Toggle("Saat ve tarih", s.showClock) { v -> set { it.copy(showClock = v) } } }
        item { Toggle("Kur bilgileri (dolar, euro, BIST, altın)", s.showRates) { v -> set { it.copy(showRates = v) } } }
        item { Toggle("Haber kayan yazısı (AA)", s.showNews) { v -> set { it.copy(showNews = v) } } }
        item { Toggle("Frekans skalası", s.showDial) { v -> set { it.copy(showDial = v) } } }
        item { Toggle("Ana ekran tuşu", s.showHome) { v -> set { it.copy(showHome = v) } } }
        item {
            Toggle(
                "Ekranda ses dalgaları",
                s.showWaves,
                note = "Gerçek dalgalar için Android mikrofon izni ister. Ses kaydedilmez.",
            ) { v ->
                set { it.copy(showWaves = v) }
                if (v && context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    askMic.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }

        item { Header("Çalma") }
        item {
            Toggle("Uygulama açılınca çal", s.autoPlayOnOpen, note = "Son dinlenen istasyon hemen başlar.") { v ->
                set { it.copy(autoPlayOnOpen = v) }
            }
        }
        item {
            Toggle("Araç / T-Box açılınca çal", s.autoPlayOnBoot, note = "Cihaz açılır açılmaz son istasyon başlar.") { v ->
                set { it.copy(autoPlayOnBoot = v) }
            }
        }
        item { Header("YouTube") }
        item {
            var key by remember(s.youtubeKey) { mutableStateOf(s.youtubeKey) }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Text("YouTube Data API anahtarı", color = t.onBg, fontSize = 15.sp)
                Text("Şarkı araması için gerekli. Nasıl alınacağı GitHub'daki README'de.", color = t.onBgDim, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = key,
                        onValueChange = { key = it.trim() },
                        singleLine = true,
                        placeholder = { Text("AIza…") },
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { set { it.copy(youtubeKey = key) } }) { Text("Kaydet") }
                }
            }
        }
        item {
            Text(
                "İpucu: LCD ekrana dokunursanız çalan şarkı ve ses dalgaları tam ekran açılır.",
                color = t.onBgDim,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun Header(text: String) {
    Text(
        text.uppercase(),
        color = LocalRadioTheme.current.accent,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun Toggle(label: String, checked: Boolean, note: String? = null, onChange: (Boolean) -> Unit) {
    val t = LocalRadioTheme.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = t.onBg, fontSize = 15.sp)
            if (note != null) Text(note, color = t.onBgDim, fontSize = 12.sp)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = t.accent),
        )
    }
}

@Composable
private fun ThemeCard(theme: RadioTheme, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .width(116.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(theme.appBg)
            .border(
                if (selected) 3.dp else 1.dp,
                if (selected) theme.accent else Color(0xFF3A3D42),
                RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Küçük önizleme: kasa, LCD ve tuşlar
        Column(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Brush.verticalGradient(theme.face))
                .border(1.5.dp, Brush.verticalGradient(theme.border), RoundedCornerShape(8.dp))
                .padding(6.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(20.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(theme.lcdBg)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text("FM 98.6", color = theme.lcdText, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(Brush.radialGradient(theme.knob)))
                Box(Modifier.size(16.dp).clip(CircleShape).background(theme.accent))
                Box(Modifier.size(12.dp).clip(CircleShape).background(Brush.radialGradient(theme.knob)))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            theme.name,
            color = theme.onBg,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}
