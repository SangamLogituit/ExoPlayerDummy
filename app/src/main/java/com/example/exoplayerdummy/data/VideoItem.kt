package com.example.exoplayerdummy.data

/**
 * =====================================================================
 * VIDEO ITEM DATA MODEL
 * =====================================================================
 *
 * This model represents a single video item in our OTT app.
 * In production OTT apps (like Netflix, Disney+, HBO Max), this would
 * come from a backend API (REST/GraphQL) and include much more metadata.
 *
 * KEY OTT CONCEPTS:
 *
 * 1. STREAM TYPE:
 *    - PROGRESSIVE (MP4): Simple file download, no adaptive bitrate.
 *      Good for short clips. Bad for long content (no quality adaptation).
 *    - HLS (HTTP Live Streaming): Apple's protocol. Uses .m3u8 manifests.
 *      Supports adaptive bitrate, subtitles, multiple audio tracks.
 *      Most widely used in OTT (Netflix, Disney+, Hulu).
 *    - DASH (Dynamic Adaptive Streaming over HTTP): Open standard by MPEG.
 *      Uses .mpd manifests. Similar capabilities to HLS.
 *      Used by YouTube, many European broadcasters.
 *
 * 2. DRM (Digital Rights Management):
 *    - Widevine: Google's DRM. Levels L1 (hardware, HD+) and L3 (software, SD).
 *    - FairPlay: Apple's DRM. Used for HLS on iOS/macOS/tvOS.
 *    - PlayReady: Microsoft's DRM. Used on Xbox, Windows.
 *    - ClearKey: Open standard DRM for testing. Not secure for production.
 *
 * 3. SUBTITLE FORMATS:
 *    - WebVTT (.vtt): Web standard. Most common in HLS.
 *    - TTML/SMPTE-TT (.ttml): Used in DASH and broadcast.
 *    - SRT (.srt): Simple format. Not natively supported in HLS/DASH manifests.
 *    - CEA-608/708: Embedded closed captions in video stream.
 *
 * 4. AD INSERTION:
 *    - CSAI (Client-Side Ad Insertion): Ads loaded by client SDK (e.g., Google IMA).
 *      Client requests ads from ad server, plays them locally.
 *    - SSAI (Server-Side Ad Insertion): Ads stitched into stream on server.
 *      No ad blockers can block. Used by Hulu, Peacock.
 *      Also called "Dynamic Ad Insertion" (DAI).
 *
 * INTERVIEW TIP: Be ready to explain the difference between CSAI and SSAI,
 * and when each is preferred. SSAI provides a seamless experience but is
 * more complex to implement. CSAI is simpler but can be ad-blocked.
 * =====================================================================
 */

/**
 * Enum representing the type of video stream.
 * TAG: StreamType
 */
enum class StreamType {
    /** Simple progressive download (MP4, WebM). No adaptive bitrate. */
    PROGRESSIVE,

    /**
     * HLS (HTTP Live Streaming) - Apple's streaming protocol.
     * Uses .m3u8 playlist files (master + media playlists).
     * Master playlist contains multiple quality variants.
     * Media playlists contain segment (.ts or .fmp4) URLs.
     *
     * HLS Manifest structure:
     * Master.m3u8 → Lists available quality levels (720p, 1080p, etc.)
     *   ├── 720p.m3u8 → Lists .ts segments for 720p
     *   ├── 1080p.m3u8 → Lists .ts segments for 1080p
     *   └── subtitles.m3u8 → Lists subtitle segments
     */
    HLS,

    /**
     * DASH (Dynamic Adaptive Streaming over HTTP) - Open standard.
     * Uses .mpd (Media Presentation Description) XML manifest.
     * MPD contains Periods → AdaptationSets → Representations.
     *
     * DASH MPD structure:
     * manifest.mpd (XML)
     *   └── Period (time segment of content)
     *       ├── AdaptationSet (video) → Representations (720p, 1080p...)
     *       ├── AdaptationSet (audio) → Representations (stereo, 5.1...)
     *       └── AdaptationSet (subtitle) → Representations (en, es...)
     */
    DASH
}

/**
 * Represents a subtitle track that can be sideloaded into the player.
 *
 * SIDELOADED vs EMBEDDED SUBTITLES:
 * - Sideloaded: Separate file (.vtt, .srt) loaded independently.
 *   Used when subtitles are not part of the streaming manifest.
 * - Embedded: Part of the HLS/DASH manifest. Player discovers them
 *   automatically from the manifest's subtitle playlist/adaptation set.
 *
 * TAG: SubtitleConfig
 */
data class SubtitleConfig(
    /** URL of the subtitle file (WebVTT, TTML, SRT) */
    val uri: String,
    /** MIME type: "text/vtt" for WebVTT, "application/ttml+xml" for TTML */
    val mimeType: String,
    /** Language code (ISO 639-1): "en", "es", "fr", etc. */
    val language: String,
    /** Human-readable label shown in the subtitle picker UI */
    val label: String
)

/**
 * Represents DRM configuration for protected content.
 *
 * DRM CONCEPTS FOR INTERVIEWS:
 *
 * 1. LICENSE SERVER: HTTP endpoint that issues DRM licenses.
 *    Client sends a "license request" (challenge), server responds with a "license".
 *    The license contains decryption keys for the content.
 *
 * 2. WIDEVINE LEVELS:
 *    - L1: Hardware-backed DRM. Content decrypted in TEE (Trusted Execution Environment).
 *      Required for HD/4K content. Most modern phones support L1.
 *    - L3: Software-only DRM. Less secure. Limited to SD quality.
 *      Used on rooted devices or emulators.
 *
 * 3. HDCP (High-bandwidth Digital Content Protection):
 *    - Protects content during output (HDMI, Miracast).
 *    - HDCP 1.4: Required for HD. HDCP 2.2: Required for 4K.
 *    - If HDCP is not supported, player should fall back to SD.
 *
 * 4. LICENSE RENEWAL:
 *    - Streaming licenses are time-limited (e.g., 24 hours).
 *    - Player must periodically renew the license before it expires.
 *    - ExoPlayer handles this automatically with `setMultiSession(true)`.
 *
 * 5. OFFLINE LICENSE (Download & Go):
 *    - Persistent license stored on device for offline playback.
 *    - Has a "rental duration" (e.g., 30 days to start, 48 hours to finish).
 *    - Must be released when content is deleted.
 *
 * TAG: DrmConfig
 */
data class DrmConfig(
    /** DRM scheme UUID. Widevine = C0EF... See CommonSchemeType constants */
    val scheme: String = "widevine",
    /** License server URL that issues DRM licenses */
    val licenseUrl: String,
    /**
     * Whether to use multi-session DRM.
     * Multi-session is needed when audio and video use different DRM keys.
     * Also enables automatic license renewal.
     */
    val multiSession: Boolean = false
)

/**
 * Main data class representing a video item.
 * This is what populates the home screen list and configures the player.
 *
 * TAG: VideoItem
 */
data class VideoItem(
    /** Unique identifier for the video */
    val id: String,
    /** Display title shown on the home screen and player overlay */
    val title: String,
    /** Brief description of the video content */
    val description: String,
    /** URL of the video stream (MP4, .m3u8, .mpd) */
    val url: String,
    /** Type of stream (PROGRESSIVE, HLS, DASH) */
    val streamType: StreamType,
    /** Whether this is a live stream (affects UI: no duration, show live indicator) */
    val isLive: Boolean = false,
    /** Whether this stream supports DVR (seek back in live) */
    val isDvr: Boolean = false,
    /** Optional thumbnail URL for the video list */
    val thumbnailUrl: String = "",
    /** Optional list of sideloaded subtitle tracks */
    val subtitles: List<SubtitleConfig> = emptyList(),
    /** Optional DRM configuration for protected content */
    val drmConfig: DrmConfig? = null,
    /**
     * Whether to enable Google IMA ads for this video.
     * In production, ad configuration would come from the backend
     * and might include custom ad tag URLs per video.
     */
    val enableAds: Boolean = false,
    /**
     * Optional custom ad tag URL. If null, uses the default Google test ad tag.
     * Ad tags use VAST (Video Ad Serving Template) or VMAP (Video Multiple Ad Playlist) format.
     *
     * VAST: Single ad break definition. Can be linear (video) or non-linear (overlay).
     * VMAP: Multiple ad breaks. Defines pre-roll, mid-roll, post-roll timing.
     *
     * TAG: AdTagUrl
     */
    val adTagUrl: String? = null,
    /** Badge text shown on the video card (e.g., "LIVE", "DRM", "ADS") */
    val badge: String = ""
)
