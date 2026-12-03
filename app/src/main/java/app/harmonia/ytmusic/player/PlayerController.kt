package app.harmonia.ytmusic.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import app.harmonia.ytmusic.data.local.AppPreferences
import app.harmonia.ytmusic.data.model.PlaybackUiState
import app.harmonia.ytmusic.data.model.RepeatMode
import app.harmonia.ytmusic.data.model.Track
import app.harmonia.ytmusic.data.model.normalizeThumbnailUrl
import app.harmonia.ytmusic.data.repository.DownloadRepository
import app.harmonia.ytmusic.data.repository.MusicRepository
import app.harmonia.ytmusic.util.NetworkMonitor
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

class PlayerController(
    private val context: Context,
    private val musicRepository: MusicRepository,
    private val downloadRepository: DownloadRepository,
    private val preferences: AppPreferences,
    private val networkMonitor: NetworkMonitor
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val trackRegistry = ConcurrentHashMap<String, Track>()
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var positionJob: Job? = null
    private var radioJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var lastRecordedPlayId: String? = null

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncFromPlayer(player)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            mediaController?.let { syncFromPlayer(it) }
            updatePositionTicker()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            mediaController?.let { syncFromPlayer(it) }
            updatePositionTicker()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val id = mediaItem?.mediaId
            if (id != null && id != lastRecordedPlayId) {
                lastRecordedPlayId = id
                trackRegistry[id]?.let { track ->
                    scope.launch { musicRepository.recordPlay(track) }
                }
            }
            mediaController?.let { syncFromPlayer(it) }
        }

        override fun onPlayerError(error: PlaybackException) {
            val msg = error.cause?.message ?: error.message ?: "Playback error"
            _state.update { it.copy(isBuffering = false, errorMessage = msg) }
        }
    }

    fun connect() {
        scope.launch {
            if (mediaController != null || controllerFuture != null) return@launch
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            val future = MediaController.Builder(context, token).buildAsync()
            controllerFuture = future
            future.addListener({
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    syncFromPlayer(controller)
                    updatePositionTicker()
                }
            }, ContextCompat.getMainExecutor(context))
        }
    }

    private suspend fun awaitController(): MediaController? {
        mediaController?.let { return it }
        if (controllerFuture == null) {
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            controllerFuture = MediaController.Builder(context, token).buildAsync()
        }
        val future = controllerFuture ?: return null
        return suspendCancellableCoroutine { cont ->
            future.addListener({
                val ctrl = runCatching { future.get() }.getOrNull()
                if (ctrl != null && mediaController == null) {
                    mediaController = ctrl
                    ctrl.addListener(playerListener)
                    syncFromPlayer(ctrl)
                    updatePositionTicker()
                }
                if (cont.isActive) cont.resume(ctrl)
            }, ContextCompat.getMainExecutor(context))
        }
    }

    fun playTrack(track: Track, startRadio: Boolean = true) {
        playTracks(listOf(track), startIndex = 0, fetchRadioIfSingle = startRadio)
    }

    fun playTracks(
        tracks: List<Track>,
        startIndex: Int = 0,
        fetchRadioIfSingle: Boolean = false
    ) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        radioJob?.cancel()

        scope.launch {
            val controller = awaitController() ?: return@launch
            val items = tracks.map { track ->
                trackRegistry[track.videoId] = track
                buildMediaItem(track)
            }
            _state.update { it.copy(errorMessage = null, isBuffering = true) }
            controller.setMediaItems(items, safeIndex, 0L)
            controller.prepare()
            controller.play()

            val activeTrack = tracks[safeIndex]
            lastRecordedPlayId = activeTrack.videoId
            musicRepository.recordPlay(activeTrack)

            if (fetchRadioIfSingle &&
                tracks.size == 1 &&
                preferences.current.autoplayRadio &&
                !preferences.current.offlineModeOnly &&
                networkMonitor.checkCurrentOnline()
            ) {
                radioJob = launch {
                    val radioTracks = runCatching {
                        musicRepository.fetchRadioQueue(activeTrack.videoId)
                    }.getOrDefault(emptyList())
                    if (radioTracks.isNotEmpty() && controller.currentMediaItem?.mediaId == activeTrack.videoId) {
                        val extraItems = radioTracks.map { rt ->
                            trackRegistry[rt.videoId] = rt
                            buildMediaItem(rt)
                        }
                        controller.addMediaItems(extraItems)
                        syncFromPlayer(controller)
                    }
                }
            }
        }
    }

    fun playNext(track: Track) {
        scope.launch {
            val controller = awaitController() ?: return@launch
            trackRegistry[track.videoId] = track
            val item = buildMediaItem(track)
            if (controller.mediaItemCount == 0) {
                controller.setMediaItem(item)
                controller.prepare()
                controller.play()
            } else {
                val insertIndex = (controller.currentMediaItemIndex + 1).coerceAtMost(controller.mediaItemCount)
                controller.addMediaItem(insertIndex, item)
                syncFromPlayer(controller)
            }
        }
    }

    fun addToQueue(track: Track) {
        scope.launch {
            val controller = awaitController() ?: return@launch
            trackRegistry[track.videoId] = track
            val item = buildMediaItem(track)
            if (controller.mediaItemCount == 0) {
                controller.setMediaItem(item)
                controller.prepare()
                controller.play()
            } else {
                controller.addMediaItem(item)
                syncFromPlayer(controller)
            }
        }
    }

    fun togglePlayPause() {
        scope.launch {
            val controller = mediaController ?: return@launch
            if (controller.isPlaying) {
                controller.pause()
            } else {
                if (controller.playbackState == Player.STATE_IDLE && controller.mediaItemCount > 0) {
                    controller.prepare()
                }
                controller.play()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        scope.launch {
            val pos = positionMs.coerceAtLeast(0L)
            mediaController?.seekTo(pos)
            _state.update { it.copy(positionMs = pos) }
        }
    }

    fun skipToNext() {
        scope.launch {
            val controller = mediaController ?: return@launch
            if (controller.hasNextMediaItem()) {
                controller.seekToNextMediaItem()
                controller.play()
            }
        }
    }

    fun skipToPrevious() {
        scope.launch {
            val controller = mediaController ?: return@launch
            if (controller.currentPosition > 4_000L) {
                controller.seekTo(0L)
            } else if (controller.hasPreviousMediaItem()) {
                controller.seekToPreviousMediaItem()
                controller.play()
            } else {
                controller.seekTo(0L)
            }
        }
    }

    fun jumpToQueueIndex(index: Int) {
        scope.launch {
            val controller = mediaController ?: return@launch
            if (index in 0 until controller.mediaItemCount) {
                controller.seekTo(index, 0L)
                controller.prepare()
                controller.play()
            }
        }
    }

    fun removeFromQueue(index: Int) {
        scope.launch {
            val controller = mediaController ?: return@launch
            if (index in 0 until controller.mediaItemCount) {
                controller.removeMediaItem(index)
                syncFromPlayer(controller)
            }
        }
    }

    fun toggleShuffle() {
        scope.launch {
            val controller = mediaController ?: return@launch
            controller.shuffleModeEnabled = !controller.shuffleModeEnabled
            syncFromPlayer(controller)
        }
    }

    fun cycleRepeatMode() {
        scope.launch {
            val controller = mediaController ?: return@launch
            controller.repeatMode = when (controller.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            syncFromPlayer(controller)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        scope.launch {
            val clamped = speed.coerceIn(0.5f, 2.0f)
            mediaController?.setPlaybackSpeed(clamped)
            _state.update { it.copy(playbackSpeed = clamped) }
        }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingMs = null) }
            return
        }
        var remaining = minutes * 60_000L
        _state.update { it.copy(sleepTimerRemainingMs = remaining) }
        sleepTimerJob = scope.launch {
            while (remaining > 0L && isActive) {
                delay(1_000L)
                remaining -= 1_000L
                _state.update { it.copy(sleepTimerRemainingMs = remaining.coerceAtLeast(0L)) }
            }
            if (remaining <= 0L) {
                mediaController?.pause()
                _state.update { it.copy(sleepTimerRemainingMs = null) }
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private suspend fun buildMediaItem(track: Track): MediaItem {
        val localArt = downloadRepository.getValidLocalArtFile(track.videoId)
        val localAudio = downloadRepository.getValidLocalAudioFile(track.videoId)
        val artUri = if (localArt != null) {
            Uri.fromFile(localArt)
        } else {
            track.thumbnailUrl.takeIf { it.isNotBlank() }?.let {
                Uri.parse(normalizeThumbnailUrl(it, 544))
            }
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .setArtworkUri(artUri)
            .setExtras(
                PlaybackService.buildTrackExtras(
                    videoId = track.videoId,
                    durationMs = track.durationMs,
                    isOffline = localAudio != null
                )
            )
            .build()

        return MediaItem.Builder()
            .setMediaId(track.videoId)
            .setUri(PlaybackService.buildHarmoniaUri(track.videoId))
            .setMediaMetadata(metadata)
            .build()
    }

    private fun syncFromPlayer(player: Player) {
        val count = player.mediaItemCount
        val queue = (0 until count).mapNotNull { idx ->
            val item = player.getMediaItemAt(idx)
            trackRegistry[item.mediaId] ?: item.toFallbackTrack()
        }
        val currentIdx = player.currentMediaItemIndex.takeIf { it in queue.indices } ?: -1
        val currentTrack = queue.getOrNull(currentIdx)
        val duration = player.duration.takeIf { it > 0L } ?: currentTrack?.durationMs ?: 0L
        val isOfflineFlag = currentTrack?.let { tr ->
            player.currentMediaItem?.mediaMetadata?.extras?.getBoolean("isOffline") ?: false
        } ?: false

        _state.update { prev ->
            prev.copy(
                currentTrack = currentTrack,
                queue = queue,
                currentIndex = currentIdx,
                isPlaying = player.isPlaying,
                isBuffering = player.playbackState == Player.STATE_BUFFERING,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                shuffleEnabled = player.shuffleModeEnabled,
                repeatMode = when (player.repeatMode) {
                    Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                    Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                    else -> RepeatMode.OFF
                },
                playbackSpeed = player.playbackParameters.speed,
                isPlayingLocalFile = isOfflineFlag
            )
        }
    }

    private fun updatePositionTicker() {
        positionJob?.cancel()
        val player = mediaController ?: return
        if (!player.isPlaying) return
        positionJob = scope.launch {
            while (isActive && player.isPlaying) {
                _state.update {
                    val dur = player.duration.takeIf { d -> d > 0L } ?: it.durationMs
                    it.copy(
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                        durationMs = dur
                    )
                }
                delay(500L)
            }
        }
    }

    private fun MediaItem.toFallbackTrack(): Track = Track(
        videoId = mediaId,
        title = mediaMetadata.title?.toString().orEmpty().ifBlank { "Unknown Track" },
        artist = mediaMetadata.artist?.toString().orEmpty().ifBlank { "Unknown Artist" },
        album = mediaMetadata.albumTitle?.toString(),
        durationMs = mediaMetadata.extras?.getLong("durationMs") ?: 0L,
        thumbnailUrl = mediaMetadata.artworkUri?.toString().orEmpty()
    )
}
