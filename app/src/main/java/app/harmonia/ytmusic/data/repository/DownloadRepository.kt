package app.harmonia.ytmusic.data.repository

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import app.harmonia.ytmusic.data.local.AppPreferences
import app.harmonia.ytmusic.data.local.DownloadedTrackEntity
import app.harmonia.ytmusic.data.local.HarmoniaDatabase
import app.harmonia.ytmusic.data.model.DownloadStatus
import app.harmonia.ytmusic.data.model.DownloadedTrack
import app.harmonia.ytmusic.data.model.Track
import app.harmonia.ytmusic.download.TrackDownloadWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class DownloadRepository(
    private val context: Context,
    private val database: HarmoniaDatabase,
    private val preferences: AppPreferences,
    private val json: Json = Json { ignoreUnknownKeys = true }
) {
    private val downloadDao = database.downloadDao()
    private val workManager = WorkManager.getInstance(context.applicationContext)

    val audioDir: File = File(context.filesDir, "offline/audio").apply { mkdirs() }
    val artDir: File = File(context.filesDir, "offline/art").apply { mkdirs() }

    fun observeAllDownloads(): Flow<List<DownloadedTrack>> =
        downloadDao.observeAllDownloads().map { list -> list.map { it.toModel() } }

    fun observeCompletedDownloads(): Flow<List<DownloadedTrack>> =
        downloadDao.observeCompletedDownloads().map { list -> list.map { it.toModel() } }

    fun observeDownloadMap(): Flow<Map<String, DownloadedTrack>> =
        observeAllDownloads().map { list -> list.associateBy { it.track.videoId } }

    fun observeStorageUsedBytes(): Flow<Long> =
        observeCompletedDownloads().map { list ->
            list.sumOf { item ->
                val audioLen = item.localAudioPath?.let { File(it).takeIf(File::exists)?.length() } ?: 0L
                val artLen = item.localArtPath?.let { File(it).takeIf(File::exists)?.length() } ?: 0L
                audioLen + artLen
            }
        }

    suspend fun getValidLocalAudioFile(videoId: String): File? = withContext(Dispatchers.IO) {
        val entity = downloadDao.getById(videoId) ?: return@withContext null
        if (entity.status != DownloadStatus.COMPLETED.name) return@withContext null
        val path = entity.localAudioPath ?: return@withContext null
        val file = File(path)
        if (file.exists() && file.length() > MIN_VALID_AUDIO_BYTES) file else null
    }

    suspend fun getValidLocalArtFile(videoId: String): File? = withContext(Dispatchers.IO) {
        val entity = downloadDao.getById(videoId) ?: return@withContext null
        val path = entity.localArtPath ?: return@withContext null
        val file = File(path)
        if (file.exists() && file.length() > 0L) file else null
    }

    suspend fun enqueueDownload(track: Track) {
        val existing = downloadDao.getById(track.videoId)
        if (existing?.status == DownloadStatus.COMPLETED.name) {
            val file = existing.localAudioPath?.let(::File)
            if (file != null && file.exists() && file.length() > MIN_VALID_AUDIO_BYTES) {
                return
            }
        }

        val now = System.currentTimeMillis()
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
                localAudioPath = existing?.localAudioPath,
                localArtPath = existing?.localArtPath,
                status = DownloadStatus.QUEUED.name,
                progressPercent = 0,
                totalBytes = 0L,
                downloadedBytes = 0L,
                formatLabel = preferences.current.audioQuality.label,
                downloadedAtEpochMs = now,
                errorMessage = null
            )
        )

        val networkType = if (preferences.current.downloadOverWifiOnly) {
            NetworkType.UNMETERED
        } else {
            NetworkType.CONNECTED
        }
        val request = OneTimeWorkRequestBuilder<TrackDownloadWorker>()
            .setInputData(
                Data.Builder()
                    .putString(TrackDownloadWorker.KEY_TRACK_JSON, json.encodeToString(track))
                    .build()
            )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(networkType)
                    .setRequiresStorageNotLow(true)
                    .build()
            )
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .addTag(TAG_DOWNLOAD)
            .build()

        workManager.enqueueUniqueWork(
            uniqueWorkName(track.videoId),
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    suspend fun enqueueDownloads(tracks: List<Track>) {
        for (track in tracks.distinctBy { it.videoId }) {
            enqueueDownload(track)
        }
    }

    suspend fun cancelDownload(videoId: String) {
        workManager.cancelUniqueWork(uniqueWorkName(videoId))
        withContext(Dispatchers.IO) {
            cleanupTempFilesFor(videoId)
        }
        downloadDao.deleteById(videoId)
    }

    suspend fun deleteDownload(videoId: String) {
        workManager.cancelUniqueWork(uniqueWorkName(videoId))
        val entity = downloadDao.getById(videoId)
        withContext(Dispatchers.IO) {
            entity?.localAudioPath?.let { File(it).delete() }
            entity?.localArtPath?.let { File(it).delete() }
            cleanupTempFilesFor(videoId)
        }
        downloadDao.deleteById(videoId)
    }

    suspend fun clearAllDownloads() {
        workManager.cancelAllWorkByTag(TAG_DOWNLOAD)
        withContext(Dispatchers.IO) {
            audioDir.listFiles()?.forEach { it.delete() }
            artDir.listFiles()?.forEach { it.delete() }
        }
        downloadDao.deleteAll()
    }

    suspend fun cleanupStaleState(): Int = withContext(Dispatchers.IO) {
        var cleanedCount = 0
        audioDir.listFiles()?.filter { it.name.endsWith(".part") }?.forEach {
            if (it.delete()) cleanedCount++
        }
        artDir.listFiles()?.filter { it.name.endsWith(".part") }?.forEach {
            if (it.delete()) cleanedCount++
        }
        val rows = downloadDao.getAllOnce()
        for (row in rows) {
            when (row.status) {
                DownloadStatus.COMPLETED.name -> {
                    val file = row.localAudioPath?.let(::File)
                    if (file == null || !file.exists() || file.length() <= MIN_VALID_AUDIO_BYTES) {
                        downloadDao.updateProgress(
                            videoId = row.videoId,
                            status = DownloadStatus.FAILED.name,
                            progress = 0,
                            downloadedBytes = 0L,
                            totalBytes = 0L,
                            errorMessage = "Downloaded file missing"
                        )
                        cleanedCount++
                    }
                }
                DownloadStatus.DOWNLOADING.name -> {
                    val workInfos = workManager.getWorkInfosForUniqueWork(uniqueWorkName(row.videoId)).get()
                    val isActive = workInfos.any { !it.state.isFinished }
                    if (!isActive) {
                        downloadDao.updateProgress(
                            videoId = row.videoId,
                            status = DownloadStatus.FAILED.name,
                            progress = row.progressPercent,
                            downloadedBytes = row.downloadedBytes,
                            totalBytes = row.totalBytes,
                            errorMessage = "Interrupted — tap to retry"
                        )
                        cleanedCount++
                    }
                }
            }
        }
        cleanedCount
    }

    private fun cleanupTempFilesFor(videoId: String) {
        audioDir.listFiles()?.filter { it.name.startsWith(videoId) && it.name.endsWith(".part") }?.forEach {
            it.delete()
        }
        artDir.listFiles()?.filter { it.name.startsWith(videoId) && it.name.endsWith(".part") }?.forEach {
            it.delete()
        }
    }

    companion object {
        const val MIN_VALID_AUDIO_BYTES = 1024L
        private const val TAG_DOWNLOAD = "harmonia_offline_download"
        fun uniqueWorkName(videoId: String): String = "download_$videoId"

        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 MB"
            val kb = bytes / 1024.0
            val mb = kb / 1024.0
            val gb = mb / 1024.0
            return when {
                gb >= 1.0 -> "%.2f GB".format(gb)
                mb >= 1.0 -> "%.1f MB".format(mb)
                else -> "%.0f KB".format(kb.coerceAtLeast(1.0))
            }
        }
    }
}
