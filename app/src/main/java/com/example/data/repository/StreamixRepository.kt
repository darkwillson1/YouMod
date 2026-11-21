package com.example.data.repository

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.CatalogSeed
import com.example.data.local.CommentEntity
import com.example.data.local.DownloadRecordEntity
import com.example.data.local.DownloadStatus
import com.example.data.local.ModBookmarkEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.VideoDao
import com.example.data.local.VideoEntity
import com.example.data.local.VideoWithDownload
import com.example.data.network.NetworkMonitor
import com.example.data.preferences.ModSettings
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.media.DislikeStats
import com.example.media.MediaEngine
import com.example.media.PlayerSnapshot
import com.example.media.ResolvedVideoDownload
import com.example.media.SponsorSegment
import com.example.media.YouTubeModApiClient
import com.example.media.YouTubeStreamResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class ModVideoIntel(
    val videoId: String,
    val sponsorSegments: List<SponsorSegment>,
    val dislikeStats: DislikeStats?
)

class StreamixRepository(
    private val videoDao: VideoDao,
    private val mediaEngine: MediaEngine,
    private val preferencesRepository: UserPreferencesRepository,
    private val networkMonitor: NetworkMonitor
) {
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val modApiClient = YouTubeModApiClient()
    private val streamResolver = YouTubeStreamResolver()
    private val thumbClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    val preferences: Flow<UserPreferences> = preferencesRepository.preferences
    val isNetworkConnected: StateFlow<Boolean> = networkMonitor.isNetworkConnected
    val playerSnapshot: StateFlow<PlayerSnapshot> = mediaEngine.playerSnapshot

    val videos: Flow<List<VideoWithDownload>> = combine(
        videoDao.observeAllVideos(),
        mediaEngine.downloadRecords
    ) { dbVideos, liveDownloads ->
        dbVideos.map { item ->
            val live = liveDownloads[item.video.id]
            if (live != null) {
                item.copy(downloadRecord = live)
            } else {
                item
            }
        }
    }

    val searchHistory: Flow<List<SearchHistoryEntity>> = videoDao.observeSearchHistory()
    val modBookmarks: Flow<List<ModBookmarkEntity>> = videoDao.observeModBookmarks()

    init {
        mediaEngine.attachRoomCallbacks(
            onUpdated = { record ->
                repoScope.launch {
                    if (record.status == DownloadStatus.NOT_DOWNLOADED) {
                        videoDao.deleteDownloadRecord(record.videoId)
                    } else {
                        videoDao.upsertDownloadRecord(record)
                    }
                }
            },
            onRemoved = { videoId ->
                repoScope.launch {
                    videoDao.deleteDownloadRecord(videoId)
                }
            }
        )

        repoScope.launch {
            combine(preferences, isNetworkConnected) { prefs, connected ->
                prefs.offlineModeEnabled || !connected
            }.collect { shouldBlockUpstream ->
                mediaEngine.setOfflineMode(shouldBlockUpstream)
            }
        }
    }

    suspend fun ensureSeeded() {
        if (videoDao.getVideoCount() == 0) {
            videoDao.insertVideos(CatalogSeed.videos)
        }
        if (videoDao.getCommentsCount() == 0) {
            videoDao.insertComments(CatalogSeed.initialComments)
        }
        mediaEngine.snapshotAllDownloads().forEach { record ->
            if (record.status != DownloadStatus.NOT_DOWNLOADED) {
                videoDao.upsertDownloadRecord(record)
            }
        }
    }

    suspend fun fetchModVideoIntel(videoId: String): ModVideoIntel = coroutineScope {
        val sponsorDeferred = async { modApiClient.fetchSponsorSegments(videoId) }
        val dislikeDeferred = async { modApiClient.fetchDislikeStats(videoId) }
        ModVideoIntel(
            videoId = videoId,
            sponsorSegments = sponsorDeferred.await(),
            dislikeStats = dislikeDeferred.await()
        )
    }

    suspend fun saveModBookmark(videoId: String, title: String, watchUrl: String) {
        val cleanTitle = title.replace(" - YouTube", "").trim().ifBlank { "YouTube Video ($videoId)" }
        videoDao.upsertModBookmark(
            ModBookmarkEntity(
                videoId = videoId,
                title = cleanTitle,
                watchUrl = watchUrl,
                thumbnailUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                savedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteModBookmark(videoId: String) {
        videoDao.deleteModBookmark(videoId)
    }

    suspend fun addCustomStream(title: String, streamUrl: String) {
        val cleanUrl = streamUrl.trim()
        val cleanTitle = title.trim().ifBlank { "Custom Stream" }
        val id = "custom_${System.currentTimeMillis()}"
        videoDao.upsertVideo(
            VideoEntity(
                id = id,
                title = cleanTitle,
                description = "User-added direct video stream ($cleanUrl).",
                channelName = "Custom Stream",
                channelHandle = "@custom_stream",
                channelAvatarColor = 0xFF00E5FF,
                channelSubscribers = "Local",
                category = "Tech & Dev",
                streamUrl = cleanUrl,
                thumbnailUrl = "",
                durationSeconds = 0,
                viewsCountText = "Custom URL",
                publishedAgo = "Just added",
                estimatedSizeMb = 25
            )
        )
    }

    fun observeVideo(videoId: String): Flow<VideoWithDownload?> = combine(
        videoDao.observeVideo(videoId),
        mediaEngine.downloadRecords
    ) { item, liveDownloads ->
        item?.let {
            val live = liveDownloads[it.video.id]
            if (live != null) it.copy(downloadRecord = live) else it
        }
    }

    fun observeComments(videoId: String): Flow<List<CommentEntity>> =
        videoDao.observeCommentsForVideo(videoId)

    suspend fun toggleLike(videoId: String) {
        val current = videoDao.getVideoById(videoId) ?: return
        val nextLiked = !current.isLiked
        val nextCount = (current.likesCount + if (nextLiked) 1 else -1).coerceAtLeast(0)
        videoDao.updateLike(videoId, nextLiked, nextCount)
    }

    suspend fun toggleWatchLater(videoId: String) {
        val current = videoDao.getVideoById(videoId) ?: return
        videoDao.updateWatchLater(videoId, !current.isWatchLater)
    }

    suspend fun toggleChannelSubscribe(channelHandle: String, currentlySubscribed: Boolean) {
        videoDao.updateChannelSubscription(channelHandle, !currentlySubscribed)
    }

    suspend fun recordWatchPosition(videoId: String, positionMs: Long) {
        videoDao.updateWatchProgress(videoId, positionMs, System.currentTimeMillis())
    }

    suspend fun postComment(videoId: String, body: String) {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return
        videoDao.insertComment(
            CommentEntity(
                videoId = videoId,
                authorName = "You",
                authorHandle = "@viewer",
                body = trimmed,
                likesCount = 1,
                createdAgo = "Just now",
                isUserComment = true,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun saveSearchQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            videoDao.upsertSearchQuery(SearchHistoryEntity(trimmed, System.currentTimeMillis()))
        }
    }

    suspend fun deleteSearchQuery(query: String) {
        videoDao.deleteSearchQuery(query)
    }

    suspend fun clearSearchHistory() {
        videoDao.clearSearchHistory()
    }

    suspend fun startDownload(videoId: String) {
        val video = videoDao.getVideoById(videoId) ?: return
        videoDao.upsertDownloadRecord(
            DownloadRecordEntity(
                videoId = videoId,
                status = DownloadStatus.QUEUED,
                progressPercent = 0f,
                bytesDownloaded = 0L,
                totalBytes = video.estimatedSizeMb.toLong() * 1024L * 1024L
            )
        )
        mediaEngine.enqueueDownload(videoId, video.streamUrl)
    }

    suspend fun downloadYouTubeVideo(
        youtubeId: String,
        fallbackTitle: String = "",
        liveInfoJson: String = "",
        cookies: String = "",
        userAgent: String = ""
    ): Result<ResolvedVideoDownload> {
        val result = streamResolver.resolveYouTubeVideo(
            youtubeId = youtubeId,
            fallbackTitle = fallbackTitle,
            liveWebViewJson = liveInfoJson,
            webViewCookies = cookies,
            webViewUserAgent = userAgent
        )
        result.onSuccess { resolved ->
            enqueueResolvedDownload(resolved)
        }
        return result
    }

    suspend fun downloadByUrl(
        rawUrl: String,
        customTitle: String = "",
        cookies: String = "",
        userAgent: String = ""
    ): Result<ResolvedVideoDownload> {
        val ytId = com.example.media.YouTubeModScripts.extractVideoId(rawUrl)
        val result = if (ytId != null) {
            streamResolver.resolveYouTubeVideo(
                youtubeId = ytId,
                fallbackTitle = customTitle,
                liveWebViewJson = "",
                webViewCookies = cookies,
                webViewUserAgent = userAgent
            )
        } else {
            streamResolver.resolveDirectUrl(rawUrl, customTitle)
        }
        result.onSuccess { resolved ->
            enqueueResolvedDownload(resolved)
        }
        return result
    }

    suspend fun importLocalVideoToVault(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val id = "local_${System.currentTimeMillis()}"
            val destFile = mediaEngine.getLocalVideoFile(id)
            var displayName = "Video importado"
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val raw = cursor.getString(idx).orEmpty()
                        if (raw.isNotBlank()) {
                            displayName = raw.replace(Regex("\\.[a-zA-Z0-9]{2,5}$"), "")
                        }
                    }
                }
            }

            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: throw IllegalStateException("No se pudo leer el video seleccionado")

            if (!destFile.exists() || destFile.length() == 0L) {
                throw IllegalStateException("El archivo de video está vacío")
            }

            val durationSec = runCatching {
                val mmr = MediaMetadataRetriever()
                mmr.setDataSource(destFile.absolutePath)
                val ms = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                mmr.release()
                (ms / 1000L).toInt()
            }.getOrDefault(0)

            val entity = VideoEntity(
                id = id,
                title = displayName,
                description = "Video importado del dispositivo para reproducción sin internet.",
                channelName = "Archivo Local",
                channelHandle = "@local",
                channelAvatarColor = 0xFF00E5FF,
                channelSubscribers = "Offline",
                category = "Offline",
                streamUrl = Uri.fromFile(destFile).toString(),
                thumbnailUrl = "",
                durationSeconds = durationSec,
                viewsCountText = "Offline",
                publishedAgo = "Importado",
                estimatedSizeMb = ((destFile.length() / (1024L * 1024L)).toInt()).coerceAtLeast(1)
            )
            videoDao.upsertVideo(entity)
            mediaEngine.registerCompletedLocalFile(id, destFile.length())
            displayName
        }
    }

    private suspend fun enqueueResolvedDownload(resolved: ResolvedVideoDownload) {
        val localThumb = cacheThumbnailLocally(resolved.videoId, resolved.thumbnailUrl)
        val estMb = ((resolved.estimatedBytes / (1024L * 1024L)).toInt()).coerceAtLeast(1)
        val entity = VideoEntity(
            id = resolved.videoId,
            title = resolved.title,
            description = resolved.description,
            channelName = resolved.channelName,
            channelHandle = resolved.channelHandle,
            channelAvatarColor = 0xFFFF2E4C,
            channelSubscribers = "Offline",
            category = "Offline",
            streamUrl = resolved.streamUrl,
            thumbnailUrl = localThumb,
            durationSeconds = resolved.durationSeconds,
            viewsCountText = "Offline",
            publishedAgo = "Descargado",
            estimatedSizeMb = estMb
        )
        videoDao.upsertVideo(entity)
        videoDao.upsertDownloadRecord(
            DownloadRecordEntity(
                videoId = resolved.videoId,
                status = DownloadStatus.QUEUED,
                progressPercent = 0f,
                bytesDownloaded = 0L,
                totalBytes = resolved.estimatedBytes
            )
        )
        mediaEngine.enqueueFileDownload(
            videoId = resolved.videoId,
            streamUrl = resolved.streamUrl,
            audioStreamUrl = resolved.audioStreamUrl,
            userAgent = resolved.userAgent,
            headers = resolved.headers,
            expectedBytes = resolved.estimatedBytes
        )
    }

    private suspend fun cacheThumbnailLocally(videoId: String, remoteUrl: String): String = withContext(Dispatchers.IO) {
        if (remoteUrl.isBlank()) return@withContext ""
        val thumbFile = mediaEngine.getLocalThumbFile(videoId)
        val ok = runCatching {
            val req = Request.Builder().url(remoteUrl).build()
            thumbClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching false
                val bytes = resp.body?.bytes() ?: return@runCatching false
                if (bytes.isEmpty()) return@runCatching false
                thumbFile.writeBytes(bytes)
                true
            }
        }.getOrDefault(false)
        if (ok && thumbFile.exists()) Uri.fromFile(thumbFile).toString() else remoteUrl
    }

    fun pauseDownload(videoId: String) = mediaEngine.pauseDownload(videoId)

    fun resumeDownload(videoId: String) = mediaEngine.resumeDownload(videoId)

    suspend fun removeDownload(videoId: String) {
        mediaEngine.removeDownload(videoId)
        videoDao.deleteDownloadRecord(videoId)
    }

    suspend fun clearAllDownloads() {
        mediaEngine.removeAllDownloads()
        videoDao.clearAllDownloadRecords()
    }

    fun getCacheBytesUsed(): Long = mediaEngine.getCacheBytesUsed()

    suspend fun setOfflineModeEnabled(enabled: Boolean) {
        preferencesRepository.setOfflineModeEnabled(enabled)
    }

    suspend fun setAutoplayNext(enabled: Boolean) {
        preferencesRepository.setAutoplayNext(enabled)
    }

    suspend fun setPreferredSpeed(speed: Float) {
        preferencesRepository.setPreferredSpeed(speed)
        mediaEngine.setPlaybackSpeed(speed)
    }

    suspend fun updateModSettings(transform: (ModSettings) -> ModSettings) {
        preferencesRepository.updateModSettings(transform)
    }

    suspend fun setBackgroundPreset(preset: com.example.data.preferences.AppBackgroundPreset) {
        preferencesRepository.setBackgroundPreset(preset)
    }

    suspend fun setCustomBackgroundImage(path: String?) {
        preferencesRepository.setCustomBackgroundImage(path)
    }

    suspend fun setCustomBackgroundVideo(path: String?) {
        preferencesRepository.setCustomBackgroundVideo(path)
    }

    suspend fun setBackgroundDimAlpha(alpha: Float) {
        preferencesRepository.setBackgroundDimAlpha(alpha)
    }

    suspend fun updateUserProfile(name: String, handle: String, bio: String) {
        preferencesRepository.updateUserProfile(name, handle, bio)
    }

    suspend fun setProfileAvatarPath(path: String?) {
        preferencesRepository.setProfileAvatarPath(path)
    }

    suspend fun setCustomLogo(path: String?, brandName: String, brandNameColorHex: Long?) {
        preferencesRepository.setCustomLogo(path, brandName, brandNameColorHex)
    }

    suspend fun setCustomBrandNameColor(colorHex: Long?) {
        preferencesRepository.setCustomBrandNameColor(colorHex)
    }

    suspend fun setSearchIconColor(colorHex: Long?) {
        preferencesRepository.setSearchIconColor(colorHex)
    }

    suspend fun clearCustomLogo() {
        preferencesRepository.clearCustomLogo()
    }

    suspend fun saveSyncedYouTubeAccount(
        isSignedIn: Boolean,
        name: String,
        handle: String,
        avatarUrl: String,
        channels: List<com.example.data.preferences.SyncedYouTubeChannel>
    ) {
        preferencesRepository.saveSyncedYouTubeAccount(isSignedIn, name, handle, avatarUrl, channels)
    }

    suspend fun clearSyncedYouTubeAccount() {
        preferencesRepository.clearSyncedYouTubeAccount()
    }

    fun playVideo(video: VideoWithDownload, preferredSpeed: Float) {
        val resumePos = if (video.video.watchPositionMs > 2_000L &&
            video.video.watchPositionMs < (video.video.durationSeconds * 1000L - 4_000L)
        ) {
            video.video.watchPositionMs
        } else {
            0L
        }
        mediaEngine.prepareAndPlay(
            videoId = video.video.id,
            streamUrl = video.video.streamUrl,
            startPositionMs = resumePos,
            speed = preferredSpeed
        )
    }

    fun togglePlayPause() = mediaEngine.togglePlayPause()
    fun pausePlayer() = mediaEngine.pause()
    fun seekTo(positionMs: Long) = mediaEngine.seekTo(positionMs)
    fun seekBy(deltaMs: Long) = mediaEngine.seekBy(deltaMs)
    fun stopPlayer() = mediaEngine.stopAndClear()
    fun getExoPlayer() = mediaEngine.player
}
