package app.harmonia.ytmusic.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.harmonia.ytmusic.data.model.DownloadStatus
import app.harmonia.ytmusic.data.model.DownloadedTrack
import app.harmonia.ytmusic.data.model.PlaybackUiState
import app.harmonia.ytmusic.data.model.Track
import app.harmonia.ytmusic.data.model.UserPlaylist
import app.harmonia.ytmusic.ui.components.ArtworkImage
import app.harmonia.ytmusic.ui.components.CompactButtonPadding
import app.harmonia.ytmusic.ui.components.EmptyState
import app.harmonia.ytmusic.ui.components.ScreenTopBar
import app.harmonia.ytmusic.ui.components.TrackRow
import app.harmonia.ytmusic.ui.theme.HarmoniaTextSecondary
import kotlinx.coroutines.flow.StateFlow

@Composable
fun LibraryScreen(
    likedTracks: List<Track>,
    likedIds: Set<String>,
    recentTracks: List<Track>,
    playlists: List<UserPlaylist>,
    downloadMap: Map<String, DownloadedTrack>,
    playbackState: PlaybackUiState,
    observePlaylistTracks: (Long) -> StateFlow<List<Track>>,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onDownloadTracks: (List<Track>) -> Unit,
    onDeleteDownload: (String, Boolean) -> Unit,
    onToggleLike: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRemoveFromPlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onClearHistory: () -> Unit,
    onOpenArtist: (String) -> Unit
) {
    // Saveable (and kept per-tab by the activity's SaveableStateHolder) so switching bottom tabs
    // doesn't reset the Library sub-tab or close the open playlist.
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var activePlaylistId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    val tabs = listOf("Liked", "Playlists", "History")

    val activePlaylist = activePlaylistId?.let { id -> playlists.firstOrNull { it.id == id } }
    if (activePlaylist != null) {
        val pl = activePlaylist
        val tracks by remember(pl.id) { observePlaylistTracks(pl.id) }.collectAsState()
        var confirmDelete by remember { mutableStateOf(false) }

        // System Back used to skip this view entirely and exit the app.
        BackHandler { activePlaylistId = null }

        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopBar(
                title = pl.name,
                subtitle = if (tracks.size == 1) "1 song" else "${tracks.size} songs",
                onBack = { activePlaylistId = null },
                actions = {
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete playlist")
                    }
                }
            )
            if (tracks.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onPlayTracks(tracks, 0) },
                        contentPadding = CompactButtonPadding,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null)
                        Spacer(Modifier.width(4.dp))
                        Text("Play All", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onDownloadTracks(tracks) },
                        contentPadding = CompactButtonPadding,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Download, null)
                        Spacer(Modifier.width(4.dp))
                        Text("Download", maxLines = 1)
                    }
                }
            } else {
                EmptyState(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    title = "This playlist is empty",
                    message = "Add songs from any track's ⋮ menu."
                )
            }

            // Deleting a playlist was a single tap on the trash icon with no undo.
            if (confirmDelete) {
                AlertDialog(
                    onDismissRequest = { confirmDelete = false },
                    title = { Text("Delete playlist?") },
                    text = { Text("\"${pl.name}\" will be permanently deleted. Downloaded songs are kept.") },
                    confirmButton = {
                        TextButton(onClick = {
                            confirmDelete = false
                            activePlaylistId = null
                            onDeletePlaylist(pl.id)
                        }) { Text("Delete") }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
                    }
                )
            }

            LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                items(tracks, key = { "pl_tr_${it.videoId}" }) { track ->
                    val dl = downloadMap[track.videoId]
                    TrackRow(
                        track = track,
                        downloadInfo = dl,
                        isCurrentTrack = playbackState.currentTrack?.videoId == track.videoId,
                        isPlaying = playbackState.isPlaying,
                        isLiked = track.videoId in likedIds,
                        onClick = {
                            val idx = tracks.indexOf(track).coerceAtLeast(0)
                            onPlayTracks(tracks, idx)
                        },
                        onDownloadClick = { onDownloadTrack(track) },
                        onDeleteDownload = { onDeleteDownload(track.videoId, dl?.status == DownloadStatus.COMPLETED) },
                        onToggleLike = { onToggleLike(track) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onRemoveFromPlaylist = { onRemoveFromPlaylist(pl.id, track.videoId) },
                        onOpenArtist = onOpenArtist
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("library_screen")
    ) {
        ScreenTopBar(title = "Library")

        // Scrollable: at the default display size or a larger font the fourth chip overflowed.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEachIndexed { idx, label ->
                FilterChip(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    label = { Text(label) },
                    modifier = Modifier.testTag("library_tab_$label")
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    if (likedTracks.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onPlayTracks(likedTracks, 0) },
                                    contentPadding = CompactButtonPadding,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Play All", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { onDownloadTracks(likedTracks) },
                                    contentPadding = CompactButtonPadding,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Download, null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Download", maxLines = 1)
                                }
                            }
                        }
                    } else {
                        item {
                            EmptyState(
                                icon = Icons.Rounded.FavoriteBorder,
                                title = "No liked songs yet",
                                message = "Tap the heart in the player or Like Song in any track's ⋮ menu."
                            )
                        }
                    }
                    items(likedTracks, key = { "liked_${it.videoId}" }) { track ->
                        val dl = downloadMap[track.videoId]
                        TrackRow(
                            track = track,
                            downloadInfo = dl,
                            isCurrentTrack = playbackState.currentTrack?.videoId == track.videoId,
                            isPlaying = playbackState.isPlaying,
                            isLiked = true,
                            onClick = {
                                val idx = likedTracks.indexOf(track).coerceAtLeast(0)
                                onPlayTracks(likedTracks, idx)
                            },
                            onDownloadClick = { onDownloadTrack(track) },
                            onDeleteDownload = { onDeleteDownload(track.videoId, dl?.status == DownloadStatus.COMPLETED) },
                            onToggleLike = { onToggleLike(track) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                            onOpenArtist = onOpenArtist
                        )
                    }
                }
            }
            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    item {
                        OutlinedButton(
                            onClick = { showCreateDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Add, null)
                            Spacer(Modifier.width(6.dp))
                            Text("New Playlist")
                        }
                    }
                    if (playlists.isEmpty()) {
                        item {
                            EmptyState(
                                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                title = "No playlists yet",
                                message = "Create one, or use Add to Playlist from any song's ⋮ menu."
                            )
                        }
                    }
                    items(playlists, key = { "upl_${it.id}" }) { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { activePlaylistId = pl.id }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ArtworkImage(
                                url = pl.coverArtUrl.orEmpty(),
                                localArtPath = null,
                                contentDescription = pl.name,
                                sizePx = 160,
                                modifier = Modifier.size(50.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    pl.name,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    if (pl.trackCount == 1) "1 song" else "${pl.trackCount} songs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = HarmoniaTextSecondary
                                )
                            }
                            Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, null, tint = HarmoniaTextSecondary)
                        }
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    if (recentTracks.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Play History",
                                actionLabel = "Clear",
                                onAction = { showClearHistoryDialog = true }
                            )
                        }
                    } else {
                        item {
                            EmptyState(
                                icon = Icons.Rounded.History,
                                title = "No play history yet",
                                message = "Songs you play are kept here on this device."
                            )
                        }
                    }
                    items(recentTracks, key = { "hist_tr_${it.videoId}" }) { track ->
                        val dl = downloadMap[track.videoId]
                        TrackRow(
                            track = track,
                            downloadInfo = dl,
                            isCurrentTrack = playbackState.currentTrack?.videoId == track.videoId,
                            isPlaying = playbackState.isPlaying,
                            isLiked = track.videoId in likedIds,
                            onClick = { onPlayTracks(recentTracks, recentTracks.indexOf(track).coerceAtLeast(0)) },
                            onDownloadClick = { onDownloadTrack(track) },
                            onDeleteDownload = { onDeleteDownload(track.videoId, dl?.status == DownloadStatus.COMPLETED) },
                            onToggleLike = { onToggleLike(track) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                            onOpenArtist = onOpenArtist
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        // Naming is the dialog's only job: open with the field focused and the keyboard up.
        val nameFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) { nameFocus.requestFocus() }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Playlist") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (name.isNotBlank()) {
                            onCreatePlaylist(name.trim())
                            showCreateDialog = false
                        }
                    }),
                    modifier = Modifier.fillMaxWidth().focusRequester(nameFocus)
                )
            },
            confirmButton = {
                TextButton(
                    // Was always enabled, so tapping it with an empty name silently did nothing.
                    enabled = name.isNotBlank(),
                    onClick = {
                        onCreatePlaylist(name.trim())
                        showCreateDialog = false
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }

    // One stray tap on "Clear" used to wipe the whole play history (and Home's Recently Played)
    // with no way back.
    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("Clear play history?") },
            text = { Text("Recently played songs will be removed from Library and Home.") },
            confirmButton = {
                TextButton(onClick = {
                    onClearHistory()
                    showClearHistoryDialog = false
                }) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) { Text("Cancel") }
            }
        )
    }
}
