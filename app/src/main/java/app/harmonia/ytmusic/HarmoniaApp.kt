package app.harmonia.ytmusic

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import app.harmonia.ytmusic.data.local.AppPreferences
import app.harmonia.ytmusic.data.local.HarmoniaDatabase
import app.harmonia.ytmusic.data.remote.InnerTubeClient
import app.harmonia.ytmusic.data.remote.StreamExtractor
import app.harmonia.ytmusic.data.repository.DownloadRepository
import app.harmonia.ytmusic.data.repository.MusicRepository
import app.harmonia.ytmusic.player.PlayerController
import app.harmonia.ytmusic.util.NetworkMonitor
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(6, 3, TimeUnit.MINUTES))
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    val preferences = AppPreferences(appContext)
    val database = HarmoniaDatabase.build(appContext)
    val networkMonitor = NetworkMonitor(appContext)
    val innerTubeClient = InnerTubeClient(httpClient)
    val streamExtractor = StreamExtractor(httpClient)
    val musicRepository = MusicRepository(innerTubeClient, database)
    val downloadRepository = DownloadRepository(appContext, database, preferences)
    val playerController = PlayerController(
        context = appContext,
        musicRepository = musicRepository,
        downloadRepository = downloadRepository,
        preferences = preferences,
        networkMonitor = networkMonitor
    )
}

class HarmoniaApp : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        container = AppContainer(this)
        appScope.launch {
            container.downloadRepository.cleanupStaleState()
        }
    }

    /**
     * Tuned specifically for Realme Narzo 20 (4GB RAM, 720x1600 HD+ IPS display):
     * - Caps memory cache at 12% of app heap to avoid GC pressure on Helio G85
     * - Caps disk cache at 64 MB
     * - Uses RGB_565 when hardware bitmaps aren't required to halve texture footprint
     */
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(container.httpClient)
            .bitmapConfig(Bitmap.Config.RGB_565)
            .allowHardware(true)
            .crossfade(180)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.12)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "image_cache"))
                    .maxSizeBytes(64L * 1024L * 1024L)
                    .build()
            }
            .build()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val playbackChannel = NotificationChannel(
                CHANNEL_PLAYBACK,
                getString(R.string.playback_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.playback_channel_desc)
                setShowBadge(false)
            }
            val downloadChannel = NotificationChannel(
                CHANNEL_DOWNLOADS,
                getString(R.string.download_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.download_channel_desc)
                setShowBadge(false)
            }
            nm.createNotificationChannels(listOf(playbackChannel, downloadChannel))
        }
    }

    companion object {
        const val CHANNEL_PLAYBACK = "harmonia_playback"
        const val CHANNEL_DOWNLOADS = "harmonia_downloads"
    }
}
