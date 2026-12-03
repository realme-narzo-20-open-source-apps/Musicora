package app.harmonia.ytmusic

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.harmonia.ytmusic.data.local.CachedLyricsEntity
import app.harmonia.ytmusic.data.local.DownloadedTrackEntity
import app.harmonia.ytmusic.data.local.HarmoniaDatabase
import app.harmonia.ytmusic.data.local.LikedTrackEntity
import app.harmonia.ytmusic.data.local.RecentTrackEntity
import app.harmonia.ytmusic.data.local.UserPlaylistEntity
import app.harmonia.ytmusic.data.local.UserPlaylistTrackEntity
import app.harmonia.ytmusic.data.model.DownloadStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HarmoniaDatabaseTest {

    private lateinit var db: HarmoniaDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, HarmoniaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun downloadsAndOfflineSearch_workEndToEnd() = runBlocking {
        val dao = db.downloadDao()
        dao.upsert(
            DownloadedTrackEntity(
                videoId = "offline_1",
                title = "Ambient Breeze",
                artist = "Harmonia Collective",
                artistId = null,
                album = "Calm Waters",
                albumId = null,
                durationText = "3:12",
                durationMs = 192_000L,
                thumbnailUrl = "",
                localAudioPath = "/tmp/offline_1.m4a",
                localArtPath = null,
                status = DownloadStatus.COMPLETED.name,
                progressPercent = 100,
                totalBytes = 3_000_000L,
                downloadedBytes = 3_000_000L,
                formatLabel = "M4A 128kbps",
                downloadedAtEpochMs = 1000L,
                errorMessage = null
            )
        )
        val completed = dao.observeCompletedDownloads().first()
        assertEquals(1, completed.size)
        val hits = dao.searchCompleted("Breeze")
        assertEquals(1, hits.size)
        assertEquals("offline_1", hits[0].videoId)
    }

    @Test
    fun likesPlaylistsAndCachedLyrics_workAndCascadeDelete() = runBlocking {
        db.likedTrackDao().insert(
            LikedTrackEntity("v1", "Song 1", "Artist 1", null, null, null, "2:30", 150_000L, "", 1L)
        )
        assertTrue(db.likedTrackDao().isLiked("v1"))

        val plId = db.playlistDao().createPlaylist(UserPlaylistEntity(name = "Study Mix", createdAtEpochMs = 1L))
        db.playlistDao().addTrackToPlaylist(
            UserPlaylistTrackEntity(plId, "v1", "Song 1", "Artist 1", null, null, null, "2:30", 150_000L, "", 2L)
        )
        assertEquals(1, db.playlistDao().observePlaylistTracks(plId).first().size)

        db.playlistDao().deletePlaylist(plId)
        assertEquals(0, db.playlistDao().observePlaylistTracks(plId).first().size)

        db.lyricsDao().saveLyrics(CachedLyricsEntity("v1", "Test verse", "Local", 10L))
        assertNotNull(db.lyricsDao().getLyrics("v1"))

        db.recentTrackDao().upsert(
            RecentTrackEntity("v1", "Song 1", "Artist 1", null, null, null, "2:30", 150_000L, "", 5L)
        )
        assertEquals(1, db.recentTrackDao().observeRecent().first().size)
        db.recentTrackDao().clearAll()
        assertEquals(0, db.recentTrackDao().observeRecent().first().size)

        db.likedTrackDao().delete("v1")
        assertNull(db.downloadDao().getById("v1"))
    }
}
