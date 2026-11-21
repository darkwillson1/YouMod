package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.DownloadStatus
import com.example.data.local.VideoWithDownload
import com.example.ui.components.CompactVideoRowCard
import com.example.ui.util.formatBytes
import com.example.ui.viewmodel.StreamixUiState

@Composable
fun OfflineVaultScreen(
    uiState: StreamixUiState,
    onToggleOfflineMode: (Boolean) -> Unit,
    onWatchVideo: (String) -> Unit,
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (String) -> Unit,
    onRemoveDownload: (String) -> Unit,
    onClearAllDownloads: () -> Unit,
    onQuickDownloadStarter: () -> Unit,
    onDownloadByUrl: (String) -> Unit,
    onImportLocalVideo: (Uri) -> Unit,
    onDownloadBookmark: (videoId: String, title: String, watchUrl: String) -> Unit,
    onOpenModBookmark: (String) -> Unit,
    onDeleteModBookmark: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmClearAll by remember { mutableStateOf(false) }
    var urlInput by remember { mutableStateOf("") }

    val localVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportLocalVideo(uri)
        }
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text("¿Vaciar Bóveda Offline?") },
            text = {
                Text("Se eliminarán los ${uiState.downloadedVideos.size} videos guardados en tu dispositivo.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearAll = false
                        onClearAllDownloads()
                    }
                ) {
                    Text("Vaciar Todo", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bóveda Offline",
                    style = MaterialTheme.typography.headlineMedium
                )
                if (uiState.downloadedVideos.isNotEmpty() || uiState.activeDownloads.isNotEmpty()) {
                    TextButton(
                        onClick = { confirmClearAll = true },
                        modifier = Modifier.testTag("clear_vault_button")
                    ) {
                        Text("Vaciar", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Storage & Offline Mode Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Storage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Column {
                            Text(
                                text = formatBytes(uiState.cacheBytesUsed),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${uiState.downloadedVideos.size} videos en caché local",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudOff,
                                    contentDescription = null,
                                    tint = if (uiState.preferences.offlineModeEnabled) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.offline_mode_label),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "Bloquea la red y reproduce solo descargas locales",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = uiState.preferences.offlineModeEnabled,
                                onCheckedChange = onToggleOfflineMode,
                                modifier = Modifier.testTag("vault_offline_switch")
                            )
                        }
                    }
                }
            }
        }

        // Download any YouTube video / URL / local file for offline viewing
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Descargar cualquier video",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = "Pega el enlace de cualquier video de YouTube o URL directa (.mp4) para guardarlo y verlo sin internet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        placeholder = { Text("https://youtube.com/watch?v=... o enlace MP4") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offline_url_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val target = urlInput.trim()
                                if (target.isNotEmpty()) {
                                    onDownloadByUrl(target)
                                    urlInput = ""
                                }
                            },
                            enabled = !uiState.isOfflineEffective &&
                                !uiState.modTelemetry.isResolvingDownload &&
                                urlInput.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("offline_download_url_button")
                        ) {
                            if (uiState.modTelemetry.isResolvingDownload) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Preparando...")
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Descargar")
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                localVideoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            modifier = Modifier.testTag("offline_import_local_video_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Galería")
                        }
                    }
                }
            }
        }

        // Saved YouTube Mod Bookmarks
        if (uiState.modBookmarks.isNotEmpty()) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bookmark,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Marcadores de YouMod (${uiState.modBookmarks.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            items(uiState.modBookmarks, key = { "bm_${it.videoId}" }) { bookmark ->
                val context = LocalContext.current
                val offlineId = "yt_${bookmark.videoId}"
                val offlineEntry = uiState.allVideos.firstOrNull { it.video.id == offlineId }
                val bmStatus = offlineEntry?.downloadStatus ?: DownloadStatus.NOT_DOWNLOADED
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (bmStatus == DownloadStatus.COMPLETED) {
                                onWatchVideo(offlineId)
                            } else {
                                onOpenModBookmark(bookmark.watchUrl)
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(bookmark.thumbnailUrl)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .build(),
                            contentDescription = bookmark.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(120.dp)
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bookmark.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when (bmStatus) {
                                    DownloadStatus.COMPLETED -> "Descargado • Ver sin internet"
                                    DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED ->
                                        "Descargando (${offlineEntry?.downloadProgress?.toInt() ?: 0}%)"
                                    else -> "Abrir o descargar offline"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (bmStatus == DownloadStatus.COMPLETED) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                        IconButton(
                            onClick = {
                                if (bmStatus == DownloadStatus.COMPLETED) {
                                    onWatchVideo(offlineId)
                                } else {
                                    onDownloadBookmark(bookmark.videoId, bookmark.title, bookmark.watchUrl)
                                }
                            },
                            enabled = !uiState.isOfflineEffective || bmStatus == DownloadStatus.COMPLETED,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            when (bmStatus) {
                                DownloadStatus.COMPLETED -> Icon(
                                    imageVector = Icons.Filled.CloudDone,
                                    contentDescription = "Reproducir offline",
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                else -> Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = "Descargar marcador offline",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(
                            onClick = { onDeleteModBookmark(bookmark.videoId) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Quitar marcador",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Active / Queued / Paused Downloads
        if (uiState.activeDownloads.isNotEmpty()) {
            item {
                Text(
                    text = "Cola de Descargas (${uiState.activeDownloads.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            items(uiState.activeDownloads, key = { "active_${it.video.id}" }) { item ->
                ActiveDownloadRow(
                    item = item,
                    onPause = { onPauseDownload(item.video.id) },
                    onResume = { onResumeDownload(item.video.id) },
                    onRemove = { onRemoveDownload(item.video.id) }
                )
            }
        }

        // Completed Offline Videos
        if (uiState.downloadedVideos.isNotEmpty()) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudDone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Listos para ver sin conexión (${uiState.downloadedVideos.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            items(uiState.downloadedVideos, key = { "done_${it.video.id}" }) { item ->
                CompactVideoRowCard(
                    item = item,
                    onWatchClick = { onWatchVideo(item.video.id) },
                    onDownloadClick = {},
                    trailingAction = {
                        IconButton(
                            onClick = { onRemoveDownload(item.video.id) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("remove_download_${item.video.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = stringResource(R.string.action_remove),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            }
        }

        // Empty State
        if (uiState.downloadedVideos.isEmpty() && uiState.activeDownloads.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_offline_empty),
                        contentDescription = "Ilustración Bóveda Offline",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(MaterialTheme.shapes.large)
                    )
                    Text(
                        text = stringResource(R.string.empty_offline_title),
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.empty_offline_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (!uiState.isOfflineEffective) {
                        Button(
                            onClick = onQuickDownloadStarter,
                            modifier = Modifier.testTag("quick_download_starter_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Descargar Demo Rápido (4 MB)")
                        }
                    } else if (uiState.preferences.offlineModeEnabled) {
                        OutlinedButton(onClick = { onToggleOfflineMode(false) }) {
                            Text("Volver Online para Descargar")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveDownloadRow(
    item: VideoWithDownload,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRemove: () -> Unit
) {
    val record = item.downloadRecord
    val progress = (item.downloadProgress / 100f).coerceIn(0f, 1f)
    val bytesText = if (record != null && record.totalBytes > 0L) {
        "${formatBytes(record.bytesDownloaded)} / ${formatBytes(record.totalBytes)}"
    } else if (record != null && record.bytesDownloaded > 0L) {
        formatBytes(record.bytesDownloaded)
    } else {
        "Preparando..."
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.video.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.downloadStatus.name.lowercase().replaceFirstChar { it.uppercase() }} • $bytesText (${item.downloadProgress.toInt()}%)",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (item.downloadStatus == DownloadStatus.FAILED) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.secondary
                        }
                    )
                    if (item.downloadStatus == DownloadStatus.FAILED && !record?.errorMessage.isNullOrBlank()) {
                        Text(
                            text = record?.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (item.downloadStatus == DownloadStatus.PAUSED || item.downloadStatus == DownloadStatus.FAILED) {
                    IconButton(
                        onClick = onResume,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.action_resume),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                } else {
                    IconButton(
                        onClick = onPause,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Pause,
                            contentDescription = stringResource(R.string.action_pause),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.action_remove),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
        }
    }
}
