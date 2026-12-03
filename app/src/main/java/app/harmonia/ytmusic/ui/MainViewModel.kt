package app.harmonia.ytmusic.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.harmonia.ytmusic.HarmoniaApp
import app.harmonia.ytmusic.data.local.UserSettings
import app.harmonia.ytmusic.data.model.AudioQuality
import app.harmonia.ytmusic.data.model.BrowsePage
import app.harmonia.ytmusic.data.model.CollectionBrowseItem
import app.harmonia.ytmusic.data.model.DownloadedTrack
import app.harmonia.ytmusic.data.model.HomeSection
import app.harmonia.ytmusic.data.model.LyricsResult
import app.harmonia.ytmusic.data.model.PlaybackUiState
import app.harmonia.ytmusic.data.model.SearchFilter
import app.harmonia.ytmusic.data.model.SearchResponse
import app.harmonia.ytmusic.data.model.Track
import app.harmonia.ytmusic.data.model.UserPlaylist
import app.harmonia.ytmusic.util.DeviceOptimizationHelper
import app.harmonia.ytmusic.util.DeviceTelemetry
import coil.Coil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val sections: List<HomeSection> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

data class SearchUiState(
    val query: String = "",
    val filter: SearchFilter = SearchFilter.ALL,
    val suggestions: List<String> = emptyList(),
    val response: SearchResponse = SearchResponse(),
    val offlineHits: List<Track> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val hasSearched: Boolean = false,
    /** The query the current results belong to; null until a search is submitted. */
    val submittedQuery: String? = null
) {
    /** True while the user is editing the field after (or before) a search was submitted. */
    val isEditingQuery: Boolean
        get() = query.isNotBlank() && query.trim() != submittedQuery
}

data class BrowseUiState(
    val browseId: String = "",
    val params: String? = null,
    val page: BrowsePage? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

data class LyricsUiState(
    val videoId: String? = null,
    val result: LyricsResult? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

@OptIn(FlowPreview::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as HarmoniaApp
    private val container = app.container
    private val musicRepo = container.musicRepository
    private val downloadRepo = container.downloadRepository
    val player = container.playerController

    val playbackState: StateFlow<PlaybackUiState> = player.state
    val isOnline: StateFlow<Boolean> = container.networkMonitor.isOnline
    val settings: StateFlow<UserSettings> = container.preferences.settings

    val downloadMap: StateFlow<Map<String, DownloadedTrack>> =
        downloadRepo.observeDownloadMap().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val allDownloads: StateFlow<List<DownloadedTrack>> =
        downloadRepo.observeAllDownloads().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val completedDownloads: StateFlow<List<DownloadedTrack>> =
        downloadRepo.observeCompletedDownloads().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val storageUsedBytes: StateFlow<Long> =
        downloadRepo.observeStorageUsedBytes().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val likedTracks: StateFlow<List<Track>> =
        musicRepo.observeLikedTracks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val likedIds: StateFlow<Set<String>> =
        musicRepo.observeLikedIds().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val recentTracks: StateFlow<List<Track>> =
        musicRepo.observeRecentTracks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchHistory: StateFlow<List<String>> =
        musicRepo.observeSearchHistory().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val userPlaylists: StateFlow<List<UserPlaylist>> =
        musicRepo.observePlaylists().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _homeState = MutableStateFlow(HomeUiState())
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _browseStack = MutableStateFlow<List<BrowseUiState>>(emptyList())
    val browseStack: StateFlow<List<BrowseUiState>> = _browseStack.asStateFlow()

    private val _lyricsState = MutableStateFlow(LyricsUiState())
    val lyricsState: StateFlow<LyricsUiState> = _lyricsState.asStateFlow()

    private val _deviceTelemetry = MutableStateFlow(DeviceOptimizationHelper.collectTelemetry(app))
    val deviceTelemetry: StateFlow<DeviceTelemetry> = _deviceTelemetry.asStateFlow()

    private val _playlistPickerTrack = MutableStateFlow<Track?>(null)
    val playlistPickerTrack: StateFlow<Track?> = _playlistPickerTrack.asStateFlow()

    private val _snackMessage = MutableStateFlow<String?>(null)
    val snackMessage: StateFlow<String?> = _snackMessage.asStateFlow()

    private val queryInputFlow = MutableStateFlow("")
    private var searchJob: Job? = null
    private var suggestionJob: Job? = null

    init {
        player.connect()
        loadHome()
        viewModelScope.launch {
            queryInputFlow
                .debounce(260L)
                .distinctUntilChanged()
                .collect { q ->
                    updateSuggestionsAndOfflineHits(q)
                }
        }
    }

    fun loadHome(force: Boolean = false) {
        if (_homeState.value.isLoading) return
        if (!force && _homeState.value.sections.isNotEmpty()) return
        if (container.preferences.current.offlineModeOnly || !container.networkMonitor.checkCurrentOnline()) {
            _homeState.update { it.copy(isLoading = false, error = null) }
            return
        }
        viewModelScope.launch {
            _homeState.update { it.copy(isLoading = true, error = null) }
            runCatching {
                musicRepo.fetchHomeAndExplore()
            }.onSuccess { sections ->
                _homeState.update { HomeUiState(sections = sections, isLoading = false, error = null) }
            }.onFailure { err ->
                _homeState.update {
                    it.copy(isLoading = false, error = err.message ?: "Unable to load feed")
                }
            }
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        if (newQuery.isBlank()) {
            // Clearing the field returns to the initial state (recent searches), instead of
            // leaving the previous query's results under an empty search box.
            searchJob?.cancel()
            suggestionJob?.cancel()
            _searchState.update {
                it.copy(
                    query = newQuery,
                    suggestions = emptyList(),
                    response = SearchResponse(),
                    offlineHits = emptyList(),
                    isLoading = false,
                    isLoadingMore = false,
                    error = null,
                    hasSearched = false,
                    submittedQuery = null
                )
            }
        } else {
            _searchState.update { it.copy(query = newQuery) }
        }
        queryInputFlow.value = newQuery
    }

    private fun updateSuggestionsAndOfflineHits(q: String) {
        suggestionJob?.cancel()
        suggestionJob = viewModelScope.launch {
            val offline = if (q.isNotBlank()) musicRepo.searchOfflineDownloads(q) else emptyList()
            val sugs = if (q.trim().length >= 2 &&
                !container.preferences.current.offlineModeOnly &&
                container.networkMonitor.checkCurrentOnline()
            ) {
                musicRepo.getSuggestions(q)
            } else {
                emptyList()
            }
            _searchState.update {
                // Drop stale results: the debounced fetch can land after the user submitted
                // the search (or kept typing), which used to re-show suggestions over results.
                if (it.query.trim() != q.trim()) return@update it
                val stillEditing = it.submittedQuery != q.trim()
                it.copy(
                    offlineHits = offline,
                    suggestions = if (stillEditing) sugs else emptyList()
                )
            }
        }
    }

    fun submitSearch(queryOverride: String? = null, filterOverride: SearchFilter? = null) {
        val targetQuery = (queryOverride ?: _searchState.value.query).trim()
        val targetFilter = filterOverride ?: _searchState.value.filter
        if (targetQuery.isBlank()) return

        suggestionJob?.cancel()
        _searchState.update {
            it.copy(
                query = targetQuery,
                filter = targetFilter,
                suggestions = emptyList(),
                hasSearched = true,
                submittedQuery = targetQuery,
                // Loading from the start, so "No results" never flashes before the spinner.
                isLoading = true,
                error = null
            )
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val offlineHits = musicRepo.searchOfflineDownloads(targetQuery)
            if (container.preferences.current.offlineModeOnly || !container.networkMonitor.checkCurrentOnline()) {
                _searchState.update {
                    it.copy(
                        offlineHits = offlineHits,
                        response = SearchResponse(),
                        isLoading = false,
                        error = if (offlineHits.isEmpty()) "No downloaded songs match \"$targetQuery\"" else null
                    )
                }
                return@launch
            }
            _searchState.update { it.copy(isLoading = true, error = null, offlineHits = offlineHits) }
            runCatching {
                musicRepo.search(targetQuery, targetFilter)
            }.onSuccess { resp ->
                _searchState.update {
                    it.copy(response = resp, isLoading = false, error = null)
                }
            }.onFailure { err ->
                // A superseded/cleared search is cancelled on purpose; don't surface
                // "StandaloneCoroutine was cancelled" as a search error.
                if (err is CancellationException) return@onFailure
                _searchState.update {
                    it.copy(isLoading = false, error = err.message ?: "Search failed")
                }
            }
        }
    }

    fun selectSearchFilter(filter: SearchFilter) {
        if (_searchState.value.filter == filter) return
        _searchState.update { it.copy(filter = filter) }
        if (_searchState.value.query.isNotBlank()) {
            submitSearch(filterOverride = filter)
        }
    }

    fun loadMoreSearch() {
        val state = _searchState.value
        val token = state.response.continuationToken ?: return
        if (state.isLoadingMore || state.isLoading) return
        viewModelScope.launch {
            _searchState.update { it.copy(isLoadingMore = true) }
            runCatching {
                musicRepo.search(state.query, state.filter, continuation = token)
            }.onSuccess { more ->
                _searchState.update { prev ->
                    prev.copy(
                        isLoadingMore = false,
                        response = SearchResponse(
                            tracks = (prev.response.tracks + more.tracks).distinctBy { it.videoId },
                            collections = (prev.response.collections + more.collections).distinctBy { it.id },
                            continuationToken = more.continuationToken
                        )
                    )
                }
            }.onFailure {
                _searchState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun openBrowse(item: CollectionBrowseItem) {
        openBrowseById(item.id, item.params)
    }

    fun openBrowseById(browseId: String, params: String? = null) {
        val stackIndex = _browseStack.value.size
        _browseStack.update { it + BrowseUiState(browseId = browseId, params = params, isLoading = true) }
        loadBrowseAt(stackIndex, browseId, params)
    }

    /** Re-requests the page on top of the browse stack after a failed load. */
    fun retryTopBrowse() {
        val stack = _browseStack.value
        val top = stack.lastOrNull() ?: return
        if (top.isLoading || top.browseId.isBlank()) return
        val stackIndex = stack.lastIndex
        _browseStack.update { s ->
            s.mapIndexed { idx, st -> if (idx == stackIndex) st.copy(isLoading = true, error = null) else st }
        }
        loadBrowseAt(stackIndex, top.browseId, top.params)
    }

    private fun loadBrowseAt(stackIndex: Int, browseId: String, params: String?) {
        viewModelScope.launch {
            runCatching {
                musicRepo.browse(browseId, params)
            }.onSuccess { page ->
                _browseStack.update { stack ->
                    stack.mapIndexed { idx, s ->
                        if (idx == stackIndex && s.browseId == browseId) {
                            s.copy(page = page, isLoading = false, error = null)
                        } else s
                    }
                }
            }.onFailure { err ->
                _browseStack.update { stack ->
                    stack.mapIndexed { idx, s ->
                        if (idx == stackIndex && s.browseId == browseId) {
                            s.copy(isLoading = false, error = err.message ?: "Failed to load")
                        } else s
                    }
                }
            }
        }
    }

    fun popBrowse() {
        _browseStack.update { if (it.isNotEmpty()) it.dropLast(1) else it }
    }

    fun clearBrowse() {
        _browseStack.value = emptyList()
    }

    fun loadLyricsForCurrent() {
        val track = playbackState.value.currentTrack ?: return
        if (_lyricsState.value.videoId == track.videoId && _lyricsState.value.result != null) return
        viewModelScope.launch {
            _lyricsState.value = LyricsUiState(videoId = track.videoId, isLoading = true)
            runCatching {
                musicRepo.fetchLyrics(track.videoId)
            }.onSuccess { res ->
                _lyricsState.value = LyricsUiState(
                    videoId = track.videoId,
                    result = res,
                    isLoading = false,
                    error = if (res == null) "Lyrics not available for this track" else null
                )
            }.onFailure { err ->
                _lyricsState.value = LyricsUiState(
                    videoId = track.videoId,
                    isLoading = false,
                    error = err.message ?: "Unable to fetch lyrics"
                )
            }
        }
    }

    fun downloadTrack(track: Track) {
        viewModelScope.launch {
            downloadRepo.enqueueDownload(track)
            _snackMessage.value = "Queued download: ${track.title}"
        }
    }

    fun downloadTracks(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        viewModelScope.launch {
            downloadRepo.enqueueDownloads(tracks)
            _snackMessage.value = "Queued ${tracks.size} tracks for download"
        }
    }

    fun cancelOrDeleteDownload(videoId: String, isCompleted: Boolean) {
        viewModelScope.launch {
            if (isCompleted) {
                downloadRepo.deleteDownload(videoId)
                _snackMessage.value = "Removed download"
            } else {
                downloadRepo.cancelDownload(videoId)
                _snackMessage.value = "Cancelled download"
            }
        }
    }

    fun clearAllDownloads() {
        viewModelScope.launch {
            downloadRepo.clearAllDownloads()
            _snackMessage.value = "Cleared all downloads"
        }
    }

    fun toggleLike(track: Track) {
        viewModelScope.launch { musicRepo.toggleLike(track) }
    }

    fun openPlaylistPicker(track: Track) {
        _playlistPickerTrack.value = track
    }

    fun dismissPlaylistPicker() {
        _playlistPickerTrack.value = null
    }

    fun createPlaylist(name: String, initialTrack: Track? = null) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            val id = musicRepo.createPlaylist(trimmed)
            if (initialTrack != null) {
                musicRepo.addTrackToPlaylist(id, initialTrack)
                _playlistPickerTrack.value = null
                _snackMessage.value = "Added to $trimmed"
            } else {
                _snackMessage.value = "Created playlist $trimmed"
            }
        }
    }

    fun addTrackToPlaylist(playlistId: Long, playlistName: String, track: Track) {
        viewModelScope.launch {
            musicRepo.addTrackToPlaylist(playlistId, track)
            _playlistPickerTrack.value = null
            _snackMessage.value = "Added to $playlistName"
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, videoId: String) {
        viewModelScope.launch { musicRepo.removeTrackFromPlaylist(playlistId, videoId) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { musicRepo.deletePlaylist(playlistId) }
    }

    fun observePlaylistTracks(playlistId: Long): StateFlow<List<Track>> =
        musicRepo.observePlaylistTracks(playlistId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun deleteSearchHistory(query: String) {
        viewModelScope.launch { musicRepo.deleteSearchHistory(query) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { musicRepo.clearSearchHistory() }
    }

    fun clearRecentHistory() {
        viewModelScope.launch { musicRepo.clearRecentHistory() }
    }

    fun setAudioQuality(quality: AudioQuality) = container.preferences.setAudioQuality(quality)
    fun setOfflineModeOnly(enabled: Boolean) = container.preferences.setOfflineModeOnly(enabled)
    fun setAutoplayRadio(enabled: Boolean) = container.preferences.setAutoplayRadio(enabled)
    fun setDownloadOverWifiOnly(enabled: Boolean) = container.preferences.setDownloadOverWifiOnly(enabled)
    fun setDynamicArtworkAccent(enabled: Boolean) = container.preferences.setDynamicArtworkAccent(enabled)
    fun setThemePreference(preference: app.harmonia.ytmusic.data.local.ThemePreference) =
        container.preferences.setThemePreference(preference)

    fun refreshTelemetry() {
        _deviceTelemetry.value = DeviceOptimizationHelper.collectTelemetry(app)
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    fun clearImageCache() {
        viewModelScope.launch {
            val loader = Coil.imageLoader(app)
            loader.memoryCache?.clear()
            loader.diskCache?.clear()
            _snackMessage.value = "Image cache cleared"
            refreshTelemetry()
        }
    }

    fun showMessage(msg: String) {
        _snackMessage.value = msg
    }

    fun clearSnackMessage() {
        _snackMessage.value = null
    }
}
