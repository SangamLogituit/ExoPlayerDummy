package com.example.exoplayerdummy.player

import android.content.Context
import android.util.Log
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

/**
 * =====================================================================
 * CACHE CONFIGURATION (SimpleCache + CacheDataSource)
 * =====================================================================
 *
 * Caching in OTT video streaming serves two purposes:
 *
 * 1. STREAMING CACHE (what we implement here):
 *    - Caches recently downloaded segments in memory/disk
 *    - Prevents re-downloading if user seeks back
 *    - Reduces CDN bandwidth costs
 *    - Improves seek performance (instant playback for cached sections)
 *
 * 2. OFFLINE DOWNLOAD (not implemented here, explained in comments):
 *    - Downloads entire video for offline playback
 *    - Uses DownloadManager + DownloadService
 *    - Requires DRM offline license for protected content
 *    - Netflix, Prime Video, Disney+ all support this
 *
 * CACHE ARCHITECTURE:
 * Player → CacheDataSource → SimpleCache (disk) → HttpDataSource (network)
 *
 * When player requests data:
 * 1. CacheDataSource checks if data is in SimpleCache
 * 2. If YES → Read from cache (instant, no network)
 * 3. If NO → Download from network via HttpDataSource, store in cache
 *
 * CACHE EVICTION:
 * - LRU (Least Recently Used): Evicts oldest data when cache is full
 * - NoOpCacheEvictor: Never evicts (for offline downloads)
 *
 * TAG: CacheConfig
 * =====================================================================
 */
object CacheConfig {

    private const val TAG = "CacheConfig"

    /**
     * Singleton SimpleCache instance.
     * IMPORTANT: Only ONE SimpleCache instance should exist per cache directory!
     * Multiple instances on the same directory will cause ConcurrentModificationException.
     *
     * TAG: CacheInstance
     */
    @Volatile
    private var cache: SimpleCache? = null

    /**
     * Maximum cache size in bytes.
     * 100 MB is reasonable for a demo app.
     *
     * Production values:
     * - Mobile app: 100-500 MB
     * - TV app: 500 MB - 2 GB
     * - Offline downloads: User-configurable, typically 1-10 GB
     */
    private const val MAX_CACHE_SIZE_BYTES = 100L * 1024 * 1024 // 100 MB

    /**
     * Gets or creates the SimpleCache singleton.
     *
     * SimpleCache stores data in a directory structure:
     * cache_dir/
     *   ├── cached_content_index.exi    (index file tracking cached data)
     *   └── *.v3.exo                    (cached data files)
     *
     * TAG: GetCache
     */
    fun getCache(context: Context): SimpleCache {
        if (cache == null) {
            synchronized(this) {
                if (cache == null) {
                    Log.d(TAG, "🗄️ Creating SimpleCache with ${MAX_CACHE_SIZE_BYTES / (1024 * 1024)}MB limit")

                    // Cache directory inside app's internal storage
                    val cacheDir = File(context.cacheDir, "exoplayer_media_cache")

                    /**
                     * LeastRecentlyUsedCacheEvictor:
                     * When cache reaches maxBytes, removes the data that was
                     * accessed LEAST recently. This ensures the most relevant
                     * (recently watched) content stays cached.
                     */
                    val evictor = LeastRecentlyUsedCacheEvictor(MAX_CACHE_SIZE_BYTES)

                    /**
                     * StandaloneDatabaseProvider:
                     * SQLite database for cache metadata (content index).
                     * Tracks which content is cached, byte ranges, etc.
                     */
                    val databaseProvider = StandaloneDatabaseProvider(context)

                    cache = SimpleCache(cacheDir, evictor, databaseProvider)
                    Log.i(TAG, "🗄️ SimpleCache created at: ${cacheDir.absolutePath}")
                }
            }
        }
        return cache!!
    }

    /**
     * Creates a CacheDataSource.Factory that the player uses to load data.
     *
     * This wraps the standard HttpDataSource with caching behavior:
     * 1. Check cache first (CacheDataSource)
     * 2. If not cached, download from network (upstreamDataSourceFactory)
     * 3. Store downloaded data in cache for future use
     *
     * TAG: CacheDataSourceFactory
     */
    fun createCacheDataSourceFactory(context: Context): DataSource.Factory {
        Log.d(TAG, "🔧 Creating CacheDataSource.Factory")

        val cache = getCache(context)

        /**
         * DefaultHttpDataSource.Factory:
         * The "upstream" data source that actually downloads from the network.
         * Configuration options:
         * - setConnectTimeoutMs: TCP connection timeout (default 8000ms)
         * - setReadTimeoutMs: Read timeout for data transfer (default 8000ms)
         * - setAllowCrossProtocolRedirects: Follow HTTP→HTTPS redirects
         * - setDefaultRequestProperties: Add custom headers (auth, CDN tokens)
         *
         * INTERVIEW TIP: Custom headers are critical in production for:
         * - CDN authentication (signed URLs, tokens)
         * - User-Agent for analytics
         * - Custom tracking headers
         */
        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)
            .setAllowCrossProtocolRedirects(true)
            .setUserAgent("ExoPlayerDummy/1.0 (Android)")

        /**
         * CacheDataSource.Factory:
         * - setCache: The SimpleCache instance
         * - setUpstreamDataSourceFactory: Network data source (used when data not cached)
         * - setCacheWriteDataSinkFactory: Write downloaded data to cache
         *   (set to null to make cache read-only)
         * - setFlags: CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR to fall back
         *   to network if cache is corrupted
         */
        return CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(httpDataSourceFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    /**
     * Release the cache. Call this when the app is being destroyed.
     *
     * IMPORTANT: Failing to release the cache can cause:
     * - Database locks preventing the next app launch from accessing cache
     * - Memory leaks
     * - Corrupted cache index
     */
    fun release() {
        Log.d(TAG, "🗄️ Releasing SimpleCache")
        cache?.release()
        cache = null
    }
}

/**
 * =====================================================================
 * OFFLINE DOWNLOAD ARCHITECTURE (Explained, Not Implemented)
 * =====================================================================
 *
 * ExoPlayer's offline download system uses these components:
 *
 * 1. DownloadManager:
 *    - Manages download queue
 *    - Handles concurrent downloads
 *    - Supports pause/resume
 *    - Persists download state to database
 *
 * 2. DownloadService (extends Service):
 *    - Runs downloads in background as a foreground service
 *    - Shows download progress notification
 *    - Handles device connectivity changes
 *
 * 3. DownloadHelper:
 *    - Prepares download by loading manifest
 *    - Allows selecting specific tracks (e.g., only 720p, only English audio)
 *    - Creates DownloadRequest
 *
 * 4. DownloadRequest:
 *    - Describes what to download (URI, custom data, track overrides)
 *    - Stored in DownloadManager's database
 *
 * OFFLINE DRM:
 * - For Widevine protected content:
 *   1. Acquire PERSISTENT license (not streaming license)
 *   2. Store license key in keySetId
 *   3. Pass keySetId when creating offline MediaItem
 *   4. License has rental duration (e.g., 30 days to start, 48 hours to finish)
 *   5. Release license when download is deleted
 *
 * DOWNLOAD FLOW:
 * 1. User clicks "Download"
 * 2. DownloadHelper.forMediaItem(mediaItem) → loads manifest
 * 3. Show track selection dialog (quality, language)
 * 4. Create DownloadRequest with selected tracks
 * 5. DownloadManager.addDownload(request)
 * 6. DownloadService downloads in background
 * 7. Show progress in notification + UI
 * 8. When complete, store download info in app database
 * 9. For playback: create MediaItem with download URI + offline license keySetId
 *
 * IMPLEMENTATION CODE PATTERN:
 *
 * ```kotlin
 * // In Application class:
 * val downloadManager = DownloadManager(
 *     context,
 *     databaseProvider,
 *     downloadCache,            // Separate cache from streaming cache!
 *     httpDataSourceFactory,
 *     Executors.newFixedThreadPool(6)  // Max concurrent downloads
 * )
 *
 * // To start a download:
 * val downloadRequest = DownloadRequest.Builder(contentId, contentUri)
 *     .setCustomCacheKey(contentId)
 *     .setData(customData)  // Store metadata
 *     .build()
 *
 * DownloadService.sendAddDownload(
 *     context,
 *     MyDownloadService::class.java,
 *     downloadRequest,
 *     /* foreground= */ false
 * )
 * ```
 *
 * TAG: OfflineDownloadArchitecture
 * =====================================================================
 */
