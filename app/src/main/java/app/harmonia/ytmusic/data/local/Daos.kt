package app.harmonia.ytmusic.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloaded_tracks ORDER BY downloadedAtEpochMs DESC")
    fun observeAllDownloads(): Flow<List<DownloadedTrackEntity>>

    @Query("SELECT * FROM downloaded_tracks WHERE status = 'COMPLETED' ORDER BY downloadedAtEpochMs DESC")
    fun observeCompletedDownloads(): Flow<List<DownloadedTrackEntity>>

    @Query("SELECT * FROM downloaded_tracks WHERE videoId = :videoId LIMIT 1")
    suspend fun getById(videoId: String): DownloadedTrackEntity?

    @Query("SELECT * FROM downloaded_tracks")
    suspend fun getAllOnce(): List<DownloadedTrackEntity>

    @Query(
        "SELECT * FROM downloaded_tracks WHERE status = 'COMPLETED' " +
            "AND (title LIKE '%' || :query || '%' OR artist LIKE '%' || :query || '%' OR COALESCE(album, '') LIKE '%' || :query || '%') " +
            "ORDER BY downloadedAtEpochMs DESC"
    )
    suspend fun searchCompleted(query: String): List<DownloadedTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DownloadedTrackEntity)

    @Query(
        "UPDATE downloaded_tracks SET status = :status, progressPercent = :progress, " +
            "downloadedBytes = :downloadedBytes, totalBytes = :totalBytes, errorMessage = :errorMessage " +
            "WHERE videoId = :videoId"
    )
    suspend fun updateProgress(
        videoId: String,
        status: String,
        progress: Int,
        downloadedBytes: Long,
        totalBytes: Long,
        errorMessage: String? = null
    )

    @Query("DELETE FROM downloaded_tracks WHERE videoId = :videoId")
    suspend fun deleteById(videoId: String)

    @Query("DELETE FROM downloaded_tracks")
    suspend fun deleteAll()
}

@Dao
interface LikedTrackDao {
    @Query("SELECT * FROM liked_tracks ORDER BY likedAtEpochMs DESC")
    fun observeLiked(): Flow<List<LikedTrackEntity>>

    @Query("SELECT videoId FROM liked_tracks")
    fun observeLikedIds(): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM liked_tracks WHERE videoId = :videoId)")
    suspend fun isLiked(videoId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: LikedTrackEntity)

    @Query("DELETE FROM liked_tracks WHERE videoId = :videoId")
    suspend fun delete(videoId: String)
}

@Dao
interface RecentTrackDao {
    @Query("SELECT * FROM recent_tracks ORDER BY playedAtEpochMs DESC LIMIT 40")
    fun observeRecent(): Flow<List<RecentTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentTrackEntity)

    @Query("DELETE FROM recent_tracks WHERE videoId NOT IN (SELECT videoId FROM recent_tracks ORDER BY playedAtEpochMs DESC LIMIT 60)")
    suspend fun trimOld()

    @Query("DELETE FROM recent_tracks")
    suspend fun clearAll()
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY searchedAtEpochMs DESC LIMIT 15")
    fun observeHistory(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE query = :query")
    suspend fun delete(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}

data class PlaylistSummaryRow(
    val id: Long,
    val name: String,
    val createdAtEpochMs: Long,
    val trackCount: Int,
    val coverArtUrl: String?
)

@Dao
interface PlaylistDao {
    @Query(
        """
        SELECT p.id, p.name, p.createdAtEpochMs,
               COUNT(t.videoId) AS trackCount,
               (SELECT thumbnailUrl FROM user_playlist_tracks WHERE playlistId = p.id ORDER BY addedAtEpochMs DESC LIMIT 1) AS coverArtUrl
        FROM user_playlists p
        LEFT JOIN user_playlist_tracks t ON p.id = t.playlistId
        GROUP BY p.id
        ORDER BY p.createdAtEpochMs DESC
        """
    )
    fun observePlaylists(): Flow<List<PlaylistSummaryRow>>

    @Query("SELECT * FROM user_playlist_tracks WHERE playlistId = :playlistId ORDER BY addedAtEpochMs ASC")
    fun observePlaylistTracks(playlistId: Long): Flow<List<UserPlaylistTrackEntity>>

    @Query("SELECT * FROM user_playlists WHERE id = :playlistId LIMIT 1")
    suspend fun getPlaylist(playlistId: Long): UserPlaylistEntity?

    @Insert
    suspend fun createPlaylist(playlist: UserPlaylistEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addTrackToPlaylist(track: UserPlaylistTrackEntity)

    @Query("DELETE FROM user_playlist_tracks WHERE playlistId = :playlistId AND videoId = :videoId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, videoId: String)

    @Query("DELETE FROM user_playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)
}

@Dao
interface LyricsDao {
    @Query("SELECT * FROM cached_lyrics WHERE videoId = :videoId LIMIT 1")
    suspend fun getLyrics(videoId: String): CachedLyricsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveLyrics(entity: CachedLyricsEntity)
}
