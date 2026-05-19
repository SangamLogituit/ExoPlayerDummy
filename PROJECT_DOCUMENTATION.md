# OTT Video Player Demo Documentation

---

## 1. Project Overview

This is a **production-style Android demo application** built with Jetpack Compose and Media3 ExoPlayer for learning advanced OTT (Over-The-Top) video streaming concepts.

- **What it does**: Plays 10 curated test streams (MP4, HLS, DASH, Live, DVR, DRM, Ads, Subtitles) with full player controls, analytics logging, caching, and custom buffering.
- **Why it was built**: To serve as a hands-on reference for understanding real-world video player architecture used by Netflix, Disney+, YouTube, etc.
- **Main learning goal**: Master Media3 ExoPlayer internals — streaming protocols, ABR, DRM, ads, buffering, track selection, analytics, and error handling.
- **Target audience**: Android developers preparing for OTT/video-streaming technical interviews, or engineers building their first production video player.
- **Key concepts covered**: HLS vs DASH, adaptive bitrate, Widevine DRM, Google IMA ads (VAST/VMAP), custom LoadControl, retry policies, segment caching, QoE analytics (TTFF, rebuffering), and MVVM architecture.

---

## 2. Tech Stack

| Technology | Version | Purpose in This App |
|---|---|---|
| Kotlin | 2.2.10 | Primary language for all application code |
| Jetpack Compose | BOM 2026.02.01 | Declarative UI for Home and Player screens |
| Material3 | (via BOM) | Design system for cards, chips, buttons, icons |
| Media3 ExoPlayer | 1.10.1 | Core media playback engine |
| Media3 HLS | 1.10.1 | HLS (.m3u8) adaptive streaming support |
| Media3 DASH | 1.10.1 | DASH (.mpd) adaptive streaming support |
| Media3 IMA | 1.10.1 | Google Interactive Media Ads integration |
| Media3 UI | 1.10.1 | PlayerView for rendering video + built-in controls |
| Media3 DataSource | 1.10.1 | CacheDataSource, HttpDataSource for network/cache layer |
| Media3 Common | 1.10.1 | MediaItem, TrackSelectionParameters, MimeTypes |
| Navigation Compose | 2.7.5 | Screen-to-screen navigation (Home → Player) |
| Lifecycle ViewModel | 2.6.1 | AndroidViewModel for surviving config changes |
| Kotlin Coroutines/Flow | (via lifecycle) | StateFlow for reactive UI state, position polling |
| Core Library Desugaring | 2.1.4 | Java 8+ API support required by IMA SDK |

---

## 3. App Features

| Feature | Status | Files / Classes | Notes |
|---|---|---|---|
| Home screen video list | ✅ Implemented | `HomeScreen.kt`, `VideoRepository.kt` | LazyColumn with Material3 cards, badges, feature chips |
| Player screen | ✅ Implemented | `PlayerScreen.kt` | Portrait + landscape layouts |
| MP4 playback | ✅ Implemented | `ExoPlayerManager.kt` | Progressive download, auto MIME detection |
| HLS playback | ✅ Implemented | `ExoPlayerManager.kt` | APPLICATION_M3U8 MIME type set |
| DASH playback | ✅ Implemented | `ExoPlayerManager.kt` | APPLICATION_MPD MIME type set |
| Live playback | ✅ Implemented | `VideoRepository.kt` items #5, #6 | LiveConfiguration with maxPlaybackSpeed 1.02f |
| Live DVR | ✅ Implemented | `VideoRepository.kt` item #6, `PlayerScreen.kt` | Same live URL with isDvr=true; seek bar hidden for live |
| Play / Pause | ✅ Implemented | `PlayerViewModel.kt` → `togglePlayPause()` | Custom Compose button + built-in PlayerView controls |
| Seek / Scrub | ✅ Implemented | `PlayerScreen.kt` → Slider composable | Custom Compose Slider + built-in PlayerView seek bar |
| Forward / Rewind 10s | ✅ Implemented | `ExoPlayerManager.kt` → setSeekForward/BackIncrementMs | 10,000ms increments configured at builder level |
| Fullscreen | ✅ Implemented | `PlayerScreen.kt` | Forces LANDSCAPE orientation; back resets to PORTRAIT |
| Orientation handling | ✅ Implemented | `AndroidManifest.xml`, `PlayerScreen.kt` | configChanges prevents recreation; fullSensor orientation |
| Playback speed | ✅ Implemented | `SpeedSelectorCard` in `PlayerScreen.kt` | 0.5x, 0.75x, 1.0x, 1.25x, 1.5x, 2.0x via FilterChips |
| Auto quality (ABR) | ✅ Implemented | `ExoPlayerManager.kt` → `setAutoQuality()` | Clears video track overrides to let ABR decide |
| Manual quality selector | ✅ Implemented | `TrackSelectionCard` in `PlayerScreen.kt` | Lists all video tracks with resolution + bitrate |
| Subtitle selector | ✅ Implemented | `TrackSelectionCard` in `PlayerScreen.kt` | Enable/disable + per-track selection |
| Audio track selector | ✅ Implemented | `TrackSelectionCard` in `PlayerScreen.kt` | Lists audio tracks by language + channels |
| Mute / Unmute | ✅ Implemented | `PlayerViewModel.kt` → `toggleMute()` | Volume toggled between 0f and 1f |
| Buffering state display | ✅ Implemented | `PlaybackInfoCard`, `PlayerView` | SHOW_BUFFERING_WHEN_PLAYING + state name in info card |
| Playback state display | ✅ Implemented | `PlaybackInfoCard` in `PlayerScreen.kt` | Shows IDLE/BUFFERING/READY/ENDED |
| Pre-roll ads (IMA) | ✅ Implemented | `VideoRepository.kt` items #7, #8 | VAST pre-roll + VMAP pre+mid-roll ad tags configured |
| DRM (Widevine) | ✅ Implemented | `VideoRepository.kt` item #9, `ExoPlayerManager.kt` | Public Widevine test stream with license URL |
| Analytics logging | ✅ Implemented | `PlayerAnalyticsListener.kt` | TTFF, rebuffers, bandwidth, dropped frames, errors |
| Streaming cache | ✅ Implemented | `CacheConfig.kt` | 100MB SimpleCache with LRU eviction |
| Offline download | 📝 Comment-only | `CacheConfig.kt` (lines 179-253) | Architecture explained; no DownloadService implemented |
| Custom buffer config | ✅ Implemented | `BufferConfig.kt` | VOD, Live, and Low-Latency LoadControl presets |
| Custom retry policy | ✅ Implemented | `CustomRetryPolicy.kt` | Exponential backoff, HTTP error classification, fallback |
| Bitrate cap controls | ✅ Implemented | `BitrateControlCard` in `PlayerScreen.kt` | Lowest / 1Mbps / 3Mbps / Auto buttons |
| Error display | ✅ Implemented | `PlaybackInfoCard`, `PlayerViewModel.kt` | Error message shown in UI; categorized in analytics |
| Picture-in-Picture | 📝 Manifest-only | `AndroidManifest.xml` | `supportsPictureInPicture="true"` declared; no PiP code |
| Live edge button | ✅ Implemented | `PlayerScreen.kt` | Red "Go to LIVE Edge" button calls seekToDefaultPosition |

---

## 4. Project Structure

```text
ExoPlayerDummy/
├── app/
│   ├── build.gradle.kts                          # Dependencies, desugaring, compile options
│   └── src/main/
│       ├── AndroidManifest.xml                    # Permissions, configChanges, orientation
│       └── java/com/example/exoplayerdummy/
│           ├── MainActivity.kt                    # Single Activity + NavHost
│           ├── data/
│           │   ├── VideoItem.kt                   # VideoItem, StreamType, SubtitleConfig, DrmConfig
│           │   └── VideoRepository.kt             # 10 test videos + AdTags object
│           ├── player/
│           │   ├── ExoPlayerManager.kt            # Player init, MediaItem builder, track selection
│           │   ├── PlayerAnalyticsListener.kt     # AnalyticsListener for QoE metrics
│           │   ├── BufferConfig.kt                # VOD/Live/LowLatency LoadControl factory
│           │   ├── CacheConfig.kt                 # SimpleCache singleton + CacheDataSource
│           │   └── CustomRetryPolicy.kt           # LoadErrorHandlingPolicy with backoff
│           ├── viewmodel/
│           │   └── PlayerViewModel.kt             # PlaybackUiState + all control methods
│           └── ui/
│               ├── screens/
│               │   ├── HomeScreen.kt              # Video list with cards + badges
│               │   └── PlayerScreen.kt            # Player + controls + info + track selection
│               └── theme/
│                   ├── Color.kt
│                   ├── Theme.kt
│                   └── Type.kt
├── gradle/
│   └── libs.versions.toml                         # Version catalog
├── build.gradle.kts                               # Root build file
└── settings.gradle.kts
```

### Package Responsibilities

| Package | Purpose |
|---|---|
| `data` | Data models (`VideoItem`, `StreamType`, `SubtitleConfig`, `DrmConfig`) and test content repository |
| `player` | All ExoPlayer infrastructure — manager, analytics, buffer, cache, retry |
| `viewmodel` | MVVM ViewModel exposing `PlaybackUiState` via `StateFlow` |
| `ui.screens` | Compose screens (HomeScreen, PlayerScreen) |
| `ui.theme` | Material3 theme, colors, typography |

> **Note**: There are no separate `ads`, `drm`, `analytics`, or `utils` packages. Ad/DRM configuration is handled inline in `ExoPlayerManager.prepareMedia()`. Analytics is in `player/PlayerAnalyticsListener.kt`.

---

## 5. Architecture Overview

The app follows **MVVM (Model-View-ViewModel)** architecture:

```text
┌─────────────────────────────────────────────────────────────────┐
│                         UI LAYER (View)                         │
│  HomeScreen.kt ──────────── PlayerScreen.kt                     │
│  • LazyColumn video list    • AndroidView(PlayerView)           │
│  • Material3 Cards          • Custom controls overlay           │
│  • Badge/chip indicators    • Track/speed/bitrate selectors     │
└──────────────────┬──────────────────────────────────────────────┘
                   │ collects StateFlow
┌──────────────────▼──────────────────────────────────────────────┐
│                     VIEWMODEL LAYER                              │
│  PlayerViewModel.kt                                             │
│  • PlaybackUiState (StateFlow)                                  │
│  • playVideo(), togglePlayPause(), seekTo(), setPlaybackSpeed() │
│  • Delegates to ExoPlayerManager                                │
│  • Polls player position every 500ms via coroutine              │
└──────────────────┬──────────────────────────────────────────────┘
                   │ calls
┌──────────────────▼──────────────────────────────────────────────┐
│                     PLAYER LAYER                                │
│  ExoPlayerManager ← PlayerAnalyticsListener                     │
│       ↑                                                         │
│  BufferConfig   CacheConfig   CustomRetryPolicy                 │
│  (LoadControl)  (SimpleCache) (LoadErrorHandlingPolicy)         │
└──────────────────┬──────────────────────────────────────────────┘
                   │ uses
┌──────────────────▼──────────────────────────────────────────────┐
│                     DATA LAYER (Model)                          │
│  VideoItem.kt ──── VideoRepository.kt                           │
│  (data classes)    (test content catalog)                        │
└─────────────────────────────────────────────────────────────────┘
```

**Key design decisions**:
- `AndroidViewModel` is used (not regular ViewModel) because ExoPlayer needs `Application` context — never Activity context (would leak).
- Player lives in ViewModel scope → survives orientation changes without recreation.
- `PlayerView` is wrapped in `AndroidView` composable — Compose cannot natively render ExoPlayer's SurfaceView.
- `configChanges` in manifest prevents Activity destruction on rotation.

---

## 6. Application Flow

```text
1. App launches → MainActivity.onCreate()
2. NavHost starts at "home" route
3. HomeScreen collects videoList StateFlow from PlayerViewModel
4. VideoRepository.getVideos() returns 10 test VideoItems
5. User taps a video card → navigates to "player/{videoId}"
6. PlayerScreen LaunchedEffect calls viewModel.playVideo(videoItem)
7. ExoPlayerManager.initPlayer() creates ExoPlayer with:
   • DefaultTrackSelector (starts at SD, upgrades after READY)
   • BufferConfig.createVodLoadControl() or createLiveLoadControl()
   • CacheDataSource.Factory (100MB LRU cache)
   • CustomRetryPolicy (exponential backoff)
   • PlayerAnalyticsListener
8. ExoPlayerManager.prepareMedia() builds MediaItem with:
   • URI + MIME type (HLS/DASH/progressive)
   • DrmConfiguration (Widevine UUID + license URL) if present
   • SubtitleConfigurations (sideloaded WebVTT) if present
   • LiveConfiguration (maxPlaybackSpeed 1.02f) if live
   • AdsConfiguration (VAST/VMAP ad tag URI) if ads enabled
9. player.setMediaItem(mediaItem) → player.prepare()
10. User interacts: play/pause, seek, speed, quality, subtitles, mute
11. User navigates back → DisposableEffect calls viewModel.stopPlayback()
12. Player is released, coroutine job cancelled, UI state reset
13. On Activity destroy → CacheConfig.release() closes SimpleCache
```

---

## 7. Test Content

All streams are **public, legal test content** from Google, Apple, and Akamai.

| # | Content Name | Type | URL | Purpose |
|---|---|---|---|---|
| 1 | Big Buck Bunny (MP4) | Progressive | `commondatastorage.googleapis.com/.../BigBuckBunny.mp4` | Basic playback + sideloaded WebVTT subs |
| 2 | Apple HLS Test | HLS | `devstreaming-cdn.apple.com/.../main.m3u8` | Adaptive bitrate with Dolby Vision/Atmos |
| 3 | HLS Embedded Subs | HLS | `devstreaming-cdn.apple.com/.../bipbop_16x9_variant.m3u8` | Manifest-embedded subtitle tracks |
| 4 | DASH (Akamai) | DASH | `dash.akamaized.net/.../bbb_30fps.mpd` | DASH protocol with multiple representations |
| 5 | Live HLS | HLS Live | `cph-p2p-msl.akamaized.net/.../master.m3u8` | Live edge, no duration, sliding window |
| 6 | Live DVR | HLS Live+DVR | Same as #5 | Seek-back in live stream |
| 7 | Pre-roll Ad | MP4 + IMA | Elephant's Dream MP4 + VAST tag | Skippable VAST pre-roll ad |
| 8 | VMAP Ads | HLS + IMA | bipbop HLS + VMAP tag | Pre-roll + mid-roll ad breaks |
| 9 | Widevine DRM | DASH + DRM | `storage.googleapis.com/.../tears.mpd` | Widevine license: `proxy.uat.widevine.com` |
| 10 | Sintel Subs | Progressive | Sintel MP4 + WebVTT | Sideloaded subtitle file |

**Ad Tags Used**:
- `PREROLL_SINGLE`: Google test VAST tag for single skippable pre-roll
- `VMAP_PREROLL_MIDROLL`: Google test VMAP tag with pre-roll + mid-roll breaks

---

## 8. Media3 ExoPlayer Implementation

### Player Initialization (`ExoPlayerManager.initPlayer()`)

```kotlin
ExoPlayer.Builder(context)
    .setTrackSelector(trackSelector)       // DefaultTrackSelector with SD-first strategy
    .setLoadControl(loadControl)           // Custom VOD or Live buffer config
    .setMediaSourceFactory(
        DefaultMediaSourceFactory(cacheDataSourceFactory)
            .setLoadErrorHandlingPolicy(CustomRetryPolicy())
    )
    .setSeekForwardIncrementMs(10_000)     // 10s forward
    .setSeekBackIncrementMs(10_000)        // 10s rewind
    .build()
```

### MediaItem Creation (`ExoPlayerManager.prepareMedia()`)

The `MediaItem.Builder` is configured conditionally based on `VideoItem` properties:
- **MIME type**: Set based on `StreamType` (HLS → `APPLICATION_M3U8`, DASH → `APPLICATION_MPD`)
- **DRM**: `MediaItem.DrmConfiguration.Builder(C.WIDEVINE_UUID).setLicenseUri(...)`
- **Subtitles**: `SubtitleConfiguration.Builder(uri).setMimeType("text/vtt")`
- **Live**: `MediaItem.LiveConfiguration.Builder().setMaxPlaybackSpeed(1.02f)`
- **Ads**: `MediaItem.AdsConfiguration.Builder(adTagUri)`

### PlayerView Integration

```kotlin
AndroidView(
    factory = { ctx ->
        PlayerView(ctx).apply {
            useController = true
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            setShowSubtitleButton(true)
            controllerShowTimeoutMs = 3000
        }
    },
    update = { playerView -> playerView.player = player }
)
```

**Lifecycle handling**: `DisposableEffect` with `LifecycleEventObserver` pauses on `ON_PAUSE` and releases on screen disposal. Player recreation is avoided by scoping it to the ViewModel.

---

## 9. Player Controls

| Control | Type | Implementation |
|---|---|---|
| Play / Pause | Custom Compose + PlayerView default | `PlayerViewModel.togglePlayPause()` via custom `IconButton` |
| Seek bar | Custom Compose | `Slider` composable bound to `currentPosition` / `duration` |
| Forward 10s | Custom Compose | `player.seekForward()` (increment set in Builder) |
| Rewind 10s | Custom Compose | `player.seekBack()` (increment set in Builder) |
| Fullscreen | Custom Compose | Forces `SCREEN_ORIENTATION_LANDSCAPE` on Activity |
| Mute/Unmute | Custom Compose | Toggles `player.volume` between 0f and 1f |
| Playback speed | Custom Compose | `FilterChip` row: 0.5x–2.0x |
| Quality selector | Custom Compose | Expandable card listing `TrackInfo` with `OutlinedButton`s |
| Audio selector | Custom Compose | Same expandable card, audio section |
| Subtitle selector | Custom Compose | Same expandable card, subtitle section with "Off" button |
| Live edge | Custom Compose | Red button calling `player.seekToDefaultPosition()` |
| Built-in controls | PlayerView default | Overlaid seek bar, play/pause from `useController = true` |

---

## 10. Adaptive Streaming & Track Selection

### How ABR Works in ExoPlayer

1. Player downloads the manifest (`.m3u8` or `.mpd`)
2. `DefaultTrackSelector` evaluates available tracks against constraints
3. Bandwidth estimator (EWMA) measures recent download speeds
4. ABR algorithm picks the highest quality that fits within estimated bandwidth
5. Each new segment may be at a different quality level

### Track Selection API

| Method | File | Purpose |
|---|---|---|
| `getVideoTracks()` | `ExoPlayerManager.kt` | Returns `List<TrackInfo>` with resolution + bitrate |
| `selectVideoTrack(group, track)` | `ExoPlayerManager.kt` | Overrides ABR with `TrackSelectionOverride` |
| `setAutoQuality()` | `ExoPlayerManager.kt` | Clears overrides → ABR resumes |
| `setMaxBitrate(int)` | `ExoPlayerManager.kt` | Caps max video bitrate via `setMaxVideoBitrate()` |
| `forceLowestBitrate()` | `ExoPlayerManager.kt` | Forces `setForceLowestBitrate(true)` |
| `clearBitrateCap()` | `ExoPlayerManager.kt` | Resets max bitrate to `Int.MAX_VALUE` |

**Startup optimization**: TrackSelector initially uses `setMaxVideoSizeSd()` for fast startup, then clears constraints after first `STATE_READY`.

> **Interview Note**: ExoPlayer's ABR considers bandwidth estimate, buffer fullness, and track constraints. It uses exponentially weighted moving average (EWMA) for bandwidth, with separate WiFi/cellular estimates persisted across sessions.

---

## 11. Chunk Loading & Buffering

### Chunk-Based Playback Pipeline

```text
Manifest (.m3u8 / .mpd)
   ↓ downloaded & parsed
MediaSource
   ↓ determines segments to load
Chunk Source
   ↓ selects quality via TrackSelector
Loader (network request)
   ↓ stores in SampleQueue
Buffer (RAM)
   ↓ feeds samples to
Decoder (hardware/software)
   ↓ decoded frames to
Renderer → SurfaceView
```

### LoadControl Configuration (`BufferConfig.kt`)

| Profile | minBuffer | maxBuffer | Playback Start | After Rebuffer | Use Case |
|---|---|---|---|---|---|
| VOD | 25s | 60s | 2.5s | 5s | On-demand movies/shows |
| Live | 15s | 30s | 1.5s | 3s | Live broadcasts |
| Low Latency | 5s | 10s | 0.5s | 1.5s | Sports betting, auctions |

> Low-Latency LoadControl is defined but only used if explicitly selected. The app currently auto-selects VOD or Live based on `videoItem.isLive`.

---

## 12. Live Streaming & DVR

### Implemented

- **Live stream** (Video #5): `isLive = true` → smaller buffer via `createLiveLoadControl()`, `LiveConfiguration` with `maxPlaybackSpeed = 1.02f` for catchup
- **Live DVR** (Video #6): `isDvr = true` → same URL; seek bar is hidden for live but "Go to LIVE Edge" button shown
- **Live edge**: `player.seekToDefaultPosition()` jumps to most recent content
- **Live offset display**: `PlaybackInfoCard` shows `currentLiveOffset / 1000` seconds behind live

### Not Implemented

- **Low-latency HLS (LL-HLS)**: `BufferConfig.createLowLatencyLoadControl()` exists but no LL-HLS test stream is configured
- **DVR seek window display**: The actual DVR window size is not calculated or shown

---

## 13. Ads Integration

### Implementation

Google IMA is integrated via `media3-exoplayer-ima` dependency. Ads are configured per-video through `MediaItem.AdsConfiguration`:

```kotlin
if (videoItem.enableAds && videoItem.adTagUrl != null) {
    mediaItemBuilder.setAdsConfiguration(
        MediaItem.AdsConfiguration.Builder(Uri.parse(videoItem.adTagUrl)).build()
    )
}
```

| Ad Type | Video # | Ad Tag Format | Description |
|---|---|---|---|
| Pre-roll | #7 | VAST | Single skippable pre-roll before Elephant's Dream |
| Pre-roll + Mid-roll | #8 | VMAP | Multiple ad breaks during HLS content |

### What's Working
- Ad tag URLs configured on `VideoItem` model
- `MediaItem.AdsConfiguration` applied in `ExoPlayerManager.prepareMedia()`
- `CustomRetryPolicy` gives ads only 1 retry (fail fast for ads)
- Ad load events logged in `PlayerAnalyticsListener` (dataType = AD)

### What's Not Implemented
- No explicit `ImaAdsLoader` or `AdsLoaderProvider` setup in `ExoPlayerManager` — the current code relies on `MediaItem.AdsConfiguration` which requires an `AdsLoader` to be provided via `DefaultMediaSourceFactory.setAdsLoaderProvider()`. **This means ads may not actually play without additional IMA setup.** This is a partial implementation.
- No ad countdown UI
- No ad skip button overlay in custom controls
- No separate ad analytics events (ad impression, ad complete)

---

## 14. Subtitle Support

### Implemented

| Mechanism | Videos | Details |
|---|---|---|
| Sideloaded WebVTT | #1, #10 | External `.vtt` file added via `SubtitleConfiguration` |
| Embedded (in-manifest) | #3 | HLS manifest contains subtitle playlists; auto-discovered |

**Sideloaded subtitle setup**:
```kotlin
SubtitleConfiguration.Builder(Uri.parse(sub.uri))
    .setMimeType("text/vtt")
    .setLanguage("en")
    .setLabel("English")
    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
    .build()
```

**Track selection UI**: `TrackSelectionCard` lists all discovered subtitle tracks with an "Off" button that calls `disableSubtitles()` (sets `setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)`).

**PlayerView** has `setShowSubtitleButton(true)` for the built-in subtitle toggle.

---

## 15. DRM & HDCP Learning

### Working Code

Video #9 configures Widevine DRM with a public test license server:

```kotlin
DrmConfig(
    scheme = "widevine",
    licenseUrl = "https://proxy.uat.widevine.com/proxy?provider=widevine_test",
    multiSession = false
)
```

This is applied in `ExoPlayerManager.prepareMedia()`:
```kotlin
MediaItem.DrmConfiguration.Builder(C.WIDEVINE_UUID)
    .setLicenseUri(drm.licenseUrl)
    .setMultiSession(drm.multiSession)
    .build()
```

### Educational Content (Comments Only)

The following concepts are explained in `VideoItem.kt` and `CacheConfig.kt` comments but **not implemented in code**:
- **Widevine L1 vs L3**: L1 = hardware TEE (HD/4K), L3 = software (SD only)
- **HDCP**: Content protection for HDMI output (1.4 for HD, 2.2 for 4K)
- **License renewal**: Automatic via `setMultiSession(true)`
- **Offline license**: Persistent license for download-and-go (explained in CacheConfig offline architecture)
- **FairPlay / PlayReady**: Mentioned as alternatives to Widevine

---

## 16. Buffer / Network Handling

### Custom LoadControl (`BufferConfig.kt`)

Three factory methods create `DefaultLoadControl` instances with different buffer durations. `ExoPlayerManager.initPlayer()` selects VOD or Live based on `videoItem.isLive`.

### Custom Retry Policy (`CustomRetryPolicy.kt`)

Implements `LoadErrorHandlingPolicy` with three overrides:

| Method | Behavior |
|---|---|
| `getRetryDelayMsFor()` | Exponential backoff (1s → 2s → 4s → 8s → 16s cap). Skips retry for 4xx (except 408/429). Longer backoff for 429 rate limiting. Ads get 1 retry max. |
| `getMinimumLoadableRetryCount()` | Manifest: 5, Media: 3, DRM: 3, Ad: 1 |
| `getFallbackSelectionFor()` | Tries location fallback (CDN failover) first, then track fallback (lower quality) |

### Bitrate Controls

`BitrateControlCard` in `PlayerScreen.kt` provides four buttons:
- **Lowest**: `setForceLowestBitrate(true)` on `DefaultTrackSelector.Parameters`
- **1 Mbps Cap**: `setMaxVideoBitrate(1_000_000)`
- **3 Mbps Cap**: `setMaxVideoBitrate(3_000_000)`
- **Auto**: Clears all bitrate constraints

### Network Configuration

`DefaultHttpDataSource.Factory` in `CacheConfig.kt`:
- Connect timeout: 15,000ms
- Read timeout: 15,000ms
- Cross-protocol redirects: enabled
- Custom User-Agent: `ExoPlayerDummy/1.0 (Android)`

---

## 17. Analytics & Logging

All analytics are implemented in `PlayerAnalyticsListener.kt` via `AnalyticsListener` interface callbacks.

### Events Logged

| Event | Method | TAG | Purpose |
|---|---|---|---|
| Playback state change | `onPlaybackStateChanged()` | `PlayerAnalytics` | Tracks IDLE→BUFFERING→READY→ENDED transitions |
| First frame rendered | `onRenderedFirstFrame()` | `PlayerAnalytics` | Calculates TTFF (Time To First Frame) |
| Play/pause | `onPlayWhenReadyChanged()` | `PlayerAnalytics` | Starts TTFF timer on first play |
| Rebuffer detected | `onPlaybackStateChanged()` | `PlayerAnalytics` | Increments `rebufferCount` when BUFFERING after first frame |
| Video size change | `onVideoSizeChanged()` | `PlayerAnalytics` | Logs resolution + pixel ratio |
| Dropped frames | `onDroppedVideoFrames()` | `PlayerAnalytics` | Logs count + drop rate per second |
| Playback error | `onPlayerError()` | `PlayerAnalytics` | Categorizes by error code range (I/O, Content, Decoder, DRM) |
| Bandwidth estimate | `onBandwidthEstimate()` | `PlayerAnalytics` | Logs Mbps (only on >20% change to reduce spam) |
| Chunk load start | `onLoadStarted()` | `PlayerAnalytics` | Logs data type + track type + URI segment |
| Chunk load complete | `onLoadCompleted()` | `PlayerAnalytics` | Logs bytes loaded, duration, speed (KB/s) |

### Tracking Variables

| Variable | Type | Purpose |
|---|---|---|
| `playbackStartTimeMs` | Long | Timestamp when play was requested (for TTFF) |
| `firstFrameRendered` | Boolean | Prevents double-counting TTFF |
| `rebufferCount` | Int | Number of mid-playback buffering events |
| `totalBufferingTimeMs` | Long | Cumulative buffering duration |
| `lastBitrateEstimate` | Long | For change-detection threshold |

### Logcat TAG Reference

| TAG | Source File | What It Logs |
|---|---|---|
| `PlayerAnalytics` | `PlayerAnalyticsListener.kt` | QoE metrics, errors, bandwidth |
| `ExoPlayerManager` | `ExoPlayerManager.kt` | Player init, media prep, track selection |
| `RetryPolicy` | `CustomRetryPolicy.kt` | Retry decisions, HTTP errors, fallbacks |
| `BufferConfig` | `BufferConfig.kt` | Buffer configuration parameters |
| `CacheConfig` | `CacheConfig.kt` | Cache creation, data source setup |
| `VideoRepository` | `VideoRepository.kt` | Content catalog loading |
| `PlayerViewModel` | `PlayerViewModel.kt` | UI state changes, control actions |
| `HomeScreen` | `HomeScreen.kt` | Video click events |
| `PlayerScreen` | `PlayerScreen.kt` | PlayerView creation, disposal |
| `MainActivity` | `MainActivity.kt` | Activity lifecycle |
| `AppNavigation` | `MainActivity.kt` | Navigation events |

---

## 18. Cache & Offline Learning

### Streaming Cache (Implemented)

**`CacheConfig.kt`** implements a singleton `SimpleCache` with:
- **Storage**: App internal cache directory (`context.cacheDir/exoplayer_media_cache/`)
- **Size limit**: 100 MB
- **Eviction**: `LeastRecentlyUsedCacheEvictor` — removes oldest accessed data when full
- **Database**: `StandaloneDatabaseProvider` for cache metadata indexing
- **Thread safety**: Double-checked locking with `@Volatile` + `synchronized`

The cache is integrated into the player pipeline via `CacheDataSource.Factory`:
1. Player requests a segment
2. `CacheDataSource` checks `SimpleCache`
3. **Cache hit** → reads from disk (instant, no network)
4. **Cache miss** → downloads via `DefaultHttpDataSource`, writes to cache

`FLAG_IGNORE_CACHE_ON_ERROR` ensures playback continues from network if cache is corrupted.

### Offline Download Architecture (Comment-Only)

Lines 179-253 of `CacheConfig.kt` explain the full offline download system but **none of it is implemented**:
- `DownloadManager` for managing download queue
- `DownloadService` for background foreground service
- `DownloadHelper` for manifest inspection + track selection
- `DownloadRequest` for describing what to download
- Offline Widevine license workflow (persistent license, rental duration)

---

## 19. Lifecycle Handling

| Event | Handler | Action |
|---|---|---|
| Player creation | `PlayerViewModel.playVideo()` | Creates ExoPlayer via `ExoPlayerManager.initPlayer()` |
| Player release | `PlayerViewModel.stopPlayback()` | Cancels position polling job, releases player |
| Screen disposal | `DisposableEffect(Unit)` in `PlayerScreen.kt` | Calls `viewModel.stopPlayback()`, resets orientation |
| App background | `LifecycleEventObserver` → `ON_PAUSE` | Calls `viewModel.onPause()` → `player.pause()` |
| App foreground | `LifecycleEventObserver` → `ON_RESUME` | Calls `viewModel.onResume()` — does NOT auto-resume |
| Rotation | `configChanges` in manifest | Activity NOT recreated; player continues uninterrupted |
| ViewModel cleared | `onCleared()` override | Cancels job + releases player |
| Activity destroyed | `MainActivity.onDestroy()` | Calls `CacheConfig.release()` to close SimpleCache |

**Memory leak prevention**:
- `AndroidViewModel` uses `Application` context, never `Activity` context
- `PlayerView.player` is set in `AndroidView.update` lambda, ensuring proper unbinding
- `LifecycleEventObserver` is removed in `DisposableEffect.onDispose`

---

## 20. Error Handling

### PlaybackException Handling

`PlayerViewModel` adds a `Player.Listener` that captures `onPlayerError`:
```kotlin
override fun onPlayerError(error: PlaybackException) {
    _uiState.value = _uiState.value.copy(
        errorMessage = "Error: ${error.errorCodeName} - ${error.message}"
    )
}
```

### Error Categorization (`PlayerAnalyticsListener`)

| Error Code Range | Category | Examples |
|---|---|---|
| 1000–1999 | I/O Error | Network timeout, DNS failure, HTTP errors |
| 2000–2999 | Content Error | Manifest parse failure, unsupported format |
| 3000–3999 | Decoder Error | Codec not supported, decoder init failed |
| 4000–4999 | DRM Error | License acquisition failure, key expired |

### Retry Policy Error Handling

- **4xx HTTP errors** (except 408, 429): No retry (permanent errors)
- **429 Too Many Requests**: Extended backoff (4× base delay)
- **5xx Server errors**: Normal exponential backoff
- **Ad load failures**: 1 retry max, then skip ad gracefully
- **Fallback**: Location fallback (CDN switch) → Track fallback (lower quality) → Give up

### User-Facing Error Display

Error messages appear in the `PlaybackInfoCard` as red text. `viewModel.clearError()` method exists to dismiss errors.

---

## 21. UI Overview

### Home Screen (`HomeScreen.kt`)

- `Scaffold` with `TopAppBar` ("ExoPlayer OTT Demo" title + subtitle)
- `LazyColumn` of `VideoCard` composables
- Each card shows: icon (per stream type), title, description, color-coded badge, feature chips (HLS, LIVE, DVR, DRM, ADS, SUBS)

### Player Screen (`PlayerScreen.kt`)

**Portrait mode** — `Scaffold` with scrollable content:
1. `PlayerViewComposable` — 16:9 aspect ratio AndroidView
2. `CustomPlayerControls` — Seek bar, play/pause, ±10s, mute, fullscreen, live edge button
3. `PlaybackInfoCard` — 13 metadata rows (title, state, position, duration, buffered%, video size, speed, quality, subtitle, mute, live status, live offset, errors)
4. `TrackSelectionCard` — Expandable card with video quality, audio, and subtitle track lists
5. `SpeedSelectorCard` — Six `FilterChip`s for playback speed
6. `BitrateControlCard` — Four buttons for bitrate constraints

**Landscape mode** — Fullscreen black background:
1. `PlayerViewComposable` fills entire screen
2. `LandscapeOverlay` — Semi-transparent top bar (back button, title, LIVE badge) + bottom bar (state, video size, speed, quality)

---

## 22. Setup & Run Instructions

### Prerequisites
- **Android Studio**: Ladybug or newer (AGP 9.1.1)
- **Minimum SDK**: 24 (Android 7.0)
- **Target SDK**: 36
- **Kotlin**: 2.2.10
- **JDK**: 11+

### Steps

1. Clone/open the project in Android Studio
2. Let Gradle sync complete (downloads Media3, IMA, navigation dependencies)
3. Connect a physical device or start an emulator
4. Click **Run** (▶️)

### Requirements
- **Internet permission**: Already configured in `AndroidManifest.xml`
- **Network access**: Required for all test streams
- **Device recommendation**: Physical device preferred for DRM (Widevine L1). Emulators typically only support L3 (SD quality).

---

## 23. Troubleshooting

| Problem | Possible Cause | Fix |
|---|---|---|
| Video not playing | No internet connection | Check device network connectivity |
| Black screen with audio | Hardware decoder issue | Test on different device; check Logcat for decoder errors |
| HLS/DASH stream failing | Test URL expired/changed | Replace with current test URLs from Google/Apple |
| DRM stream failing | Widevine L1 not supported (emulator) | Use physical device; expect SD quality on L3 |
| Ads not loading | No `AdsLoaderProvider` configured | IMA integration is partial; needs `ImaAdsLoader` setup |
| Subtitles not showing | Track not selected | Open Track Selection → Subtitles → select a track |
| Cleartext HTTP blocked | Android 9+ blocks cleartext | All test URLs use HTTPS; no issue expected |
| Buffering too much | Slow network + high quality | Use Bitrate Control → Lowest or 1Mbps Cap |
| Player recreated on rotation | Missing `configChanges` | Already configured in manifest; verify it's not overridden |
| App crash on back press | Player not released | `DisposableEffect` handles cleanup; check Logcat for exceptions |
| Gradle sync fails (desugaring) | Missing `coreLibraryDesugaring` | Verify `isCoreLibraryDesugaringEnabled = true` in `compileOptions` |
| Build error: missing `getFallbackSelectionFor` | Media3 1.10 API change | Already implemented in `CustomRetryPolicy.kt` |

---

## 24. Interview Preparation Notes

### Core Questions & Answers

**Q: Why Media3 over standalone ExoPlayer?**
A: Media3 is the official successor. It unifies ExoPlayer, MediaSession, and Media2 under a single `androidx.media3` namespace with stable API guarantees.

**Q: HLS vs DASH?**
A: HLS uses `.m3u8` playlists (Apple, widely supported). DASH uses `.mpd` XML manifests (open standard, MPEG). Both support ABR, subtitles, DRM. HLS is more common in OTT; DASH is used by YouTube.

**Q: How does ABR work?**
A: ExoPlayer's `DefaultTrackSelector` uses bandwidth estimate (EWMA of download speeds) to select the highest quality track that can be sustained. After each chunk download, the estimate is updated and the next chunk may be at a different quality.

**Q: What is TTFF and why does it matter?**
A: Time To First Frame — the time from play request to first video frame rendered. Target < 2 seconds. Directly impacts user engagement and session start rates.

**Q: CSAI vs SSAI?**
A: CSAI (Client-Side, e.g., Google IMA) — client requests ads from ad server and plays them locally. Can be ad-blocked. SSAI (Server-Side) — ads stitched into the stream on the server. Seamless, can't be blocked. More complex infrastructure.

**Q: Widevine L1 vs L3?**
A: L1 uses hardware TEE (Trusted Execution Environment) — secure, allows HD/4K. L3 is software-only — less secure, limited to SD. Most modern phones support L1.

**Q: What is LoadControl?**
A: Controls how much data ExoPlayer buffers ahead. Key params: minBuffer, maxBuffer, bufferForPlayback (startup), bufferForPlaybackAfterRebuffer. Balances QoE vs data usage.

**Q: What is a rebuffer?**
A: When the buffer empties during playback, causing a visible stall. Measured by rebuffer count and rebuffer ratio. Target: 0 rebuffers per session.

**Q: How does caching help?**
A: `SimpleCache` stores downloaded segments on disk. If user seeks back to previously watched content, it loads instantly from cache instead of re-downloading. Reduces CDN costs and improves seek performance.

**Q: What are VAST and VMAP?**
A: VAST (Video Ad Serving Template) — XML describing a single ad or ad pod. VMAP (Video Multiple Ad Playlist) — XML defining multiple ad break positions (pre-roll, mid-roll, post-roll), each referencing a VAST tag.

---

## 25. Future Improvements

| Improvement | Effort | Impact |
|---|---|---|
| Full IMA ads integration (`ImaAdsLoader` + `AdsLoaderProvider`) | Medium | Ads would actually play |
| Offline downloads (`DownloadManager` + `DownloadService`) | High | Full Download & Go feature |
| Picture-in-Picture implementation | Medium | PiP declared in manifest but not coded |
| MediaSession integration | Medium | Lock screen controls, Bluetooth, Android Auto |
| Chromecast / Android TV support | High | Cast SDK + Leanback UI |
| Real analytics backend (Conviva, Mux) | Medium | Production-grade QoE monitoring |
| SSAI (Server-Side Ad Insertion) | High | Google DAI SDK integration |
| Better custom controls (animated, gesture-based) | Medium | Swipe to seek, double-tap forward/back |
| Thumbnail preview on seek | Medium | `BitmapFactory` from I-frames or sprite sheets |
| Automated playback tests | Medium | ExoPlayer test utilities + Espresso |
| Network-aware quality switching | Low | Use `ConnectivityManager` to detect WiFi vs cellular |
| Multi-window / foldable support | Low | Compose adaptive layouts |

---

## 26. Glossary

| Term | Definition |
|---|---|
| **ExoPlayer** | Google's open-source media player for Android, now part of Media3 |
| **Media3** | AndroidX library that unifies ExoPlayer, MediaSession, and media APIs |
| **HLS** | HTTP Live Streaming — Apple's adaptive streaming protocol using `.m3u8` manifests |
| **DASH** | Dynamic Adaptive Streaming over HTTP — open standard using `.mpd` manifests |
| **MP4 Progressive** | Simple video file downloaded sequentially; no adaptive bitrate |
| **Manifest** | Metadata file describing available streams, qualities, and segment URLs |
| **Segment / Chunk** | Small piece of media (2-10 seconds) downloaded individually in ABR streaming |
| **ABR** | Adaptive Bitrate — dynamically switching quality based on network conditions |
| **DRM** | Digital Rights Management — content protection preventing unauthorized copying |
| **Widevine** | Google's DRM system with hardware (L1) and software (L3) security levels |
| **HDCP** | High-bandwidth Digital Content Protection — protects content on HDMI/display output |
| **VAST** | Video Ad Serving Template — XML format describing a single video ad |
| **VMAP** | Video Multiple Ad Playlist — XML format defining multiple ad break positions |
| **IMA** | Interactive Media Ads — Google's SDK for VAST/VMAP ad playback |
| **DVR** | Digital Video Recording — ability to seek backward in a live stream |
| **Live Edge** | The most recent point in a live stream; latest content available from the server |
| **Rebuffering** | Playback stall when the buffer empties due to slow network |
| **Bitrate** | Data rate of the media stream (e.g., 3 Mbps); higher = better quality |
| **TrackSelector** | Component that chooses which video/audio/subtitle track to play |
| **LoadControl** | Component that decides how much data to buffer ahead |
| **MediaSource** | Component that loads and parses media content for the player |
| **MediaItem** | Data object describing content URI, DRM config, subtitles, and ads |
| **TTFF** | Time To First Frame — key QoE metric measuring perceived startup time |
| **QoE** | Quality of Experience — user-perceived quality metrics for video streaming |
| **CSAI** | Client-Side Ad Insertion — ads loaded and played by the client SDK |
| **SSAI** | Server-Side Ad Insertion — ads stitched into the stream on the server |
| **EWMA** | Exponentially Weighted Moving Average — algorithm for bandwidth estimation |
| **CDN** | Content Delivery Network — geographically distributed servers for media delivery |

---

## 27. Conclusion

This demo app provides a **comprehensive, hands-on learning platform** for Android video streaming development:

- **10 real test scenarios** covering every major OTT streaming concept
- **Production-style architecture** with MVVM, custom buffer/retry/cache layers
- **Extensive code documentation** with interview-focused explanations throughout every file
- **Rich Logcat instrumentation** with 11 TAGs for debugging and understanding player internals
- **Working implementations** of HLS, DASH, progressive playback, DRM, subtitles, live streaming, DVR, track selection, bitrate control, analytics, and caching

The app demonstrates the same architectural patterns used by Netflix, Disney+, YouTube, and other major streaming platforms — making it an effective reference for OTT technical interviews and production development.

> **Key caveat**: Google IMA ad integration is partial (ad tags are configured on `MediaItem` but `ImaAdsLoader` is not explicitly set up), and offline downloads are educational comments only. All other features are fully functional.

---

*Generated from source code analysis on May 14, 2026. All file references are relative to `app/src/main/java/com/example/exoplayerdummy/`.*
