package com.example.exoplayerdummy.player

import android.util.Log
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData

/**
 * =====================================================================
 * PLAYER ANALYTICS LISTENER
 * =====================================================================
 *
 * This listener captures all important playback events for analytics.
 *
 * In a production OTT app, these events would be sent to:
 * - Conviva (most popular for OTT video analytics)
 * - Mux Data (developer-friendly video analytics)
 * - Adobe Analytics / Heartbeat
 * - Custom backend analytics
 * - Firebase Analytics
 *
 * KEY METRICS FOR OTT INTERVIEWS:
 *
 * 1. TTFF (Time To First Frame): Time from play() to first video frame rendered.
 *    This is the #1 QoE metric. Target: < 2 seconds.
 *
 * 2. Rebuffer Rate: % of time spent buffering during playback.
 *    Target: < 1%. High rebuffering = users leave.
 *
 * 3. Rebuffer Count: Number of buffering events during playback.
 *    Each rebuffer is a "stall" that frustrates users.
 *
 * 4. Video Start Failure Rate: % of play attempts that fail.
 *    Target: < 0.5%. Includes network errors, DRM failures, etc.
 *
 * 5. Bitrate: Average bitrate during playback.
 *    Higher = better quality. Track bitrate switches to understand ABR behavior.
 *
 * 6. Dropped Frames: Frames the device couldn't render in time.
 *    High drop rate = device can't handle the resolution/codec.
 *
 * 7. Error Rate: Frequency and types of playback errors.
 *    Categorize: network, DRM, codec, manifest parsing, etc.
 *
 * TAG: AnalyticsListener
 * =====================================================================
 */
class PlayerAnalyticsListener : AnalyticsListener {

    companion object {
        private const val TAG = "PlayerAnalytics"
    }

    // ====================================================================
    // TRACKING VARIABLES
    // ====================================================================
    private var playbackStartTimeMs: Long = 0L
    private var firstFrameRendered: Boolean = false
    private var rebufferCount: Int = 0
    private var bufferingStartTimeMs: Long = 0L
    private var totalBufferingTimeMs: Long = 0L
    private var lastBitrateEstimate: Long = 0L

    /**
     * Called when playback state changes.
     *
     * Player States:
     * - STATE_IDLE: Player has been created but not prepared. No resources loaded.
     * - STATE_BUFFERING: Player is loading data. Could be initial load or rebuffer.
     * - STATE_READY: Player has enough data to play. Playback can start/resume.
     * - STATE_ENDED: Playback has reached the end of the media.
     *
     * INTERVIEW TIP: Understanding state transitions is crucial:
     * IDLE → BUFFERING (prepare called) → READY (enough data) → ENDED (media finished)
     * READY → BUFFERING (rebuffer when network is slow) → READY (recovered)
     */
    override fun onPlaybackStateChanged(
        eventTime: AnalyticsListener.EventTime,
        state: Int
    ) {
        val stateName = when (state) {
            Player.STATE_IDLE -> "IDLE"
            Player.STATE_BUFFERING -> "BUFFERING"
            Player.STATE_READY -> "READY"
            Player.STATE_ENDED -> "ENDED"
            else -> "UNKNOWN($state)"
        }
        Log.i(TAG, "🎬 PlaybackState → $stateName | position=${eventTime.currentPlaybackPositionMs}ms")

        when (state) {
            Player.STATE_BUFFERING -> {
                bufferingStartTimeMs = System.currentTimeMillis()
                if (firstFrameRendered) {
                    // This is a REBUFFER (buffering after playback started)
                    rebufferCount++
                    Log.w(TAG, "⏳ REBUFFER #$rebufferCount started at position=${eventTime.currentPlaybackPositionMs}ms")
                    Log.w(TAG, "   Rebuffers cause user frustration. Target: 0 rebuffers per session.")
                } else {
                    // This is INITIAL BUFFERING (before first frame)
                    Log.i(TAG, "⏳ Initial buffering started...")
                }
            }

            Player.STATE_READY -> {
                if (bufferingStartTimeMs > 0) {
                    val bufferDuration = System.currentTimeMillis() - bufferingStartTimeMs
                    totalBufferingTimeMs += bufferDuration
                    Log.i(TAG, "✅ Buffering ended. Duration=${bufferDuration}ms | Total buffering=${totalBufferingTimeMs}ms")
                    bufferingStartTimeMs = 0L
                }
            }

            Player.STATE_ENDED -> {
                Log.i(TAG, "🏁 Playback ended. Total rebuffers=$rebufferCount | Total buffering time=${totalBufferingTimeMs}ms")
            }
        }
    }

    /**
     * Called when the first video frame is rendered.
     *
     * This is the most important metric: TTFF (Time To First Frame).
     * It measures perceived startup time from the user's perspective.
     *
     * Formula: TTFF = firstFrameRenderedTime - playRequestedTime
     *
     * Factors affecting TTFF:
     * 1. DNS resolution time
     * 2. TCP/TLS handshake time
     * 3. Manifest download & parsing time
     * 4. First segment download time
     * 5. Decoder initialization time
     * 6. DRM license acquisition time (if DRM content)
     *
     * TAG: FirstFrame
     */
    override fun onRenderedFirstFrame(
        eventTime: AnalyticsListener.EventTime,
        output: Any,
        renderTimeMs: Long
    ) {
        if (!firstFrameRendered) {
            firstFrameRendered = true
            val ttff = if (playbackStartTimeMs > 0) {
                System.currentTimeMillis() - playbackStartTimeMs
            } else {
                renderTimeMs
            }
            Log.i(TAG, "🖼️ ═══════════════════════════════════════")
            Log.i(TAG, "🖼️ FIRST FRAME RENDERED!")
            Log.i(TAG, "🖼️ TTFF (Time To First Frame) = ${ttff}ms")
            Log.i(TAG, "🖼️ Target TTFF: < 2000ms")
            Log.i(TAG, "🖼️ ═══════════════════════════════════════")
        }
    }

    /**
     * Called when playWhenReady changes (user pressed play/pause).
     * This is where we start timing TTFF.
     */
    override fun onPlayWhenReadyChanged(
        eventTime: AnalyticsListener.EventTime,
        playWhenReady: Boolean,
        reason: Int
    ) {
        if (playWhenReady && !firstFrameRendered) {
            playbackStartTimeMs = System.currentTimeMillis()
            Log.i(TAG, "▶️ Play requested. Starting TTFF timer.")
        }
        Log.d(TAG, "▶️ playWhenReady=$playWhenReady | reason=$reason")
    }

    /**
     * Called when video size changes.
     * This tells you the actual resolution being decoded.
     *
     * INTERVIEW TIP: Video size != display size.
     * A 1080p video on a 720p screen still decodes at 1080p,
     * wasting battery and bandwidth. Good ABR algorithms consider
     * the actual display resolution.
     */
    override fun onVideoSizeChanged(
        eventTime: AnalyticsListener.EventTime,
        videoSize: VideoSize
    ) {
        Log.i(TAG, "📐 Video size changed: ${videoSize.width}x${videoSize.height} " +
                "| pixelRatio=${videoSize.pixelWidthHeightRatio}")
    }

    /**
     * Called when frames are dropped.
     *
     * Dropped frames mean the device couldn't decode/render fast enough.
     * Causes:
     * 1. Resolution too high for device hardware
     * 2. Codec not hardware-accelerated (using software decoder)
     * 3. Device overheating / thermal throttling
     * 4. Too many background processes
     *
     * INTERVIEW TIP: If dropped frames are high, consider:
     * - Capping max resolution based on device capabilities
     * - Using a codec that has hardware decoder support (H.264 > VP9 > AV1)
     * - Reducing video complexity (lower bitrate at same resolution)
     */
    override fun onDroppedVideoFrames(
        eventTime: AnalyticsListener.EventTime,
        droppedFrames: Int,
        elapsedMs: Long
    ) {
        Log.w(TAG, "⚠️ Dropped $droppedFrames frames in ${elapsedMs}ms " +
                "| Drop rate=${if (elapsedMs > 0) (droppedFrames * 1000L / elapsedMs) else 0} fps")
    }

    /**
     * Called when a playback error occurs.
     *
     * Error categories in OTT:
     * 1. SOURCE errors: Bad URL, 404, manifest parse failure
     * 2. RENDERER errors: Codec not supported, decoder initialization failed
     * 3. UNEXPECTED errors: OOM, internal player errors
     * 4. REMOTE errors: DRM license failure, server errors
     * 5. BEHIND_LIVE_WINDOW: Seeked too far behind live edge (for live streams)
     *
     * TAG: PlaybackError
     */
    override fun onPlayerError(
        eventTime: AnalyticsListener.EventTime,
        error: PlaybackException
    ) {
        Log.e(TAG, "❌ ═══════════════════════════════════════")
        Log.e(TAG, "❌ PLAYBACK ERROR!")
        Log.e(TAG, "❌ Error code: ${error.errorCode}")
        Log.e(TAG, "❌ Error code name: ${error.errorCodeName}")
        Log.e(TAG, "❌ Message: ${error.message}")
        Log.e(TAG, "❌ Cause: ${error.cause?.message}")
        Log.e(TAG, "❌ ═══════════════════════════════════════")

        // Categorize the error for analytics
        when {
            error.errorCode in 1000..1999 -> {
                Log.e(TAG, "❌ Category: I/O ERROR (network, file access)")
            }
            error.errorCode in 2000..2999 -> {
                Log.e(TAG, "❌ Category: CONTENT ERROR (parsing, format)")
            }
            error.errorCode in 3000..3999 -> {
                Log.e(TAG, "❌ Category: DECODER ERROR (codec, renderer)")
            }
            error.errorCode in 4000..4999 -> {
                Log.e(TAG, "❌ Category: DRM ERROR (license, key)")
            }
            else -> {
                Log.e(TAG, "❌ Category: OTHER ERROR")
            }
        }
    }

    /**
     * Called when bandwidth estimate changes.
     *
     * Bandwidth estimation is how ExoPlayer decides which quality to stream.
     * It uses a sliding window average of recent download speeds.
     *
     * INTERVIEW TIP: ExoPlayer's default bandwidth estimator:
     * - Uses exponentially weighted moving average (EWMA)
     * - Has separate estimates for WiFi and cellular
     * - Persists estimates across sessions for faster startup
     * - You can provide initial bandwidth estimate for first-time users
     */
    override fun onBandwidthEstimate(
        eventTime: AnalyticsListener.EventTime,
        totalLoadTimeMs: Int,
        totalBytesLoaded: Long,
        bitrateEstimate: Long
    ) {
        // Only log significant changes (>20% difference) to avoid spam
        if (lastBitrateEstimate == 0L ||
            kotlin.math.abs(bitrateEstimate - lastBitrateEstimate) > lastBitrateEstimate * 0.2
        ) {
            val bitrateMbps = bitrateEstimate / 1_000_000.0
            Log.d(TAG, "📊 Bandwidth estimate: ${String.format("%.2f", bitrateMbps)} Mbps " +
                    "(${bitrateEstimate / 1000} kbps) | loaded=${totalBytesLoaded / 1024}KB in ${totalLoadTimeMs}ms")
            lastBitrateEstimate = bitrateEstimate
        }
    }

    /**
     * Called when a media load (segment download) starts.
     * This is where you can see chunk-by-chunk loading behavior.
     *
     * CHUNK LOADING IN ABR:
     * 1. Player reads manifest (master playlist / MPD)
     * 2. ABR algorithm selects quality level based on bandwidth estimate
     * 3. Player downloads next segment (chunk) at selected quality
     * 4. After download, bandwidth estimate is updated
     * 5. Next chunk may be at different quality if bandwidth changed
     *
     * This is the "adaptive" part of Adaptive Bitrate Streaming.
     */
    override fun onLoadStarted(
        eventTime: AnalyticsListener.EventTime,
        loadEventInfo: LoadEventInfo,
        mediaLoadData: MediaLoadData
    ) {
        Log.v(TAG, "📥 Load started: type=${getLoadTypeName(mediaLoadData.dataType)} " +
                "| trackType=${getTrackTypeName(mediaLoadData.trackType)} " +
                "| uri=${loadEventInfo.uri.lastPathSegment}")
    }

    /**
     * Called when a media load completes.
     */
    override fun onLoadCompleted(
        eventTime: AnalyticsListener.EventTime,
        loadEventInfo: LoadEventInfo,
        mediaLoadData: MediaLoadData
    ) {
        val loadTimeMs = loadEventInfo.loadDurationMs
        val bytesLoaded = loadEventInfo.bytesLoaded
        val speedKBps = if (loadTimeMs > 0) (bytesLoaded / loadTimeMs) else 0

        Log.v(TAG, "📥 Load complete: type=${getLoadTypeName(mediaLoadData.dataType)} " +
                "| ${bytesLoaded / 1024}KB in ${loadTimeMs}ms (${speedKBps}KB/s) " +
                "| uri=${loadEventInfo.uri.lastPathSegment}")
    }

    // ====================================================================
    // HELPER METHODS
    // ====================================================================

    private fun getLoadTypeName(dataType: Int): String = when (dataType) {
        1 -> "MEDIA"
        2 -> "MANIFEST"
        3 -> "DRM"
        4 -> "MANIFEST_PART"  // For low-latency HLS
        7 -> "AD"
        else -> "OTHER($dataType)"
    }

    private fun getTrackTypeName(trackType: Int): String = when (trackType) {
        0 -> "UNKNOWN"
        1 -> "DEFAULT"
        2 -> "VIDEO"
        3 -> "AUDIO"  // Actually audio uses C.TRACK_TYPE_AUDIO
        4 -> "TEXT"
        else -> "OTHER($trackType)"
    }

    /**
     * Reset analytics state. Call this when switching videos.
     */
    fun reset() {
        Log.d(TAG, "🔄 Analytics reset")
        playbackStartTimeMs = 0L
        firstFrameRendered = false
        rebufferCount = 0
        bufferingStartTimeMs = 0L
        totalBufferingTimeMs = 0L
        lastBitrateEstimate = 0L
    }
}
