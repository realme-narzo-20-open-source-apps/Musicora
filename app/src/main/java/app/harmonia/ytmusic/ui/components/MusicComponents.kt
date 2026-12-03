package app.harmonia.ytmusic.ui.components

import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistRemove
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.unit.sp
import androidx.palette.graphics.Palette
import app.harmonia.ytmusic.data.model.CollectionBrowseItem
import app.harmonia.ytmusic.data.model.CollectionType
import app.harmonia.ytmusic.data.model.DownloadStatus
import app.harmonia.ytmusic.data.model.DownloadedTrack
import app.harmonia.ytmusic.data.model.PlaybackUiState
import app.harmonia.ytmusic.data.model.RepeatMode
import app.harmonia.ytmusic.data.model.Track
import app.harmonia.ytmusic.data.model.UserPlaylist
import app.harmonia.ytmusic.data.model.formatDurationMs
import app.harmonia.ytmusic.data.model.normalizeThumbnailUrl
import app.harmonia.ytmusic.ui.LyricsUiState
import app.harmonia.ytmusic.ui.theme.HarmoniaAccent
import app.harmonia.ytmusic.ui.theme.HarmoniaBackground
import app.harmonia.ytmusic.ui.theme.HarmoniaEmerald
import app.harmonia.ytmusic.ui.theme.HarmoniaSurfaceHigh
import app.harmonia.ytmusic.ui.theme.HarmoniaTextSecondary
import coil.Coil
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ArtworkImage(
    url: String,
    localArtPath: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    sizePx: Int = 256,
    isCircle: Boolean = false,
    cornerRadius: Dp = 10.dp
) {
    val context = LocalContext.current
    val modelData: Any? = remember(localArtPath, url, sizePx) {
        val localFile = localArtPath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
        localFile ?: normalizeThumbnailUrl(url, sizePx).takeIf { it.isNotBlank() }
    }
    val shape = if (isCircle) CircleShape else RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .clip(shape)
            .background(HarmoniaSurfaceHigh),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = HarmoniaTextSecondary.copy(alpha = 0.45f),
            modifier = Modifier.size(24.dp)
        )
        if (modelData != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(modelData)
                    .size(sizePx)
                    .precision(Precision.INEXACT)
                    .allowHardware(true)
                    .build(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun TrackRow(
    track: Track,
    downloadInfo: DownloadedTrack?,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    isLiked: Boolean,
    onClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onDeleteDownload: () -> Unit,
    onToggleLike: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenArtist: ((String) -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val isDownloaded = downloadInfo?.status == DownloadStatus.COMPLETED

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (isCurrentTrack) HarmoniaAccent.copy(alpha = 0.09f) else Color.Transparent)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag("track_row_${track.videoId}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(contentAlignment = Alignment.Center) {
            ArtworkImage(
                url = track.thumbnailUrl,
                localArtPath = downloadInfo?.localArtPath,
                contentDescription = track.title,
                sizePx = 220,
                modifier = Modifier.size(50.dp)
            )
            if (isCurrentTrack && isPlaying) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.52f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "Playing",
                        tint = HarmoniaAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = if (isCurrentTrack) HarmoniaAccent else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isDownloaded) {
                    Icon(
                        imageVector = Icons.Rounded.OfflinePin,
                        contentDescription = "Downloaded",
                        tint = HarmoniaEmerald,
                        modifier = Modifier
                            .size(14.dp)
                            .padding(end = 3.dp)
                    )
                }
                val sub = buildString {
                    append(track.artist)
                    if (!track.durationText.isNullOrBlank()) append(" · ${track.durationText}")
                    else if (track.durationMs > 0L) append(" · ${formatDurationMs(track.durationMs)}")
                }
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = HarmoniaTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        DownloadActionButton(
            downloadInfo = downloadInfo,
            onDownload = onDownloadClick,
            onCancelOrDelete = onDeleteDownload,
            modifier = Modifier.testTag("download_btn_${track.videoId}")
        )

        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Track options",
                    tint = HarmoniaTextSecondary
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Play Next") },
                    leadingIcon = { Icon(Icons.Rounded.PlayArrow, null) },
                    onClick = {
                        menuExpanded = false
                        onPlayNext()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Add to Queue") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, null) },
                    onClick = {
                        menuExpanded = false
                        onAddToQueue()
                    }
                )
                DropdownMenuItem(
                    text = { Text(if (isLiked) "Remove from Liked" else "Like Song") },
                    leadingIcon = {
                        Icon(
                            if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            null,
                            tint = if (isLiked) HarmoniaAccent else LocalContentColor.current
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onToggleLike()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Add to Playlist") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null) },
                    onClick = {
                        menuExpanded = false
                        onAddToPlaylist()
                    }
                )
                if (onRemoveFromPlaylist != null) {
                    DropdownMenuItem(
                        text = { Text("Remove from Playlist") },
                        leadingIcon = { Icon(Icons.Rounded.PlaylistRemove, null) },
                        onClick = {
                            menuExpanded = false
                            onRemoveFromPlaylist()
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text(if (isDownloaded) "Remove Download" else "Download") },
                    leadingIcon = {
                        Icon(if (isDownloaded) Icons.Rounded.DeleteOutline else Icons.Rounded.DownloadForOffline, null)
                    },
                    onClick = {
                        menuExpanded = false
                        if (isDownloaded) onDeleteDownload() else onDownloadClick()
                    }
                )
                val artistId = track.artistId
                if (!artistId.isNullOrBlank() && onOpenArtist != null) {
                    DropdownMenuItem(
                        text = { Text("Go to Artist") },
                        leadingIcon = { Icon(Icons.Rounded.Person, null) },
                        onClick = {
                            menuExpanded = false
                            onOpenArtist(artistId)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun DownloadActionButton(
    downloadInfo: DownloadedTrack?,
    onDownload: () -> Unit,
    onCancelOrDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (downloadInfo?.status) {
        DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING -> {
            IconButton(onClick = onCancelOrDelete, modifier = modifier) {
                Box(contentAlignment = Alignment.Center) {
                    if (downloadInfo.progressPercent > 0) {
                        CircularProgressIndicator(
                            progress = { downloadInfo.progressPercent / 100f },
                            modifier = Modifier.size(22.dp),
                            color = HarmoniaAccent,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = HarmoniaAccent,
                            strokeWidth = 2.5.dp
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cancel download",
                        tint = HarmoniaTextSecondary,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }
        DownloadStatus.COMPLETED -> {
            // The "downloaded" badge doubles as the delete button. One accidental tap used to
            // wipe the offline file instantly, so ask first.
            var confirmRemove by remember { mutableStateOf(false) }
            IconButton(onClick = { confirmRemove = true }, modifier = modifier) {
                Icon(
                    imageVector = Icons.Rounded.DownloadDone,
                    contentDescription = "Downloaded. Tap to remove",
                    tint = HarmoniaEmerald
                )
            }
            if (confirmRemove) {
                AlertDialog(
                    onDismissRequest = { confirmRemove = false },
                    title = { Text("Remove download?") },
                    text = {
                        Text(
                            "\"${downloadInfo.track.title}\" will be removed from your downloads.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            confirmRemove = false
                            onCancelOrDelete()
                        }) { Text("Remove") }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmRemove = false }) { Text("Cancel") }
                    }
                )
            }
        }
        else -> {
            IconButton(onClick = onDownload, modifier = modifier) {
                Icon(
                    imageVector = Icons.Rounded.DownloadForOffline,
                    contentDescription = "Download",
                    tint = HarmoniaTextSecondary
                )
            }
        }
    }
}

@Composable
fun CollectionCard(
    item: CollectionBrowseItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isArtist = item.type == CollectionType.ARTIST
    Column(
        modifier = modifier
            .width(138.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(4.dp)
    ) {
        ArtworkImage(
            url = item.thumbnailUrl,
            localArtPath = null,
            contentDescription = item.title,
            sizePx = 360,
            isCircle = isArtist,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        )
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (isArtist) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.fillMaxWidth()
        )
        if (item.subtitle.isNotBlank()) {
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = HarmoniaTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (isArtist) TextAlign.Center else TextAlign.Start,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun OfflineBanner(
    isOfflineMode: Boolean,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onOpenDownloads,
        color = HarmoniaSurfaceHigh,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.WifiOff,
                contentDescription = null,
                tint = HarmoniaEmerald,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isOfflineMode) "Downloads Only Is On" else "No Internet Connection",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "Tap to listen to your downloaded songs",
                    style = MaterialTheme.typography.bodySmall,
                    color = HarmoniaTextSecondary
                )
            }
            Text(
                text = "Downloads",
                color = HarmoniaEmerald,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun MiniPlayer(
    playbackState: PlaybackUiState,
    downloadInfo: DownloadedTrack?,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = playbackState.currentTrack ?: return
    val progress = if (playbackState.durationMs > 0L) {
        (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onExpand)
            .testTag("mini_player")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            PlainLinearProgress(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArtworkImage(
                    url = track.thumbnailUrl,
                    localArtPath = downloadInfo?.localArtPath,
                    contentDescription = track.title,
                    sizePx = 192,
                    cornerRadius = 6.dp,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (downloadInfo?.status == DownloadStatus.COMPLETED || playbackState.isPlayingLocalFile) {
                            Icon(
                                imageVector = Icons.Rounded.OfflinePin,
                                contentDescription = "Downloaded",
                                tint = HarmoniaEmerald,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = HarmoniaTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (playbackState.isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .size(20.dp),
                        color = HarmoniaAccent,
                        strokeWidth = 2.dp
                    )
                }
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.testTag("mini_play_pause")
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = onNext,
                    modifier = Modifier.testTag("mini_next")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

/** Tighter than Material's 24dp default so two side-by-side buttons don't wrap on 360dp screens. */
val CompactButtonPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)

/**
 * A flat progress line. Material 3 (1.3+) draws a gap between the active and inactive parts and a
 * dot "stop indicator" at the end, which shows up as a stray red dot on thin progress bars.
 */
@Composable
fun PlainLinearProgress(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = HarmoniaAccent,
    trackColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
    strokeCap: StrokeCap = StrokeCap.Butt
) {
    LinearProgressIndicator(
        progress = progress,
        modifier = modifier,
        color = color,
        trackColor = trackColor,
        strokeCap = strokeCap,
        gapSize = 0.dp,
        drawStopIndicator = {}
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullPlayerOverlay(
    playbackState: PlaybackUiState,
    downloadMap: Map<String, DownloadedTrack>,
    likedIds: Set<String>,
    lyricsState: LyricsUiState,
    dynamicAccentEnabled: Boolean,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: (Track) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onDeleteDownload: (String, Boolean) -> Unit,
    onLoadLyrics: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onOpenArtist: (String) -> Unit,
    onAddToPlaylist: (Track) -> Unit
) {
    val track = playbackState.currentTrack ?: return
    val context = LocalContext.current
    val downloadInfo = downloadMap[track.videoId]
    val isDownloaded = downloadInfo?.status == DownloadStatus.COMPLETED
    val isLiked = track.videoId in likedIds

    var showLyrics by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showSleepMenu by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }

    val accent = HarmoniaAccent
    val onBg = MaterialTheme.colorScheme.onBackground
    var dynamicTint by remember { mutableStateOf(accent) }
    LaunchedEffect(track.videoId, dynamicAccentEnabled, downloadInfo?.localArtPath, accent) {
        if (!dynamicAccentEnabled) {
            dynamicTint = accent
            return@LaunchedEffect
        }
        val source: Any? = downloadInfo?.localArtPath?.let(::File)?.takeIf { it.exists() }
            ?: normalizeThumbnailUrl(track.thumbnailUrl, 256).takeIf { it.isNotBlank() }
        if (source != null) {
            val extracted = withContext(Dispatchers.IO) {
                runCatching {
                    val req = ImageRequest.Builder(context)
                        .data(source)
                        .size(128)
                        .allowHardware(false)
                        .build()
                    val bmp = (Coil.imageLoader(context).execute(req).drawable as? BitmapDrawable)?.bitmap
                        ?: return@runCatching null
                    val palette = Palette.from(bmp).maximumColorCount(8).generate()
                    val rgb = palette.getVibrantColor(palette.getMutedColor(accent.toArgb()))
                    Color(rgb)
                }.getOrNull()
            }
            if (extracted != null) dynamicTint = extracted
        }
    }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableFloatStateOf(0f) }
    val sliderValue = if (isScrubbing) scrubPositionMs else playbackState.positionMs.toFloat()
    val durationFloat = playbackState.durationMs.coerceAtLeast(1L).toFloat()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(HarmoniaBackground)
            .background(
                Brush.verticalGradient(
                    listOf(
                        dynamicTint.copy(alpha = 0.36f),
                        HarmoniaBackground,
                        HarmoniaBackground
                    )
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("full_player")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onCollapse, modifier = Modifier.testTag("collapse_player")) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimize player", tint = onBg)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "NOW PLAYING",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = HarmoniaTextSecondary
                    )
                    if (playbackState.sleepTimerRemainingMs != null) {
                        Text(
                            text = "Sleep ${formatDurationMs(playbackState.sleepTimerRemainingMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = HarmoniaAccent
                        )
                    }
                }
                IconButton(onClick = { onAddToPlaylist(track) }) {
                    Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "Add to playlist", tint = onBg)
                }
            }

            // Middle content: Artwork OR Lyrics OR Queue
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                when {
                    showQueue -> {
                        // Open the queue at the playing track (one row of context above it)
                        // instead of always at the top of a possibly 50+ item radio queue.
                        val queueListState = rememberLazyListState(
                            initialFirstVisibleItemIndex = playbackState.currentIndex.coerceAtLeast(0)
                        )
                        LazyColumn(state = queueListState, modifier = Modifier.fillMaxSize()) {
                            item {
                                Text(
                                    text = "Up Next (${playbackState.queue.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                            itemsIndexed(playbackState.queue) { idx, qTrack ->
                                val isCur = idx == playbackState.currentIndex
                                val qDown = downloadMap[qTrack.videoId]?.status == DownloadStatus.COMPLETED
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onJumpToQueueIndex(idx) }
                                        .background(
                                            if (isCur) HarmoniaAccent.copy(alpha = 0.14f) else Color.Transparent,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ArtworkImage(
                                        url = qTrack.thumbnailUrl,
                                        localArtPath = downloadMap[qTrack.videoId]?.localArtPath,
                                        contentDescription = qTrack.title,
                                        sizePx = 128,
                                        modifier = Modifier.size(42.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = qTrack.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isCur) HarmoniaAccent else onBg,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (qDown) "Downloaded · ${qTrack.artist}" else qTrack.artist,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = HarmoniaTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (!isCur) {
                                        IconButton(onClick = { onRemoveFromQueue(idx) }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Remove from queue", tint = HarmoniaTextSecondary)
                                        }
                                    } else {
                                        // Same footprint as the remove button so the playing row
                                        // isn't shorter than the rest of the queue.
                                        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Rounded.GraphicEq,
                                                contentDescription = "Now playing",
                                                tint = HarmoniaAccent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    showLyrics -> {
                        LaunchedEffect(track.videoId) { onLoadLyrics() }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    lyricsState.isLoading -> CircularProgressIndicator(color = HarmoniaAccent)
                                    lyricsState.result != null -> {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .verticalScroll(rememberScrollState())
                                        ) {
                                            Text(
                                                text = lyricsState.result.lyrics,
                                                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp),
                                                color = onBg
                                            )
                                            lyricsState.result.source?.let { src ->
                                                Spacer(Modifier.height(14.dp))
                                                Text(src, style = MaterialTheme.typography.bodySmall, color = HarmoniaTextSecondary)
                                            }
                                        }
                                    }
                                    else -> Text(
                                        text = lyricsState.error ?: "No lyrics found",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = HarmoniaTextSecondary
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        ArtworkImage(
                            url = track.thumbnailUrl,
                            localArtPath = downloadInfo?.localArtPath,
                            contentDescription = track.title,
                            sizePx = 544,
                            modifier = Modifier
                                .fillMaxWidth(0.84f)
                                .aspectRatio(1f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Track Metadata & Quick Heart + Download
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = onBg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = HarmoniaTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(enabled = !track.artistId.isNullOrBlank()) {
                            track.artistId?.let {
                                onCollapse()
                                onOpenArtist(it)
                            }
                        }
                    )
                }
                DownloadActionButton(
                    downloadInfo = downloadInfo,
                    onDownload = { onDownloadTrack(track) },
                    onCancelOrDelete = { onDeleteDownload(track.videoId, isDownloaded) },
                    modifier = Modifier.testTag("full_player_download")
                )
                IconButton(onClick = { onToggleLike(track) }) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isLiked) "Remove from liked songs" else "Like",
                        tint = if (isLiked) HarmoniaAccent else onBg
                    )
                }
            }

            // Seekbar: a thin 4dp track with a round thumb. The Material 3 default is a 16dp
            // slab with a bar thumb, a gap around it and a stop dot, which is far too heavy here.
            val seekColors = SliderDefaults.colors(
                thumbColor = onBg,
                activeTrackColor = HarmoniaAccent,
                inactiveTrackColor = MaterialTheme.colorScheme.outline
            )
            val seekInteraction = remember { MutableInteractionSource() }
            Slider(
                value = sliderValue.coerceIn(0f, durationFloat),
                onValueChange = {
                    isScrubbing = true
                    scrubPositionMs = it
                },
                onValueChangeFinished = {
                    isScrubbing = false
                    onSeekTo(scrubPositionMs.toLong())
                },
                valueRange = 0f..durationFloat,
                colors = seekColors,
                interactionSource = seekInteraction,
                thumb = {
                    val dragged by seekInteraction.collectIsDraggedAsState()
                    val pressed by seekInteraction.collectIsPressedAsState()
                    // Fixed layout size so the track doesn't shift when the dot grows.
                    Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .size(if (dragged || pressed) 18.dp else 13.dp)
                                .background(onBg, CircleShape)
                        )
                    }
                },
                track = { sliderState ->
                    SliderDefaults.Track(
                        sliderState = sliderState,
                        modifier = Modifier.height(4.dp),
                        colors = seekColors,
                        drawStopIndicator = null,
                        thumbTrackGapSize = 0.dp,
                        trackInsideCornerSize = 0.dp
                    )
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatDurationMs(sliderValue.toLong()), style = MaterialTheme.typography.labelMedium, color = HarmoniaTextSecondary)
                Text(formatDurationMs(playbackState.durationMs), style = MaterialTheme.typography.labelMedium, color = HarmoniaTextSecondary)
            }

            Spacer(Modifier.height(8.dp))

            // Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (playbackState.shuffleEnabled) HarmoniaAccent else HarmoniaTextSecondary
                    )
                }
                IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        tint = onBg,
                        modifier = Modifier.size(34.dp)
                    )
                }
                FilledIconButton(
                    onClick = onTogglePlayPause,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = onBg),
                    modifier = Modifier
                        .size(66.dp)
                        .testTag("full_play_pause")
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                        tint = HarmoniaBackground,
                        modifier = Modifier.size(36.dp)
                    )
                }
                IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = onBg,
                        modifier = Modifier.size(34.dp)
                    )
                }
                IconButton(onClick = onCycleRepeat) {
                    Icon(
                        imageVector = if (playbackState.repeatMode == RepeatMode.ONE) {
                            Icons.Rounded.RepeatOne
                        } else {
                            Icons.Rounded.Repeat
                        },
                        contentDescription = "Repeat",
                        tint = if (playbackState.repeatMode != RepeatMode.OFF) HarmoniaAccent else HarmoniaTextSecondary
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Secondary Actions Row: Lyrics, Queue, Speed, Sleep Timer.
            // Equal-width cells: with SpaceEvenly the whole row shifted sideways whenever the
            // speed label changed width ("1.0x" -> "1.25x"), and it overflowed on 360dp screens.
            val timerActive = playbackState.sleepTimerRemainingMs != null
            Row(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    PlayerActionButton(
                        icon = Icons.Rounded.Lyrics,
                        label = "Lyrics",
                        active = showLyrics,
                        onClick = {
                            showQueue = false
                            showLyrics = !showLyrics
                        }
                    )
                }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    PlayerActionButton(
                        icon = Icons.AutoMirrored.Rounded.QueueMusic,
                        label = "Queue",
                        active = showQueue,
                        onClick = {
                            showLyrics = false
                            showQueue = !showQueue
                        }
                    )
                }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    PlayerActionButton(
                        icon = Icons.Rounded.Speed,
                        label = formatSpeed(playbackState.playbackSpeed),
                        active = abs(playbackState.playbackSpeed - 1f) > 0.01f,
                        onClick = { showSpeedMenu = true }
                    )
                    DropdownMenu(
                        expanded = showSpeedMenu,
                        onDismissRequest = { showSpeedMenu = false }
                    ) {
                        listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { spd ->
                            val isCurrent = abs(playbackState.playbackSpeed - spd) < 0.01f
                            DropdownMenuItem(
                                text = { Text(formatSpeed(spd)) },
                                trailingIcon = if (isCurrent) {
                                    { Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = HarmoniaAccent) }
                                } else null,
                                onClick = {
                                    showSpeedMenu = false
                                    onSetSpeed(spd)
                                }
                            )
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    PlayerActionButton(
                        icon = Icons.Rounded.Bedtime,
                        label = "Sleep",
                        active = timerActive,
                        onClick = { showSleepMenu = true }
                    )
                    DropdownMenu(
                        expanded = showSleepMenu,
                        onDismissRequest = { showSleepMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (timerActive) "Turn off timer" else "Off") },
                            trailingIcon = if (!timerActive) {
                                { Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = HarmoniaAccent) }
                            } else null,
                            onClick = {
                                showSleepMenu = false
                                onSetSleepTimer(null)
                            }
                        )
                        listOf(15, 30, 60).forEach { mins ->
                            DropdownMenuItem(
                                text = { Text("$mins min") },
                                onClick = {
                                    showSleepMenu = false
                                    onSetSleepTimer(mins)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerActionButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (active) HarmoniaAccent else HarmoniaTextSecondary
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        modifier = modifier
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun formatSpeed(speed: Float): String = "${(speed * 100f).roundToInt() / 100f}x"

@Composable
fun PlaylistPickerDialog(
    track: Track,
    playlists: List<UserPlaylist>,
    onDismiss: () -> Unit,
    onCreateAndAdd: (String) -> Unit,
    onAddToExisting: (UserPlaylist) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to Playlist") },
        text = {
            // Scrollable: with more than a handful of playlists the list used to be clipped by
            // the dialog with no way to reach the rest.
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("New playlist name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (newName.isNotBlank()) onCreateAndAdd(newName)
                    }),
                    modifier = Modifier.fillMaxWidth()
                )
                if (playlists.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Or add to an existing playlist", style = MaterialTheme.typography.labelMedium, color = HarmoniaTextSecondary)
                    Spacer(Modifier.height(4.dp))
                }
                playlists.forEach { pl ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onAddToExisting(pl) }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Was a check-circle, which read as "already added".
                        Icon(
                            Icons.AutoMirrored.Rounded.PlaylistAdd,
                            null,
                            tint = HarmoniaAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            pl.name,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            if (pl.trackCount == 1) "1 song" else "${pl.trackCount} songs",
                            style = MaterialTheme.typography.bodySmall,
                            color = HarmoniaTextSecondary
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (newName.isNotBlank()) onCreateAndAdd(newName) },
                enabled = newName.isNotBlank()
            ) {
                Text("Create & Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
