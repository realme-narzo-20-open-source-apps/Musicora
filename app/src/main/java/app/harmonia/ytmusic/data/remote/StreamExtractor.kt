package app.harmonia.ytmusic.data.remote

import app.harmonia.ytmusic.data.model.AudioQuality
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

data class ResolvedAudioStream(
    val videoId: String,
    val url: String,
    val extension: String,
    val mimeType: String,
    val bitrateKbps: Int,
    val contentLengthBytes: Long,
    val resolvedAtMs: Long = System.currentTimeMillis()
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean =
        nowMs - resolvedAtMs > STREAM_TTL_MS

    companion object {
        private const val STREAM_TTL_MS = 3L * 60L * 60L * 1000L
    }
}

class OkHttpNewPipeDownloader(
    private val httpClient: OkHttpClient
) : Downloader() {
    override fun execute(request: Request): Response {
        val body = request.dataToSend()?.toRequestBody(null)
        val builder = okhttp3.Request.Builder()
            .url(request.url())
            .method(request.httpMethod(), body)

        request.headers().forEach { (key, values) ->
            values.forEach { value -> builder.addHeader(key, value) }
        }
        if (!request.headers().containsKey("User-Agent")) {
            builder.header("User-Agent", DEFAULT_USER_AGENT)
        }

        httpClient.newCall(builder.build()).execute().use { resp ->
            val responseBody = resp.body?.string().orEmpty()
            return Response(
                resp.code,
                resp.message,
                resp.headers.toMultimap(),
                responseBody,
                resp.request.url.toString()
            )
        }
    }

    companion object {
        private const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; rv:128.0) Gecko/20100101 Firefox/128.0"
    }
}

class StreamExtractor(
    private val httpClient: OkHttpClient
) {
    private val cache = ConcurrentHashMap<String, ResolvedAudioStream>()

    init {
        ensureInitialized(httpClient)
    }

    fun invalidate(videoId: String) {
        cache.keys.filter { it.startsWith("${videoId}_") }.forEach { cache.remove(it) }
    }

    fun resolveAudioStreamBlocking(
        videoId: String,
        quality: AudioQuality,
        forceRefresh: Boolean = false
    ): ResolvedAudioStream {
        val cacheKey = "${videoId}_${quality.name}"
        if (!forceRefresh) {
            val cached = cache[cacheKey]
            if (cached != null && !cached.isExpired()) {
                return cached
            }
        } else {
            cache.remove(cacheKey)
        }

        val info = StreamInfo.getInfo(
            ServiceList.YouTube,
            "https://music.youtube.com/watch?v=$videoId"
        )
        val selected = selectBestAudioStream(info.audioStreams, quality)
            ?: throw IOException("No playable audio streams found for $videoId")

        val ext = when (selected.format) {
            MediaFormat.M4A -> "m4a"
            MediaFormat.WEBMA, MediaFormat.WEBMA_OPUS -> "webm"
            MediaFormat.MP3 -> "mp3"
            else -> "m4a"
        }
        val mime = selected.format?.mimeType ?: if (ext == "webm") "audio/webm" else "audio/mp4"
        val resolved = ResolvedAudioStream(
            videoId = videoId,
            url = selected.content,
            extension = ext,
            mimeType = mime,
            bitrateKbps = selected.averageBitrate.coerceAtLeast(48),
            contentLengthBytes = selected.itagItem?.contentLength ?: -1L
        )
        cache[cacheKey] = resolved
        return resolved
    }

    companion object {
        private val initialized = AtomicBoolean(false)

        fun ensureInitialized(httpClient: OkHttpClient) {
            if (initialized.compareAndSet(false, true)) {
                NewPipe.init(OkHttpNewPipeDownloader(httpClient))
            }
        }

        fun selectBestAudioStream(
            streams: List<AudioStream>,
            quality: AudioQuality
        ): AudioStream? {
            val progressive = streams.filter {
                it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.content.isNotBlank()
            }.ifEmpty {
                streams.filter { it.content.isNotBlank() }
            }
            if (progressive.isEmpty()) return null

            return when (quality) {
                AudioQuality.BALANCED -> {
                    progressive
                        .filter { it.format == MediaFormat.M4A }
                        .maxByOrNull { it.averageBitrate }
                        ?: progressive.maxByOrNull { it.averageBitrate }
                }
                AudioQuality.HIGH -> {
                    progressive.maxByOrNull { it.averageBitrate }
                }
                AudioQuality.DATA_SAVER -> {
                    progressive
                        .filter { it.averageBitrate in 32..80 }
                        .minByOrNull { it.averageBitrate }
                        ?: progressive.minByOrNull { it.averageBitrate }
                }
            }
        }
    }
}
