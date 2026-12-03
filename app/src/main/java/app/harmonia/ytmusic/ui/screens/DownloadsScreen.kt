package app.harmonia.ytmusic.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.harmonia.ytmusic.data.model.DownloadStatus
import app.harmonia.ytmusic.data.model.DownloadedTrack
import app.harmonia.ytmusic.data.model.PlaybackUiState
import app.harmonia.ytmusic.data.model.Track
import app.harmonia.ytmusic.data.repository.DownloadRepository
import app.harmonia.ytmusic.ui.components.CompactButtonPadding
import app.harmonia.ytmusic.ui.components.EmptyState
import app.harmonia.ytmusic.ui.components.PlainLinearProgress
import app.harmonia.ytmusic.ui.components.ScreenTopBar
import app.harmonia.ytmusic.ui.components.TrackRow

/** Downloads tab: title + "N saved · size", filter field, then the list. */
@Composable
fun DownloadsScreen(
    allDownloads: List<DownloadedTrack>,
    storageUsedBytes: Long,
    likedIds: Set<String>,
    playbackState: PlaybackUiState,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onDeleteDownload: (String, Boolean) -> Unit,
    onToggleLike: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onOpenArtist: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val completed = allDownloads.filter { it.status == DownloadStatus.COMPLETED }
    val activeOrFailed = allDownloads.filter { it.status != DownloadStatus.COMPLETED }
    val q = query.trim()
    fun DownloadedTrack.matches() = q.isEmpty() ||
        track.title.contains(q, ignoreCase = true) || track.artist.contains(q, ignoreCase = true)
    val shownCompleted = completed.filter { it.matches() }
    val shownActive = activeOrFailed.filter { it.matches() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("downloads_screen"),
    ) {
        ScreenTopBar(
            title = "Downloads",
            subtitle = "${completed.size} saved · ${DownloadRepository.formatBytes(storageUsedBytes)}",
        )

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Filter downloads…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
        )

        if (shownCompleted.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Button(
                    onClick = { onPlayTracks(shownCompleted.map { it.track }, 0) },
                    contentPadding = CompactButtonPadding,
                    modifier = Modifier.weight(1f).testTag("play_all_offline"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Play All", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onPlayTracks(shownCompleted.map { it.track }.shuffled(), 0) },
                    contentPadding = CompactButtonPadding,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Shuffle", maxLines = 1)
                }
            }
        }

        when {
            allDownloads.isEmpty() -> EmptyState(
                icon = Icons.Rounded.DownloadForOffline,
                title = "No downloads yet",
                message = "Tap the download icon on any song to save it to this device.",
                modifier = Modifier.testTag("downloads_empty_state"),
            )
            shownCompleted.isEmpty() && shownActive.isEmpty() -> EmptyState(
                icon = Icons.Rounded.SearchOff,
                title = "No matches",
                message = "No downloaded songs match \"$q\".",
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                if (shownActive.isNotEmpty()) {
                    item(key = "dl_active_header") { SectionHeader(title = "In Progress") }
                    items(shownActive, key = { "dl_act_${it.track.videoId}" }) { item ->
                        ActiveDownloadCard(
                            item = item,
                            onRetry = { onDownloadTrack(item.track) },
                            onRemove = { onDeleteDownload(item.track.videoId, false) },
                        )
                    }
                    if (shownCompleted.isNotEmpty()) {
                        item(key = "dl_done_header") { SectionHeader(title = "Downloaded") }
                    }
                }
                items(shownCompleted, key = { "dl_done_${it.track.videoId}" }) { dl ->
                    TrackRow(
                        track = dl.track,
                        downloadInfo = dl,
                        isCurrentTrack = playbackState.currentTrack?.videoId == dl.track.videoId,
                        isPlaying = playbackState.isPlaying,
                        isLiked = dl.track.videoId in likedIds,
                        onClick = {
                            val list = shownCompleted.map { it.track }
                            val idx = list.indexOfFirst { it.videoId == dl.track.videoId }.coerceAtLeast(0)
                            onPlayTracks(list, idx)
                        },
                        onDownloadClick = {},
                        onDeleteDownload = { onDeleteDownload(dl.track.videoId, true) },
                        onToggleLike = { onToggleLike(dl.track) },
                        onPlayNext = { onPlayNext(dl.track) },
                        onAddToQueue = { onAddToQueue(dl.track) },
                        onAddToPlaylist = { onAddToPlaylist(dl.track) },
                        onOpenArtist = onOpenArtist,
                    )
                }
            }
        }
    }
}

/** Card for a queued, downloading or failed item, with progress and retry/remove actions. */
@Composable
private fun ActiveDownloadCard(
    item: DownloadedTrack,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
) {
    val failed = item.status == DownloadStatus.FAILED
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.track.title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = when (item.status) {
                            DownloadStatus.QUEUED -> "Queued"
                            DownloadStatus.DOWNLOADING -> "Downloading ${item.progressPercent}%"
                            DownloadStatus.FAILED -> item.errorMessage ?: "Failed"
                            else -> item.status.name
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                    )
                }
                if (failed) {
                    IconButton(onClick = onRetry) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Retry download")
                    }
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = if (failed) Icons.Rounded.DeleteOutline else Icons.Rounded.Close,
                        contentDescription = if (failed) "Remove" else "Cancel download",
                    )
                }
            }
            if (!failed) {
                Spacer(Modifier.height(8.dp))
                if (item.progressPercent > 0) {
                    PlainLinearProgress(
                        progress = { item.progressPercent / 100f },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                        strokeCap = StrokeCap.Round,
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
