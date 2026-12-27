package com.arabaradyosu.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    val theme: Int = 0,
    val showWeather: Boolean = true,
    val showClock: Boolean = true,
    val showRates: Boolean = true,
    val showNews: Boolean = true,
    val showDial: Boolean = true,
    val showHome: Boolean = true,
    val showWaves: Boolean = true,
    val autoPlayOnOpen: Boolean = true,
    val autoPlayOnBoot: Boolean = true,
    val youtubeKey: String = "",
)

/** Ayarlar sekmesindeki seçimler. Cihazda saklanır, tüm ekranlar aynı akıştan okur. */
object SettingsStore {
    private const val P = "set_"
    private var flow: MutableStateFlow<AppSettings>? = null

    fun get(context: Context): StateFlow<AppSettings> {
        flow?.let { return it.asStateFlow() }
        val f = MutableStateFlow(load(context.applicationContext))
        flow = f
        return f.asStateFlow()
    }

    fun current(context: Context): AppSettings = flow?.value ?: load(context.applicationContext)

    fun update(context: Context, change: (AppSettings) -> AppSettings) {
        val app = context.applicationContext
        get(app)
        val f = flow ?: return
        val next = change(f.value)
        f.value = next
        save(app, next)
    }

    private fun load(c: Context): AppSettings {
        val p = c.getSharedPreferences(Prefs.NAME, Context.MODE_PRIVATE)
        val d = AppSettings()
        return AppSettings(
            theme = p.getInt(P + "theme", d.theme),
            showWeather = p.getBoolean(P + "weather", d.showWeather),
            showClock = p.getBoolean(P + "clock", d.showClock),
            showRates = p.getBoolean(P + "rates", d.showRates),
            showNews = p.getBoolean(P + "news", d.showNews),
            showDial = p.getBoolean(P + "dial", d.showDial),
            showHome = p.getBoolean(P + "home", d.showHome),
            showWaves = p.getBoolean(P + "waves", d.showWaves),
            autoPlayOnOpen = p.getBoolean(P + "autoplay_open", d.autoPlayOnOpen),
            autoPlayOnBoot = p.getBoolean(P + "autoplay_boot", d.autoPlayOnBoot),
            youtubeKey = p.getString(P + "yt_key", "").orEmpty(),
        )
    }

    private fun save(c: Context, s: AppSettings) {
        c.getSharedPreferences(Prefs.NAME, Context.MODE_PRIVATE).edit()
            .putInt(P + "theme", s.theme)
            .putBoolean(P + "weather", s.showWeather)
            .putBoolean(P + "clock", s.showClock)
            .putBoolean(P + "rates", s.showRates)
            .putBoolean(P + "news", s.showNews)
            .putBoolean(P + "dial", s.showDial)
            .putBoolean(P + "home", s.showHome)
            .putBoolean(P + "waves", s.showWaves)
            .putBoolean(P + "autoplay_open", s.autoPlayOnOpen)
            .putBoolean(P + "autoplay_boot", s.autoPlayOnBoot)
            .putString(P + "yt_key", s.youtubeKey)
            .apply()
    }
}
