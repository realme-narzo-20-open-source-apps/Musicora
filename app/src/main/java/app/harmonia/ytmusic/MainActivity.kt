package app.harmonia.ytmusic

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.core.content.ContextCompat
import app.harmonia.ytmusic.data.local.ThemePreference
import app.harmonia.ytmusic.data.model.Track
import app.harmonia.ytmusic.ui.BrowseUiState
import app.harmonia.ytmusic.ui.MainViewModel
import app.harmonia.ytmusic.ui.components.FullPlayerOverlay
import app.harmonia.ytmusic.ui.components.MiniPlayer
import app.harmonia.ytmusic.ui.components.PlaylistPickerDialog
import app.harmonia.ytmusic.ui.screens.BrowseScreen
import app.harmonia.ytmusic.ui.screens.DownloadsScreen
import app.harmonia.ytmusic.ui.screens.HomeScreen
import app.harmonia.ytmusic.ui.screens.LibraryScreen
import app.harmonia.ytmusic.ui.screens.SearchScreen
import app.harmonia.ytmusic.ui.screens.SettingsScreen
import app.harmonia.ytmusic.ui.theme.HarmoniaTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val notifPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* Best effort */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        handleDeepLink(intent)

        setContent {
            val settings by viewModel.settings.collectAsState()
            val isDark = when (settings.themePreference) {
                ThemePreference.DARK -> true
                ThemePreference.LIGHT -> false
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
            }
            HarmoniaTheme(darkTheme = isDark) {
                val homeState by viewModel.homeState.collectAsState()
                val searchState by viewModel.searchState.collectAsState()
                val browseStack by viewModel.browseStack.collectAsState()
                val playbackState by viewModel.playbackState.collectAsState()
                val lyricsState by viewModel.lyricsState.collectAsState()
                val downloadMap by viewModel.downloadMap.collectAsState()
                val allDownloads by viewModel.allDownloads.collectAsState()
                val completedDownloads by viewModel.completedDownloads.collectAsState()
                val storageUsedBytes by viewModel.storageUsedBytes.collectAsState()
                val likedTracks by viewModel.likedTracks.collectAsState()
                val likedIds by viewModel.likedIds.collectAsState()
                val recentTracks by viewModel.recentTracks.collectAsState()
                val searchHistory by viewModel.searchHistory.collectAsState()
                val playlists by viewModel.userPlaylists.collectAsState()
                val isOnline by viewModel.isOnline.collectAsState()
                val telemetry by viewModel.deviceTelemetry.collectAsState()
                val pickerTrack by viewModel.playlistPickerTrack.collectAsState()
                val snackMessage by viewModel.snackMessage.collectAsState()

                // Saveable so the selected tab / expanded player survive rotation and other
                // configuration changes instead of snapping back to Home.
                var selectedNav by rememberSaveable { mutableIntStateOf(0) }
                var isPlayerExpanded by rememberSaveable { mutableStateOf(false) }
                // Settings opens from Home's gear, on top of the current tab.
                var showSettings by rememberSaveable { mutableStateOf(false) }
                val snackbarHostState = remember { SnackbarHostState() }

                // Keeps each tab's (and each browse page's) UI state — scroll position, Library
                // sub-tab, open playlist — while it is off screen. Without this every tab switch
                // reset the screen to its top/default state.
                val saveableStateHolder = rememberSaveableStateHolder()
                fun browseKey(index: Int, state: BrowseUiState) = "browse_${index}_${state.browseId}"
                fun popBrowse() {
                    val stack = viewModel.browseStack.value
                    stack.lastOrNull()?.let { saveableStateHolder.removeState(browseKey(stack.lastIndex, it)) }
                    viewModel.popBrowse()
                }
                fun clearBrowse() {
                    viewModel.browseStack.value.forEachIndexed { idx, st ->
                        saveableStateHolder.removeState(browseKey(idx, st))
                    }
                    viewModel.clearBrowse()
                }

                // A deep link that opens an album/playlist should show it, not stay under Settings.
                LaunchedEffect(browseStack.size) {
                    if (browseStack.isNotEmpty()) showSettings = false
                }

                LaunchedEffect(playbackState.currentTrack == null) {
                    if (playbackState.currentTrack == null) isPlayerExpanded = false
                }

                LaunchedEffect(snackMessage) {
                    val msg = snackMessage ?: return@LaunchedEffect
                    snackbarHostState.showSnackbar(msg)
                    viewModel.clearSnackMessage()
                }

                LaunchedEffect(playbackState.errorMessage) {
                    val err = playbackState.errorMessage ?: return@LaunchedEffect
                    snackbarHostState.showSnackbar(err)
                    viewModel.player.clearError()
                }

                // Lowest-priority back handling: pop browse pages, then return to Home before
                // letting the system close the app. (The full player and the Library playlist
                // detail register their own handlers later, so they take precedence.)
                BackHandler(enabled = browseStack.isNotEmpty() || selectedNav != 0) {
                    if (browseStack.isNotEmpty()) {
                        popBrowse()
                    } else {
                        selectedNav = 0
                    }
                }

                val navItems = listOf(
                    "Home" to Icons.Rounded.Home,
                    "Search" to Icons.Rounded.Search,
                    "Downloads" to Icons.Rounded.DownloadForOffline,
                    "Library" to Icons.Rounded.LibraryMusic
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            Column {
                                if (playbackState.currentTrack != null) {
                                    val curId = playbackState.currentTrack!!.videoId
                                    MiniPlayer(
                                        playbackState = playbackState,
                                        downloadInfo = downloadMap[curId],
                                        onTogglePlayPause = { viewModel.player.togglePlayPause() },
                                        onNext = { viewModel.player.skipToNext() },
                                        onExpand = { isPlayerExpanded = true }
                                    )
                                }
                                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                                    navItems.forEachIndexed { idx, (label, icon) ->
                                        NavigationBarItem(
                                            // Keep the originating tab highlighted while a browse
                                            // page (album/artist/playlist) or Settings is open on top.
                                            selected = selectedNav == idx,
                                            onClick = {
                                                clearBrowse()
                                                showSettings = false
                                                selectedNav = idx
                                            },
                                            icon = { Icon(icon, contentDescription = label) },
                                            label = { Text(label) },
                                            modifier = Modifier.testTag("nav_$label")
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            val topBrowse = browseStack.lastOrNull()
                            if (showSettings) {
                                BackHandler { showSettings = false }
                                SettingsScreen(
                                    settings = settings,
                                    telemetry = telemetry,
                                    storageUsedBytes = storageUsedBytes,
                                    onBack = { showSettings = false },
                                    onSelectQuality = { viewModel.setAudioQuality(it) },
                                    onToggleOfflineOnly = { viewModel.setOfflineModeOnly(it) },
                                    onToggleAutoplay = { viewModel.setAutoplayRadio(it) },
                                    onToggleWifiOnly = { viewModel.setDownloadOverWifiOnly(it) },
                                    onToggleDynamicAccent = { viewModel.setDynamicArtworkAccent(it) },
                                    onSetTheme = { viewModel.setThemePreference(it) },
                                    onClearImageCache = { viewModel.clearImageCache() },
                                    onClearAllDownloads = { viewModel.clearAllDownloads() },
                                    onRefreshTelemetry = { viewModel.refreshTelemetry() }
                                )
                            } else if (topBrowse != null) {
                                saveableStateHolder.SaveableStateProvider(browseKey(browseStack.lastIndex, topBrowse)) {
                                    BrowseScreen(
                                        browseState = topBrowse,
                                        downloadMap = downloadMap,
                                        likedIds = likedIds,
                                        playbackState = playbackState,
                                        onBack = { popBrowse() },
                                        onRetry = { viewModel.retryTopBrowse() },
                                        onPlayTracks = { list, idx -> viewModel.player.playTracks(list, idx) },
                                        onDownloadTrack = { viewModel.downloadTrack(it) },
                                        onDownloadAll = { viewModel.downloadTracks(it) },
                                        onDeleteDownload = { id, done -> viewModel.cancelOrDeleteDownload(id, done) },
                                        onToggleLike = { viewModel.toggleLike(it) },
                                        onPlayNext = { viewModel.player.playNext(it) },
                                        onAddToQueue = { viewModel.player.addToQueue(it) },
                                        onAddToPlaylist = { viewModel.openPlaylistPicker(it) },
                                        onOpenBrowse = { viewModel.openBrowse(it) },
                                        onOpenArtist = { viewModel.openBrowseById(it) }
                                    )
                                }
                            } else {
                                saveableStateHolder.SaveableStateProvider("tab_$selectedNav") {
                                    when (selectedNav) {
                                        0 -> HomeScreen(
                                            homeState = homeState,
                                            isOnline = isOnline,
                                            offlineModeOnly = settings.offlineModeOnly,
                                            completedDownloads = completedDownloads,
                                            recentTracks = recentTracks,
                                            downloadMap = downloadMap,
                                            likedIds = likedIds,
                                            playbackState = playbackState,
                                            onRefresh = { viewModel.loadHome(force = true) },
                                            onOpenSearch = { selectedNav = 1 },
                                            onOpenSettings = { showSettings = true },
                                            onPlayTrack = { viewModel.player.playTrack(it) },
                                            onPlayTracks = { list, idx -> viewModel.player.playTracks(list, idx) },
                                            onOpenBrowse = { viewModel.openBrowse(it) },
                                            onOpenDownloads = { selectedNav = 2 },
                                            onDownloadTrack = { viewModel.downloadTrack(it) },
                                            onDeleteDownload = { id, done -> viewModel.cancelOrDeleteDownload(id, done) },
                                            onToggleLike = { viewModel.toggleLike(it) },
                                            onPlayNext = { viewModel.player.playNext(it) },
                                            onAddToQueue = { viewModel.player.addToQueue(it) },
                                            onAddToPlaylist = { viewModel.openPlaylistPicker(it) },
                                            onOpenArtist = { viewModel.openBrowseById(it) }
                                        )
                                        1 -> SearchScreen(
                                            searchState = searchState,
                                            searchHistory = searchHistory,
                                            downloadMap = downloadMap,
                                            likedIds = likedIds,
                                            playbackState = playbackState,
                                            onQueryChange = { viewModel.onSearchQueryChange(it) },
                                            onSubmitSearch = { viewModel.submitSearch(it) },
                                            onSelectFilter = { viewModel.selectSearchFilter(it) },
                                            onLoadMore = { viewModel.loadMoreSearch() },
                                            onDeleteHistory = { viewModel.deleteSearchHistory(it) },
                                            onClearHistory = { viewModel.clearSearchHistory() },
                                            onPlayTrack = { viewModel.player.playTrack(it) },
                                            onOpenBrowse = { viewModel.openBrowse(it) },
                                            onDownloadTrack = { viewModel.downloadTrack(it) },
                                            onDeleteDownload = { id, done -> viewModel.cancelOrDeleteDownload(id, done) },
                                            onToggleLike = { viewModel.toggleLike(it) },
                                            onPlayNext = { viewModel.player.playNext(it) },
                                            onAddToQueue = { viewModel.player.addToQueue(it) },
                                            onAddToPlaylist = { viewModel.openPlaylistPicker(it) },
                                            onOpenArtist = { viewModel.openBrowseById(it) }
                                        )
                                        2 -> DownloadsScreen(
                                            allDownloads = allDownloads,
                                            storageUsedBytes = storageUsedBytes,
                                            likedIds = likedIds,
                                            playbackState = playbackState,
                                            onPlayTracks = { list, idx -> viewModel.player.playTracks(list, idx) },
                                            onDownloadTrack = { viewModel.downloadTrack(it) },
                                            onDeleteDownload = { id, done -> viewModel.cancelOrDeleteDownload(id, done) },
                                            onToggleLike = { viewModel.toggleLike(it) },
                                            onPlayNext = { viewModel.player.playNext(it) },
                                            onAddToQueue = { viewModel.player.addToQueue(it) },
                                            onAddToPlaylist = { viewModel.openPlaylistPicker(it) },
                                            onOpenArtist = { viewModel.openBrowseById(it) }
                                        )
                                        else -> LibraryScreen(
                                            likedTracks = likedTracks,
                                            likedIds = likedIds,
                                            recentTracks = recentTracks,
                                            playlists = playlists,
                                            downloadMap = downloadMap,
                                            playbackState = playbackState,
                                            observePlaylistTracks = { viewModel.observePlaylistTracks(it) },
                                            onPlayTracks = { list, idx -> viewModel.player.playTracks(list, idx) },
                                            onDownloadTrack = { viewModel.downloadTrack(it) },
                                            onDownloadTracks = { viewModel.downloadTracks(it) },
                                            onDeleteDownload = { id, done -> viewModel.cancelOrDeleteDownload(id, done) },
                                            onToggleLike = { viewModel.toggleLike(it) },
                                            onPlayNext = { viewModel.player.playNext(it) },
                                            onAddToQueue = { viewModel.player.addToQueue(it) },
                                            onAddToPlaylist = { viewModel.openPlaylistPicker(it) },
                                            onCreatePlaylist = { viewModel.createPlaylist(it) },
                                            onRemoveFromPlaylist = { plId, vId -> viewModel.removeTrackFromPlaylist(plId, vId) },
                                            onDeletePlaylist = { viewModel.deletePlaylist(it) },
                                            onClearHistory = { viewModel.clearRecentHistory() },
                                            onOpenArtist = { viewModel.openBrowseById(it) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isPlayerExpanded && playbackState.currentTrack != null) {
                        // Registered after the screen content, so Back collapses the player first
                        // even when a screen (e.g. Library playlist detail) has its own handler.
                        BackHandler { isPlayerExpanded = false }
                        FullPlayerOverlay(
                            playbackState = playbackState,
                            downloadMap = downloadMap,
                            likedIds = likedIds,
                            lyricsState = lyricsState,
                            dynamicAccentEnabled = settings.dynamicArtworkAccent,
                            onCollapse = { isPlayerExpanded = false },
                            onTogglePlayPause = { viewModel.player.togglePlayPause() },
                            onSeekTo = { viewModel.player.seekTo(it) },
                            onPrevious = { viewModel.player.skipToPrevious() },
                            onNext = { viewModel.player.skipToNext() },
                            onToggleShuffle = { viewModel.player.toggleShuffle() },
                            onCycleRepeat = { viewModel.player.cycleRepeatMode() },
                            onToggleLike = { viewModel.toggleLike(it) },
                            onDownloadTrack = { viewModel.downloadTrack(it) },
                            onDeleteDownload = { id, done -> viewModel.cancelOrDeleteDownload(id, done) },
                            onLoadLyrics = { viewModel.loadLyricsForCurrent() },
                            onSetSpeed = { viewModel.player.setPlaybackSpeed(it) },
                            onSetSleepTimer = { viewModel.player.setSleepTimerMinutes(it) },
                            onJumpToQueueIndex = { viewModel.player.jumpToQueueIndex(it) },
                            onRemoveFromQueue = { viewModel.player.removeFromQueue(it) },
                            onOpenArtist = { viewModel.openBrowseById(it) },
                            onAddToPlaylist = { viewModel.openPlaylistPicker(it) }
                        )
                    }

                    pickerTrack?.let { tr ->
                        PlaylistPickerDialog(
                            track = tr,
                            playlists = playlists,
                            onDismiss = { viewModel.dismissPlaylistPicker() },
                            onCreateAndAdd = { name -> viewModel.createPlaylist(name, tr) },
                            onAddToExisting = { pl -> viewModel.addTrackToPlaylist(pl.id, pl.name, tr) }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val data = intent?.data ?: return
        val videoId = data.getQueryParameter("v")
        val listId = data.getQueryParameter("list")
        if (!videoId.isNullOrBlank()) {
            viewModel.player.playTrack(
                Track(
                    videoId = videoId,
                    title = "YouTube Music Track",
                    artist = "Loading..."
                )
            )
        } else if (!listId.isNullOrBlank()) {
            val browseId = if (listId.startsWith("VL")) listId else "VL$listId"
            viewModel.openBrowseById(browseId)
        }
    }
}
