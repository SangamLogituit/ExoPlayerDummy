package com.example.exoplayerdummy.player

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaItem.SubtitleConfiguration
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.example.exoplayerdummy.data.StreamType
import com.example.exoplayerdummy.data.VideoItem

/**
 * =====================================================================
 * EXOPLAYER MANAGER - Central player management class
 * =====================================================================
 * Handles: player creation, media item building, track selection,
 * quality switching, subtitle management, and lifecycle.
 *
 * INTERVIEW KEY CONCEPTS:
 * - DefaultTrackSelector: ABR algorithm that selects video/audio/text tracks
 * - LoadControl: Buffer configuration
 * - MediaItem: Describes content (URL, DRM, subtitles)
 * - TrackSelectionParameters: Constraints for track selection (max resolution, etc.)
 *
 * TAG: ExoPlayerManager
 * =====================================================================
 */
class ExoPlayerManager(private val context: Context) {

    companion object {
        private const val TAG = "ExoPlayerManager"
    }

    var player: ExoPlayer? = null
        private set

    /** Track selector - controls quality/audio/subtitle selection */
    private var trackSelector: DefaultTrackSelector? = null

    /** Analytics listener for logging events */
    private val analyticsListener = PlayerAnalyticsListener()

    // ================================================================
    // PLAYER CREATION
    // ================================================================

    /**
     * Creates and configures an ExoPlayer instance.
     *
     * ARCHITECTURE:
     * ExoPlayer is built with Builder pattern:
     * ExoPlayer.Builder(context)
     *   .setTrackSelector(...)     → ABR quality selection
     *   .setLoadControl(...)       → Buffer configuration
     *   .setMediaSourceFactory(...) → How to load content
     *   .build()
     *
     * TAG: InitPlayer
     */
    fun initPlayer(isLive: Boolean = false): ExoPlayer {
        Log.i(TAG, "🎬 ═══ INITIALIZING EXOPLAYER ═══")
        Log.i(TAG, "🎬 isLive=$isLive")

        // Release existing player if any
        releasePlayer()

        // 1. Create TrackSelector with ABR parameters
        trackSelector = DefaultTrackSelector(context).apply {
            parameters = parameters
                .buildUpon()
                .setMaxVideoSizeSd() // Start with SD for faster startup
                .setPreferredTextLanguage("en")
                .build()
        }
        Log.d(TAG, "🎬 TrackSelector created with SD max initially")

        // 2. Select appropriate LoadControl based on content type
        val loadControl = if (isLive) {
            BufferConfig.createLiveLoadControl()
        } else {
            BufferConfig.createVodLoadControl()
        }

        // 3. Create CacheDataSource for efficient streaming
        val cacheDataSourceFactory = CacheConfig.createCacheDataSourceFactory(context)

        // 4. Build ExoPlayer
        player = ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector!!)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(
                androidx.media3.exoplayer.source.DefaultMediaSourceFactory(cacheDataSourceFactory)
                    .setLoadErrorHandlingPolicy(CustomRetryPolicy())
            )
            .setSeekForwardIncrementMs(10_000)
            .setSeekBackIncrementMs(10_000)
            .build()
            .also { exoPlayer ->
                exoPlayer.addAnalyticsListener(analyticsListener)
                exoPlayer.playWhenReady = true

                // Allow max resolution after initial buffering
                exoPlayer.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(state: Int) {
                        if (state == Player.STATE_READY) {
                            trackSelector?.parameters = trackSelector!!.parameters
                                .buildUpon()
                                .clearVideoSizeConstraints()
                                .build()
                            Log.d(TAG, "🎬 Cleared video size constraints after first READY state")
                        }
                    }
                })
            }

        Log.i(TAG, "🎬 ExoPlayer created successfully")
        return player!!
    }

    // ================================================================
    // MEDIA ITEM BUILDING
    // ================================================================

    /**
     * Builds a MediaItem from a VideoItem and sets it on the player.
     *
     * MediaItem is the modern way to describe content in Media3.
     * It replaces the old MediaSource approach from ExoPlayer 2.x.
     *
     * TAG: PrepareMedia
     */
    fun prepareMedia(videoItem: VideoItem) {
        val p = player ?: run {
            Log.e(TAG, "❌ Player not initialized!")
            return
        }

        Log.i(TAG, "📀 ═══ PREPARING MEDIA ═══")
        Log.i(TAG, "📀 Title: ${videoItem.title}")
        Log.i(TAG, "📀 URL: ${videoItem.url}")
        Log.i(TAG, "📀 StreamType: ${videoItem.streamType}")
        Log.i(TAG, "📀 isLive: ${videoItem.isLive}")
        Log.i(TAG, "📀 DRM: ${videoItem.drmConfig != null}")
        Log.i(TAG, "📀 Ads: ${videoItem.enableAds}")
        Log.i(TAG, "📀 Subtitles: ${videoItem.subtitles.size}")

        analyticsListener.reset()

        val mediaItemBuilder = MediaItem.Builder()
            .setUri(videoItem.url)
            .setMediaId(videoItem.id)

        // Set MIME type based on stream type
        when (videoItem.streamType) {
            StreamType.HLS -> {
                mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
                Log.d(TAG, "📀 MIME type: application/x-mpegURL (HLS)")
            }
            StreamType.DASH -> {
                mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
                Log.d(TAG, "📀 MIME type: application/dash+xml (DASH)")
            }
            StreamType.PROGRESSIVE -> {
                Log.d(TAG, "📀 MIME type: auto-detected (progressive)")
            }
        }

        // Configure DRM if present
        videoItem.drmConfig?.let { drm ->
            Log.i(TAG, "🔐 Configuring Widevine DRM")
            Log.i(TAG, "🔐 License URL: ${drm.licenseUrl}")
            mediaItemBuilder.setDrmConfiguration(
                MediaItem.DrmConfiguration.Builder(C.WIDEVINE_UUID)
                    .setLicenseUri(drm.licenseUrl)
                    .setMultiSession(drm.multiSession)
                    .build()
            )
        }

        // Add sideloaded subtitles
        if (videoItem.subtitles.isNotEmpty()) {
            val subtitleConfigs = videoItem.subtitles.map { sub ->
                Log.d(TAG, "📝 Adding subtitle: ${sub.label} (${sub.language})")
                SubtitleConfiguration.Builder(Uri.parse(sub.uri))
                    .setMimeType(sub.mimeType)
                    .setLanguage(sub.language)
                    .setLabel(sub.label)
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
            }
            mediaItemBuilder.setSubtitleConfigurations(subtitleConfigs)
        }

        // Configure live playback
        if (videoItem.isLive) {
            mediaItemBuilder.setLiveConfiguration(
                MediaItem.LiveConfiguration.Builder()
                    .setMaxPlaybackSpeed(1.02f)
                    .build()
            )
            Log.d(TAG, "📡 Live configuration applied")
        }

        // Configure ad tag
        if (videoItem.enableAds && videoItem.adTagUrl != null) {
            mediaItemBuilder.setAdsConfiguration(
                MediaItem.AdsConfiguration.Builder(Uri.parse(videoItem.adTagUrl)).build()
            )
            Log.i(TAG, "📺 Ad tag configured: ${videoItem.adTagUrl.take(80)}...")
        }

        val mediaItem = mediaItemBuilder.build()
        p.setMediaItem(mediaItem)
        p.prepare()

        Log.i(TAG, "📀 Media prepared. Waiting for first frame...")
    }

    // ================================================================
    // TRACK SELECTION (Quality, Audio, Subtitles)
    // ================================================================

    data class TrackInfo(
        val groupIndex: Int,
        val trackIndex: Int,
        val label: String,
        val isSelected: Boolean
    )

    /** Get available video quality tracks */
    fun getVideoTracks(): List<TrackInfo> {
        val p = player ?: return emptyList()
        val tracks = mutableListOf<TrackInfo>()

        for (group in p.currentTracks.groups) {
            if (group.type == C.TRACK_TYPE_VIDEO) {
                for (i in 0 until group.length) {
                    val format = group.getTrackFormat(i)
                    if (format.width <= 0 || format.height <= 0) {
                        Log.d(TAG, "Skipping video track with unknown size: bitrate=${format.bitrate}")
                        continue
                    }
                    val label = "${format.width}x${format.height} (${(format.bitrate / 1000)}kbps)"
                    tracks.add(TrackInfo(
                        groupIndex = p.currentTracks.groups.indexOf(group),
                        trackIndex = i,
                        label = label,
                        isSelected = group.isTrackSelected(i)
                    ))
                }
            }
        }
        Log.d(TAG, "📊 Video tracks: ${tracks.map { "${it.label}${if (it.isSelected) " ✓" else ""}" }}")
        return tracks
    }

    /** Get available audio tracks */
    fun getAudioTracks(): List<TrackInfo> {
        val p = player ?: return emptyList()
        val tracks = mutableListOf<TrackInfo>()

        for (group in p.currentTracks.groups) {
            if (group.type == C.TRACK_TYPE_AUDIO) {
                for (i in 0 until group.length) {
                    val format = group.getTrackFormat(i)
                    val label = "${format.language ?: "Unknown"} - ${format.channelCount}ch (${(format.bitrate / 1000)}kbps)"
                    tracks.add(TrackInfo(
                        groupIndex = p.currentTracks.groups.indexOf(group),
                        trackIndex = i,
                        label = label,
                        isSelected = group.isTrackSelected(i)
                    ))
                }
            }
        }
        Log.d(TAG, "🔊 Audio tracks: ${tracks.map { "${it.label}${if (it.isSelected) " ✓" else ""}" }}")
        return tracks
    }

    /** Get available subtitle tracks */
    fun getSubtitleTracks(): List<TrackInfo> {
        val p = player ?: return emptyList()
        val tracks = mutableListOf<TrackInfo>()

        for (group in p.currentTracks.groups) {
            if (group.type == C.TRACK_TYPE_TEXT) {
                for (i in 0 until group.length) {
                    val format = group.getTrackFormat(i)
                    val label = format.label ?: format.language ?: "Subtitle ${tracks.size + 1}"
                    tracks.add(TrackInfo(
                        groupIndex = p.currentTracks.groups.indexOf(group),
                        trackIndex = i,
                        label = label,
                        isSelected = group.isTrackSelected(i)
                    ))
                }
            }
        }
        Log.d(TAG, "📝 Subtitle tracks: ${tracks.map { "${it.label}${if (it.isSelected) " ✓" else ""}" }}")
        return tracks
    }

    /** Select a specific video quality track (manual quality override) */
    fun selectVideoTrack(groupIndex: Int, trackIndex: Int) {
        val p = player ?: return
        val group = p.currentTracks.groups.getOrNull(groupIndex) ?: return
        Log.i(TAG, "📊 Selecting video track: group=$groupIndex track=$trackIndex")

        p.trackSelectionParameters = p.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .addOverride(TrackSelectionOverride(group.mediaTrackGroup, listOf(trackIndex)))
            .build()
    }

    /** Reset to auto quality selection (ABR) */
    fun setAutoQuality() {
        val p = player ?: return
        Log.i(TAG, "📊 Setting AUTO quality (ABR)")
        p.trackSelectionParameters = p.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .build()
    }

    /** Select an audio track */
    fun selectAudioTrack(groupIndex: Int, trackIndex: Int) {
        val p = player ?: return
        val group = p.currentTracks.groups.getOrNull(groupIndex) ?: return
        Log.i(TAG, "🔊 Selecting audio track: group=$groupIndex track=$trackIndex")

        p.trackSelectionParameters = p.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .addOverride(TrackSelectionOverride(group.mediaTrackGroup, listOf(trackIndex)))
            .build()
    }

    /** Select a subtitle track */
    fun selectSubtitleTrack(groupIndex: Int, trackIndex: Int) {
        val p = player ?: return
        val group = p.currentTracks.groups.getOrNull(groupIndex) ?: return
        Log.i(TAG, "📝 Selecting subtitle track: group=$groupIndex track=$trackIndex")

        p.trackSelectionParameters = p.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .addOverride(TrackSelectionOverride(group.mediaTrackGroup, listOf(trackIndex)))
            .build()
    }

    /** Disable subtitles */
    fun disableSubtitles() {
        val p = player ?: return
        Log.i(TAG, "📝 Disabling subtitles")
        p.trackSelectionParameters = p.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
    }

    /** Enable subtitles */
    fun enableSubtitles() {
        val p = player ?: return
        Log.i(TAG, "📝 Enabling subtitles")
        p.trackSelectionParameters = p.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .build()
    }

    // ================================================================
    // PLAYBACK SPEED
    // ================================================================

    fun setPlaybackSpeed(speed: Float) {
        Log.i(TAG, "⏩ Setting playback speed: ${speed}x")
        player?.setPlaybackSpeed(speed)
    }

    // ================================================================
    // BITRATE CAP - For network-constrained scenarios
    // ================================================================

    fun setMaxBitrate(maxBitrate: Int) {
        Log.i(TAG, "📊 Setting max video bitrate: ${maxBitrate / 1000}kbps")
        trackSelector?.parameters = trackSelector!!.parameters
            .buildUpon()
            .setMaxVideoBitrate(maxBitrate)
            .build()
    }

    fun forceLowestBitrate() {
        Log.i(TAG, "📊 Forcing LOWEST video bitrate")
        trackSelector?.parameters = trackSelector!!.parameters
            .buildUpon()
            .setForceLowestBitrate(true)
            .build()
    }

    fun clearBitrateCap() {
        Log.i(TAG, "📊 Clearing bitrate cap (auto quality)")
        trackSelector?.parameters = trackSelector!!.parameters
            .buildUpon()
            .setMaxVideoBitrate(Int.MAX_VALUE)
            .setForceLowestBitrate(false)
            .build()
    }

    // ================================================================
    // LIFECYCLE
    // ================================================================

    fun releasePlayer() {
        Log.i(TAG, "🛑 Releasing ExoPlayer")
        player?.let {
            it.removeAnalyticsListener(analyticsListener)
            it.release()
        }
        player = null
        trackSelector = null
    }
}
