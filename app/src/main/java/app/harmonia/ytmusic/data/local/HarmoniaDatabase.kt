package app.harmonia.ytmusic.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        DownloadedTrackEntity::class,
        LikedTrackEntity::class,
        RecentTrackEntity::class,
        SearchHistoryEntity::class,
        UserPlaylistEntity::class,
        UserPlaylistTrackEntity::class,
        CachedLyricsEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class HarmoniaDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao
    abstract fun likedTrackDao(): LikedTrackDao
    abstract fun recentTrackDao(): RecentTrackDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun lyricsDao(): LyricsDao

    companion object {
        fun build(context: Context): HarmoniaDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                HarmoniaDatabase::class.java,
                "harmonia_music.db"
            ).build()
    }
}
