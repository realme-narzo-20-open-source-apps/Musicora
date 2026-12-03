package app.harmonia.ytmusic.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import app.harmonia.ytmusic.data.model.DownloadStatus
import app.harmonia.ytmusic.data.model.DownloadedTrack
import app.harmonia.ytmusic.data.model.Track

@Entity(tableName = "downloaded_tracks")
data class DownloadedTrackEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val artist: String,
    val artistId: String?,
    val album: String?,
    val albumId: String?,
    val durationText: String?,
    val durationMs: Long,
    val thumbnailUrl: String,
    val localAudioPath: String?,
    val localArtPath: String?,
    val status: String,
    val progressPercent: Int,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val formatLabel: String,
    val downloadedAtEpochMs: Long,
    val errorMessage: String?
) {
    fun toModel(): DownloadedTrack = DownloadedTrack(
        track = Track(
            videoId = videoId,
            title = title,
            artist = artist,
            artistId = artistId,
            album = album,
            albumId = albumId,
            durationText = durationText,
            durationMs = durationMs,
            thumbnailUrl = thumbnailUrl
        ),
        localAudioPath = localAudioPath,
        localArtPath = localArtPath,
        status = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.NONE),
        progressPercent = progressPercent,
        totalBytes = totalBytes,
        downloadedBytes = downloadedBytes,
        formatLabel = formatLabel,
        downloadedAtEpochMs = downloadedAtEpochMs,
        errorMessage = errorMessage
    )
}

@Entity(tableName = "liked_tracks")
data class LikedTrackEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val artist: String,
    val artistId: String?,
    val album: String?,
    val albumId: String?,
    val durationText: String?,
    val durationMs: Long,
    val thumbnailUrl: String,
    val likedAtEpochMs: Long
) {
    fun toTrack(): Track = Track(
        videoId = videoId,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        durationText = durationText,
        durationMs = durationMs,
        thumbnailUrl = thumbnailUrl
    )
}

@Entity(tableName = "recent_tracks")
data class RecentTrackEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val artist: String,
    val artistId: String?,
    val album: String?,
    val albumId: String?,
    val durationText: String?,
    val durationMs: Long,
    val thumbnailUrl: String,
    val playedAtEpochMs: Long
) {
    fun toTrack(): Track = Track(
        videoId = videoId,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        durationText = durationText,
        durationMs = durationMs,
        thumbnailUrl = thumbnailUrl
    )
}

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val searchedAtEpochMs: Long
)

@Entity(tableName = "user_playlists")
data class UserPlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAtEpochMs: Long
)

@Entity(
    tableName = "user_playlist_tracks",
    primaryKeys = ["playlistId", "videoId"],
    foreignKeys = [
        ForeignKey(
            entity = UserPlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId")]
)
data class UserPlaylistTrackEntity(
    val playlistId: Long,
    val videoId: String,
    val title: String,
    val artist: String,
    val artistId: String?,
    val album: String?,
    val albumId: String?,
    val durationText: String?,
    val durationMs: Long,
    val thumbnailUrl: String,
    val addedAtEpochMs: Long
) {
    fun toTrack(): Track = Track(
        videoId = videoId,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        durationText = durationText,
        durationMs = durationMs,
        thumbnailUrl = thumbnailUrl
    )
}

@Entity(tableName = "cached_lyrics")
data class CachedLyricsEntity(
    @PrimaryKey val videoId: String,
    val lyrics: String,
    val source: String?,
    val cachedAtEpochMs: Long
)
