package com.example.media

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class SponsorSegment(
    val startTimeSec: Double,
    val endTimeSec: Double,
    val category: String
)

data class DislikeStats(
    val likes: Long,
    val dislikes: Long,
    val rating: Double
)

class YouTubeModApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun fetchSponsorSegments(videoId: String): List<SponsorSegment> = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext emptyList()
        runCatching {
            val categoriesJson = URLEncoder.encode(
                "[\"sponsor\",\"selfpromo\",\"intro\",\"outro\",\"interaction\"]",
                "UTF-8"
            )
            val url = "https://sponsor.ajay.app/api/skipSegments?videoID=$videoId&categories=$categoriesJson"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "StreamixModAndroid/1.0")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return@withContext emptyList()
                val arr = JSONArray(body)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val segment = obj.optJSONArray("segment") ?: continue
                        if (segment.length() >= 2) {
                            val start = segment.optDouble(0, -1.0)
                            val end = segment.optDouble(1, -1.0)
                            val category = obj.optString("category", "sponsor")
                            if (start >= 0.0 && end > start) {
                                add(SponsorSegment(start, end, category))
                            }
                        }
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun fetchDislikeStats(videoId: String): DislikeStats? = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext null
        runCatching {
            val url = "https://returnyoutubedislikeapi.com/votes?videoId=$videoId"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "StreamixModAndroid/1.0")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return@withContext null
                val json = JSONObject(body)
                DislikeStats(
                    likes = json.optLong("likes", 0L),
                    dislikes = json.optLong("dislikes", 0L),
                    rating = json.optDouble("rating", 0.0)
                )
            }
        }.getOrNull()
    }
}
