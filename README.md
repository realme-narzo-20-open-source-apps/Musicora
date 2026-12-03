# Musicora

An ad-free, open-source Android YouTube Music client written in Kotlin and Jetpack Compose, tuned for stability and memory efficiency on the **Realme Narzo 20 (RMX2193)** — 4 GB RAM, MediaTek Helio G85, Android 11, 720×1600 HD+ display.

## Key Features
- **Ad-Free Streaming & Browsing**: Strips sponsored banners, premium upsells, and video ad streams by extracting progressive audio-only streams via `NewPipeExtractor`.
- **Download & Listen Offline**:
  - Background WorkManager downloader with foreground `dataSync` notification (`TrackDownloadWorker`) to resist Realme UI background suspension.
  - Atomic `.part` writes with byte-length verification, local artwork caching, and automatic lyrics caching.
  - Dedicated **Library → Downloads** manager with offline storage reporting, Play All / Shuffle offline, local search matching, and explicit **Offline Mode Only** switch.
  - Automatic playback from verified local files whenever a track is downloaded.
- **Narzo 20 Performance Tuning**:
  - Media3 `ExoPlayer` `DefaultLoadControl` capped at 8 MB target buffer bytes (`15s/35s/1.5s/3s`) with audio-focus and noisy headset handling.
  - Coil `ImageLoader` capped at 12% heap memory cache, 64 MB disk cache, `RGB_565` textures, and thumbnail sizes clamped to `220–544px` for the 720×1600 screen.
  - Automatic HTTP 403/410 stream URL refresh recovery from paused background state.
  - Built-in Realme Narzo 20 telemetry & battery optimization settings shortcut.

## Architecture
- `app/src/main/java/app/harmonia/ytmusic/data/remote/`: YouTube Music `WEB_REMIX` InnerTube client/parser and `NewPipeExtractor` audio stream resolver.
- `app/src/main/java/app/harmonia/ytmusic/data/local/`: Room database (`HarmoniaDatabase`) for offline downloads, likes, playlists, search/play history, and cached lyrics.
- `app/src/main/java/app/harmonia/ytmusic/download/`: `TrackDownloadWorker` foreground WorkManager downloader.
- `app/src/main/java/app/harmonia/ytmusic/player/`: Media3 `PlaybackService` (`ResolvingDataSource` + `ExoPlayer` + `MediaSession`) and `PlayerController`.
- `app/src/main/java/app/harmonia/ytmusic/ui/`: Jetpack Compose Material 3 screens (`Home`, `Search`, `Library`, `Browse`, `Settings`, `FullPlayerOverlay`).

## Build & Test
```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug assembleRelease
./gradlew connectedDebugAndroidTest
```

## License
GNU General Public License v3.0 (GPL-3.0). See [LICENSE](LICENSE).
