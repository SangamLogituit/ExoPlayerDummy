package com.example.exoplayerdummy.player

import android.util.Log
import androidx.media3.exoplayer.DefaultLoadControl

/**
 * =====================================================================
 * CUSTOM BUFFER CONFIGURATION (LoadControl)
 * =====================================================================
 *
 * LoadControl determines HOW MUCH data ExoPlayer buffers ahead.
 * This is critical for balancing:
 * 1. User experience (less rebuffering with more buffer)
 * 2. Data usage (larger buffer = more data downloaded)
 * 3. Memory usage (buffer is held in RAM/disk)
 * 4. Startup time (larger initial buffer = slower startup)
 *
 * DEFAULT VALUES (ExoPlayer defaults):
 * - minBufferMs = 50_000 (50 seconds)
 * - maxBufferMs = 50_000 (50 seconds)
 * - bufferForPlaybackMs = 2_500 (2.5 seconds needed to start)
 * - bufferForPlaybackAfterRebufferMs = 5_000 (5 seconds needed after rebuffer)
 *
 * PRODUCTION RECOMMENDATIONS:
 * - Mobile cellular: Smaller buffers to save data (30s max)
 * - Mobile WiFi: Medium buffers (60s max)
 * - TV/STB: Large buffers for best experience (120s max)
 * - Live streams: Smaller buffers for lower latency
 * - Low-latency live: Minimal buffers (2-5 seconds)
 *
 * INTERVIEW TIP: Buffer configuration is a trade-off between QoE and cost.
 * More buffering = fewer stalls but higher CDN egress costs (wasted data
 * if user stops watching). OTT companies tune this based on content type
 * and network conditions.
 *
 * TAG: BufferConfig
 * =====================================================================
 */
object BufferConfig {

    private const val TAG = "BufferConfig"

    /**
     * Creates a LoadControl for VOD (Video on Demand) content.
     *
     * VOD buffer strategy:
     * - Generous buffers because content is not time-sensitive
     * - Larger bufferForPlayback for smoother startup
     * - Even larger bufferForPlaybackAfterRebuffer to prevent repeat rebuffers
     *
     * TAG: VodLoadControl
     */
    fun createVodLoadControl(): DefaultLoadControl {
        Log.d(TAG, "🔧 Creating VOD LoadControl")
        Log.d(TAG, "   minBufferMs=25000 (25s)")
        Log.d(TAG, "   maxBufferMs=60000 (60s)")
        Log.d(TAG, "   bufferForPlaybackMs=2500 (2.5s to start)")
        Log.d(TAG, "   bufferForPlaybackAfterRebufferMs=5000 (5s after rebuffer)")

        return DefaultLoadControl.Builder()
            /**
             * setBufferDurationsMs(minBuffer, maxBuffer, playback, playbackAfterRebuffer):
             *
             * @param minBufferMs: Player tries to have AT LEAST this much buffered.
             *   If buffer drops below this, player starts loading more data.
             *
             * @param maxBufferMs: Player stops loading when buffer reaches this.
             *   Higher = smoother but uses more data/memory.
             *
             * @param bufferForPlaybackMs: Minimum buffer needed to START playback.
             *   Lower = faster startup but risk of immediate rebuffer.
             *   This directly affects TTFF (Time To First Frame)!
             *
             * @param bufferForPlaybackAfterRebufferMs: Minimum buffer needed to
             *   RESUME playback after a rebuffer. Usually higher than initial
             *   playback buffer because if we rebuffered once, network is likely
             *   unstable, so we want more buffer before resuming.
             */
            .setBufferDurationsMs(
                /* minBufferMs= */ 25_000,
                /* maxBufferMs= */ 60_000,
                /* bufferForPlaybackMs= */ 2_500,
                /* bufferForPlaybackAfterRebufferMs= */ 5_000
            )
            .build()
    }

    /**
     * Creates a LoadControl for LIVE content.
     *
     * Live buffer strategy:
     * - Smaller buffers to stay close to live edge
     * - Fast startup (low bufferForPlayback) because users expect "live"
     * - Moderate rebuffer buffer
     *
     * LIVE EDGE CONCEPT:
     * The "live edge" is the most recent content available from the server.
     * Buffer too much → you fall behind live (high "live offset")
     * Buffer too little → you rebuffer when network dips
     *
     * TAG: LiveLoadControl
     */
    fun createLiveLoadControl(): DefaultLoadControl {
        Log.d(TAG, "🔧 Creating LIVE LoadControl")
        Log.d(TAG, "   minBufferMs=15000 (15s)")
        Log.d(TAG, "   maxBufferMs=30000 (30s)")
        Log.d(TAG, "   bufferForPlaybackMs=1500 (1.5s to start)")
        Log.d(TAG, "   bufferForPlaybackAfterRebufferMs=3000 (3s after rebuffer)")

        return DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs= */ 15_000,
                /* maxBufferMs= */ 30_000,
                /* bufferForPlaybackMs= */ 1_500,
                /* bufferForPlaybackAfterRebufferMs= */ 3_000
            )
            .build()
    }

    /**
     * Creates a LoadControl for LOW LATENCY live content.
     *
     * Low latency live streaming aims for < 3 second latency.
     * Technologies:
     * - LL-HLS (Low Latency HLS): Uses partial segments, blocking playlist reload
     * - LL-DASH (Low Latency DASH): Uses chunked transfer encoding, small segments
     * - CMAF (Common Media Application Format): Common container for both
     *
     * INTERVIEW TIP: Low latency is critical for:
     * - Sports betting (odds sync with action)
     * - Live auctions
     * - Interactive live events (Q&A)
     * - Esports
     *
     * Regular live streaming has 10-30 second latency.
     * Low latency targets 2-5 seconds.
     * Ultra-low latency (WebRTC) targets < 1 second.
     *
     * TAG: LowLatencyLoadControl
     */
    fun createLowLatencyLoadControl(): DefaultLoadControl {
        Log.d(TAG, "🔧 Creating LOW LATENCY LoadControl")

        return DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs= */ 5_000,
                /* maxBufferMs= */ 10_000,
                /* bufferForPlaybackMs= */ 500,
                /* bufferForPlaybackAfterRebufferMs= */ 1_500
            )
            .build()
    }
}
