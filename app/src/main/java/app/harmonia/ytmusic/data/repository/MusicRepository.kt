package app.harmonia.ytmusic.data.repository

import app.harmonia.ytmusic.data.local.CachedLyricsEntity
import app.harmonia.ytmusic.data.local.HarmoniaDatabase
import app.harmonia.ytmusic.data.local.LikedTrackEntity
import app.harmonia.ytmusic.data.local.RecentTrackEntity
import app.harmonia.ytmusic.data.local.SearchHistoryEntity
import app.harmonia.ytmusic.data.local.UserPlaylistEntity
import app.harmonia.ytmusic.data.local.UserPlaylistTrackEntity
import app.harmonia.ytmusic.data.model.BrowsePage
import app.harmonia.ytmusic.data.model.HomeSection
import app.harmonia.ytmusic.data.model.LyricsResult
import app.harmonia.ytmusic.data.model.SearchFilter
import app.harmonia.ytmusic.data.model.SearchResponse
import app.harmonia.ytmusic.data.model.Track
import app.harmonia.ytmusic.data.model.UserPlaylist
import app.harmonia.ytmusic.data.remote.InnerTubeClient
import app.harmonia.ytmusic.data.remote.InnerTubeParser
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MusicRepository(
    private val innerTube: InnerTubeClient,
    private val database: HarmoniaDatabase
) {
    private val likedDao = database.likedTrackDao()
    private val recentDao = database.recentTrackDao()
    private val historyDao = database.searchHistoryDao()
    private val playlistDao = database.playlistDao()
    private val lyricsDao = database.lyricsDao()
    private val downloadDao = database.downloadDao()

    fun observeLikedTracks(): Flow<List<Track>> =
        likedDao.observeLiked().map { list -> list.map { it.toTrack() } }

    fun observeLikedIds(): Flow<Set<String>> =
        likedDao.observeLikedIds().map { it.toSet() }

    fun observeRecentTracks(): Flow<List<Track>> =
        recentDao.observeRecent().map { list -> list.map { it.toTrack() } }

    fun observeSearchHistory(): Flow<List<String>> =
        historyDao.observeHistory().map { list -> list.map { it.query } }

    fun observePlaylists(): Flow<List<UserPlaylist>> =
        playlistDao.observePlaylists().map { rows ->
            rows.map {
                UserPlaylist(
                    id = it.id,
                    name = it.name,
                    createdAtEpochMs = it.createdAtEpochMs,
                    trackCount = it.trackCount,
                    coverArtUrl = it.coverArtUrl
                )
            }
        }

    fun observePlaylistTracks(playlistId: Long): Flow<List<Track>> =
        playlistDao.observePlaylistTracks(playlistId).map { rows -> rows.map { it.toTrack() } }

    suspend fun getPlaylist(playlistId: Long): UserPlaylistEntity? =
        playlistDao.getPlaylist(playlistId)

    suspend fun fetchHomeAndExplore(): List<HomeSection> = coroutineScope {
        val homeDeferred = async {
            runCatching { InnerTubeParser.parseHomeSections(innerTube.browse("FEmusic_home")) }
                .getOrDefault(emptyList())
        }
        val exploreDeferred = async {
            runCatching { InnerTubeParser.parseHomeSections(innerTube.browse("FEmusic_explore")) }
                .getOrDefault(emptyList())
        }
        val home = homeDeferred.await()
        val explore = exploreDeferred.await()
        if (home.isEmpty() && explore.isEmpty()) {
            // Trigger one direct call so network error surfaces cleanly to UI
            return@coroutineScope InnerTubeParser.parseHomeSections(innerTube.browse("FEmusic_home"))
        }
        val combined = mutableListOf<HomeSection>()
        val seenTitles = mutableSetOf<String>()
        (home + explore).forEach { section ->
            if (seenTitles.add(section.title)) {
                combined += section
            }
        }
        combined
    }

    suspend fun search(query: String, filter: SearchFilter, continuation: String? = null): SearchResponse {
        val cleaned = query.trim()
        if (cleaned.isBlank() && continuation == null) return SearchResponse()
        if (continuation == null && cleaned.isNotBlank()) {
            historyDao.upsert(SearchHistoryEntity(cleaned, System.currentTimeMillis()))
        }
        val json = innerTube.search(
            query = cleaned,
            params = filter.innertubeParams,
            continuation = continuation
        )
        return InnerTubeParser.parseSearch(json)
    }

    suspend fun searchOfflineDownloads(query: String): List<Track> {
        val cleaned = query.trim()
        if (cleaned.isBlank()) return emptyList()
        return downloadDao.searchCompleted(cleaned).map { it.toModel().track }
    }

    suspend fun getSuggestions(input: String): List<String> {
        val cleaned = input.trim()
        if (cleaned.length < 2) return emptyList()
        return runCatching {
            InnerTubeParser.parseSearchSuggestions(innerTube.getSearchSuggestions(cleaned))
        }.getOrDefault(emptyList())
    }

    suspend fun browse(browseId: String, params: String? = null): BrowsePage {
        val json = innerTube.browse(browseId, params)
        return InnerTubeParser.parseBrowsePage(browseId, json)
    }

    suspend fun fetchRadioQueue(seedVideoId: String): List<Track> {
        val json = innerTube.next(videoId = seedVideoId, playlistId = "RDAMVM$seedVideoId")
        val nextResult = InnerTubeParser.parseNext(json)
        return nextResult.radioTracks.filter { it.videoId != seedVideoId }
    }

    suspend fun fetchLyrics(videoId: String): LyricsResult? {
        lyricsDao.getLyrics(videoId)?.let { cached ->
            return LyricsResult(videoId, cached.lyrics, cached.source)
        }
        val nextJson = innerTube.next(videoId = videoId)
        val nextResult = InnerTubeParser.parseNext(nextJson)
        val lyricsBrowseId = nextResult.lyricsBrowseId ?: return null
        val lyricsJson = innerTube.browse(lyricsBrowseId)
        val (text, source) = InnerTubeParser.parseLyrics(lyricsJson) ?: return null
        lyricsDao.saveLyrics(
            CachedLyricsEntity(
                videoId = videoId,
                lyrics = text,
                source = source,
                cachedAtEpochMs = System.currentTimeMillis()
            )
        )
        return LyricsResult(videoId, text, source)
    }

    suspend fun toggleLike(track: Track) {
        if (likedDao.isLiked(track.videoId)) {
            likedDao.delete(track.videoId)
        } else {
            likedDao.insert(
                LikedTrackEntity(
                    videoId = track.videoId,
                    title = track.title,
                    artist = track.artist,
                    artistId = track.artistId,
                    album = track.album,
                    albumId = track.albumId,
                    durationText = track.durationText,
                    durationMs = track.durationMs,
                    thumbnailUrl = track.thumbnailUrl,
                    likedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun recordPlay(track: Track) {
        recentDao.upsert(
            RecentTrackEntity(
                videoId = track.videoId,
                title = track.title,
                artist = track.artist,
                artistId = track.artistId,
                album = track.album,
                albumId = track.albumId,
                durationText = track.durationText,
                durationMs = track.durationMs,
                thumbnailUrl = track.thumbnailUrl,
                playedAtEpochMs = System.currentTimeMillis()
            )
        )
        recentDao.trimOld()
    }

    suspend fun createPlaylist(name: String): Long {
        val cleaned = name.trim()
        require(cleaned.isNotBlank()) { "Playlist name cannot be blank" }
        return playlistDao.createPlaylist(
            UserPlaylistEntity(
                name = cleaned,
                createdAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun addTrackToPlaylist(playlistId: Long, track: Track) {
        playlistDao.addTrackToPlaylist(
            UserPlaylistTrackEntity(
                playlistId = playlistId,
                videoId = track.videoId,
                title = track.title,
                artist = track.artist,
                artistId = track.artistId,
                album = track.album,
                albumId = track.albumId,
                durationText = track.durationText,
                durationMs = track.durationMs,
                thumbnailUrl = track.thumbnailUrl,
                addedAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, videoId: String) {
        playlistDao.removeTrackFromPlaylist(playlistId, videoId)
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun deleteSearchHistory(query: String) = historyDao.delete(query)
    suspend fun clearSearchHistory() = historyDao.clearAll()
    suspend fun clearRecentHistory() = recentDao.clearAll()
}
