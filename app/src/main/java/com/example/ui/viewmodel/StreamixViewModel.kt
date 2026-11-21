package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CommentEntity
import com.example.data.local.DownloadStatus
import com.example.data.local.ModBookmarkEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.VideoWithDownload
import com.example.data.preferences.ModSettings
import com.example.data.preferences.SyncedYouTubeChannel
import com.example.data.preferences.UserPreferences
import com.example.data.repository.ModVideoIntel
import com.example.data.repository.StreamixRepository
import com.example.media.PlayerSnapshot
import org.json.JSONArray
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class LibraryTab {
    WATCH_LATER,
    LIKED,
    HISTORY
}

data class ModTelemetryState(
    val currentYouTubeUrl: String = "https://m.youtube.com",
    val currentYouTubeTitle: String = "YouTube",
    val currentYouTubeVideoId: String? = null,
    val currentIntel: ModVideoIntel? = null,
    val adsSkippedCount: Int = 0,
    val promosHiddenCount: Int = 0,
    val sponsorsSkippedCount: Int = 0,
    val isYouTubeSyncing: Boolean = false,
    val isResolvingDownload: Boolean = false,
    val lastModToast: String? = null,
    val pendingOpenUrl: String? = null
)

data class StreamixUiState(
    val isLoading: Boolean = true,
    val allVideos: List<VideoWithDownload> = emptyList(),
    val selectedCategory: String = "All",
    val searchQuery: String = "",
    val searchHistory: List<SearchHistoryEntity> = emptyList(),
    val selectedChannelFilter: String? = null,
    val selectedLibraryTab: LibraryTab = LibraryTab.WATCH_LATER,
    val activeVideoId: String? = null,
    val isFullscreen: Boolean = false,
    val isNetworkConnected: Boolean = true,
    val preferences: UserPreferences = UserPreferences(),
    val cacheBytesUsed: Long = 0L,
    val modBookmarks: List<ModBookmarkEntity> = emptyList(),
    val modTelemetry: ModTelemetryState = ModTelemetryState()
) {
    val isOfflineEffective: Boolean
        get() = preferences.offlineModeEnabled || !isNetworkConnected

    val feedVideos: List<VideoWithDownload>
        get() {
            val base = if (isOfflineEffective) {
                allVideos.filter { it.isDownloaded }
            } else {
                allVideos
            }
            return if (selectedCategory == "All") {
                base
            } else {
                base.filter { it.video.category == selectedCategory }
            }
        }

    val featuredVideo: VideoWithDownload?
        get() = feedVideos.firstOrNull { it.video.isFeatured } ?: feedVideos.firstOrNull()

    val searchResults: List<VideoWithDownload>
        get() {
            val pool = if (isOfflineEffective) allVideos.filter { it.isDownloaded } else allVideos
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) return pool
            return pool.filter {
                it.video.title.lowercase().contains(q) ||
                    it.video.channelName.lowercase().contains(q) ||
                    it.video.category.lowercase().contains(q)
            }
        }

    val downloadedVideos: List<VideoWithDownload>
        get() = allVideos.filter { it.downloadStatus == DownloadStatus.COMPLETED }

    val activeDownloads: List<VideoWithDownload>
        get() = allVideos.filter {
            it.downloadStatus == DownloadStatus.DOWNLOADING ||
                it.downloadStatus == DownloadStatus.QUEUED ||
                it.downloadStatus == DownloadStatus.PAUSED ||
                it.downloadStatus == DownloadStatus.FAILED
        }

    val activeVideo: VideoWithDownload?
        get() = activeVideoId?.let { id -> allVideos.firstOrNull { it.video.id == id } }

    val upNextVideos: List<VideoWithDownload>
        get() {
            val current = activeVideo ?: return emptyList()
            val pool = if (isOfflineEffective) downloadedVideos else allVideos
            return pool.filter { it.video.id != current.video.id }
                .sortedByDescending { it.video.category == current.video.category }
        }

    val activeModsCount: Int
        get() {
            val m = preferences.modSettings
            var c = 0
            if (m.adBlockEnabled) c++
            if (m.sponsorBlockEnabled) c++
            if (m.returnDislikeEnabled) c++
            if (m.hideShortsEnabled) c++
            if (m.hideCommentsEnabled) c++
            if (m.oledThemeEnabled) c++
            if (m.backgroundPlayEnabled) c++
            if (m.forcedSpeed != 1.0f) c++
            if (m.customCssPatch.isNotBlank()) c++
            return c
        }
}

class StreamixViewModel(
    private val repository: StreamixRepository
) : ViewModel() {

    private val selectedCategory = MutableStateFlow("All")
    private val searchQuery = MutableStateFlow("")
    private val selectedChannelFilter = MutableStateFlow<String?>(null)
    private val selectedLibraryTab = MutableStateFlow(LibraryTab.WATCH_LATER)
    private val activeVideoId = MutableStateFlow<String?>(null)
    private val isFullscreen = MutableStateFlow(false)
    private val cacheBytesTick = MutableStateFlow(0L)
    private val modTelemetry = MutableStateFlow(ModTelemetryState())

    val playerSnapshot: StateFlow<PlayerSnapshot> = repository.playerSnapshot

    private val filterParams = combine(
        selectedCategory,
        searchQuery,
        selectedChannelFilter,
        selectedLibraryTab
    ) { category, query, channel, tab ->
        Quad(category, query, channel, tab)
    }

    private val playerParams = combine(
        activeVideoId,
        isFullscreen,
        cacheBytesTick
    ) { videoId, fullscreen, cacheBytes ->
        Triple(videoId, fullscreen, cacheBytes)
    }

    private val baseData = combine(
        repository.videos,
        repository.searchHistory,
        repository.modBookmarks,
        repository.isNetworkConnected,
        repository.preferences
    ) { videos, history, bookmarks, connected, prefs ->
        BaseData(videos, history, bookmarks, connected, prefs)
    }

    val uiState: StateFlow<StreamixUiState> = combine(
        baseData,
        filterParams,
        playerParams,
        modTelemetry
    ) { base, filters, playerMeta, telemetry ->
        StreamixUiState(
            isLoading = false,
            allVideos = base.videos,
            selectedCategory = filters.first,
            searchQuery = filters.second,
            searchHistory = base.history,
            selectedChannelFilter = filters.third,
            selectedLibraryTab = filters.fourth,
            activeVideoId = playerMeta.first,
            isFullscreen = playerMeta.second,
            isNetworkConnected = base.connected,
            preferences = base.prefs,
            cacheBytesUsed = playerMeta.third,
            modBookmarks = base.bookmarks,
            modTelemetry = telemetry
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StreamixUiState()
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeVideoComments: StateFlow<List<CommentEntity>> = activeVideoId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.observeComments(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private var lastHandledEndedVideoId: String? = null

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            cacheBytesTick.value = repository.getCacheBytesUsed()
        }

        viewModelScope.launch {
            while (isActive) {
                delay(2_500L)
                val currentId = activeVideoId.value
                val snap = playerSnapshot.value
                if (currentId != null && snap.isPlaying && snap.currentPositionMs > 0L) {
                    repository.recordWatchPosition(currentId, snap.currentPositionMs)
                }
                cacheBytesTick.value = repository.getCacheBytesUsed()
            }
        }

        viewModelScope.launch {
            playerSnapshot
                .map { it.playbackEnded }
                .distinctUntilChanged()
                .collect { ended ->
                    val currentId = activeVideoId.value
                    val state = uiState.value
                    if (ended &&
                        currentId != null &&
                        lastHandledEndedVideoId != currentId &&
                        state.preferences.autoplayNext
                    ) {
                        lastHandledEndedVideoId = currentId
                        val next = state.upNextVideos.firstOrNull()
                        if (next != null) {
                            openAndPlayVideo(next.video.id)
                        }
                    }
                }
        }
    }

    fun getExoPlayer() = repository.getExoPlayer()

    // --- YouTube Mod Actions ---

    fun onYouTubeLocationChanged(url: String, title: String, videoId: String?) {
        val prevVideoId = modTelemetry.value.currentYouTubeVideoId
        modTelemetry.value = modTelemetry.value.copy(
            currentYouTubeUrl = url,
            currentYouTubeTitle = title.ifBlank { modTelemetry.value.currentYouTubeTitle },
            currentYouTubeVideoId = videoId,
            currentIntel = if (videoId == prevVideoId) modTelemetry.value.currentIntel else null
        )

        if (videoId != null && videoId != prevVideoId) {
            viewModelScope.launch {
                val intel = repository.fetchModVideoIntel(videoId)
                if (modTelemetry.value.currentYouTubeVideoId == videoId) {
                    modTelemetry.value = modTelemetry.value.copy(currentIntel = intel)
                }
            }
        }
    }

    fun recordAdSkipped() {
        modTelemetry.value = modTelemetry.value.copy(
            adsSkippedCount = modTelemetry.value.adsSkippedCount + 1,
            lastModToast = "Anuncio saltado por YouMod"
        )
    }

    fun recordPromosHidden(count: Int) {
        modTelemetry.value = modTelemetry.value.copy(
            promosHiddenCount = modTelemetry.value.promosHiddenCount + count
        )
    }

    fun recordSponsorSkipped(category: String) {
        modTelemetry.value = modTelemetry.value.copy(
            sponsorsSkippedCount = modTelemetry.value.sponsorsSkippedCount + 1,
            lastModToast = "SponsorBlock: segmento \"$category\" saltado"
        )
    }

    fun consumeModToast() {
        modTelemetry.value = modTelemetry.value.copy(lastModToast = null)
    }

    fun beginYouTubeSync() {
        modTelemetry.value = modTelemetry.value.copy(isYouTubeSyncing = true)
    }

    fun onYouTubeAccountSync(
        isSignedIn: Boolean,
        name: String,
        handle: String,
        avatarUrl: String,
        channelsJson: String,
        isManualResult: Boolean
    ) {
        val channels = parseSyncedChannels(channelsJson)
        val cleanName = name.trim()
        val cleanHandle = handle.trim()
        val cleanAvatar = avatarUrl.trim()
        val effectiveSignedIn = isSignedIn || cleanHandle.isNotBlank() || cleanAvatar.isNotBlank()

        viewModelScope.launch {
            if (effectiveSignedIn || channels.isNotEmpty()) {
                repository.saveSyncedYouTubeAccount(
                    isSignedIn = effectiveSignedIn,
                    name = cleanName,
                    handle = cleanHandle,
                    avatarUrl = cleanAvatar,
                    channels = channels
                )
            } else if (isManualResult) {
                repository.clearSyncedYouTubeAccount()
            }
        }

        if (isManualResult) {
            val toastMsg = if (effectiveSignedIn) {
                if (channels.isNotEmpty()) {
                    "Cuenta YouTube sincronizada (${channels.size} canales)"
                } else {
                    "Cuenta YouTube sincronizada"
                }
            } else {
                "Inicia sesión en YouTube para sincronizar tu cuenta"
            }
            modTelemetry.value = modTelemetry.value.copy(
                isYouTubeSyncing = false,
                lastModToast = toastMsg
            )
        }
    }

    fun applySyncedYouTubeToProfile() {
        val prefs = uiState.value.preferences
        val synced = prefs.syncedYouTube
        if (!synced.isSignedIn && synced.accountName.isBlank() && synced.accountHandle.isBlank()) {
            modTelemetry.value = modTelemetry.value.copy(
                lastModToast = "Sincroniza primero una cuenta de YouTube"
            )
            return
        }
        viewModelScope.launch {
            val nextName = synced.accountName.ifBlank { prefs.profileName }
            val nextHandle = synced.accountHandle.ifBlank { prefs.profileHandle }
            repository.updateUserProfile(nextName, nextHandle, prefs.profileBio)
            if (synced.avatarUrl.isNotBlank() && prefs.profileAvatarPath != null) {
                runCatching { java.io.File(prefs.profileAvatarPath).delete() }
                repository.setProfileAvatarPath(null)
            }
            modTelemetry.value = modTelemetry.value.copy(
                lastModToast = "Datos de YouTube aplicados a tu perfil"
            )
        }
    }

    fun signOutYouTubeAccount() {
        viewModelScope.launch {
            repository.clearSyncedYouTubeAccount()
            modTelemetry.value = modTelemetry.value.copy(
                isYouTubeSyncing = false,
                lastModToast = "Sesión de YouTube cerrada"
            )
        }
    }

    private fun parseSyncedChannels(rawJson: String): List<SyncedYouTubeChannel> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val chName = obj.optString("name").trim()
                    val chUrl = obj.optString("url").trim()
                    val chAvatar = obj.optString("avatar").trim()
                    if (chName.isNotBlank() && chUrl.isNotBlank()) {
                        add(SyncedYouTubeChannel(name = chName, url = chUrl, avatarUrl = chAvatar))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun requestOpenYouTubeUrl(url: String) {
        modTelemetry.value = modTelemetry.value.copy(pendingOpenUrl = url)
    }

    fun consumePendingOpenUrl() {
        modTelemetry.value = modTelemetry.value.copy(pendingOpenUrl = null)
    }

    fun updateModSettings(transform: (ModSettings) -> ModSettings) {
        viewModelScope.launch {
            repository.updateModSettings(transform)
        }
    }

    fun cycleForcedSpeed() {
        val speeds = listOf(1.0f, 1.25f, 1.5f, 2.0f, 2.5f, 3.0f)
        val current = uiState.value.preferences.modSettings.forcedSpeed
        val idx = speeds.indexOf(current)
        val next = speeds[(idx + 1) % speeds.size]
        updateModSettings { it.copy(forcedSpeed = next) }
        modTelemetry.value = modTelemetry.value.copy(
            lastModToast = "Velocidad YouMod: ${next}x"
        )
    }

    fun setBackgroundPreset(preset: com.example.data.preferences.AppBackgroundPreset) {
        viewModelScope.launch {
            repository.setBackgroundPreset(preset)
        }
    }

    fun importCustomBackgroundImage(context: android.content.Context, uri: android.net.Uri) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val dir = java.io.File(context.filesDir, "app_backgrounds").apply {
                    if (!exists()) mkdirs()
                }
                dir.listFiles()?.forEach { it.delete() }
                val dest = java.io.File(dir, "bg_${System.currentTimeMillis()}.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                if (dest.exists() && dest.length() > 0L) {
                    repository.setCustomBackgroundImage(dest.absolutePath)
                }
            }
        }
    }

    fun clearCustomBackgroundImage() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val currentPath = uiState.value.preferences.customBackgroundImagePath
            if (currentPath != null) {
                runCatching { java.io.File(currentPath).delete() }
            }
            repository.setCustomBackgroundImage(null)
        }
    }

    fun importCustomBackgroundVideo(context: android.content.Context, uri: android.net.Uri) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val dir = java.io.File(context.filesDir, "app_background_videos").apply {
                    if (!exists()) mkdirs()
                }
                dir.listFiles()?.forEach { it.delete() }
                val dest = java.io.File(dir, "bg_video_${System.currentTimeMillis()}.mp4")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                if (dest.exists() && dest.length() > 0L) {
                    repository.setCustomBackgroundVideo(dest.absolutePath)
                }
            }
        }
    }

    fun clearCustomBackgroundVideo() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val currentPath = uiState.value.preferences.customBackgroundVideoPath
            if (currentPath != null) {
                runCatching { java.io.File(currentPath).delete() }
            }
            repository.setCustomBackgroundVideo(null)
        }
    }

    fun setBackgroundDimAlpha(alpha: Float) {
        viewModelScope.launch {
            repository.setBackgroundDimAlpha(alpha)
        }
    }

    fun updateUserProfile(name: String, handle: String, bio: String) {
        viewModelScope.launch {
            repository.updateUserProfile(name, handle, bio)
        }
    }

    fun importProfileAvatar(context: android.content.Context, uri: android.net.Uri) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val dir = java.io.File(context.filesDir, "user_avatars").apply {
                    if (!exists()) mkdirs()
                }
                dir.listFiles()?.forEach { it.delete() }
                val dest = java.io.File(dir, "avatar_${System.currentTimeMillis()}.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                if (dest.exists() && dest.length() > 0L) {
                    repository.setProfileAvatarPath(dest.absolutePath)
                }
            }
        }
    }

    fun clearProfileAvatar() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val currentPath = uiState.value.preferences.profileAvatarPath
            if (currentPath != null) {
                runCatching { java.io.File(currentPath).delete() }
            }
            repository.setProfileAvatarPath(null)
        }
    }

    fun saveCustomDrawnLogo(
        context: android.content.Context,
        pngBytes: ByteArray,
        brandName: String,
        brandNameColorHex: Long?
    ) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val dir = java.io.File(context.filesDir, "brand_logos").apply {
                    if (!exists()) mkdirs()
                }
                dir.listFiles()?.forEach { it.delete() }
                val dest = java.io.File(dir, "logo_${System.currentTimeMillis()}.png")
                dest.writeBytes(pngBytes)
                if (dest.exists() && dest.length() > 0L) {
                    repository.setCustomLogo(dest.absolutePath, brandName, brandNameColorHex)
                }
            }
        }
    }

    fun importCustomLogoImage(
        context: android.content.Context,
        uri: android.net.Uri,
        brandName: String,
        brandNameColorHex: Long?
    ) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val dir = java.io.File(context.filesDir, "brand_logos").apply {
                    if (!exists()) mkdirs()
                }
                dir.listFiles()?.forEach { it.delete() }
                val dest = java.io.File(dir, "logo_${System.currentTimeMillis()}.png")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                if (dest.exists() && dest.length() > 0L) {
                    repository.setCustomLogo(dest.absolutePath, brandName, brandNameColorHex)
                }
            }
        }
    }

    fun setCustomBrandNameColor(colorHex: Long?) {
        viewModelScope.launch {
            repository.setCustomBrandNameColor(colorHex)
        }
    }

    fun setSearchIconColor(colorHex: Long?) {
        viewModelScope.launch {
            repository.setSearchIconColor(colorHex)
        }
    }

    fun clearCustomLogo() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val currentPath = uiState.value.preferences.customLogoPath
            if (currentPath != null) {
                runCatching { java.io.File(currentPath).delete() }
            }
            repository.clearCustomLogo()
        }
    }

    fun toggleBookmarkCurrentYouTubeVideo() {
        val telemetry = modTelemetry.value
        val videoId = telemetry.currentYouTubeVideoId ?: return
        val alreadySaved = uiState.value.modBookmarks.any { it.videoId == videoId }
        viewModelScope.launch {
            if (alreadySaved) {
                repository.deleteModBookmark(videoId)
                modTelemetry.value = modTelemetry.value.copy(
                    lastModToast = "Eliminado de marcadores del Mod"
                )
            } else {
                repository.saveModBookmark(
                    videoId = videoId,
                    title = telemetry.currentYouTubeTitle,
                    watchUrl = telemetry.currentYouTubeUrl
                )
                modTelemetry.value = modTelemetry.value.copy(
                    lastModToast = "Guardado en marcadores del Mod"
                )
            }
        }
    }

    fun deleteModBookmark(videoId: String) {
        viewModelScope.launch {
            repository.deleteModBookmark(videoId)
        }
    }

    fun addCustomStream(title: String, streamUrl: String) {
        viewModelScope.launch {
            repository.addCustomStream(title, streamUrl)
        }
    }

    // --- Native Streams & Offline Actions ---

    fun selectCategory(category: String) {
        selectedCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun submitSearchQuery(query: String) {
        searchQuery.value = query
        viewModelScope.launch {
            repository.saveSearchQuery(query)
        }
    }

    fun deleteSearchHistoryItem(query: String) {
        viewModelScope.launch {
            repository.deleteSearchQuery(query)
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            repository.clearSearchHistory()
        }
    }

    fun selectChannelFilter(channelHandle: String?) {
        selectedChannelFilter.value =
            if (selectedChannelFilter.value == channelHandle) null else channelHandle
    }

    fun selectLibraryTab(tab: LibraryTab) {
        selectedLibraryTab.value = tab
    }

    fun openAndPlayVideo(videoId: String) {
        val prevId = activeVideoId.value
        val prevPos = playerSnapshot.value.currentPositionMs
        if (prevId != null && prevPos > 0L) {
            viewModelScope.launch {
                repository.recordWatchPosition(prevId, prevPos)
            }
        }

        activeVideoId.value = videoId
        lastHandledEndedVideoId = null
        viewModelScope.launch {
            val target = uiState.value.allVideos.firstOrNull { it.video.id == videoId }
            if (target != null) {
                repository.playVideo(target, uiState.value.preferences.preferredSpeed)
                repository.recordWatchPosition(videoId, target.video.watchPositionMs)
            }
        }
    }

    fun retryActiveVideo() {
        val current = uiState.value.activeVideo ?: return
        repository.playVideo(current, uiState.value.preferences.preferredSpeed)
    }

    fun togglePlayPause() = repository.togglePlayPause()

    fun pausePlayer() = repository.pausePlayer()

    fun seekTo(positionMs: Long) = repository.seekTo(positionMs)

    fun seekBy(deltaMs: Long) = repository.seekBy(deltaMs)

    fun closeMiniPlayer() {
        val currentId = activeVideoId.value
        val pos = playerSnapshot.value.currentPositionMs
        if (currentId != null && pos > 0L) {
            viewModelScope.launch { repository.recordWatchPosition(currentId, pos) }
        }
        isFullscreen.value = false
        activeVideoId.value = null
        repository.stopPlayer()
    }

    fun setFullscreen(fullscreen: Boolean) {
        isFullscreen.value = fullscreen
    }

    fun setPlaybackSpeed(speed: Float) {
        viewModelScope.launch {
            repository.setPreferredSpeed(speed)
        }
    }

    fun toggleLike(videoId: String) {
        viewModelScope.launch { repository.toggleLike(videoId) }
    }

    fun toggleWatchLater(videoId: String) {
        viewModelScope.launch { repository.toggleWatchLater(videoId) }
    }

    fun toggleSubscribe(channelHandle: String, currentlySubscribed: Boolean) {
        viewModelScope.launch {
            repository.toggleChannelSubscribe(channelHandle, currentlySubscribed)
        }
    }

    fun postComment(videoId: String, text: String) {
        viewModelScope.launch {
            repository.postComment(videoId, text)
        }
    }

    fun startDownload(videoId: String) {
        viewModelScope.launch {
            repository.startDownload(videoId)
            cacheBytesTick.value = repository.getCacheBytesUsed()
        }
    }

    fun beginDownloadResolve() {
        modTelemetry.value = modTelemetry.value.copy(isResolvingDownload = true)
    }

    fun failDownloadResolve(reason: String = "No se pudo detectar el video para descargar") {
        modTelemetry.value = modTelemetry.value.copy(
            isResolvingDownload = false,
            lastModToast = reason
        )
    }

    fun downloadYouTubeVideo(
        youtubeId: String,
        fallbackTitle: String,
        liveInfoJson: String,
        cookies: String,
        userAgent: String
    ) {
        viewModelScope.launch {
            modTelemetry.value = modTelemetry.value.copy(isResolvingDownload = true)
            val result = repository.downloadYouTubeVideo(
                youtubeId = youtubeId,
                fallbackTitle = fallbackTitle,
                liveInfoJson = liveInfoJson,
                cookies = cookies,
                userAgent = userAgent
            )
            val toast = result.fold(
                onSuccess = { resolved ->
                    "Descargando offline: \"${resolved.title}\""
                },
                onFailure = { err ->
                    err.localizedMessage ?: "No se pudo descargar este video"
                }
            )
            modTelemetry.value = modTelemetry.value.copy(
                isResolvingDownload = false,
                lastModToast = toast
            )
            cacheBytesTick.value = repository.getCacheBytesUsed()
        }
    }

    fun downloadFromUserUrl(
        rawUrl: String,
        customTitle: String = "",
        cookies: String = "",
        userAgent: String = ""
    ) {
        val cleanUrl = rawUrl.trim()
        if (cleanUrl.isBlank()) {
            modTelemetry.value = modTelemetry.value.copy(
                lastModToast = "Pega un enlace de YouTube o URL de video"
            )
            return
        }
        viewModelScope.launch {
            modTelemetry.value = modTelemetry.value.copy(isResolvingDownload = true)
            val result = repository.downloadByUrl(
                rawUrl = cleanUrl,
                customTitle = customTitle,
                cookies = cookies,
                userAgent = userAgent
            )
            val toast = result.fold(
                onSuccess = { resolved ->
                    "Descargando para ver sin internet: \"${resolved.title}\""
                },
                onFailure = { err ->
                    err.localizedMessage ?: "No se pudo descargar el video desde esa URL"
                }
            )
            modTelemetry.value = modTelemetry.value.copy(
                isResolvingDownload = false,
                lastModToast = toast
            )
            cacheBytesTick.value = repository.getCacheBytesUsed()
        }
    }

    fun importLocalVideoToVault(context: android.content.Context, uri: android.net.Uri) {
        viewModelScope.launch {
            val result = repository.importLocalVideoToVault(context, uri)
            val toast = result.fold(
                onSuccess = { title -> "\"$title\" guardado en tu Bóveda Offline" },
                onFailure = { err -> err.localizedMessage ?: "No se pudo importar el video" }
            )
            modTelemetry.value = modTelemetry.value.copy(lastModToast = toast)
            cacheBytesTick.value = repository.getCacheBytesUsed()
        }
    }

    fun pauseDownload(videoId: String) = repository.pauseDownload(videoId)

    fun resumeDownload(videoId: String) {
        if (videoId.startsWith("yt_")) {
            val videoItem = uiState.value.allVideos.firstOrNull { it.video.id == videoId }
            if (videoItem?.downloadStatus == DownloadStatus.FAILED) {
                downloadYouTubeVideo(
                    youtubeId = videoId.removePrefix("yt_"),
                    fallbackTitle = videoItem.video.title,
                    liveInfoJson = "",
                    cookies = "",
                    userAgent = ""
                )
                return
            }
        }
        repository.resumeDownload(videoId)
    }

    fun removeDownload(videoId: String) {
        viewModelScope.launch {
            repository.removeDownload(videoId)
            delay(150L)
            cacheBytesTick.value = repository.getCacheBytesUsed()
        }
    }

    fun clearAllDownloads() {
        viewModelScope.launch {
            repository.clearAllDownloads()
            delay(200L)
            cacheBytesTick.value = repository.getCacheBytesUsed()
        }
    }

    fun setOfflineModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setOfflineModeEnabled(enabled)
        }
    }

    fun setAutoplayNext(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoplayNext(enabled)
        }
    }

    private data class BaseData(
        val videos: List<VideoWithDownload>,
        val history: List<SearchHistoryEntity>,
        val bookmarks: List<ModBookmarkEntity>,
        val connected: Boolean,
        val prefs: UserPreferences
    )

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    companion object {
        fun factory(repository: StreamixRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return StreamixViewModel(repository) as T
                }
            }
    }
}
