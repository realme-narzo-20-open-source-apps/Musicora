package app.harmonia.ytmusic.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.harmonia.ytmusic.data.model.CollectionBrowseItem
import app.harmonia.ytmusic.data.model.CollectionType
import app.harmonia.ytmusic.data.model.DownloadStatus
import app.harmonia.ytmusic.data.model.DownloadedTrack
import app.harmonia.ytmusic.data.model.PlaybackUiState
import app.harmonia.ytmusic.data.model.Track
import app.harmonia.ytmusic.ui.BrowseUiState
import app.harmonia.ytmusic.ui.components.ArtworkImage
import app.harmonia.ytmusic.ui.components.CollectionCard
import app.harmonia.ytmusic.ui.components.CompactButtonPadding
import app.harmonia.ytmusic.ui.components.ScreenTopBar
import app.harmonia.ytmusic.ui.components.TrackRow
import app.harmonia.ytmusic.ui.theme.HarmoniaAccent
import app.harmonia.ytmusic.ui.theme.HarmoniaTextSecondary

@Composable
fun BrowseScreen(
    browseState: BrowseUiState,
    downloadMap: Map<String, DownloadedTrack>,
    likedIds: Set<String>,
    playbackState: PlaybackUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onDownloadAll: (List<Track>) -> Unit,
    onDeleteDownload: (String, Boolean) -> Unit,
    onToggleLike: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onOpenBrowse: (CollectionBrowseItem) -> Unit,
    onOpenArtist: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenTopBar(
            title = browseState.page?.title ?: if (browseState.error != null) "" else "Loading…",
            onBack = onBack
        )

        when {
            browseState.isLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = HarmoniaAccent)
                }
            }
            browseState.error != null -> {
                // Previously a dead end: the error text with no way to try again.
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        browseState.error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = HarmoniaTextSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onRetry) { Text("Retry") }
                }
            }
            browseState.page != null -> {
                val page = browseState.page
                val isArtist = page.type == CollectionType.ARTIST
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    item(key = "br_header") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ArtworkImage(
                                url = page.thumbnailUrl,
                                localArtPath = null,
                                contentDescription = page.title,
                                sizePx = 544,
                                isCircle = isArtist,
                                modifier = Modifier.size(180.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                page.title,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                textAlign = TextAlign.Center
                            )
                            if (page.subtitle.isNotBlank()) {
                                // Artist pages put a full bio paragraph here; cap it at 3 lines
                                // (tap to expand) and center it under the centered title.
                                var expanded by rememberSaveable(page.browseId) { mutableStateOf(false) }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    page.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = HarmoniaTextSecondary,
                                    textAlign = TextAlign.Center,
                                    maxLines = if (expanded) Int.MAX_VALUE else 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { expanded = !expanded }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                            if (page.tracks.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onPlayTracks(page.tracks, 0) },
                                        contentPadding = CompactButtonPadding,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Play All", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { onPlayTracks(page.tracks.shuffled(), 0) },
                                        contentPadding = CompactButtonPadding,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Shuffle, null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Shuffle", maxLines = 1)
                                    }
                                    IconButton(onClick = { onDownloadAll(page.tracks) }) {
                                        Icon(Icons.Rounded.DownloadForOffline, contentDescription = "Download all")
                                    }
                                }
                            }
                        }
                    }

                    if (page.tracks.isNotEmpty()) {
                        itemsIndexed(page.tracks, key = { _, t -> "br_tr_${t.videoId}" }) { idx, track ->
                            val dl = downloadMap[track.videoId]
                            TrackRow(
                                track = track,
                                downloadInfo = dl,
                                isCurrentTrack = playbackState.currentTrack?.videoId == track.videoId,
                                isPlaying = playbackState.isPlaying,
                                isLiked = track.videoId in likedIds,
                                onClick = { onPlayTracks(page.tracks, idx) },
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

                    page.sections.forEachIndexed { secIdx, sec ->
                        // De-duplicate and index the keys: a repeated section title or item id
                        // would throw "Key was already used" and crash the page.
                        val collections = sec.items.filterIsInstance<CollectionBrowseItem>().distinctBy { it.id }
                        if (collections.isNotEmpty()) {
                            item(key = "br_sec_${secIdx}_${sec.title}") {
                                SectionHeader(title = sec.title)
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(collections, key = { "br_col_${it.id}" }) { col ->
                                        CollectionCard(item = col, onClick = { onOpenBrowse(col) })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
