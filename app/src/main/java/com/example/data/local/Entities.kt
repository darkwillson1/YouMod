package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class DownloadStatus {
    NOT_DOWNLOADED,
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED
}

@Entity(tableName = "videos")
data class VideoEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val channelName: String,
    val channelHandle: String,
    val channelAvatarColor: Long,
    val channelSubscribers: String,
    val category: String,
    val streamUrl: String,
    val thumbnailUrl: String,
    val durationSeconds: Int,
    val viewsCountText: String,
    val publishedAgo: String,
    val estimatedSizeMb: Int,
    val isFeatured: Boolean = false,
    val isLiked: Boolean = false,
    val likesCount: Int = 0,
    val isWatchLater: Boolean = false,
    val isSubscribed: Boolean = false,
    val watchPositionMs: Long = 0L,
    val lastWatchedAt: Long = 0L
)

@Entity(tableName = "downloads")
data class DownloadRecordEntity(
    @PrimaryKey val videoId: String,
    val status: DownloadStatus = DownloadStatus.NOT_DOWNLOADED,
    val progressPercent: Float = 0f,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis(),
    val errorMessage: String? = null
)

@Entity(tableName = "comments")
data class CommentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val videoId: String,
    val authorName: String,
    val authorHandle: String,
    val body: String,
    val likesCount: Int = 0,
    val createdAgo: String = "Just now",
    val isUserComment: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val searchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "mod_bookmarks")
data class ModBookmarkEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val watchUrl: String,
    val thumbnailUrl: String,
    val savedAt: Long = System.currentTimeMillis()
)

data class VideoWithDownload(
    @Embedded val video: VideoEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "videoId"
    )
    val downloadRecord: DownloadRecordEntity?
) {
    val downloadStatus: DownloadStatus
        get() = downloadRecord?.status ?: DownloadStatus.NOT_DOWNLOADED

    val isDownloaded: Boolean
        get() = downloadStatus == DownloadStatus.COMPLETED

    val downloadProgress: Float
        get() = downloadRecord?.progressPercent ?: 0f
}
