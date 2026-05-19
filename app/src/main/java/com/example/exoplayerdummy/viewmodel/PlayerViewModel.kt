package com.example.exoplayerdummy.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import com.example.exoplayerdummy.data.VideoItem
import com.example.exoplayerdummy.data.VideoRepository
import com.example.exoplayerdummy.player.ExoPlayerManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * =====================================================================
 * PLAYER VIEW MODEL - MVVM Architecture
 * =====================================================================
 *
 * This ViewModel survives configuration changes (rotation).
 * The player is managed here, NOT in the Activity/Composable.
 *
 * MVVM in OTT apps:
 * - Model: VideoItem, VideoRepository
 * - View: Compose screens (HomeScreen, PlayerScreen)
 * - ViewModel: PlayerViewModel (this class)
 *
 * WHY AndroidViewModel?
 * We need Application context for ExoPlayer (not Activity context,
 * which would leak on rotation).
 *
 * TAG: PlayerViewModel
 * =====================================================================
 */

/** Playback UI state exposed to Compose */
data class PlaybackUiState(
    val isPlaying: Boolean = false,
    val playbackState: Int = Player.STATE_IDLE,
    val playbackStateName: String = "IDLE",
    val currentPosition: Long = 0L,
    val duration: Long = 0L,
    val bufferedPercentage: Int = 0,
    val videoSize: String = "N/A",
    val isMuted: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val isLive: Boolean = false,
    val liveOffset: Long = 0L,
    val errorMessage: String? = null,
    val currentBitrate: String = "Auto",
    val selectedQuality: String = "Auto",
    val selectedSubtitle: String = "Off",
    val bitrateEstimate: Long = 0L
)

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "PlayerViewModel"
    }

    val playerManager = ExoPlayerManager(application.applicationContext)

    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private val _videoList = MutableStateFlow<List<VideoItem>>(emptyList())
    val videoList: StateFlow<List<VideoItem>> = _videoList.asStateFlow()

    private var currentVideoItem: VideoItem? = null
    private var positionUpdateJob: kotlinx.coroutines.Job? = null

    init {
        Log.d(TAG, "🏗️ PlayerViewModel created")
        loadVideoList()
    }

    private fun loadVideoList() {
        _videoList.value = VideoRepository.getVideos()
        Log.d(TAG, "📋 Video list loaded: ${_videoList.value.size} items")
    }

    /**
     * Initialize player and start playing a video.
     * Called when user navigates to PlayerScreen.
     */
    fun playVideo(videoItem: VideoItem) {
        Log.i(TAG, "▶️ playVideo: ${videoItem.title}")
        currentVideoItem = videoItem

        val player = playerManager.initPlayer(isLive = videoItem.isLive)

        // Add state listener
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                updateUiState()
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                updateUiState()
            }
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                updateUiState()
            }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Error: ${error.errorCodeName} - ${error.message}"
                )
            }
        })

        // Prepare media (without ads for simplicity in this flow)
        playerManager.prepareMedia(videoItem)

        // Start position polling
        startPositionUpdates()
    }

    private fun startPositionUpdates() {
        positionUpdateJob?.cancel()
        positionUpdateJob = viewModelScope.launch {
            while (isActive) {
                updateUiState()
                delay(500)
            }
        }
    }

    private fun updateUiState() {
        val p = playerManager.player ?: return
        val stateName = when (p.playbackState) {
            Player.STATE_IDLE -> "IDLE"
            Player.STATE_BUFFERING -> "BUFFERING"
            Player.STATE_READY -> "READY"
            Player.STATE_ENDED -> "ENDED"
            else -> "UNKNOWN"
        }

        _uiState.value = PlaybackUiState(
            isPlaying = p.isPlaying,
            playbackState = p.playbackState,
            playbackStateName = stateName,
            currentPosition = p.currentPosition,
            duration = p.duration,
            bufferedPercentage = p.bufferedPercentage,
            videoSize = "${p.videoSize.width}x${p.videoSize.height}",
            isMuted = p.volume == 0f,
            playbackSpeed = p.playbackParameters.speed,
            isLive = p.isCurrentMediaItemLive,
            liveOffset = if (p.isCurrentMediaItemLive) p.currentLiveOffset else 0L,
            errorMessage = _uiState.value.errorMessage,
            bitrateEstimate = 0L,
            selectedQuality = _uiState.value.selectedQuality,
            selectedSubtitle = _uiState.value.selectedSubtitle
        )
    }

    // ================================================================
    // PLAYBACK CONTROLS
    // ================================================================

    fun togglePlayPause() {
        val p = playerManager.player ?: return
        if (p.isPlaying) {
            p.pause()
            Log.d(TAG, "⏸️ Paused")
        } else {
            p.play()
            Log.d(TAG, "▶️ Playing")
        }
    }

    fun seekForward() {
        playerManager.player?.seekForward()
        Log.d(TAG, "⏩ Seek forward 10s")
    }

    fun seekBack() {
        playerManager.player?.seekBack()
        Log.d(TAG, "⏪ Seek back 10s")
    }

    fun seekTo(positionMs: Long) {
        playerManager.player?.seekTo(positionMs)
        Log.d(TAG, "🔍 Seek to ${positionMs}ms")
    }

    fun seekToLiveEdge() {
        playerManager.player?.seekToDefaultPosition()
        Log.d(TAG, "📡 Seek to live edge")
    }

    fun toggleMute() {
        val p = playerManager.player ?: return
        val newMuted = p.volume != 0f
        p.volume = if (newMuted) 0f else 1f
        _uiState.value = _uiState.value.copy(isMuted = newMuted)
        Log.d(TAG, "🔊 Muted: $newMuted")
    }

    fun setPlaybackSpeed(speed: Float) {
        playerManager.setPlaybackSpeed(speed)
        _uiState.value = _uiState.value.copy(playbackSpeed = speed)
    }

    // Track selection delegates
    fun getVideoTracks() = playerManager.getVideoTracks()
    fun getAudioTracks() = playerManager.getAudioTracks()
    fun getSubtitleTracks() = playerManager.getSubtitleTracks()

    fun selectVideoTrack(groupIndex: Int, trackIndex: Int, label: String) {
        playerManager.selectVideoTrack(groupIndex, trackIndex)
        _uiState.value = _uiState.value.copy(selectedQuality = label)
    }

    fun setAutoQuality() {
        playerManager.setAutoQuality()
        _uiState.value = _uiState.value.copy(selectedQuality = "Auto")
    }

    fun selectAudioTrack(groupIndex: Int, trackIndex: Int) {
        playerManager.selectAudioTrack(groupIndex, trackIndex)
    }

    fun selectSubtitleTrack(groupIndex: Int, trackIndex: Int, label: String) {
        playerManager.selectSubtitleTrack(groupIndex, trackIndex)
        _uiState.value = _uiState.value.copy(selectedSubtitle = label)
    }

    fun disableSubtitles() {
        playerManager.disableSubtitles()
        _uiState.value = _uiState.value.copy(selectedSubtitle = "Off")
    }

    fun enableSubtitles() {
        playerManager.enableSubtitles()
    }

    fun setMaxBitrate(maxBitrate: Int) = playerManager.setMaxBitrate(maxBitrate)
    fun forceLowestBitrate() = playerManager.forceLowestBitrate()
    fun clearBitrateCap() = playerManager.clearBitrateCap()

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }

    // ================================================================
    // LIFECYCLE
    // ================================================================

    fun onPause() {
        Log.d(TAG, "⏸️ onPause - pausing player")
        playerManager.player?.pause()
    }

    fun onResume() {
        Log.d(TAG, "▶️ onResume")
        // Don't auto-resume; let user decide
    }

    fun stopPlayback() {
        Log.d(TAG, "🛑 Stopping playback")
        positionUpdateJob?.cancel()
        playerManager.releasePlayer()
        _uiState.value = PlaybackUiState()
    }

    override fun onCleared() {
        super.onCleared()
        Log.d(TAG, "🗑️ ViewModel cleared - releasing player")
        positionUpdateJob?.cancel()
        playerManager.releasePlayer()
    }
}
