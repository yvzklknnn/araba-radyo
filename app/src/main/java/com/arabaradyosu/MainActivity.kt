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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import com.arabaradyosu.ui.MainViewModel
import com.arabaradyosu.ui.RadioScreen

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = AppColors) {
                val notifPermission = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { }
                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= 33) {
                        notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                Scaffold(containerColor = AppColors.background) { padding ->
                    RadioScreen(vm, padding)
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
