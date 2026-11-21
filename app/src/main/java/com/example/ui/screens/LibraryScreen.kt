package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.VideoWithDownload
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.CompactVideoRowCard
import com.example.ui.viewmodel.LibraryTab
import com.example.ui.viewmodel.StreamixUiState

@Composable
fun LibraryScreen(
    uiState: StreamixUiState,
    onSelectChannelFilter: (String?) -> Unit,
    onSelectTab: (LibraryTab) -> Unit,
    onWatchVideo: (String) -> Unit,
    onDownloadAction: (VideoWithDownload) -> Unit,
    modifier: Modifier = Modifier
) {
    val subscribedChannels = uiState.allVideos
        .filter { it.video.isSubscribed }
        .distinctBy { it.video.channelHandle }

    val baseList = if (uiState.isOfflineEffective) {
        uiState.downloadedVideos
    } else {
        uiState.allVideos
    }

    val channelFiltered = uiState.selectedChannelFilter?.let { handle ->
        baseList.filter { it.video.channelHandle == handle }
    } ?: baseList

    val tabVideos = when (uiState.selectedLibraryTab) {
        LibraryTab.WATCH_LATER -> channelFiltered.filter { it.video.isWatchLater }
        LibraryTab.LIKED -> channelFiltered.filter { it.video.isLiked }
        LibraryTab.HISTORY -> channelFiltered
            .filter { it.video.lastWatchedAt > 0L }
            .sortedByDescending { it.video.lastWatchedAt }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Your Library",
                style = MaterialTheme.typography.headlineMedium
            )
        }

        // Subscribed Channels Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Subscriptions,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Subscriptions",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    if (uiState.selectedChannelFilter != null) {
                        Text(
                            text = "Show All",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { onSelectChannelFilter(null) }
                        )
                    }
                }

                if (subscribedChannels.isEmpty()) {
                    Text(
                        text = "Subscribe to creators while watching videos to follow them here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(subscribedChannels, key = { it.video.channelHandle }) { item ->
                            val isSelected = uiState.selectedChannelFilter == item.video.channelHandle
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .width(72.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable { onSelectChannelFilter(item.video.channelHandle) }
                                    .padding(4.dp)
                            ) {
                                ChannelAvatar(
                                    channelName = item.video.channelName,
                                    accentColorHex = item.video.channelAvatarColor,
                                    size = 54.dp,
                                    modifier = if (isSelected) {
                                        Modifier.border(
                                            2.5.dp,
                                            MaterialTheme.colorScheme.primary,
                                            CircleShape
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                Text(
                                    text = item.video.channelName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        // Segmented Tabs
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val tabs = listOf(
                    Triple(LibraryTab.WATCH_LATER, "Saved", Icons.Filled.Bookmark),
                    Triple(LibraryTab.LIKED, "Liked", Icons.Filled.ThumbUp),
                    Triple(LibraryTab.HISTORY, "History", Icons.Filled.History)
                )
                tabs.forEachIndexed { index, (tab, label, icon) ->
                    SegmentedButton(
                        selected = uiState.selectedLibraryTab == tab,
                        onClick = { onSelectTab(tab) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                        icon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("library_tab_${tab.name}")
                    ) {
                        Text(text = label, maxLines = 1)
                    }
                }
            }
        }

        if (tabVideos.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val (title, subtitle) = when (uiState.selectedLibraryTab) {
                        LibraryTab.WATCH_LATER -> "Nothing saved yet" to "Tap the bookmark icon on any video to save it for later."
                        LibraryTab.LIKED -> "No liked videos yet" to "Videos you like while streaming will appear right here."
                        LibraryTab.HISTORY -> "Watch history is empty" to "Start watching a stream — your resume position is saved automatically."
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            items(tabVideos, key = { it.video.id }) { item ->
                CompactVideoRowCard(
                    item = item,
                    onWatchClick = { onWatchVideo(item.video.id) },
                    onDownloadClick = { onDownloadAction(item) }
                )
            }
        }
    }
}
