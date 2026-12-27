package com.arabaradyosu.ui

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Uygulamanın görünümünü belirleyen renk takımı. Ayarlardan 5 tanesi seçilebilir. */
data class RadioTheme(
    val name: String,
    val appBg: Color,
    val face: List<Color>,          // radyo kasası (yukarıdan aşağı)
    val border: List<Color>,        // çerçeve
    val lcdBg: Color,
    val lcdText: Color,
    val lcdDim: Color,
    val accent: Color,              // çal tuşu, seçili hafıza, sekme
    val accentDark: Color,
    val accentLight: Color,
    val knob: List<Color>,          // diğer yuvarlak tuşlar
    val knobIcon: Color,
    val preset: List<Color>,        // hafıza tuşları
    val presetText: Color,
    val dial: List<Color>,          // frekans skalası
    val dialInk: Color,
    val needle: Color,
    val bar: List<Color>,           // üst bilgi çubuğu
    val onBg: Color = Color(0xFFECEEF1),
    val onBgDim: Color = Color(0xFFA9AFB8),
)

val RadioThemes = listOf(
    RadioTheme(
        name = "Klasik",
        appBg = Color(0xFF121417),
        face = listOf(Color(0xFF45484E), Color(0xFF26282C), Color(0xFF1C1D20)),
        border = listOf(Color(0xFFC9CED6), Color(0xFF8A9099)),
        lcdBg = Color(0xFF16240F), lcdText = Color(0xFF9CFF57), lcdDim = Color(0xFF5E9A35),
        accent = Color(0xFFFFB300), accentDark = Color(0xFFB57F00), accentLight = Color(0xFFFFD54F),
        knob = listOf(Color(0xFFF1F3F5), Color(0xFFC9CED6), Color(0xFF8A9099)), knobIcon = Color(0xFF1C1D20),
        preset = listOf(Color(0xFFE4E7EB), Color(0xFF9EA4AD)), presetText = Color(0xFF1C1D20),
        dial = listOf(Color(0xFFFFD98A), Color(0xFFF0B544)), dialInk = Color(0xFF3B2A06),
        needle = Color(0xFFFF3B30),
        bar = listOf(Color(0xFF2A2C31), Color(0xFF16171A)),
    ),
    RadioTheme(
        name = "Gece Mavisi",
        appBg = Color(0xFF0B1220),
        face = listOf(Color(0xFF243652), Color(0xFF15223A), Color(0xFF0E182B)),
        border = listOf(Color(0xFFBFD4F2), Color(0xFF6E86A8)),
        lcdBg = Color(0xFF07182B), lcdText = Color(0xFF7FD4FF), lcdDim = Color(0xFF3E86B3),
        accent = Color(0xFF29B6F6), accentDark = Color(0xFF0277BD), accentLight = Color(0xFF81D4FA),
        knob = listOf(Color(0xFFE8F0FA), Color(0xFFB4C6DE), Color(0xFF6E86A8)), knobIcon = Color(0xFF0E182B),
        preset = listOf(Color(0xFFDCE7F5), Color(0xFF93A9C6)), presetText = Color(0xFF0E182B),
        dial = listOf(Color(0xFF9FDBFF), Color(0xFF5AB4E8)), dialInk = Color(0xFF06253D),
        needle = Color(0xFFFF4081),
        bar = listOf(Color(0xFF1A2740), Color(0xFF0B1220)),
    ),
    RadioTheme(
        name = "Ahşap Retro",
        appBg = Color(0xFF1A120B),
        face = listOf(Color(0xFF8A5A33), Color(0xFF63391C), Color(0xFF452612)),
        border = listOf(Color(0xFFE6C36A), Color(0xFF9C7A2E)),
        lcdBg = Color(0xFF241405), lcdText = Color(0xFFFFB347), lcdDim = Color(0xFFB0742A),
        accent = Color(0xFFE6A532), accentDark = Color(0xFF9C6A12), accentLight = Color(0xFFFFD27A),
        knob = listOf(Color(0xFFF7E7BF), Color(0xFFD9B870), Color(0xFF9C7A2E)), knobIcon = Color(0xFF3A220F),
        preset = listOf(Color(0xFFF2E2C0), Color(0xFFC9AE7C)), presetText = Color(0xFF3A220F),
        dial = listOf(Color(0xFFFFE6B0), Color(0xFFF2C272)), dialInk = Color(0xFF4A2C0A),
        needle = Color(0xFFC62828),
        bar = listOf(Color(0xFF3A2614), Color(0xFF1A120B)),
        onBg = Color(0xFFF5EBDD), onBgDim = Color(0xFFC2AE95),
    ),
    RadioTheme(
        name = "Spor Kırmızı",
        appBg = Color(0xFF0D0D0F),
        face = listOf(Color(0xFF2C2C30), Color(0xFF1A1A1D), Color(0xFF111113)),
        border = listOf(Color(0xFFE53935), Color(0xFF7F1D1B)),
        lcdBg = Color(0xFF1E0707), lcdText = Color(0xFFFF5A4F), lcdDim = Color(0xFFA8342D),
        accent = Color(0xFFE53935), accentDark = Color(0xFF8E1B18), accentLight = Color(0xFFFF7A6E),
        knob = listOf(Color(0xFF5A5A60), Color(0xFF38383D), Color(0xFF222225)), knobIcon = Color(0xFFF2F2F2),
        preset = listOf(Color(0xFF45454B), Color(0xFF2A2A2E)), presetText = Color(0xFFF2F2F2),
        dial = listOf(Color(0xFF3A3A3F), Color(0xFF26262A)), dialInk = Color(0xFFFF8A80),
        needle = Color(0xFFFFFFFF),
        bar = listOf(Color(0xFF222225), Color(0xFF0D0D0F)),
    ),
    RadioTheme(
        name = "Modern Sade",
        appBg = Color(0xFF16171A),
        face = listOf(Color(0xFF222428), Color(0xFF222428), Color(0xFF222428)),
        border = listOf(Color(0xFF34363B), Color(0xFF34363B)),
        lcdBg = Color(0xFF2B2D32), lcdText = Color(0xFFFFFFFF), lcdDim = Color(0xFF9FA4AD),
        accent = Color(0xFF1DE9B6), accentDark = Color(0xFF00A383), accentLight = Color(0xFF64FFDA),
        knob = listOf(Color(0xFF3A3D43), Color(0xFF3A3D43), Color(0xFF3A3D43)), knobIcon = Color(0xFFECEEF1),
        preset = listOf(Color(0xFF33363C), Color(0xFF33363C)), presetText = Color(0xFFECEEF1),
        dial = listOf(Color(0xFF2B2D32), Color(0xFF2B2D32)), dialInk = Color(0xFF9FA4AD),
        needle = Color(0xFF1DE9B6),
        bar = listOf(Color(0xFF1C1D21), Color(0xFF16171A)),
    ),
)

val LocalRadioTheme = staticCompositionLocalOf { RadioThemes[0] }
