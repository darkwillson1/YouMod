package com.example.media

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.FileDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.data.local.DownloadRecordEntity
import com.example.data.local.DownloadStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

data class PlayerSnapshot(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val playbackEnded: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val errorMessage: String? = null
)

@OptIn(UnstableApi::class)
class MediaEngine(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val databaseProvider = StandaloneDatabaseProvider(appContext)
    private val downloadDirectory = File(appContext.filesDir, "streamix_offline_cache").apply {
        if (!exists()) mkdirs()
    }
    val offlineVideosDir = File(appContext.filesDir, "offline_videos").apply {
        if (!exists()) mkdirs()
    }
    val offlineThumbsDir = File(appContext.filesDir, "offline_thumbs").apply {
        if (!exists()) mkdirs()
    }

    private val downloadCache = SimpleCache(
        downloadDirectory,
        NoOpCacheEvictor(),
        databaseProvider
    )

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val httpDataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
        .setUserAgent("StreamixAndroid/1.0")

    private val fileDataSourceFactory = FileDataSource.Factory()

    @Volatile
    private var blockNetworkUpstream: Boolean = false

    private val gatedUpstreamFactory = DataSource.Factory {
        GatedDataSource(
            shouldBlockNetwork = { blockNetworkUpstream },
            networkDelegate = httpDataSourceFactory.createDataSource(),
            fileDelegate = fileDataSourceFactory.createDataSource()
        )
    }

    private val playbackCacheDataSourceFactory: DataSource.Factory = CacheDataSource.Factory()
        .setCache(downloadCache)
        .setUpstreamDataSourceFactory(gatedUpstreamFactory)
        .setCacheWriteDataSinkFactory(null)

    val downloadManager: DownloadManager = DownloadManager(
        appContext,
        databaseProvider,
        downloadCache,
        httpDataSourceFactory,
        Executors.newFixedThreadPool(3)
    ).apply {
        maxParallelDownloads = 3
        resumeDownloads()
    }

    val player: ExoPlayer = ExoPlayer.Builder(appContext)
        .setMediaSourceFactory(
            DefaultMediaSourceFactory(appContext)
                .setDataSourceFactory(playbackCacheDataSourceFactory)
        )
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private val _playerSnapshot = MutableStateFlow(PlayerSnapshot())
    val playerSnapshot: StateFlow<PlayerSnapshot> = _playerSnapshot.asStateFlow()

    private val _downloadRecords = MutableStateFlow<Map<String, DownloadRecordEntity>>(emptyMap())
    val downloadRecords: StateFlow<Map<String, DownloadRecordEntity>> = _downloadRecords.asStateFlow()

    private data class PendingFileDownload(
        val videoId: String,
        val streamUrl: String,
        val audioStreamUrl: String?,
        val userAgent: String,
        val headers: Map<String, String>,
        val expectedBytes: Long
    )

    private val pendingFileRequests = ConcurrentHashMap<String, PendingFileDownload>()
    private val activeFileJobs = ConcurrentHashMap<String, Job>()
    private val fileDownloadRecords = ConcurrentHashMap<String, DownloadRecordEntity>()

    private var downloadPollJob: Job? = null
    private var playerPollJob: Job? = null
    private var onDownloadRecordUpdated: ((DownloadRecordEntity) -> Unit)? = null
    private var onDownloadRecordRemoved: ((String) -> Unit)? = null

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                updatePlayerSnapshot()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                updatePlayerSnapshot(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    playbackEnded = playbackState == Player.STATE_ENDED
                )
            }

            override fun onPlayerError(error: PlaybackException) {
                val msg = if (blockNetworkUpstream) {
                    "Modo Offline activo: descarga este video para verlo sin internet."
                } else {
                    error.localizedMessage ?: "No se pudo reproducir el video. Revisa tu conexión."
                }
                _playerSnapshot.value = _playerSnapshot.value.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = msg
                )
            }
        })

        downloadManager.addListener(object : DownloadManager.Listener {
            override fun onDownloadChanged(
                downloadManager: DownloadManager,
                download: Download,
                finalException: Exception?
            ) {
                val record = mapDownloadToRecord(download, finalException)
                onDownloadRecordUpdated?.invoke(record)
                refreshDownloadMap()
                ensureDownloadPolling()
            }

            override fun onDownloadRemoved(
                downloadManager: DownloadManager,
                download: Download
            ) {
                onDownloadRecordRemoved?.invoke(download.request.id)
                refreshDownloadMap()
            }
        })

        scanExistingLocalFiles()
        refreshDownloadMap()
        ensureDownloadPolling()
        startPlayerPolling()
    }

    fun getLocalVideoFile(videoId: String): File =
        File(offlineVideosDir, "${sanitizeFileName(videoId)}.mp4")

    fun getLocalThumbFile(videoId: String): File =
        File(offlineThumbsDir, "${sanitizeFileName(videoId)}.jpg")

    private fun getLocalPartFile(videoId: String): File =
        File(offlineVideosDir, "${sanitizeFileName(videoId)}.part")

    private fun sanitizeFileName(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9._-]"), "_")

    private fun scanExistingLocalFiles() {
        offlineVideosDir.listFiles()?.forEach { file ->
            if (file.isFile && file.extension.equals("mp4", ignoreCase = true) && file.length() > 0L) {
                val id = file.nameWithoutExtension
                val len = file.length()
                fileDownloadRecords[id] = DownloadRecordEntity(
                    videoId = id,
                    status = DownloadStatus.COMPLETED,
                    progressPercent = 100f,
                    bytesDownloaded = len,
                    totalBytes = len,
                    updatedAt = file.lastModified()
                )
            }
        }
    }

    fun attachRoomCallbacks(
        onUpdated: (DownloadRecordEntity) -> Unit,
        onRemoved: (String) -> Unit
    ) {
        onDownloadRecordUpdated = onUpdated
        onDownloadRecordRemoved = onRemoved
        refreshDownloadMap()
    }

    fun setOfflineMode(blockNetwork: Boolean) {
        blockNetworkUpstream = blockNetwork
    }

    fun prepareAndPlay(
        videoId: String,
        streamUrl: String,
        startPositionMs: Long = 0L,
        speed: Float = 1.0f
    ) {
        _playerSnapshot.value = _playerSnapshot.value.copy(
            errorMessage = null,
            playbackEnded = false,
            isBuffering = true
        )

        val localFile = getLocalVideoFile(videoId).takeIf { it.exists() && it.length() > 0L }
        val mediaItem = if (localFile != null) {
            MediaItem.Builder()
                .setMediaId(videoId)
                .setUri(Uri.fromFile(localFile))
                .build()
        } else {
            val cachedRequest = runCatching {
                downloadManager.downloadIndex.getDownload(videoId)?.takeIf {
                    it.state == Download.STATE_COMPLETED
                }?.request
            }.getOrNull()

            cachedRequest?.toMediaItem() ?: MediaItem.Builder()
                .setMediaId(videoId)
                .setUri(Uri.parse(streamUrl))
                .build()
        }

        player.setMediaItem(mediaItem)
        player.setPlaybackSpeed(speed)
        player.prepare()
        if (startPositionMs > 0L) {
            player.seekTo(startPositionMs)
        }
        player.playWhenReady = true
        updatePlayerSnapshot()
    }

    fun togglePlayPause() {
        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0L)
            player.play()
        } else if (player.isPlaying) {
            player.pause()
        } else {
            player.play()
        }
        updatePlayerSnapshot()
    }

    fun pause() {
        player.pause()
        updatePlayerSnapshot()
    }

    fun seekTo(positionMs: Long) {
        val duration = player.duration.coerceAtLeast(0L)
        val clamped = if (duration > 0L) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
        player.seekTo(clamped)
        updatePlayerSnapshot()
    }

    fun seekBy(deltaMs: Long) {
        seekTo(player.currentPosition + deltaMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
        _playerSnapshot.value = _playerSnapshot.value.copy(playbackSpeed = speed)
    }

    fun stopAndClear() {
        player.stop()
        player.clearMediaItems()
        _playerSnapshot.value = PlayerSnapshot()
    }

    fun enqueueDownload(videoId: String, streamUrl: String) {
        val request = DownloadRequest.Builder(videoId, Uri.parse(streamUrl)).build()
        downloadManager.addDownload(request)
        downloadManager.resumeDownloads()
        ensureDownloadPolling()
    }

    fun enqueueFileDownload(
        videoId: String,
        streamUrl: String,
        audioStreamUrl: String? = null,
        userAgent: String,
        headers: Map<String, String> = emptyMap(),
        expectedBytes: Long = 0L
    ) {
        val req = PendingFileDownload(
            videoId = videoId,
            streamUrl = streamUrl,
            audioStreamUrl = audioStreamUrl,
            userAgent = userAgent,
            headers = headers,
            expectedBytes = expectedBytes
        )
        pendingFileRequests[videoId] = req
        startFileDownloadJob(req)
    }

    fun registerCompletedLocalFile(videoId: String, fileSizeBytes: Long) {
        val record = DownloadRecordEntity(
            videoId = videoId,
            status = DownloadStatus.COMPLETED,
            progressPercent = 100f,
            bytesDownloaded = fileSizeBytes,
            totalBytes = fileSizeBytes,
            updatedAt = System.currentTimeMillis()
        )
        publishFileRecord(record)
    }

    private fun startFileDownloadJob(req: PendingFileDownload) {
        activeFileJobs[req.videoId]?.cancel()
        val initialRecord = DownloadRecordEntity(
            videoId = req.videoId,
            status = DownloadStatus.QUEUED,
            progressPercent = 0f,
            bytesDownloaded = getLocalPartFile(req.videoId).takeIf { it.exists() }?.length() ?: 0L,
            totalBytes = req.expectedBytes,
            updatedAt = System.currentTimeMillis()
        )
        publishFileRecord(initialRecord)

        val job = scope.launch(Dispatchers.IO) {
            val finalFile = getLocalVideoFile(req.videoId)
            val partFile = getLocalPartFile(req.videoId)
            val videoPartFile = File(offlineVideosDir, "${sanitizeFileName(req.videoId)}.vpart")
            val audioPartFile = File(offlineVideosDir, "${sanitizeFileName(req.videoId)}.apart")

            try {
                if (req.audioStreamUrl.isNullOrBlank()) {
                    streamUrlToFile(
                        videoId = req.videoId,
                        url = req.streamUrl,
                        destFile = partFile,
                        userAgent = req.userAgent,
                        headers = req.headers,
                        expectedTotalHint = req.expectedBytes,
                        allowRangeResume = true,
                        progressScale = 1.0f,
                        progressOffset = 0f
                    )
                } else {
                    val vSize = streamUrlToFile(
                        videoId = req.videoId,
                        url = req.streamUrl,
                        destFile = videoPartFile,
                        userAgent = req.userAgent,
                        headers = req.headers,
                        expectedTotalHint = (req.expectedBytes * 0.78).toLong(),
                        allowRangeResume = false,
                        progressScale = 0.72f,
                        progressOffset = 0f
                    )
                    streamUrlToFile(
                        videoId = req.videoId,
                        url = req.audioStreamUrl,
                        destFile = audioPartFile,
                        userAgent = req.userAgent,
                        headers = req.headers,
                        expectedTotalHint = (req.expectedBytes * 0.22).toLong().coerceAtLeast(512_000L),
                        allowRangeResume = false,
                        progressScale = 0.22f,
                        progressOffset = 0.72f,
                        baseDownloadedOffset = vSize
                    )
                    publishFileRecord(
                        DownloadRecordEntity(
                            videoId = req.videoId,
                            status = DownloadStatus.DOWNLOADING,
                            progressPercent = 96f,
                            bytesDownloaded = videoPartFile.length() + audioPartFile.length(),
                            totalBytes = videoPartFile.length() + audioPartFile.length(),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    muxAudioAndVideoMp4(videoPartFile, audioPartFile, partFile)
                    videoPartFile.delete()
                    audioPartFile.delete()
                }

                if (!partFile.exists() || partFile.length() <= 0L) {
                    throw IOException("Archivo descargado vacío")
                }
                if (finalFile.exists()) finalFile.delete()
                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }

                val size = finalFile.length()
                publishFileRecord(
                    DownloadRecordEntity(
                        videoId = req.videoId,
                        status = DownloadStatus.COMPLETED,
                        progressPercent = 100f,
                        bytesDownloaded = size,
                        totalBytes = size,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            } catch (_: CancellationException) {
                val partialBytes = partFile.takeIf { it.exists() }?.length() ?: 0L
                val existingTotal = fileDownloadRecords[req.videoId]?.totalBytes ?: req.expectedBytes
                val pct = if (existingTotal > 0L) {
                    ((partialBytes * 100f) / existingTotal).coerceIn(0f, 99f)
                } else {
                    fileDownloadRecords[req.videoId]?.progressPercent ?: 0f
                }
                publishFileRecord(
                    DownloadRecordEntity(
                        videoId = req.videoId,
                        status = DownloadStatus.PAUSED,
                        progressPercent = pct,
                        bytesDownloaded = partialBytes,
                        totalBytes = existingTotal,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            } catch (err: Exception) {
                videoPartFile.delete()
                audioPartFile.delete()
                publishFileRecord(
                    DownloadRecordEntity(
                        videoId = req.videoId,
                        status = DownloadStatus.FAILED,
                        progressPercent = 0f,
                        bytesDownloaded = partFile.takeIf { it.exists() }?.length() ?: 0L,
                        totalBytes = req.expectedBytes,
                        updatedAt = System.currentTimeMillis(),
                        errorMessage = err.localizedMessage ?: "Error al descargar el video"
                    )
                )
            } finally {
                activeFileJobs.remove(req.videoId)
            }
        }
        activeFileJobs[req.videoId] = job
    }

    private suspend fun streamUrlToFile(
        videoId: String,
        url: String,
        destFile: File,
        userAgent: String,
        headers: Map<String, String>,
        expectedTotalHint: Long,
        allowRangeResume: Boolean,
        progressScale: Float,
        progressOffset: Float,
        baseDownloadedOffset: Long = 0L
    ): Long = withContext(Dispatchers.IO) {
        val existingBytes = if (allowRangeResume && destFile.exists()) destFile.length() else 0L
        if (!allowRangeResume && destFile.exists()) {
            destFile.delete()
        }

        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
        headers.forEach { (k, v) -> reqBuilder.header(k, v) }
        if (existingBytes > 0L) {
            reqBuilder.header("Range", "bytes=$existingBytes-")
        }

        okHttpClient.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} al descargar video")
            }
            val body = response.body ?: throw IOException("Respuesta vacía del servidor")
            val isPartial = response.code == 206
            val startOffset = if (isPartial) existingBytes else 0L
            val contentLen = body.contentLength().coerceAtLeast(0L)
            val totalForFile = if (contentLen > 0L) startOffset + contentLen else expectedTotalHint

            body.byteStream().use { input ->
                FileOutputStream(destFile, isPartial).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var written = startOffset
                    var lastEmitTime = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        written += read

                        val now = System.currentTimeMillis()
                        if (now - lastEmitTime >= 220L) {
                            lastEmitTime = now
                            val rawPct = if (totalForFile > 0L) {
                                (written.toFloat() / totalForFile.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0.15f
                            }
                            val scaledPct = ((progressOffset + rawPct * progressScale) * 100f)
                                .coerceIn(0f, 99f)
                            publishFileRecord(
                                DownloadRecordEntity(
                                    videoId = videoId,
                                    status = DownloadStatus.DOWNLOADING,
                                    progressPercent = scaledPct,
                                    bytesDownloaded = baseDownloadedOffset + written,
                                    totalBytes = baseDownloadedOffset + totalForFile,
                                    updatedAt = now
                                )
                            )
                        }
                    }
                    output.flush()
                    written
                }
            }
        }
    }

    private fun muxAudioAndVideoMp4(videoFile: File, audioFile: File, outputFile: File) {
        if (outputFile.exists()) outputFile.delete()
        val videoExtractor = MediaExtractor()
        val audioExtractor = MediaExtractor()
        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

        try {
            videoExtractor.setDataSource(videoFile.absolutePath)
            audioExtractor.setDataSource(audioFile.absolutePath)

            val videoTrackIdx = (0 until videoExtractor.trackCount).firstOrNull { idx ->
                videoExtractor.getTrackFormat(idx).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
            } ?: throw IOException("No se encontró pista de video")

            val audioTrackIdx = (0 until audioExtractor.trackCount).firstOrNull { idx ->
                audioExtractor.getTrackFormat(idx).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: throw IOException("No se encontró pista de audio")

            videoExtractor.selectTrack(videoTrackIdx)
            audioExtractor.selectTrack(audioTrackIdx)

            val muxVideoTrack = muxer.addTrack(videoExtractor.getTrackFormat(videoTrackIdx))
            val muxAudioTrack = muxer.addTrack(audioExtractor.getTrackFormat(audioTrackIdx))
            muxer.start()

            val buffer = ByteBuffer.allocate(512 * 1024)
            val info = MediaCodec.BufferInfo()

            fun copyTrack(extractor: MediaExtractor, muxTrack: Int) {
                while (true) {
                    val sampleSize = extractor.readSampleData(buffer, 0)
                    if (sampleSize < 0) break
                    info.offset = 0
                    info.size = sampleSize
                    info.presentationTimeUs = extractor.sampleTime
                    info.flags = extractor.sampleFlags
                    muxer.writeSampleData(muxTrack, buffer, info)
                    extractor.advance()
                }
            }

            copyTrack(videoExtractor, muxVideoTrack)
            copyTrack(audioExtractor, muxAudioTrack)
            muxer.stop()
        } finally {
            runCatching { videoExtractor.release() }
            runCatching { audioExtractor.release() }
            runCatching { muxer.release() }
        }
    }

    private fun publishFileRecord(record: DownloadRecordEntity) {
        if (record.status == DownloadStatus.NOT_DOWNLOADED) {
            fileDownloadRecords.remove(record.videoId)
            onDownloadRecordRemoved?.invoke(record.videoId)
        } else {
            fileDownloadRecords[record.videoId] = record
            onDownloadRecordUpdated?.invoke(record)
        }
        scope.launch {
            refreshDownloadMap()
        }
    }

    fun pauseDownload(videoId: String) {
        val activeJob = activeFileJobs[videoId]
        if (activeJob != null) {
            activeJob.cancel()
        } else {
            downloadManager.setStopReason(videoId, 1)
            refreshDownloadMap()
        }
    }

    fun resumeDownload(videoId: String) {
        val pending = pendingFileRequests[videoId]
        if (pending != null) {
            startFileDownloadJob(pending)
        } else {
            downloadManager.setStopReason(videoId, Download.STOP_REASON_NONE)
            downloadManager.resumeDownloads()
            ensureDownloadPolling()
        }
    }

    fun removeDownload(videoId: String) {
        activeFileJobs.remove(videoId)?.cancel()
        pendingFileRequests.remove(videoId)
        fileDownloadRecords.remove(videoId)
        getLocalVideoFile(videoId).delete()
        getLocalPartFile(videoId).delete()
        getLocalThumbFile(videoId).delete()
        File(offlineVideosDir, "${sanitizeFileName(videoId)}.vpart").delete()
        File(offlineVideosDir, "${sanitizeFileName(videoId)}.apart").delete()

        downloadManager.removeDownload(videoId)
        onDownloadRecordRemoved?.invoke(videoId)
        refreshDownloadMap()
    }

    fun removeAllDownloads() {
        activeFileJobs.values.forEach { it.cancel() }
        activeFileJobs.clear()
        pendingFileRequests.clear()
        fileDownloadRecords.clear()
        offlineVideosDir.listFiles()?.forEach { it.delete() }
        offlineThumbsDir.listFiles()?.forEach { it.delete() }
        downloadManager.removeAllDownloads()
        _downloadRecords.value = emptyMap()
    }

    fun getCacheBytesUsed(): Long {
        val cacheBytes = runCatching { downloadCache.cacheSpace }.getOrDefault(0L)
        val localBytes = runCatching {
            offlineVideosDir.listFiles()?.sumOf { it.length() } ?: 0L
        }.getOrDefault(0L)
        return cacheBytes + localBytes
    }

    fun snapshotAllDownloads(): List<DownloadRecordEntity> {
        val merged = linkedMapOf<String, DownloadRecordEntity>()
        runCatching {
            val cursor = downloadManager.downloadIndex.getDownloads()
            cursor.use {
                while (it.moveToNext()) {
                    val rec = mapDownloadToRecord(it.download, null)
                    merged[rec.videoId] = rec
                }
            }
        }
        fileDownloadRecords.forEach { (id, rec) ->
            merged[id] = rec
        }
        return merged.values.toList()
    }

    private fun startPlayerPolling() {
        playerPollJob?.cancel()
        playerPollJob = scope.launch {
            while (isActive) {
                if (player.isPlaying || player.playbackState == Player.STATE_BUFFERING) {
                    updatePlayerSnapshot()
                }
                delay(250L)
            }
        }
    }

    private fun ensureDownloadPolling() {
        if (downloadPollJob?.isActive == true) return
        downloadPollJob = scope.launch {
            while (isActive) {
                val active = downloadManager.currentDownloads
                if (active.isEmpty()) {
                    refreshDownloadMap()
                    break
                }
                active.forEach { download ->
                    val record = mapDownloadToRecord(download, null)
                    onDownloadRecordUpdated?.invoke(record)
                }
                refreshDownloadMap()
                delay(250L)
            }
        }
    }

    private fun refreshDownloadMap() {
        val records = snapshotAllDownloads()
        _downloadRecords.value = records.associateBy { it.videoId }
    }

    private fun updatePlayerSnapshot(
        isBuffering: Boolean = player.playbackState == Player.STATE_BUFFERING,
        playbackEnded: Boolean = player.playbackState == Player.STATE_ENDED
    ) {
        _playerSnapshot.value = _playerSnapshot.value.copy(
            isPlaying = player.isPlaying,
            isBuffering = isBuffering,
            playbackEnded = playbackEnded,
            currentPositionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = player.duration.coerceAtLeast(0L),
            bufferedPositionMs = player.bufferedPosition.coerceAtLeast(0L),
            playbackSpeed = player.playbackParameters.speed
        )
    }

    private fun mapDownloadToRecord(
        download: Download,
        exception: Exception?
    ): DownloadRecordEntity {
        val status = when (download.state) {
            Download.STATE_QUEUED -> DownloadStatus.QUEUED
            Download.STATE_DOWNLOADING -> DownloadStatus.DOWNLOADING
            Download.STATE_STOPPED -> DownloadStatus.PAUSED
            Download.STATE_COMPLETED -> DownloadStatus.COMPLETED
            Download.STATE_FAILED -> DownloadStatus.FAILED
            Download.STATE_RESTARTING -> DownloadStatus.QUEUED
            Download.STATE_REMOVING -> DownloadStatus.NOT_DOWNLOADED
            else -> DownloadStatus.NOT_DOWNLOADED
        }
        val pct = download.percentDownloaded.let {
            if (it == C.PERCENTAGE_UNSET.toFloat() || it < 0f) {
                if (status == DownloadStatus.COMPLETED) 100f else 0f
            } else {
                it.coerceIn(0f, 100f)
            }
        }
        val total = download.contentLength.let {
            if (it == C.LENGTH_UNSET.toLong() || it < 0L) 0L else it
        }
        return DownloadRecordEntity(
            videoId = download.request.id,
            status = status,
            progressPercent = pct,
            bytesDownloaded = download.bytesDownloaded.coerceAtLeast(0L),
            totalBytes = total,
            updatedAt = download.updateTimeMs,
            errorMessage = exception?.localizedMessage
        )
    }

    private class GatedDataSource(
        private val shouldBlockNetwork: () -> Boolean,
        private val networkDelegate: DataSource,
        private val fileDelegate: DataSource
    ) : DataSource {
        private var activeDelegate: DataSource? = null

        override fun addTransferListener(transferListener: TransferListener) {
            networkDelegate.addTransferListener(transferListener)
            fileDelegate.addTransferListener(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long {
            val isLocalFile = dataSpec.uri.scheme.equals("file", ignoreCase = true)
            if (isLocalFile) {
                activeDelegate = fileDelegate
                return fileDelegate.open(dataSpec)
            }
            if (shouldBlockNetwork()) {
                throw IOException("Modo Offline activo. Descarga el video para reproducirlo sin internet.")
            }
            activeDelegate = networkDelegate
            return networkDelegate.open(dataSpec)
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            return activeDelegate?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT
        }

        override fun getUri(): Uri? = activeDelegate?.uri

        override fun close() {
            runCatching { activeDelegate?.close() }
            activeDelegate = null
        }
    }
}
