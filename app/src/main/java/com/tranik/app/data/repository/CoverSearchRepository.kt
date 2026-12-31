package com.tranik.app.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

/**
 * جست‌وجوی کاور آلبوم از iTunes Search (بدون نیاز به کلید API).
 *
 * آدرس‌های کاور iTunes به شکل `.../100x100bb.jpg` می‌آیند؛ با جایگزینی این
 * بخش، نسخهٔ بزرگ‌تر همان تصویر گرفته می‌شود تا کیفیت کاور روی فایل بالا بماند.
 */
@Singleton
class CoverSearchRepository @Inject constructor() {

    data class CoverHit(
        val trackName: String,
        val artistName: String,
        val collectionName: String,
        val artworkUrl: String
    )

    /** جست‌وجو؛ در صورت نبود شبکه یا جواب خالی، Result.failure با پیام فارسی. */
    suspend fun search(term: String, limit: Int = 8): Result<List<CoverHit>> = withContext(Dispatchers.IO) {
        if (term.isBlank()) return@withContext Result.failure(Exception("برای جست‌وجو حداقل نام خواننده یا آهنگ لازم است"))
        return@withContext try {
            val encoded = URLEncoder.encode(term, "UTF-8")
            val url = URL("https://itunes.apple.com/search?term=$encoded&media=music&entity=song&limit=$limit")
            val json = httpGet(url) ?: return@withContext Result.failure(Exception("سرویس کاور جواب نداد"))
            val items = JSONObject(json).optJSONArray("results")
            if (items == null || items.length() == 0) {
                Result.failure(Exception("کاورشابهی پیدا نشد — عبارت دیگری را امتحان کن"))
            } else {
                val hits = (0 until items.length()).mapNotNull { index ->
                    val item = items.optJSONObject(index) ?: return@mapNotNull null
                    val artwork = item.optString("artworkUrl100")
                    if (artwork.isBlank()) return@mapNotNull null
                    CoverHit(
                        trackName = item.optString("trackName"),
                        artistName = item.optString("artistName"),
                        collectionName = item.optString("collectionName"),
                        artworkUrl = highResolutionUrl(artwork)
                    )
                }.distinctBy { it.artworkUrl }
                if (hits.isEmpty()) Result.failure(Exception("کاورشابهی پیدا نشد")) else Result.success(hits)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** دانلود بایت تصویر. */
    suspend fun fetchImage(artworkUrl: String): Result<ByteArray> = withContext(Dispatchers.IO) {
        try {
            val bytes = httpGetBytes(URL(artworkUrl))
            if (bytes == null || bytes.isEmpty()) {
                Result.failure(Exception("تصویر دانلود نشد"))
            } else {
                Result.success(bytes)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** `100x100bb` → `600x600bb` (نسخهٔ باکیفیت همان تصویر). */
    fun highResolutionUrl(artworkUrl: String, size: Int = 600): String =
        artworkUrl.replace(Regex("""/\d+x\d+bb"""), "/${size}x${size}bb")

    private fun httpGet(url: URL): String? = open(url)?.let { connection ->
        try {
            val code = connection.responseCode
            if (code !in 200..299) return null
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun httpGetBytes(url: URL): ByteArray? = open(url)?.let { connection ->
        try {
            val code = connection.responseCode
            if (code !in 200..299) return null
            connection.inputStream.use { it.readBytes() }
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: URL): HttpURLConnection? = try {
        (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/json, image/*")
        }
    } catch (e: Exception) {
        null
    }
}
