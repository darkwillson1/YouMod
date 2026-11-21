package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Comment
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.exoplayer.ExoPlayer
import com.example.R
import com.example.data.local.CommentEntity
import com.example.data.local.DownloadStatus
import com.example.data.local.VideoWithDownload
import com.example.media.PlayerSnapshot
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.CommentsBottomSheet
import com.example.ui.components.CompactVideoRowCard
import com.example.ui.components.VideoPlayerSurface
import com.example.ui.util.formatCompactCount
import com.example.ui.viewmodel.StreamixUiState

@Composable
fun WatchScreen(
    videoItem: VideoWithDownload?,
    uiState: StreamixUiState,
    player: ExoPlayer,
    playerSnapshot: PlayerSnapshot,
    comments: List<CommentEntity>,
    onBack: () -> Unit,
    onToggleFullscreen: (Boolean) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSpeedSelected: (Float) -> Unit,
    onRetry: () -> Unit,
    onToggleLike: (String) -> Unit,
    onToggleWatchLater: (String) -> Unit,
    onToggleSubscribe: (String, Boolean) -> Unit,
    onDownloadAction: (VideoWithDownload) -> Unit,
    onRemoveDownload: (String) -> Unit,
    onPostComment: (String, String) -> Unit,
    onSelectUpNext: (String) -> Unit,
    onToggleAutoplay: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = context as? Activity

    var descriptionExpanded by rememberSaveable { mutableStateOf(false) }
    var commentsSheetOpen by rememberSaveable { mutableStateOf(false) }

    // Apply orientation & immersive bars cleanly during fullscreen
    DisposableEffect(uiState.isFullscreen) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (uiState.isFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (uiState.isFullscreen && activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                val controller = WindowCompat.getInsetsController(activity.window, view)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler {
        if (uiState.isFullscreen) {
            onToggleFullscreen(false)
        } else {
            onBack()
        }
    }

    if (videoItem == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val video = videoItem.video

    if (commentsSheetOpen) {
        CommentsBottomSheet(
            comments = comments,
            onPostComment = { text -> onPostComment(video.id, text) },
            onDismiss = { commentsSheetOpen = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .then(if (uiState.isFullscreen) Modifier else Modifier.statusBarsPadding())
    ) {
        // Player Surface
        VideoPlayerSurface(
            player = player,
            snapshot = playerSnapshot,
            title = video.title,
            isDownloaded = videoItem.isDownloaded,
            isFullscreen = uiState.isFullscreen,
            onBackClick = {
                if (uiState.isFullscreen) onToggleFullscreen(false) else onBack()
            },
            onTogglePlayPause = onTogglePlayPause,
            onSeekTo = onSeekTo,
            onSeekBy = onSeekBy,
            onSpeedSelected = onSpeedSelected,
            onToggleFullscreen = { onToggleFullscreen(!uiState.isFullscreen) },
            onRetry = onRetry,
            modifier = if (uiState.isFullscreen) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            }
        )

        if (!uiState.isFullscreen) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Title & Stats
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { descriptionExpanded = !descriptionExpanded }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${video.viewsCountText} • ${video.publishedAgo} • ${video.category}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (descriptionExpanded) {
                                    Icons.Filled.ExpandLess
                                } else {
                                    Icons.Filled.ExpandMore
                                },
                                contentDescription = "Toggle description",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        AnimatedVisibility(visible = descriptionExpanded) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                            ) {
                                Text(
                                    text = video.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }

                // Action Pill Bar
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            ActionChipPill(
                                icon = if (video.isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                label = formatCompactCount(video.likesCount),
                                active = video.isLiked,
                                onClick = { onToggleLike(video.id) },
                                modifier = Modifier.testTag("watch_like_button")
                            )
                        }

                        item {
                            when (videoItem.downloadStatus) {
                                DownloadStatus.COMPLETED -> {
                                    ActionChipPill(
                                        icon = Icons.Filled.CloudDone,
                                        label = "Downloaded",
                                        active = true,
                                        activeColor = MaterialTheme.colorScheme.secondary,
                                        activeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        onClick = { onRemoveDownload(video.id) },
                                        modifier = Modifier.testTag("watch_download_button")
                                    )
                                }
                                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                                    Surface(
                                        onClick = { onDownloadAction(videoItem) },
                                        shape = RoundedCornerShape(22.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        modifier = Modifier
                                            .height(42.dp)
                                            .testTag("watch_download_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CircularProgressIndicator(
                                                progress = { (videoItem.downloadProgress / 100f).coerceIn(0f, 1f) },
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                            Text(
                                                text = "Downloading ${videoItem.downloadProgress.toInt()}%",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    ActionChipPill(
                                        icon = Icons.Filled.Download,
                                        label = if (videoItem.downloadStatus == DownloadStatus.PAUSED) {
                                            "Resume"
                                        } else {
                                            "Download (${video.estimatedSizeMb} MB)"
                                        },
                                        active = false,
                                        onClick = { onDownloadAction(videoItem) },
                                        modifier = Modifier.testTag("watch_download_button")
                                    )
                                }
                            }
                        }

                        if (videoItem.isDownloaded) {
                            item {
                                ActionChipPill(
                                    icon = Icons.Filled.DeleteOutline,
                                    label = "Delete Offline",
                                    active = false,
                                    onClick = { onRemoveDownload(video.id) },
                                    modifier = Modifier.testTag("watch_delete_offline_button")
                                )
                            }
                        }

                        item {
                            ActionChipPill(
                                icon = if (video.isWatchLater) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                label = if (video.isWatchLater) "Saved" else "Watch Later",
                                active = video.isWatchLater,
                                onClick = { onToggleWatchLater(video.id) },
                                modifier = Modifier.testTag("watch_save_button")
                            )
                        }

                        item {
                            ActionChipPill(
                                icon = Icons.Filled.Share,
                                label = "Share",
                                active = false,
                                onClick = {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Mira \"${video.title}\" en YouMod: ${video.streamUrl}"
                                        )
                                        type = "text/plain"
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share video"))
                                },
                                modifier = Modifier.testTag("watch_share_button")
                            )
                        }
                    }
                }

                // Channel Bar
                item {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ChannelAvatar(
                            channelName = video.channelName,
                            accentColorHex = video.channelAvatarColor,
                            size = 42.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = video.channelName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${video.channelSubscribers} subscribers",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            onClick = { onToggleSubscribe(video.channelHandle, video.isSubscribed) },
                            shape = RoundedCornerShape(22.dp),
                            color = if (video.isSubscribed) {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier
                                .height(42.dp)
                                .testTag("watch_subscribe_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (video.isSubscribed) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = stringResource(
                                        if (video.isSubscribed) {
                                            R.string.action_subscribed
                                        } else {
                                            R.string.action_subscribe
                                        }
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (video.isSubscribed) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onPrimary
                                    }
                                )
                            }
                        }
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                // Comments Preview Card
                item {
                    Surface(
                        onClick = { commentsSheetOpen = true },
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("watch_comments_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Comment,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Comments (${comments.size})",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            val topComment = comments.firstOrNull()
                            Text(
                                text = topComment?.let { "${it.authorHandle}: ${it.body}" }
                                    ?: "Be the first to comment on this video...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Up Next Header + Autoplay Toggle
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Up Next",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Autoplay",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Switch(
                                checked = uiState.preferences.autoplayNext,
                                onCheckedChange = onToggleAutoplay
                            )
                        }
                    }
                }

                items(uiState.upNextVideos, key = { "upnext_${it.video.id}" }) { item ->
                    CompactVideoRowCard(
                        item = item,
                        onWatchClick = { onSelectUpNext(item.video.id) },
                        onDownloadClick = { onDownloadAction(item) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionChipPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    activeContainerColor: Color = MaterialTheme.colorScheme.primaryContainer
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = if (active) activeContainerColor else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.height(42.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) activeColor else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                color = if (active) activeColor else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
