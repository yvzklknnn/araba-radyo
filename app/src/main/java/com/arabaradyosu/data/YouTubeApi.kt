package com.arabaradyosu.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.text.HtmlCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

data class YtVideo(val id: String, val title: String, val channel: String, val thumb: String)

/** YouTube Data API v3 ile şarkı arama (resmi API; kullanıcının kendi anahtarıyla). */
object YouTubeApi {

    suspend fun search(context: Context, apiKey: String, query: String): List<YtVideo> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(query, "UTF-8")
        val k = URLEncoder.encode(apiKey.trim(), "UTF-8")
        val url = URL(
            "https://www.googleapis.com/youtube/v3/search?part=snippet&type=video&videoEmbeddable=true" +
                "&maxResults=25&regionCode=TR&relevanceLanguage=tr&q=$q&key=$k"
        )
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            // Anahtar "Android uygulamaları" ile kısıtlandıysa Google bu iki başlığı ister.
            setRequestProperty("X-Android-Package", context.packageName)
            signingSha1(context)?.let { setRequestProperty("X-Android-Cert", it) }
        }
        try {
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IOException(errorMessage(code, body))
            val items = JSONObject(body).optJSONArray("items") ?: return@withContext emptyList()
            (0 until items.length()).mapNotNull { i ->
                val it = items.getJSONObject(i)
                val id = it.optJSONObject("id")?.optString("videoId").orEmpty()
                val sn = it.optJSONObject("snippet") ?: return@mapNotNull null
                if (id.isEmpty()) return@mapNotNull null
                val th = sn.optJSONObject("thumbnails")
                YtVideo(
                    id = id,
                    title = decode(sn.optString("title")),
                    channel = decode(sn.optString("channelTitle")),
                    thumb = (th?.optJSONObject("medium") ?: th?.optJSONObject("default"))?.optString("url").orEmpty(),
                )
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun decode(s: String) = HtmlCompat.fromHtml(s, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()

    private fun errorMessage(code: Int, body: String): String {
        val reason = runCatching {
            JSONObject(body).getJSONObject("error").getJSONArray("errors").getJSONObject(0).optString("reason")
        }.getOrNull().orEmpty()
        return when {
            reason.contains("quota", true) -> "Bugünkü YouTube arama hakkı doldu. Yarın tekrar deneyin."
            reason.contains("keyInvalid", true) || code == 400 -> "YouTube API anahtarı geçersiz. Ayarlardan kontrol edin."
            code == 403 -> "YouTube anahtarı bu uygulamaya izin vermiyor (kısıtlamaları kontrol edin)."
            else -> "YouTube araması yapılamadı (HTTP $code)."
        }
    }

    @Suppress("DEPRECATION")
    private fun signingSha1(context: Context): String? = runCatching {
        val pm = context.packageManager
        val sigBytes = if (Build.VERSION.SDK_INT >= 28) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        } else {
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures?.firstOrNull()?.toByteArray()
        } ?: return null
        MessageDigest.getInstance("SHA-1").digest(sigBytes).joinToString("") { "%02X".format(it) }
    }.getOrNull()
}
