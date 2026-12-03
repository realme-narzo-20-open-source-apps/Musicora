package app.harmonia.ytmusic.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import app.harmonia.ytmusic.ui.theme.CrimsonRed
import app.harmonia.ytmusic.ui.components.ScreenTopBar
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.harmonia.ytmusic.data.model.CollectionBrowseItem
import app.harmonia.ytmusic.data.model.DownloadedTrack
import app.harmonia.ytmusic.data.model.PlaybackUiState
import app.harmonia.ytmusic.data.model.Track
import app.harmonia.ytmusic.data.model.TrackBrowseItem
import app.harmonia.ytmusic.ui.HomeUiState
import app.harmonia.ytmusic.ui.components.ArtworkImage
import app.harmonia.ytmusic.ui.components.CollectionCard
import app.harmonia.ytmusic.ui.components.CompactButtonPadding
import app.harmonia.ytmusic.ui.components.OfflineBanner
import app.harmonia.ytmusic.ui.components.TrackRow
import app.harmonia.ytmusic.ui.theme.HarmoniaAccent
import app.harmonia.ytmusic.ui.theme.HarmoniaEmerald
import app.harmonia.ytmusic.ui.theme.HarmoniaSurface
import app.harmonia.ytmusic.ui.theme.HarmoniaSurfaceHigh
import app.harmonia.ytmusic.ui.theme.HarmoniaTextSecondary

@Composable
fun HomeScreen(
    homeState: HomeUiState,
    isOnline: Boolean,
    offlineModeOnly: Boolean,
    completedDownloads: List<DownloadedTrack>,
    recentTracks: List<Track>,
    downloadMap: Map<String, DownloadedTrack>,
    likedIds: Set<String>,
    playbackState: PlaybackUiState,
    onRefresh: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onOpenBrowse: (CollectionBrowseItem) -> Unit,
    onOpenDownloads: () -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onDeleteDownload: (String, Boolean) -> Unit,
    onToggleLike: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onOpenArtist: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen")
    ) {
    // Header: brand tile + bold name, then refresh / search / settings.
    ScreenTopBar(
        title = "Musicora",
        titleContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(CrimsonRed),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Musicora",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        },
        actions = {
            IconButton(onClick = onRefresh, modifier = Modifier.testTag("home_refresh")) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh feed")
            }
            IconButton(onClick = onOpenSearch, modifier = Modifier.testTag("home_search_btn")) {
                Icon(Icons.Rounded.Search, contentDescription = "Search")
            }
            IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("home_settings_btn")) {
                Icon(Icons.Rounded.Settings, contentDescription = "Settings")
            }
        }
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {

        if (!isOnline || offlineModeOnly) {
            item {
                OfflineBanner(
                    isOfflineMode = offlineModeOnly,
                    onOpenDownloads = onOpenDownloads
                )
            }
        }

        if (completedDownloads.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Downloaded (${completedDownloads.size})",
                    actionLabel = "See All",
                    onAction = onOpenDownloads
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            onPlayTracks(completedDownloads.map { it.track }, 0)
                        },
                        contentPadding = CompactButtonPadding,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play All", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            onPlayTracks(completedDownloads.map { it.track }.shuffled(), 0)
                        },
                        contentPadding = CompactButtonPadding,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Shuffle, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Shuffle", maxLines = 1)
                    }
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(completedDownloads.take(12), key = { "offline_${it.track.videoId}" }) { dl ->
                        Surface(
                            onClick = { onPlayTrack(dl.track) },
                            color = HarmoniaSurface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.width(136.dp)
                        ) {
                            Column(Modifier.padding(8.dp)) {
                                Box {
                                    ArtworkImage(
                                        url = dl.track.thumbnailUrl,
                                        localArtPath = dl.localArtPath,
                                        contentDescription = dl.track.title,
                                        sizePx = 256,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(116.dp)
                                    )
                                    Icon(
                                        Icons.Rounded.DownloadDone,
                                        contentDescription = null,
                                        tint = HarmoniaEmerald,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                            .size(18.dp)
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    dl.track.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    dl.track.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = HarmoniaTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        if (recentTracks.isNotEmpty()) {
            item {
                SectionHeader(title = "Recently Played")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(recentTracks.take(12), key = { _, tr -> "recent_${tr.videoId}" }) { _, track ->
                        val dl = downloadMap[track.videoId]
                        Column(
                            modifier = Modifier
                                .width(116.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onPlayTrack(track) }
                        ) {
                            ArtworkImage(
                                url = track.thumbnailUrl,
                                localArtPath = dl?.localArtPath,
                                contentDescription = track.title,
                                sizePx = 240,
                                modifier = Modifier.size(116.dp)
                            )
                            Spacer(Modifier.height(5.dp))
                            Text(
                                track.title,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                track.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = HarmoniaTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (homeState.isLoading && homeState.sections.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = HarmoniaAccent)
                }
            }
        } else if (homeState.error != null && homeState.sections.isEmpty() && isOnline && !offlineModeOnly) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(homeState.error, style = MaterialTheme.typography.bodyMedium, color = HarmoniaTextSecondary)
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = onRefresh) { Text("Retry") }
                }
            }
        }

        // Keys include the section index and items are de-duplicated: a feed that repeats a
        // song inside a shelf (or two shelves sharing a title) would otherwise crash the
        // LazyColumn with "Key was already used".
        homeState.sections.forEachIndexed { sectionIdx, section ->
            val sectionKey = "${sectionIdx}_${section.title}"
            item(key = "header_$sectionKey") {
                SectionHeader(title = section.title)
            }
            if (section.isTrackRowLayout) {
                val trackItems = section.items.filterIsInstance<TrackBrowseItem>().distinctBy { it.id }
                itemsIndexed(
                    trackItems.take(8),
                    key = { _, item -> "home_tr_${sectionKey}_${item.id}" }
                ) { _, item ->
                    val track = item.track
                    TrackRow(
                        track = track,
                        downloadInfo = downloadMap[track.videoId],
                        isCurrentTrack = playbackState.currentTrack?.videoId == track.videoId,
                        isPlaying = playbackState.isPlaying,
                        isLiked = track.videoId in likedIds,
                        onClick = { onPlayTrack(track) },
                        onDownloadClick = { onDownloadTrack(track) },
                        onDeleteDownload = {
                            onDeleteDownload(
                                track.videoId,
                                downloadMap[track.videoId]?.status?.name == "COMPLETED"
                            )
                        },
                        onToggleLike = { onToggleLike(track) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onOpenArtist = onOpenArtist
                    )
                }
            } else {
                item(key = "carousel_$sectionKey") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(section.items.distinctBy { it.id }, key = { "card_${it.id}" }) { entry ->
                            when (entry) {
                                is CollectionBrowseItem -> {
                                    if (entry.type == app.harmonia.ytmusic.data.model.CollectionType.MOOD_CATEGORY &&
                                        entry.thumbnailUrl.isBlank()
                                    ) {
                                        Surface(
                                            onClick = { onOpenBrowse(entry) },
                                            color = HarmoniaSurfaceHigh,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .width(156.dp)
                                                .height(54.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(4.dp)
                                                        .height(26.dp)
                                                        .clip(RoundedCornerShape(2.dp))
                                                        .background(HarmoniaAccent)
                                                )
                                                Spacer(Modifier.width(10.dp))
                                                Text(
                                                    text = entry.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    } else {
                                        CollectionCard(
                                            item = entry,
                                            onClick = { onOpenBrowse(entry) }
                                        )
                                    }
                                }
                                is TrackBrowseItem -> Column(
                                    modifier = Modifier
                                        .width(138.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onPlayTrack(entry.track) }
                                        .padding(4.dp)
                                ) {
                                    ArtworkImage(
                                        url = entry.thumbnailUrl,
                                        localArtPath = downloadMap[entry.track.videoId]?.localArtPath,
                                        contentDescription = entry.title,
                                        sizePx = 300,
                                        modifier = Modifier.size(130.dp)
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        entry.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        entry.track.artist,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = HarmoniaTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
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

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, color = HarmoniaAccent)
            }
        }
    }
}
