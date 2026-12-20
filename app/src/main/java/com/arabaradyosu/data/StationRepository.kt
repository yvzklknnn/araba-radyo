package com.arabaradyosu.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * İstasyon listesi herkese açık Radio Browser veritabanından (radio-browser.info) gelir.
 * Favoriler ve son çalınan istasyon cihazda saklanır.
 */
class StationRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences(Prefs.NAME, Context.MODE_PRIVATE)
    private val cacheFile = File(context.filesDir, "stations.json")

    fun favorites(): List<Station> = Station.listFromJson(prefs.getString(KEY_FAVORITES, null))

    fun saveFavorites(list: List<Station>) {
        prefs.edit().putString(KEY_FAVORITES, Station.listToJson(list)).apply()
    }

    fun lastStation(): Station? =
        prefs.getString(KEY_LAST, null)?.let { runCatching { Station.fromJson(org.json.JSONObject(it)) }.getOrNull() }

    fun saveLast(station: Station) {
        prefs.edit().putString(KEY_LAST, station.toJson().toString()).apply()
    }

    fun cachedStations(): List<Station> =
        if (cacheFile.exists()) Station.listFromJson(runCatching { cacheFile.readText() }.getOrNull()) else emptyList()

    suspend fun fetchTurkishStations(): List<Station> = withContext(Dispatchers.IO) {
        var lastError: Exception? = null
        for (host in HOSTS.shuffled()) {
            try {
                val list = download(host)
                if (list.isNotEmpty()) {
                    runCatching { cacheFile.writeText(Station.listToJson(list)) }
                    return@withContext list
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IOException("Boş liste")
    }

    private fun download(host: String): List<Station> {
        val url = URL(
            "https://$host/json/stations/bycountrycodeexact/TR" +
                "?hidebroken=true&order=clickcount&reverse=true&limit=800"
        )
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", "ArabaRadyosu/1.0")
        }
        try {
            if (conn.responseCode != 200) throw IOException("HTTP ${conn.responseCode}")
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            return parse(text)
        } finally {
            conn.disconnect()
        }
    }

    private fun parse(text: String): List<Station> {
        val arr = JSONArray(text)
        val out = ArrayList<Station>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val streamUrl = o.optString("url_resolved").ifBlank { o.optString("url") }.trim()
            val name = o.optString("name").trim()
            if (streamUrl.isEmpty() || name.isEmpty()) continue
            out += Station(
                id = o.optString("stationuuid"),
                name = name,
                url = streamUrl,
                favicon = o.optString("favicon").trim(),
                tags = o.optString("tags"),
                bitrate = o.optInt("bitrate"),
                codec = o.optString("codec"),
            )
        }
        return out.distinctBy { it.name.lowercase() }
    }

    companion object {
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_LAST = "last_station"
        private val HOSTS = listOf(
            "de1.api.radio-browser.info",
            "de2.api.radio-browser.info",
            "fi1.api.radio-browser.info",
            "nl1.api.radio-browser.info",
            "at1.api.radio-browser.info",
        )
    }
}

object Prefs {
    const val NAME = "araba_radyosu"
    private const val KEY_SLEEP_END = "sleep_end"

    fun sleepEnd(context: Context): Long =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE).getLong(KEY_SLEEP_END, 0L)

    fun setSleepEnd(context: Context, value: Long) {
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit().putLong(KEY_SLEEP_END, value).apply()
    }
}
