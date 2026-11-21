package com.example.media

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ResolvedVideoDownload(
    val videoId: String,
    val title: String,
    val channelName: String,
    val channelHandle: String,
    val description: String,
    val durationSeconds: Int,
    val thumbnailUrl: String,
    val streamUrl: String,
    val audioStreamUrl: String? = null,
    val userAgent: String,
    val headers: Map<String, String> = emptyMap(),
    val estimatedBytes: Long = 0L
)

class YouTubeStreamResolver {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private data class FormatCandidate(
        val url: String,
        val itag: Int,
        val height: Int,
        val bitrate: Long,
        val mimeType: String,
        val hasAudio: Boolean,
        val hasVideo: Boolean,
        val contentLength: Long
    )

    private data class ClientProfile(
        val clientName: String,
        val clientVersion: String,
        val clientIdHeader: String,
        val userAgent: String,
        val deviceMake: String,
        val deviceModel: String,
        val osName: String,
        val osVersion: String,
        val androidSdkVersion: Int? = null,
        val thirdPartyEmbedUrl: String? = null
    )

    private val clientProfiles = listOf(
        ClientProfile(
            clientName = "ANDROID_VR",
            clientVersion = "1.56.21",
            clientIdHeader = "28",
            userAgent = "com.google.android.apps.youtube.vr.oculus/1.56.21 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
            deviceMake = "Oculus",
            deviceModel = "Quest 3",
            osName = "Android",
            osVersion = "12L",
            androidSdkVersion = 32
        ),
        ClientProfile(
            clientName = "IOS",
            clientVersion = "19.29.1",
            clientIdHeader = "5",
            userAgent = "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X;)",
            deviceMake = "Apple",
            deviceModel = "iPhone16,2",
            osName = "iPhone",
            osVersion = "17.5.1.21F90"
        ),
        ClientProfile(
            clientName = "ANDROID",
            clientVersion = "19.29.37",
            clientIdHeader = "3",
            userAgent = "com.google.android.youtube/19.29.37 (Linux; U; Android 14) gzip",
            deviceMake = "Google",
            deviceModel = "Pixel 8",
            osName = "Android",
            osVersion = "14",
            androidSdkVersion = 34
        ),
        ClientProfile(
            clientName = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
            clientVersion = "2.0",
            clientIdHeader = "85",
            userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
            deviceMake = "Generic",
            deviceModel = "SmartTV",
            osName = "Android",
            osVersion = "12",
            thirdPartyEmbedUrl = "https://www.youtube.com/"
        )
    )

    suspend fun resolveYouTubeVideo(
        youtubeId: String,
        fallbackTitle: String = "",
        liveWebViewJson: String = "",
        webViewCookies: String = "",
        webViewUserAgent: String = ""
    ): Result<ResolvedVideoDownload> = withContext(Dispatchers.IO) {
        val cleanId = youtubeId.trim()
        if (cleanId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("ID de video inválido"))
        }

        val thumbUrl = "https://i.ytimg.com/vi/$cleanId/hqdefault.jpg"
        val cleanFallbackTitle = fallbackTitle
            .replace(" - YouTube", "")
            .replace(" - YouMod", "")
            .trim()
            .ifBlank { "Video de YouTube ($cleanId)" }

        var bestTitle = cleanFallbackTitle
        var bestAuthor = "YouTube"
        var bestDescription = "Video guardado en YouMod para ver sin internet."
        var bestDuration = 0

        // 1. Try live WebView extracted streamingData / direct src first (uses active WebView session)
        if (liveWebViewJson.isNotBlank()) {
            val liveParsed = runCatching { JSONObject(liveWebViewJson) }.getOrNull()
            if (liveParsed != null) {
                val t = liveParsed.optString("title").trim()
                val a = liveParsed.optString("author").trim()
                val d = liveParsed.optString("shortDescription").trim()
                val len = liveParsed.optString("lengthSeconds").toIntOrNull() ?: 0
                if (t.isNotBlank()) bestTitle = t
                if (a.isNotBlank()) bestAuthor = a
                if (d.isNotBlank()) bestDescription = d
                if (len > 0) bestDuration = len

                val ua = webViewUserAgent.ifBlank {
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36"
                }
                val headers = buildMap {
                    if (webViewCookies.isNotBlank()) put("Cookie", webViewCookies)
                    put("Referer", "https://m.youtube.com/")
                    put("Origin", "https://m.youtube.com")
                }

                val liveFormats = parseFormatsArray(liveParsed.optJSONArray("formats"), defaultHasAudio = true, defaultHasVideo = true)
                val liveAdaptive = parseFormatsArray(liveParsed.optJSONArray("adaptiveFormats"), defaultHasAudio = false, defaultHasVideo = false)

                pickPlayableStream(
                    formats = liveFormats,
                    adaptive = liveAdaptive,
                    userAgent = ua,
                    headers = headers
                )?.let { chosen ->
                    return@withContext Result.success(
                        ResolvedVideoDownload(
                            videoId = "yt_$cleanId",
                            title = bestTitle,
                            channelName = bestAuthor,
                            channelHandle = toHandle(bestAuthor),
                            description = bestDescription,
                            durationSeconds = bestDuration,
                            thumbnailUrl = thumbUrl,
                            streamUrl = chosen.videoUrl,
                            audioStreamUrl = chosen.audioUrl,
                            userAgent = ua,
                            headers = headers,
                            estimatedBytes = chosen.estimatedBytes
                        )
                    )
                }

                val directSrc = liveParsed.optString("videoSrc").trim()
                if (directSrc.startsWith("https://") && !directSrc.startsWith("blob:")) {
                    val probeLen = probeStreamBytes(directSrc, ua, headers)
                    if (probeLen != null) {
                        return@withContext Result.success(
                            ResolvedVideoDownload(
                                videoId = "yt_$cleanId",
                                title = bestTitle,
                                channelName = bestAuthor,
                                channelHandle = toHandle(bestAuthor),
                                description = bestDescription,
                                durationSeconds = bestDuration,
                                thumbnailUrl = thumbUrl,
                                streamUrl = directSrc,
                                audioStreamUrl = null,
                                userAgent = ua,
                                headers = headers,
                                estimatedBytes = probeLen
                            )
                        )
                    }
                }
            }
        }

        // 2. Query InnerTube player API across resilient client profiles
        for (profile in clientProfiles) {
            val responseJson = fetchInnerTubePlayer(cleanId, profile, webViewCookies) ?: continue
            val details = responseJson.optJSONObject("videoDetails")
            if (details != null) {
                val t = details.optString("title").trim()
                val a = details.optString("author").trim()
                val d = details.optString("shortDescription").trim()
                val len = details.optString("lengthSeconds").toIntOrNull() ?: 0
                if (t.isNotBlank()) bestTitle = t
                if (a.isNotBlank()) bestAuthor = a
                if (d.isNotBlank()) bestDescription = d
                if (len > 0) bestDuration = len
            }

            val streamingData = responseJson.optJSONObject("streamingData") ?: continue
            val formats = parseFormatsArray(
                streamingData.optJSONArray("formats"),
                defaultHasAudio = true,
                defaultHasVideo = true
            )
            val adaptive = parseFormatsArray(
                streamingData.optJSONArray("adaptiveFormats"),
                defaultHasAudio = false,
                defaultHasVideo = false
            )

            val headers = buildMap {
                if (webViewCookies.isNotBlank()) put("Cookie", webViewCookies)
                if (profile.thirdPartyEmbedUrl != null) {
                    put("Referer", "https://www.youtube.com/")
                }
            }

            val chosen = pickPlayableStream(
                formats = formats,
                adaptive = adaptive,
                userAgent = profile.userAgent,
                headers = headers
            )
            if (chosen != null) {
                return@withContext Result.success(
                    ResolvedVideoDownload(
                        videoId = "yt_$cleanId",
                        title = bestTitle,
                        channelName = bestAuthor,
                        channelHandle = toHandle(bestAuthor),
                        description = bestDescription,
                        durationSeconds = bestDuration,
                        thumbnailUrl = thumbUrl,
                        streamUrl = chosen.videoUrl,
                        audioStreamUrl = chosen.audioUrl,
                        userAgent = profile.userAgent,
                        headers = headers,
                        estimatedBytes = chosen.estimatedBytes
                    )
                )
            }
        }

        Result.failure(
            IllegalStateException(
                "YouTube protegió la descarga directa de este video. Prueba otro video o pega un enlace directo MP4."
            )
        )
    }

    suspend fun resolveDirectUrl(
        rawUrl: String,
        customTitle: String = ""
    ): Result<ResolvedVideoDownload> = withContext(Dispatchers.IO) {
        val normalized = normalizeUrl(rawUrl)
        val uri = runCatching { Uri.parse(normalized) }.getOrNull()
        val scheme = uri?.scheme?.lowercase().orEmpty()
        if (scheme != "http" && scheme != "https") {
            return@withContext Result.failure(IllegalArgumentException("Ingresa un enlace http:// o https:// válido"))
        }

        val ytId = YouTubeModScripts.extractVideoId(normalized)
        if (ytId != null) {
            return@withContext resolveYouTubeVideo(youtubeId = ytId, fallbackTitle = customTitle)
        }

        val ua = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36"
        val probeSize = probeStreamBytes(normalized, ua, emptyMap())
            ?: return@withContext Result.failure(
                IllegalStateException("No se pudo acceder al video en esa URL. Verifica que el enlace sea público y directo.")
            )

        val fileSegment = uri?.lastPathSegment
            ?.substringBefore('?')
            ?.replace(Regex("\\.[a-zA-Z0-9]{2,5}$"), "")
            ?.replace('_', ' ')
            ?.replace('-', ' ')
            ?.trim()
            .orEmpty()

        val title = customTitle.trim().ifBlank {
            fileSegment.ifBlank { "Video descargado" }
        }
        val stableHash = normalized.hashCode().toUInt().toString(16)
        Result.success(
            ResolvedVideoDownload(
                videoId = "url_$stableHash",
                title = title,
                channelName = uri?.host?.removePrefix("www.").orEmpty().ifBlank { "Enlace Web" },
                channelHandle = "@web_offline",
                description = "Video descargado desde $normalized",
                durationSeconds = 0,
                thumbnailUrl = "",
                streamUrl = normalized,
                audioStreamUrl = null,
                userAgent = ua,
                headers = emptyMap(),
                estimatedBytes = probeSize
            )
        )
    }

    private data class ChosenStreams(
        val videoUrl: String,
        val audioUrl: String?,
        val estimatedBytes: Long
    )

    private fun pickPlayableStream(
        formats: List<FormatCandidate>,
        adaptive: List<FormatCandidate>,
        userAgent: String,
        headers: Map<String, String>
    ): ChosenStreams? {
        // Prefer progressive MP4 with both video + audio (e.g. itag 22 720p, itag 18 360p)
        val muxedCandidates = formats
            .filter { it.url.startsWith("http") && it.hasVideo && it.hasAudio }
            .sortedWith(
                compareByDescending<FormatCandidate> { it.mimeType.contains("mp4", ignoreCase = true) }
                    .thenByDescending { it.height.coerceAtMost(1080) }
                    .thenByDescending { it.bitrate }
            )

        for (candidate in muxedCandidates) {
            val probed = probeStreamBytes(candidate.url, userAgent, headers)
            if (probed != null) {
                return ChosenStreams(
                    videoUrl = candidate.url,
                    audioUrl = null,
                    estimatedBytes = if (probed > 0L) probed else candidate.contentLength
                )
            }
        }

        // Fallback: pick best H.264/AVC MP4 video + AAC M4A audio for local MediaMuxer merging
        val videoCandidates = adaptive
            .filter {
                it.url.startsWith("http") &&
                    it.hasVideo &&
                    !it.hasAudio &&
                    it.mimeType.contains("video/mp4", ignoreCase = true) &&
                    it.mimeType.contains("avc1", ignoreCase = true) &&
                    it.height <= 1080
            }
            .sortedWith(
                compareByDescending<FormatCandidate> { it.height in 360..720 }
                    .thenByDescending { it.height }
                    .thenByDescending { it.bitrate }
            )

        val audioCandidates = adaptive
            .filter {
                it.url.startsWith("http") &&
                    it.hasAudio &&
                    !it.hasVideo &&
                    it.mimeType.contains("audio/mp4", ignoreCase = true)
            }
            .sortedByDescending { it.bitrate }

        val bestAudio = audioCandidates.firstOrNull {
            probeStreamBytes(it.url, userAgent, headers) != null
        }

        if (bestAudio != null) {
            for (vid in videoCandidates) {
                val vidSize = probeStreamBytes(vid.url, userAgent, headers)
                if (vidSize != null) {
                    val est = (if (vidSize > 0L) vidSize else vid.contentLength) + bestAudio.contentLength
                    return ChosenStreams(
                        videoUrl = vid.url,
                        audioUrl = bestAudio.url,
                        estimatedBytes = est
                    )
                }
            }
        }

        return null
    }

    private fun fetchInnerTubePlayer(
        videoId: String,
        profile: ClientProfile,
        cookies: String
    ): JSONObject? {
        return runCatching {
            val clientObj = JSONObject().apply {
                put("clientName", profile.clientName)
                put("clientVersion", profile.clientVersion)
                put("deviceMake", profile.deviceMake)
                put("deviceModel", profile.deviceModel)
                put("osName", profile.osName)
                put("osVersion", profile.osVersion)
                put("hl", "es")
                put("gl", "US")
                profile.androidSdkVersion?.let { put("androidSdkVersion", it) }
            }
            val contextObj = JSONObject().apply {
                put("client", clientObj)
                if (profile.thirdPartyEmbedUrl != null) {
                    put("thirdParty", JSONObject().put("embedUrl", profile.thirdPartyEmbedUrl))
                }
            }
            val payload = JSONObject().apply {
                put("videoId", videoId)
                put("context", contextObj)
                put("contentCheckOk", true)
                put("racyCheckOk", true)
            }

            val reqBuilder = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("User-Agent", profile.userAgent)
                .header("Content-Type", "application/json")
                .header("X-YouTube-Client-Name", profile.clientIdHeader)
                .header("X-YouTube-Client-Version", profile.clientVersion)
                .header("Origin", "https://www.youtube.com")

            if (cookies.isNotBlank()) {
                reqBuilder.header("Cookie", cookies)
            }

            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@runCatching null
                JSONObject(body)
            }
        }.getOrNull()
    }

    private fun parseFormatsArray(
        arr: JSONArray?,
        defaultHasAudio: Boolean,
        defaultHasVideo: Boolean
    ): List<FormatCandidate> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val url = obj.optString("url").trim()
                if (!url.startsWith("http")) continue
                val mime = obj.optString("mimeType")
                val hasAudio = if (obj.has("audioQuality") || obj.has("audioChannels")) {
                    obj.optString("audioQuality").isNotBlank() || obj.optInt("audioChannels", 0) > 0
                } else {
                    defaultHasAudio || mime.startsWith("audio/", ignoreCase = true)
                }
                val height = obj.optInt("height", 0)
                val hasVideo = height > 0 || defaultHasVideo || mime.startsWith("video/", ignoreCase = true)
                add(
                    FormatCandidate(
                        url = url,
                        itag = obj.optInt("itag", 0),
                        height = height,
                        bitrate = obj.optLong("bitrate", 0L),
                        mimeType = mime,
                        hasAudio = hasAudio,
                        hasVideo = hasVideo,
                        contentLength = obj.optString("contentLength").toLongOrNull() ?: 0L
                    )
                )
            }
        }
    }

    private fun probeStreamBytes(
        url: String,
        userAgent: String,
        headers: Map<String, String>
    ): Long? {
        return runCatching {
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Range", "bytes=0-1023")
            headers.forEach { (k, v) -> builder.header(k, v) }
            client.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val contentRange = resp.header("Content-Range")
                val totalFromRange = contentRange
                    ?.substringAfter('/', "")
                    ?.trim()
                    ?.toLongOrNull()
                val contentLength = resp.header("Content-Length")?.toLongOrNull()
                totalFromRange ?: contentLength ?: 0L
            }
        }.getOrNull()
    }

    private fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    private fun toHandle(author: String): String {
        val slug = author.lowercase()
            .replace(Regex("[^a-z0-9]"), "")
            .take(18)
            .ifBlank { "youtube" }
        return "@$slug"
    }
}
