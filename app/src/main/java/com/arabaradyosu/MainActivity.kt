package com.arabaradyosu

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arabaradyosu.data.SettingsStore
import com.arabaradyosu.ui.LocalRadioTheme
import com.arabaradyosu.ui.RadioThemes
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.arabaradyosu.ui.InfoViewModel
import com.arabaradyosu.ui.NewsTicker
import com.arabaradyosu.ui.TopInfoBar
import com.arabaradyosu.ui.MainViewModel
import com.arabaradyosu.ui.RadioScreen

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()
    private val info: InfoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val settings by remember { SettingsStore.get(this) }.collectAsStateWithLifecycle()
            val theme = RadioThemes.getOrElse(settings.theme) { RadioThemes[0] }
            val colors = AppColors.copy(
                primary = theme.accent,
                background = theme.appBg,
                surface = theme.appBg,
                onBackground = theme.onBg,
                onSurface = theme.onBg,
                onSurfaceVariant = theme.onBgDim,
            )
            CompositionLocalProvider(LocalRadioTheme provides theme) {
            MaterialTheme(colorScheme = colors) {
                val permissions = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) { result ->
                    if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                        result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                    ) info.refreshWeather()
                }
                LaunchedEffect(Unit) {
                    val list = mutableListOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    )
                    if (Build.VERSION.SDK_INT >= 33) list += Manifest.permission.POST_NOTIFICATIONS
                    permissions.launch(list.toTypedArray())
                }
                // Araç ekranları geniş ve alçaktır: yükseklik azsa sıkı düzen.
                val compact = LocalConfiguration.current.screenHeightDp < 520
                Scaffold(containerColor = theme.appBg) { padding ->
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        TopInfoBar(info, compact)
                        Box(Modifier.weight(1f)) {
                            RadioScreen(vm, PaddingValues(0.dp), compact)
                        }
                        NewsTicker(info)
                    }
                }
            }
            }
        }
    }
}

private val AppColors = darkColorScheme(
    primary = Color(0xFFFFB300),
    onPrimary = Color(0xFF1C1D20),
    secondary = Color(0xFFC9CED6),
    background = Color(0xFF121417),
    onBackground = Color(0xFFECEEF1),
    surface = Color(0xFF1C1F24),
    onSurface = Color(0xFFECEEF1),
    surfaceVariant = Color(0xFF2A2D33),
    onSurfaceVariant = Color(0xFFA9AFB8),
)
