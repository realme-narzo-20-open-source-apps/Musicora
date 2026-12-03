package app.harmonia.ytmusic.player

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import app.harmonia.ytmusic.HarmoniaApp
import app.harmonia.ytmusic.MainActivity
import kotlinx.coroutines.runBlocking
import java.io.IOException

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var lastRetriedMediaId: String? = null

    override fun onCreate() {
        super.onCreate()
        val app = applicationContext as HarmoniaApp
        val container = app.container

        val okHttpFactory = OkHttpDataSource.Factory(container.httpClient)
            .setUserAgent(STREAM_USER_AGENT)
        val upstreamFactory = DefaultDataSource.Factory(this, okHttpFactory)

        val resolvingFactory = ResolvingDataSource.Factory(
            upstreamFactory,
            object : ResolvingDataSource.Resolver {
                override fun resolveDataSpec(dataSpec: DataSpec): DataSpec {
                    val uri = dataSpec.uri
                    if (uri.scheme != SCHEME_HARMONIA) {
                        return dataSpec
                    }
                    val videoId = uri.lastPathSegment
                        ?: throw IOException("Missing videoId in Harmonia URI: $uri")

                    // 1. Always prefer verified local offline file first
                    val localFile = runBlocking {
                        container.downloadRepository.getValidLocalAudioFile(videoId)
                    }
                    if (localFile != null) {
                        return dataSpec.buildUpon()
                            .setUri(Uri.fromFile(localFile))
                            .build()
                    }

                    // 2. Respect explicit Offline-Only mode
                    if (container.preferences.current.offlineModeOnly) {
                        throw IOException("Downloads Only is on and this song isn't downloaded")
                    }

                    // 3. Extract ad-free audio stream via NewPipeExtractor
                    val resolved = container.streamExtractor.resolveAudioStreamBlocking(
                        videoId = videoId,
                        quality = container.preferences.current.audioQuality
                    )
                    return dataSpec.buildUpon()
                        .setUri(Uri.parse(resolved.url))
                        .build()
                }
            }
        )

        // LoadControl tuned specifically for Realme Narzo 20 (4GB RAM / Helio G85)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                15_000, // minBufferMs
                35_000, // maxBufferMs
                1_500,  // bufferForPlaybackMs (fast start)
                3_000   // bufferForPlaybackAfterRebufferMs
            )
            .setTargetBufferBytes(8 * 1024 * 1024) // 8 MB hard cap
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val renderersFactory = DefaultRenderersFactory(this)
            .setEnableDecoderFallback(true)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exoPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(resolvingFactory))
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        exoPlayer.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                lastRetriedMediaId = null
            }

            override fun onPlayerError(error: PlaybackException) {
                val mediaId = exoPlayer.currentMediaItem?.mediaId ?: return
                val isHttpExpiry = generateSequence(error.cause) { it.cause }
                    .any { cause ->
                        cause is HttpDataSource.InvalidResponseCodeException &&
                            (cause.responseCode == 403 || cause.responseCode == 410)
                    }
                if (isHttpExpiry && lastRetriedMediaId != mediaId) {
                    lastRetriedMediaId = mediaId
                    container.streamExtractor.invalidate(mediaId)
                    val resumePos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    val idx = exoPlayer.currentMediaItemIndex
                    exoPlayer.seekTo(idx, resumePos)
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = true
                }
            }
        })

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val sessionPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val session = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(sessionPendingIntent)
            .build()

        this.player = exoPlayer
        this.mediaSession = session
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        player = null
        super.onDestroy()
    }

    companion object {
        const val SCHEME_HARMONIA = "harmonia"
        const val HOST_TRACK = "track"
        private const val STREAM_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; rv:128.0) Gecko/20100101 Firefox/128.0"

        fun buildHarmoniaUri(videoId: String): Uri =
            Uri.Builder()
                .scheme(SCHEME_HARMONIA)
                .authority(HOST_TRACK)
                .appendPath(videoId)
                .build()

        fun buildTrackExtras(videoId: String, durationMs: Long, isOffline: Boolean): Bundle =
            Bundle().apply {
                putString("videoId", videoId)
                putLong("durationMs", durationMs)
                putBoolean("isOffline", isOffline)
            }
    }
}
