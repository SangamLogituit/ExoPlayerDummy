package com.example.exoplayerdummy.player

import android.util.Log
import androidx.media3.common.C
import androidx.media3.datasource.HttpDataSource.HttpDataSourceException
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import java.io.IOException

/**
 * =====================================================================
 * CUSTOM RETRY POLICY (LoadErrorHandlingPolicy)
 * =====================================================================
 *
 * This policy determines how ExoPlayer handles load failures (network errors,
 * HTTP errors, etc.) during streaming.
 *
 * DEFAULT BEHAVIOR (without custom policy):
 * - ExoPlayer retries failed loads with exponential backoff
 * - Gives up after a few retries and throws a PlaybackException
 *
 * WHY CUSTOMIZE?
 * - Different retry strategies for different error types
 * - Custom backoff intervals
 * - Different retry counts for manifest vs. segment loads
 * - Graceful handling of known server errors
 * - Analytics on retry behavior
 *
 * PRODUCTION SCENARIOS:
 * 1. CDN failover: If primary CDN returns 5xx, switch to backup CDN
 * 2. Token refresh: If 403 Forbidden, refresh auth token and retry
 * 3. Geo-blocking: If 451 Unavailable, show user-friendly message
 * 4. Rate limiting: If 429 Too Many Requests, increase backoff
 *
 * TAG: RetryPolicy
 * =====================================================================
 */
class CustomRetryPolicy : LoadErrorHandlingPolicy {

    companion object {
        private const val TAG = "RetryPolicy"

        /**
         * Maximum retry count before giving up.
         * Production values vary:
         * - Manifest loads: 5-10 retries (critical, must succeed)
         * - Media segments: 3-5 retries (can skip segments in some cases)
         * - DRM license: 3 retries (usually a permanent error if it fails)
         */
        private const val MAX_RETRY_COUNT = 5

        /**
         * Base retry delay in milliseconds.
         * Actual delay = baseDelay * 2^(retryCount-1) (exponential backoff)
         *
         * Example with 1000ms base:
         * Retry 1: 1000ms
         * Retry 2: 2000ms
         * Retry 3: 4000ms
         * Retry 4: 8000ms
         * Retry 5: 16000ms
         *
         * INTERVIEW TIP: Exponential backoff prevents thundering herd.
         * If a CDN goes down and millions of clients retry simultaneously,
         * exponential backoff with jitter spreads out the retry attempts.
         */
        private const val BASE_RETRY_DELAY_MS = 1000L

        /** Maximum delay cap to prevent excessively long waits */
        private const val MAX_RETRY_DELAY_MS = 16_000L

        /** How long to exclude a failed location (CDN) before trying it again */
        private const val DEFAULT_LOCATION_EXCLUSION_MS = 5_000L

        /** How long to exclude a failed track before trying it again */
        private const val DEFAULT_TRACK_EXCLUSION_MS = 60_000L
    }

    /**
     * Called when a load fails. Determines the retry behavior.
     *
     * @return LoadErrorHandlingPolicy.LoadErrorInfo with retry delay,
     *         or C.TIME_UNSET to give up (throw error to player)
     *
     * TAG: GetRetryDelayMs
     */
    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
        val error = loadErrorInfo.exception
        val errorCount = loadErrorInfo.errorCount
        val dataType = loadErrorInfo.mediaLoadData.dataType

        val dataTypeName = when (dataType) {
            C.DATA_TYPE_MEDIA -> "MEDIA_SEGMENT"
            C.DATA_TYPE_MANIFEST -> "MANIFEST"
            C.DATA_TYPE_DRM -> "DRM_LICENSE"
            C.DATA_TYPE_AD -> "AD"
            else -> "OTHER($dataType)"
        }

        Log.w(TAG, "⚠️ Load error #$errorCount for $dataTypeName: ${error.message}")

        // ============================================================
        // DECISION: Should we retry?
        // ============================================================

        // Check if it's an HTTP error
        if (error is HttpDataSourceException) {
            val httpError = error
            Log.w(TAG, "   HTTP error type: ${httpError.type}")

            // Don't retry client errors (4xx) except 408 (timeout) and 429 (rate limit)
            // 4xx errors are usually permanent (bad URL, unauthorized, not found)
            val statusCode = when (val cause = error.cause) {
                is androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException ->
                    cause.responseCode
                else -> -1
            }

            if (statusCode in 400..499 && statusCode != 408 && statusCode != 429) {
                Log.e(TAG, "   ❌ HTTP $statusCode is a client error. NOT retrying.")
                return C.TIME_UNSET // Don't retry
            }

            if (statusCode == 429) {
                // Rate limited - use longer backoff
                val delay = minOf(BASE_RETRY_DELAY_MS * 4 * (1L shl (errorCount - 1)), MAX_RETRY_DELAY_MS)
                Log.w(TAG, "   ⏳ Rate limited (429). Retry in ${delay}ms")
                return delay
            }
        }

        // Give up after max retries
        if (errorCount >= MAX_RETRY_COUNT) {
            Log.e(TAG, "   ❌ Max retries ($MAX_RETRY_COUNT) reached. Giving up.")
            return C.TIME_UNSET // Don't retry
        }

        // For ad loading failures, give up quickly (1 retry)
        // Users shouldn't wait for ads to load
        if (dataType == C.DATA_TYPE_AD && errorCount >= 1) {
            Log.w(TAG, "   ⏭️ Ad load failed. Skipping ad (graceful degradation).")
            return C.TIME_UNSET
        }

        // Calculate exponential backoff delay
        val delay = minOf(BASE_RETRY_DELAY_MS * (1L shl (errorCount - 1)), MAX_RETRY_DELAY_MS)
        Log.i(TAG, "   🔄 Retrying in ${delay}ms (attempt ${errorCount + 1}/$MAX_RETRY_COUNT)")

        return delay
    }

    /**
     * Returns the minimum number of times a load must be retried before
     * the error is propagated as a "load error" that could end playback.
     *
     * Different data types get different treatment:
     * - Manifest: Most retries (must succeed for playback to work)
     * - Media segments: Moderate retries
     * - DRM: Fewer retries (usually fails permanently if first attempt fails)
     *
     * TAG: MinLoadableRetryCount
     */
    /**
     * Called to determine fallback selection when a load error occurs.
     * Returning null means use default fallback behavior.
     *
     * FALLBACK OPTIONS:
     * - FallbackType.TYPE_LOCATION: Try a different server/CDN location
     * - FallbackType.TYPE_TRACK: Try a different track (e.g., lower quality)
     *
     * In production, you could implement CDN failover here:
     * If primary CDN fails, fall back to secondary CDN.
     *
     * TAG: FallbackSelection
     */
    override fun getFallbackSelectionFor(
        fallbackOptions: LoadErrorHandlingPolicy.FallbackOptions,
        loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo
    ): LoadErrorHandlingPolicy.FallbackSelection? {
        Log.d(TAG, "🔄 getFallbackSelectionFor: errorCount=${loadErrorInfo.errorCount}")

        // Try location fallback first (different CDN/server), then track fallback (lower quality)
        if (fallbackOptions.isFallbackAvailable(LoadErrorHandlingPolicy.FALLBACK_TYPE_LOCATION)) {
            Log.d(TAG, "   → Falling back to alternative LOCATION (CDN failover)")
            return LoadErrorHandlingPolicy.FallbackSelection(
                LoadErrorHandlingPolicy.FALLBACK_TYPE_LOCATION,
                DEFAULT_LOCATION_EXCLUSION_MS
            )
        }
        if (fallbackOptions.isFallbackAvailable(LoadErrorHandlingPolicy.FALLBACK_TYPE_TRACK)) {
            Log.d(TAG, "   → Falling back to alternative TRACK (lower quality)")
            return LoadErrorHandlingPolicy.FallbackSelection(
                LoadErrorHandlingPolicy.FALLBACK_TYPE_TRACK,
                DEFAULT_TRACK_EXCLUSION_MS
            )
        }

        Log.d(TAG, "   → No fallback available, returning null (default behavior)")
        return null
    }

    override fun getMinimumLoadableRetryCount(dataType: Int): Int {
        return when (dataType) {
            C.DATA_TYPE_MANIFEST -> {
                Log.d(TAG, "📋 Manifest retry count: 5 (critical load)")
                5
            }
            C.DATA_TYPE_MEDIA -> {
                Log.d(TAG, "🎬 Media segment retry count: 3")
                3
            }
            C.DATA_TYPE_DRM -> {
                Log.d(TAG, "🔐 DRM license retry count: 3")
                3
            }
            C.DATA_TYPE_AD -> {
                Log.d(TAG, "📺 Ad retry count: 1 (fail fast for ads)")
                1
            }
            else -> {
                Log.d(TAG, "❓ Other data type retry count: 3")
                3
            }
        }
    }
}
