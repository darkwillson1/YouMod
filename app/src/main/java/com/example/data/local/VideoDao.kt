package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoDao {

    @Transaction
    @Query("SELECT * FROM videos ORDER BY isFeatured DESC, id ASC")
    fun observeAllVideos(): Flow<List<VideoWithDownload>>

    @Transaction
    @Query("SELECT * FROM videos WHERE id = :videoId LIMIT 1")
    fun observeVideo(videoId: String): Flow<VideoWithDownload?>

    @Query("SELECT * FROM videos WHERE id = :videoId LIMIT 1")
    suspend fun getVideoById(videoId: String): VideoEntity?

    @Query("SELECT COUNT(*) FROM videos")
    suspend fun getVideoCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertVideos(videos: List<VideoEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideo(video: VideoEntity)

    @Query("UPDATE videos SET isLiked = :liked, likesCount = :likesCount WHERE id = :videoId")
    suspend fun updateLike(videoId: String, liked: Boolean, likesCount: Int)

    @Query("UPDATE videos SET isWatchLater = :watchLater WHERE id = :videoId")
    suspend fun updateWatchLater(videoId: String, watchLater: Boolean)

    @Query("UPDATE videos SET isSubscribed = :subscribed WHERE channelHandle = :channelHandle")
    suspend fun updateChannelSubscription(channelHandle: String, subscribed: Boolean)

    @Query("UPDATE videos SET watchPositionMs = :positionMs, lastWatchedAt = :watchedAt WHERE id = :videoId")
    suspend fun updateWatchProgress(videoId: String, positionMs: Long, watchedAt: Long)

    // Downloads
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownloadRecord(record: DownloadRecordEntity)

    @Query("DELETE FROM downloads WHERE videoId = :videoId")
    suspend fun deleteDownloadRecord(videoId: String)

    @Query("DELETE FROM downloads")
    suspend fun clearAllDownloadRecords()

    @Query("SELECT * FROM downloads")
    suspend fun getAllDownloadRecordsOnce(): List<DownloadRecordEntity>

    // Comments
    @Query("SELECT * FROM comments WHERE videoId = :videoId ORDER BY isUserComment DESC, createdAt DESC")
    fun observeCommentsForVideo(videoId: String): Flow<List<CommentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComments(comments: List<CommentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComment(comment: CommentEntity)

    @Query("SELECT COUNT(*) FROM comments")
    suspend fun getCommentsCount(): Int

    // Search history
    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 10")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchQuery(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE query = :query")
    suspend fun deleteSearchQuery(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()

    // Mod Bookmarks (Real YouTube Videos saved by user)
    @Query("SELECT * FROM mod_bookmarks ORDER BY savedAt DESC")
    fun observeModBookmarks(): Flow<List<ModBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertModBookmark(bookmark: ModBookmarkEntity)

    @Query("DELETE FROM mod_bookmarks WHERE videoId = :videoId")
    suspend fun deleteModBookmark(videoId: String)
}
