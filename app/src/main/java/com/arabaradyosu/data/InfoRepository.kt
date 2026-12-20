package com.arabaradyosu.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.text.HtmlCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

data class Weather(val place: String, val tempC: Int, val code: Int, val isDay: Boolean) {
    val emoji: String
        get() = when (code) {
            0 -> if (isDay) "☀️" else "🌙"
            1, 2 -> if (isDay) "⛅" else "☁️"
            3 -> "☁️"
            45, 48 -> "🌫️"
            in 51..67, in 80..82 -> "🌧️"
            in 71..77, 85, 86 -> "❄️"
            in 95..99 -> "⛈️"
            else -> "🌡️"
        }

    val description: String
        get() = when (code) {
            0 -> "Açık"
            1 -> "Az bulutlu"
            2 -> "Parçalı bulutlu"
            3 -> "Kapalı"
            45, 48 -> "Sisli"
            in 51..57 -> "Çisenti"
            in 61..67 -> "Yağmurlu"
            in 71..77 -> "Karlı"
            in 80..82 -> "Sağanak"
            85, 86 -> "Kar sağanağı"
            in 95..99 -> "Gök gürültülü"
            else -> ""
        }
}

data class Quote(val label: String, val value: String, val changePct: Double?)

/** Hava durumu (Open-Meteo), piyasa verileri ve AA gündem başlıkları. */
class InfoRepository(private val context: Context) {

    private val tr = Locale("tr", "TR")

    // ---------------- Hava durumu ----------------

    suspend fun weather(): Weather? = withContext(Dispatchers.IO) {
        val loc = deviceLocation()
        var lat = loc?.latitude
        var lon = loc?.longitude
        var ipCity: String? = null
        if (lat == null || lon == null) {
            // Konum izni yoksa veya GPS bulamazsa: internet bağlantısının konumu.
            val ip = runCatching { JSONObject(Http.get("https://ipwho.is/?lang=tr")) }.getOrNull()
            if (ip != null && ip.optBoolean("success")) {
                lat = ip.optDouble("latitude")
                lon = ip.optDouble("longitude")
                ipCity = ip.optString("city").ifBlank { null }
            }
        }
        if (lat == null || lon == null || lat.isNaN() || lon.isNaN()) return@withContext null

        val la = String.format(Locale.US, "%.4f", lat)
        val lo = String.format(Locale.US, "%.4f", lon)
        val json = JSONObject(
            Http.get("https://api.open-meteo.com/v1/forecast?latitude=$la&longitude=$lo&current=temperature_2m,weather_code,is_day&timezone=auto")
        )
        val cur = json.getJSONObject("current")
        Weather(
            place = placeName(lat, lon) ?: ipCity ?: "",
            tempC = cur.getDouble("temperature_2m").roundToInt(),
            code = cur.optInt("weather_code", -1),
            isDay = cur.optInt("is_day", 1) == 1,
        )
    }

    private fun hasLocationPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    private suspend fun deviceLocation(): Location? {
        if (!hasLocationPermission()) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = runCatching { lm.getProviders(true) }.getOrDefault(emptyList())
        val last = providers
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        if (last != null && System.currentTimeMillis() - last.time < 30 * 60_000L) return last
        if (Build.VERSION.SDK_INT >= 30) {
            for (p in listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)) {
                if (p !in providers) continue
                val fresh = withTimeoutOrNull(15_000L) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        val signal = CancellationSignal()
                        cont.invokeOnCancellation { signal.cancel() }
                        runCatching {
                            lm.getCurrentLocation(p, signal, context.mainExecutor) { cont.resume(it) }
                        }.onFailure { cont.resume(null) }
                    }
                }
                if (fresh != null) return fresh
            }
        }
        return last
    }

    /** "Kadıköy, İstanbul" gibi bir yer adı. */
    @Suppress("DEPRECATION")
    private fun placeName(lat: Double, lon: Double): String? {
        if (Geocoder.isPresent()) {
            val a = runCatching { Geocoder(context, tr).getFromLocation(lat, lon, 1)?.firstOrNull() }.getOrNull()
            if (a != null) {
                val district = a.subAdminArea ?: a.locality ?: a.subLocality
                val city = a.adminArea
                val name = listOfNotNull(district, city).distinct().joinToString(", ")
                if (name.isNotBlank()) return name
            }
        }
        return runCatching {
            val la = String.format(Locale.US, "%.4f", lat)
            val lo = String.format(Locale.US, "%.4f", lon)
            val o = JSONObject(
                Http.get("https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=$la&longitude=$lo&localityLanguage=tr")
            )
            listOf(o.optString("locality"), o.optString("principalSubdivision"))
                .filter { it.isNotBlank() }.distinct().joinToString(", ").ifBlank { null }
        }.getOrNull()
    }

    // ---------------- Piyasalar ----------------

    suspend fun quotes(): List<Quote> = withContext(Dispatchers.IO) {
        val found = HashMap<String, Pair<Double, Double?>>() // etiket -> (değer, % değişim)

        for (url in listOf("https://finans.truncgil.com/v4/today.json", "https://finans.truncgil.com/today.json")) {
            if (found.size == 4) break
            runCatching { parseTruncgil(Http.get(url)) }.getOrNull()?.forEach { (k, v) ->
                if (k !in found) found[k] = v
            }
        }

        // Eksik kalanlar için Yahoo Finance.
        if (DOLAR !in found) yahoo("USDTRY=X")?.let { found[DOLAR] = it }
        if (EURO !in found) yahoo("EURTRY=X")?.let { found[EURO] = it }
        if (BIST !in found) yahoo("XU100.IS")?.let { found[BIST] = it }
        if (GRAM !in found) {
            val ons = yahoo("GC=F")
            val usd = found[DOLAR]?.first
            if (ons != null && usd != null) found[GRAM] = Pair(ons.first * usd / 31.1034768, ons.second)
        }

        listOf(DOLAR, EURO, BIST, GRAM).mapNotNull { label ->
            found[label]?.let { (v, ch) -> Quote(label, format(label, v), ch) }
        }
    }

    private fun format(label: String, v: Double): String {
        val sym = DecimalFormatSymbols(tr)
        return when (label) {
            BIST -> DecimalFormat("#,##0", sym).format(v)
            DOLAR, EURO -> DecimalFormat("#,##0.00##", sym).format(v) + " ₺"
            else -> DecimalFormat("#,##0.00", sym).format(v) + " ₺"
        }
    }

    private fun norm(s: String): String = s.uppercase(tr)
        .replace('Ç', 'C').replace('Ğ', 'G').replace('İ', 'I').replace('I', 'I')
        .replace('Ö', 'O').replace('Ş', 'S').replace('Ü', 'U')
        .filter { it.isLetterOrDigit() }

    private fun parseTruncgil(text: String): Map<String, Pair<Double, Double?>> {
        val root = JSONObject(text)
        val wanted = mapOf(
            DOLAR to setOf("USD", "ABDDOLARI"),
            EURO to setOf("EUR", "EURO"),
            GRAM to setOf("GRA", "GRAMALTIN"),
            BIST to setOf("XU100", "BIST100", "BIST"),
        )
        val out = HashMap<String, Pair<Double, Double?>>()
        // Bazı sürümlerde veriler "Rates" gibi bir alt nesnede durur.
        val containers = mutableListOf(root)
        root.keys().forEach { k -> root.optJSONObject(k)?.let { if (it.length() > 4) containers += it } }
        for (c in containers) {
            c.keys().forEach { key ->
                val n = norm(key)
                val label = wanted.entries.firstOrNull { n in it.value }?.key ?: return@forEach
                if (label in out) return@forEach
                val o = c.optJSONObject(key) ?: return@forEach
                val value = field(o, "SATIS", "SELLING", "SELL", "SON", "LAST", "PRICE", "ALIS", "BUYING")
                    ?.let { parseNum(it) } ?: return@forEach
                val change = field(o, "DEGISIM", "CHANGE", "DEGISIMYUZDE")?.let { parseNum(it) }
                out[label] = Pair(value, change)
            }
        }
        return out
    }

    private fun field(o: JSONObject, vararg names: String): String? {
        val keys = o.keys().asSequence().toList()
        for (name in names) {
            val k = keys.firstOrNull { norm(it) == name } ?: continue
            val v = o.opt(k)?.toString()?.trim()
            if (!v.isNullOrEmpty() && v != "null") return v
        }
        return null
    }

    /** "41,8122", "4.123,45", "%0,12", "41.81" gibi değerleri sayıya çevirir. */
    private fun parseNum(raw: String): Double? {
        var s = raw.filter { it.isDigit() || it == '.' || it == ',' || it == '-' }
        if (s.isEmpty()) return null
        val lastDot = s.lastIndexOf('.')
        val lastComma = s.lastIndexOf(',')
        s = when {
            lastDot >= 0 && lastComma >= 0 ->
                if (lastComma > lastDot) s.replace(".", "").replace(',', '.') else s.replace(",", "")
            lastComma >= 0 -> s.replace(',', '.')
            s.count { it == '.' } > 1 -> s.replace(".", "")
            else -> s
        }
        return s.toDoubleOrNull()
    }

    private fun yahoo(symbol: String): Pair<Double, Double?>? = runCatching {
        val enc = URLEncoder.encode(symbol, "UTF-8")
        val o = JSONObject(Http.get("https://query1.finance.yahoo.com/v8/finance/chart/$enc?range=1d&interval=1d"))
        val meta = o.getJSONObject("chart").getJSONArray("result").getJSONObject(0).getJSONObject("meta")
        val price = meta.getDouble("regularMarketPrice")
        val prev = meta.optDouble("chartPreviousClose", meta.optDouble("previousClose", Double.NaN))
        val change = if (prev.isNaN() || prev == 0.0) null else (price - prev) / prev * 100
        Pair(price, change)
    }.getOrNull()

    // ---------------- Haberler ----------------

    suspend fun headlines(): List<String> = withContext(Dispatchers.IO) {
        var lastError: Exception? = null
        for (url in NEWS_SOURCES) {
            try {
                val titles = parseFeedTitles(Http.get(url))
                    .map { it.removeSuffix(" - Anadolu Ajansı").removeSuffix(" - AA").trim() }
                    .filter { it.length > 8 }
                    .distinct()
                    .take(25)
                if (titles.isNotEmpty()) return@withContext titles
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IOException("Haber bulunamadı")
    }

    /** RSS/Atom başlıklarını hoşgörülü biçimde okur (bozuk XML'de de çalışır). */
    private fun parseFeedTitles(xml: String): List<String> {
        val itemRe = Regex("<(item|entry)\\b[^>]*>(.*?)</\\1>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val titleRe = Regex("<title\\b[^>]*>(.*?)</title>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        return itemRe.findAll(xml).mapNotNull { m ->
            val raw = titleRe.find(m.groupValues[2])?.groupValues?.get(1) ?: return@mapNotNull null
            val noCdata = raw.replace("<![CDATA[", "").replace("]]>", "")
            HtmlCompat.fromHtml(noCdata, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
                .replace(Regex("\\s+"), " ").trim()
                .ifEmpty { null }
        }.toList()
    }

    companion object {
        const val DOLAR = "DOLAR"
        const val EURO = "EURO"
        const val BIST = "BIST 100"
        const val GRAM = "GRAM ALTIN"

        private val NEWS_SOURCES = listOf(
            "https://www.aa.com.tr/tr/rss/default?cat=guncel",
            "https://www.aa.com.tr/tr/rss/default?cat=gundem",
            "https://www.aa.com.tr/tr/rss/default?cat=live",
            // Yedek: Google Haberler üzerinden yalnızca AA başlıkları
            "https://news.google.com/rss/search?q=site:aa.com.tr&hl=tr&gl=TR&ceid=TR:tr",
        )
    }
}

object Http {
    fun get(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 13; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36",
            )
            setRequestProperty("Accept", "application/rss+xml, application/xml, text/xml, application/json, */*")
            setRequestProperty("Accept-Language", "tr-TR,tr;q=0.9")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
