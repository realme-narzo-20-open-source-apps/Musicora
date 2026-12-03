package app.harmonia.ytmusic

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkInfo
import androidx.work.WorkManager
import app.harmonia.ytmusic.data.model.DownloadStatus
import app.harmonia.ytmusic.data.model.SearchFilter
import app.harmonia.ytmusic.data.repository.DownloadRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class EndToEndOfflineAndStreamingTest {

    @Test
    fun liveInnerTube_onlineStream_download_andOfflineExoPlayerPlayback_succeedOnDevice() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as HarmoniaApp
        val container = app.container

        val previousOfflineSetting = container.preferences.current.offlineModeOnly
        var downloadedId: String? = null

        try {
            container.preferences.setOfflineModeOnly(false)

            // 1. Verify live ad-free YouTube Music Home & Search
            val homeSections = container.musicRepository.fetchHomeAndExplore()
            assertTrue("Expected non-empty home sections", homeSections.isNotEmpty())

            val searchResult = container.musicRepository.search("lofi chill beats", SearchFilter.SONGS)
            assertTrue("Expected non-empty track search results", searchResult.tracks.isNotEmpty())

            // Pick a standard-length song (30s to 8m) rather than multi-hour compilations
            val targetTrack = searchResult.tracks.firstOrNull {
                it.durationMs in 30_000L..480_000L
            } ?: searchResult.tracks.first()
            downloadedId = targetTrack.videoId

            // 2. Verify NewPipeExtractor resolves playable ad-free audio stream
            val stream = container.streamExtractor.resolveAudioStreamBlocking(
                videoId = targetTrack.videoId,
                quality = container.preferences.current.audioQuality,
                forceRefresh = true
            )
            assertTrue(stream.url.startsWith("https://"))
            assertTrue(stream.bitrateKbps >= 32)

            // 3. Test live online ad-free playback via Media3 ExoPlayer + PlaybackService
            container.downloadRepository.deleteDownload(targetTrack.videoId)
            container.playerController.connect()
            container.playerController.playTracks(listOf(targetTrack), startIndex = 0, fetchRadioIfSingle = false)

            withTimeout(25_000L) {
                while (true) {
                    val st = container.playerController.state.value
                    if (st.errorMessage != null) {
                        throw AssertionError("Online playback error: ${st.errorMessage}")
                    }
                    if (st.currentTrack?.videoId == targetTrack.videoId && st.isPlaying && st.positionMs > 200L) {
                        assertFalse(st.isPlayingLocalFile)
                        break
                    }
                    delay(200L)
                }
            }
            container.playerController.togglePlayPause()

            // 4. Download track for offline playback via chunked Range WorkManager worker
            container.downloadRepository.enqueueDownload(targetTrack)
            val wm = WorkManager.getInstance(context)
            withTimeout(60_000L) {
                while (true) {
                    val info = wm.getWorkInfosForUniqueWork(
                        DownloadRepository.uniqueWorkName(targetTrack.videoId)
                    ).get().firstOrNull()
                    val dbRow = container.database.downloadDao().getById(targetTrack.videoId)
                    if (dbRow?.status == DownloadStatus.COMPLETED.name) {
                        break
                    }
                    if (info != null && info.state == WorkInfo.State.FAILED) {
                        throw AssertionError("Download worker failed: ${dbRow?.errorMessage}")
                    }
                    delay(300L)
                }
            }

            // 5. Verify local file integrity and zero orphaned .part files
            val localAudioFile = container.downloadRepository.getValidLocalAudioFile(targetTrack.videoId)
            assertNotNull("Expected valid local downloaded audio file", localAudioFile)
            assertTrue(localAudioFile!!.exists() && localAudioFile.length() > 10_240L)
            val partFiles = container.downloadRepository.audioDir.listFiles()
                ?.filter { it.name.endsWith(".part") }
                .orEmpty()
            assertTrue("Expected no orphaned .part files", partFiles.isEmpty())

            // 6. Switch to Offline-Only mode (blocks network streams) and play downloaded track locally
            container.preferences.setOfflineModeOnly(true)
            container.playerController.playTracks(listOf(targetTrack), startIndex = 0, fetchRadioIfSingle = false)

            withTimeout(20_000L) {
                while (true) {
                    val st = container.playerController.state.value
                    if (st.errorMessage != null) {
                        throw AssertionError("Playback error in offline mode: ${st.errorMessage}")
                    }
                    if (st.currentTrack?.videoId == targetTrack.videoId && st.isPlaying && st.positionMs > 150L) {
                        assertTrue(st.isPlayingLocalFile)
                        assertTrue(st.durationMs > 0L)
                        break
                    }
                    delay(200L)
                }
            }

            container.playerController.togglePlayPause()
            delay(300L)
            assertFalse(container.playerController.state.value.isPlaying)
            assertNull(container.playerController.state.value.errorMessage)

            // 7. Verify offline search finds the downloaded track locally
            val keyword = targetTrack.title.split(" ").firstOrNull { it.length >= 3 } ?: targetTrack.title.take(4)
            val offlineMatches = container.musicRepository.searchOfflineDownloads(keyword)
            assertTrue(offlineMatches.any { it.videoId == targetTrack.videoId })

            // 8. Verify deletion removes file & DB record cleanly
            container.downloadRepository.deleteDownload(targetTrack.videoId)
            assertFalse(File(localAudioFile.absolutePath).exists())
            assertEquals(null, container.downloadRepository.getValidLocalAudioFile(targetTrack.videoId))
        } finally {
            downloadedId?.let { container.downloadRepository.deleteDownload(it) }
            container.preferences.setOfflineModeOnly(previousOfflineSetting)
        }
    }
}
