package com.example.exoplayerdummy.data

import android.util.Log

/**
 * Test video repository for the home screen.
 *
 * The catalog is intentionally limited to adaptive streams with subtitle support:
 * HLS and DASH only. Progressive MP4, ads, live, and DRM samples are hidden from
 * the app flow so tapping a card goes straight into the player experience.
 */
object VideoRepository {

    private const val TAG = "VideoRepository"

    fun getVideos(): List<VideoItem> {
        Log.d(TAG, "Loading HLS/DASH subtitle catalog")

        val videos = listOf(
            VideoItem(
                id = "hls_subtitles",
                title = "HLS with Embedded Subtitles",
                description = "Adaptive HLS stream with subtitle tracks in the manifest.",
                url = "https://devstreaming-cdn.apple.com/videos/streaming/examples/bipbop_16x9/bipbop_16x9_variant.m3u8",
                streamType = StreamType.HLS,
                badge = "HLS"
            ),
            VideoItem(
                id = "dash_subtitles",
                title = "DASH with Subtitles",
                description = "Adaptive DASH stream with a sideloaded English WebVTT subtitle track.",
                url = "https://dash.akamaized.net/akamai/bbb_30fps/bbb_30fps.mpd",
                streamType = StreamType.DASH,
                subtitles = listOf(
                    SubtitleConfig(
                        uri = "https://raw.githubusercontent.com/nickreeves96/webvtt-examples/master/subtitles.vtt",
                        mimeType = "text/vtt",
                        language = "en",
                        label = "English"
                    )
                ),
                badge = "DASH"
            )
        )

        Log.i(TAG, "Loaded ${videos.size} videos")
        videos.forEachIndexed { index, video ->
            Log.d(TAG, "[$index] ${video.title} | ${video.streamType}")
        }

        return videos
    }

    fun getVideoById(id: String): VideoItem? {
        Log.d(TAG, "getVideoById(id=$id)")
        return getVideos().find { it.id == id }.also {
            if (it != null) {
                Log.d(TAG, "Found: ${it.title}")
            } else {
                Log.w(TAG, "Video not found for id=$id")
            }
        }
    }
}
