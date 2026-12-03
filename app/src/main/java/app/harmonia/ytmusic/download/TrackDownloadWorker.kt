package app.harmonia.ytmusic.download

import android.app.Notification
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import app.harmonia.ytmusic.HarmoniaApp
import app.harmonia.ytmusic.data.local.DownloadedTrackEntity
import app.harmonia.ytmusic.data.model.DownloadStatus
import app.harmonia.ytmusic.data.model.Track
import app.harmonia.ytmusic.data.model.normalizeThumbnailUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

class TrackDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val rawJson = inputData.getString(KEY_TRACK_JSON)
        val track = rawJson?.let { runCatching { json.decodeFromString<Track>(it) }.getOrNull() }
        val notifId = (track?.videoId ?: id.toString()).hashCode() and 0x7FFFFFFF
        return createForegroundInfo(
            notifId = notifId,
            title = track?.title ?: "Downloading track",
            progress = 0,
            indeterminate = true
        )
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val rawJson = inputData.getString(KEY_TRACK_JSON) ?: return@withContext Result.failure()
        val track = runCatching { json.decodeFromString<Track>(rawJson) }.getOrNull()
            ?: return@withContext Result.failure()

        val app = applicationContext as HarmoniaApp
        val container = app.container
        val downloadDao = container.database.downloadDao()
        val downloadRepo = container.downloadRepository
        val quality = container.preferences.current.audioQuality

        val notifId = track.videoId.hashCode() and 0x7FFFFFFF

        try {
            runCatching {
                setForeground(createForegroundInfo(notifId, track.title, 0, indeterminate = true))
            }

            downloadDao.updateProgress(
                videoId = track.videoId,
                status = DownloadStatus.DOWNLOADING.name,
                progress = 0,
                downloadedBytes = 0L,
                totalBytes = 0L,
                errorMessage = null
            )

            val resolved = container.streamExtractor.resolveAudioStreamBlocking(
                videoId = track.videoId,
                quality = quality,
                forceRefresh = true
            )

            val audioDest = File(downloadRepo.audioDir, "${track.videoId}.${resolved.extension}")
            val audioPart = File(downloadRepo.audioDir, "${track.videoId}.${resolved.extension}.part")
            audioPart.delete()

            var downloaded = 0L
            var totalBytes = resolved.contentLengthBytes.coerceAtLeast(0L)
            var lastProgressUpdateMs = 0L
            var lastPercent = -1
            val copyBuffer = ByteArray(16 * 1024)

            FileOutputStream(audioPart).use { output ->
                var singleFullResponseDone = false
                while (!singleFullResponseDone && (totalBytes <= 0L || downloaded < totalBytes)) {
                    if (isStopped) {
                        audioPart.delete()
                        return@withContext Result.failure()
                    }

                    val rangeEnd = if (totalBytes > 0L) {
                        minOf(downloaded + CHUNK_SIZE_BYTES - 1L, totalBytes - 1L)
                    } else {
                        downloaded + CHUNK_SIZE_BYTES - 1L
                    }

                    val request = Request.Builder()
                        .url(resolved.url)
                        .header("User-Agent", STREAM_USER_AGENT)
                        .header("Range", "bytes=$downloaded-$rangeEnd")
                        .build()

                    container.httpClient.newCall(request).execute().use { response ->
                        if (response.code == 416 && downloaded > 0L) {
                            singleFullResponseDone = true
                            return@use
                        }
                        if (!response.isSuccessful) {
                            throw IOException("Audio download HTTP ${response.code}")
                        }
                        val body = response.body ?: throw IOException("Empty response body")

                        if (response.code == 200) {
                            // Server ignored Range and returned full stream
                            val fullLen = body.contentLength()
                            if (fullLen > 0L) totalBytes = fullLen
                            singleFullResponseDone = true
                        } else {
                            // Parse Content-Range: bytes start-end/total
                            val contentRange = response.header("Content-Range")
                            val parsedTotal = contentRange?.substringAfter('/')?.toLongOrNull()
                            if (parsedTotal != null && parsedTotal > 0L) {
                                totalBytes = parsedTotal
                            }
                        }

                        var chunkBytes = 0L
                        body.byteStream().use { input ->
                            while (true) {
                                if (isStopped) {
                                    audioPart.delete()
                                    return@withContext Result.failure()
                                }
                                val read = input.read(copyBuffer)
                                if (read == -1) break
                                output.write(copyBuffer, 0, read)
                                downloaded += read
                                chunkBytes += read

                                val now = System.currentTimeMillis()
                                val pct = if (totalBytes > 0L) {
                                    ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 99)
                                } else {
                                    0
                                }
                                if (pct != lastPercent && (now - lastProgressUpdateMs >= 400L || pct - lastPercent >= 4)) {
                                    lastProgressUpdateMs = now
                                    lastPercent = pct
                                    downloadDao.updateProgress(
                                        videoId = track.videoId,
                                        status = DownloadStatus.DOWNLOADING.name,
                                        progress = pct,
                                        downloadedBytes = downloaded,
                                        totalBytes = totalBytes.coerceAtLeast(downloaded),
                                        errorMessage = null
                                    )
                                    runCatching {
                                        setForeground(
                                            createForegroundInfo(
                                                notifId = notifId,
                                                title = track.title,
                                                progress = pct,
                                                indeterminate = totalBytes <= 0L
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        if (!singleFullResponseDone && chunkBytes < CHUNK_SIZE_BYTES && totalBytes <= 0L) {
                            singleFullResponseDone = true
                        }
                        if (chunkBytes == 0L) {
                            singleFullResponseDone = true
                        }
                    }
                }
                output.flush()
            }

            if (downloaded <= 1024L || (totalBytes > 0L && downloaded < totalBytes)) {
                audioPart.delete()
                throw IOException("Incomplete audio download ($downloaded / $totalBytes bytes)")
            }
            if (audioDest.exists()) audioDest.delete()
            if (!audioPart.renameTo(audioDest)) {
                audioPart.copyTo(audioDest, overwrite = true)
                audioPart.delete()
            }

            // Cache album artwork locally for crisp offline UI & lockscreen media art
            val localArtFile = downloadArtworkIfPossible(
                httpClient = container.httpClient,
                url = normalizeThumbnailUrl(track.thumbnailUrl, 544),
                dest = File(downloadRepo.artDir, "${track.videoId}.jpg")
            )

            // Best-effort prefetch lyrics for offline listening
            runCatching { container.musicRepository.fetchLyrics(track.videoId) }

            val finalSize = audioDest.length()
            downloadDao.upsert(
                DownloadedTrackEntity(
                    videoId = track.videoId,
                    title = track.title,
                    artist = track.artist,
                    artistId = track.artistId,
                    album = track.album,
                    albumId = track.albumId,
                    durationText = track.durationText,
                    durationMs = track.durationMs,
                    thumbnailUrl = track.thumbnailUrl,
                    localAudioPath = audioDest.absolutePath,
                    localArtPath = localArtFile?.absolutePath,
                    status = DownloadStatus.COMPLETED.name,
                    progressPercent = 100,
                    totalBytes = finalSize,
                    downloadedBytes = finalSize,
                    formatLabel = "${resolved.extension.uppercase()} ${resolved.bitrateKbps}kbps",
                    downloadedAtEpochMs = System.currentTimeMillis(),
                    errorMessage = null
                )
            )
            Result.success()
        } catch (t: Throwable) {
            downloadDao.updateProgress(
                videoId = track.videoId,
                status = DownloadStatus.FAILED.name,
                progress = 0,
                downloadedBytes = 0L,
                totalBytes = 0L,
                errorMessage = t.message ?: "Download failed"
            )
            Result.failure()
        }
    }

    private fun downloadArtworkIfPossible(
        httpClient: okhttp3.OkHttpClient,
        url: String,
        dest: File
    ): File? {
        if (url.isBlank()) return null
        val part = File(dest.parentFile, "${dest.name}.part")
        return runCatching {
            val req = Request.Builder().url(url).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val bytes = resp.body?.bytes() ?: return null
                if (bytes.isEmpty()) return null
                part.writeBytes(bytes)
                if (dest.exists()) dest.delete()
                if (!part.renameTo(dest)) {
                    part.copyTo(dest, overwrite = true)
                    part.delete()
                }
                dest
            }
        }.getOrNull()
    }

    private fun createForegroundInfo(
        notifId: Int,
        title: String,
        progress: Int,
        indeterminate: Boolean
    ): ForegroundInfo {
        val notification: Notification = NotificationCompat.Builder(
            applicationContext,
            HarmoniaApp.CHANNEL_DOWNLOADS
        )
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Downloading")
            .setContentText(title)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, indeterminate)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                notifId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(notifId, notification)
        }
    }

    companion object {
        const val KEY_TRACK_JSON = "track_json"
        private const val CHUNK_SIZE_BYTES = 512L * 1024L
        private const val STREAM_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; rv:128.0) Gecko/20100101 Firefox/128.0"
    }
}
