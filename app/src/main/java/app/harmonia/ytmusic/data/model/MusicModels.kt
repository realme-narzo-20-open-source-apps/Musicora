package app.harmonia.ytmusic.data.model

import kotlinx.serialization.Serializable

@Serializable
data class Track(
    val videoId: String,
    val title: String,
    val artist: String,
    val artistId: String? = null,
    val album: String? = null,
    val albumId: String? = null,
    val durationText: String? = null,
    val durationMs: Long = 0L,
    val thumbnailUrl: String = "",
    val playlistSetVideoId: String? = null,
    val isExplicit: Boolean = false
)

sealed interface BrowseItem {
    val id: String
    val title: String
    val subtitle: String
    val thumbnailUrl: String
}

data class TrackBrowseItem(
    val track: Track
) : BrowseItem {
    override val id: String get() = track.videoId
    override val title: String get() = track.title
    override val subtitle: String get() = buildString {
        append(track.artist)
        if (!track.album.isNullOrBlank()) append(" • ${track.album}")
        if (!track.durationText.isNullOrBlank()) append(" • ${track.durationText}")
    }
    override val thumbnailUrl: String get() = track.thumbnailUrl
}

data class CollectionBrowseItem(
    override val id: String,
    override val title: String,
    override val subtitle: String,
    override val thumbnailUrl: String,
    val type: CollectionType,
    val params: String? = null
) : BrowseItem

enum class CollectionType {
    ALBUM,
    PLAYLIST,
    ARTIST,
    MOOD_CATEGORY
}

data class HomeSection(
    val title: String,
    val items: List<BrowseItem>,
    val isTrackRowLayout: Boolean = false
)

enum class SearchFilter(val label: String, val innertubeParams: String?) {
    ALL("All", null),
    SONGS("Songs", "EgWKAQIIAWoKEAMQBBAJEAoQBQ%3D%3D"),
    VIDEOS("Videos", "EgWKAQIQAWoKEAMQBBAJEAoQBQ%3D%3D"),
    ALBUMS("Albums", "EgWKAQIYAWoKEAMQBBAJEAoQBQ%3D%3D"),
    ARTISTS("Artists", "EgWKAQIgAWoKEAMQBBAJEAoQBQ%3D%3D"),
    PLAYLISTS("Playlists", "EgWKAQIoAWoKEAMQBBAJEAoQBQ%3D%3D")
}

data class SearchResponse(
    val tracks: List<Track> = emptyList(),
    val collections: List<CollectionBrowseItem> = emptyList(),
    val continuationToken: String? = null
)

data class BrowsePage(
    val browseId: String,
    val title: String,
    val subtitle: String,
    val description: String? = null,
    val thumbnailUrl: String = "",
    val type: CollectionType,
    val tracks: List<Track> = emptyList(),
    val sections: List<HomeSection> = emptyList()
)

data class LyricsResult(
    val videoId: String,
    val lyrics: String,
    val source: String? = null
)

enum class AudioQuality(val label: String, val summary: String) {
    BALANCED("Balanced (M4A 128kbps)", "Best battery & hardware decoding on Narzo 20"),
    HIGH("High (Opus 160kbps)", "Highest available audio fidelity"),
    DATA_SAVER("Data Saver (48-70kbps)", "Minimal bandwidth & smaller downloads")
}

enum class DownloadStatus {
    NONE,
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED,
    CANCELLED
}

data class DownloadedTrack(
    val track: Track,
    val localAudioPath: String?,
    val localArtPath: String?,
    val status: DownloadStatus,
    val progressPercent: Int,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val formatLabel: String,
    val downloadedAtEpochMs: Long,
    val errorMessage: String? = null
)

data class UserPlaylist(
    val id: Long,
    val name: String,
    val createdAtEpochMs: Long,
    val trackCount: Int,
    val coverArtUrl: String? = null
)

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

data class PlaybackUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerRemainingMs: Long? = null,
    val isPlayingLocalFile: Boolean = false,
    val errorMessage: String? = null
)

fun normalizeThumbnailUrl(url: String, maxSizePx: Int = 544): String {
    if (url.isBlank()) return ""
    val normalized = if (url.startsWith("//")) "https:$url" else url
    return if (normalized.contains("googleusercontent.com") || normalized.contains("ggpht.com")) {
        val base = normalized.substringBefore("=w").substringBefore("=s")
        if (base.contains("=")) normalized else "$base=w$maxSizePx-h$maxSizePx-l90-rj"
    } else {
        normalized
    }
}

fun parseDurationTextToMs(text: String?): Long {
    if (text.isNullOrBlank()) return 0L
    val parts = text.trim().split(":").mapNotNull { it.toLongOrNull() }
    return when (parts.size) {
        2 -> (parts[0] * 60 + parts[1]) * 1000L
        3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000L
        else -> 0L
    }
}

fun formatDurationMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSeconds = ms / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
