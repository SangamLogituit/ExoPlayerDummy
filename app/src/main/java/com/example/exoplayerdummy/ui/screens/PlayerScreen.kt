package com.example.exoplayerdummy.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.util.Log
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.example.exoplayerdummy.data.VideoItem
import com.example.exoplayerdummy.player.ExoPlayerManager
import com.example.exoplayerdummy.viewmodel.PlaybackUiState
import com.example.exoplayerdummy.viewmodel.PlayerViewModel

private const val TAG = "PlayerScreen"

/**
 * Player Screen - Full video player with controls and info overlay.
 * Uses AndroidView to embed Media3 PlayerView in Compose.
 * TAG: PlayerScreen
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    videoItem: VideoItem,
    onBackClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val lifecycleOwner = LocalLifecycleOwner.current

    // Initialize player when screen appears
    LaunchedEffect(videoItem.id) {
        Log.i(TAG, "🎬 LaunchedEffect: Playing ${videoItem.title}")
        (context as? Activity)?.requestedOrientation =
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        viewModel.playVideo(videoItem)
    }

    // Handle lifecycle (pause on background)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.onPause()
                Lifecycle.Event.ON_RESUME -> viewModel.onResume()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Cleanup when leaving screen
    DisposableEffect(Unit) {
        onDispose {
            Log.i(TAG, "🛑 PlayerScreen disposed - stopping playback")
            viewModel.stopPlayback()
            // Reset orientation
            (context as? Activity)?.requestedOrientation =
                ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        }
    }

    if (isLandscape) {
        // Fullscreen landscape mode
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            PlayerViewComposable(
                viewModel = viewModel,
                modifier = Modifier.fillMaxSize()
            )
            // Minimal overlay in landscape
            LandscapeOverlay(
                viewModel = viewModel,
                uiState = uiState,
                videoItem = videoItem,
                onBackClick = onBackClick
            )
        }
    } else {
        // Portrait mode with info below
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(videoItem.title, maxLines = 1) },
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                        }
                    }
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Player view
                item {
                    PlayerViewComposable(
                        viewModel = viewModel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    )
                }

                // Custom controls
                item {
                    CustomPlayerControls(
                        viewModel = viewModel,
                        uiState = uiState,
                        videoItem = videoItem,
                        context = context
                    )
                }

                // Playback info overlay
                item {
                    PlaybackInfoCard(uiState = uiState, videoItem = videoItem)
                }

                // Track selection
                item {
                    TrackSelectionCard(viewModel = viewModel)
                }

                // Speed selector
                item {
                    SpeedSelectorCard(viewModel = viewModel, uiState = uiState)
                }

                // Bitrate controls
                item {
                    BitrateControlCard(viewModel = viewModel)
                }

                item { Spacer(Modifier.height(32.dp)) }
            }
        }
    }
}

/**
 * Embeds Media3 PlayerView inside Compose using AndroidView.
 * KEY: We use `remember` + key to avoid recreating the view on recomposition.
 * TAG: PlayerViewComposable
 */
@Composable
fun PlayerViewComposable(
    viewModel: PlayerViewModel,
    modifier: Modifier = Modifier
) {
    val player = viewModel.playerManager.player

    AndroidView(
        factory = { ctx ->
            Log.d(TAG, "🖥️ Creating PlayerView (AndroidView factory)")
            PlayerView(ctx).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                useController = true
                setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                setShowSubtitleButton(true)
                controllerShowTimeoutMs = 3000
            }
        },
        update = { playerView ->
            playerView.player = player
        },
        modifier = modifier.background(Color.Black)
    )
}

@Composable
private fun CustomPlayerControls(
    viewModel: PlayerViewModel,
    uiState: PlaybackUiState,
    videoItem: VideoItem,
    context: android.content.Context
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Controls", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(8.dp))

            // Seek bar
            if (!uiState.isLive && uiState.duration > 0) {
                Slider(
                    value = uiState.currentPosition.toFloat(),
                    onValueChange = { viewModel.seekTo(it.toLong()) },
                    valueRange = 0f..uiState.duration.toFloat(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatTime(uiState.currentPosition), fontSize = 12.sp)
                    Text(formatTime(uiState.duration), fontSize = 12.sp)
                }
            }

            // Control buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewModel.seekBack() }) {
                    Icon(Icons.Filled.Replay10, "Rewind 10s")
                }
                IconButton(onClick = { viewModel.togglePlayPause() }) {
                    Icon(
                        if (uiState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        "Play/Pause",
                        modifier = Modifier.size(48.dp)
                    )
                }
                IconButton(onClick = { viewModel.seekForward() }) {
                    Icon(Icons.Filled.Forward10, "Forward 10s")
                }
                IconButton(onClick = { viewModel.toggleMute() }) {
                    Icon(
                        if (uiState.isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                        "Mute"
                    )
                }
                IconButton(onClick = {
                    (context as? Activity)?.requestedOrientation =
                        ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                }) {
                    Icon(Icons.Filled.Fullscreen, "Fullscreen")
                }
            }

            // Live edge button
            if (uiState.isLive) {
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { viewModel.seekToLiveEdge() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                ) {
                    Icon(Icons.Filled.FiberManualRecord, null, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Go to LIVE Edge")
                }
            }
        }
    }
}

@Composable
private fun PlaybackInfoCard(uiState: PlaybackUiState, videoItem: VideoItem) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("📊 Playback Info", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(8.dp))

            InfoRow("Title", videoItem.title)
            InfoRow("Stream Type", videoItem.streamType.name)
            InfoRow("State", uiState.playbackStateName)
            InfoRow("Playing", if (uiState.isPlaying) "▶️ Yes" else "⏸️ No")
            InfoRow("Position", formatTime(uiState.currentPosition))
            InfoRow("Duration", if (uiState.duration > 0) formatTime(uiState.duration) else "N/A (Live)")
            InfoRow("Buffered", "${uiState.bufferedPercentage}%")
            InfoRow("Video Size", uiState.videoSize)
            InfoRow("Speed", "${uiState.playbackSpeed}x")
            InfoRow("Quality", uiState.selectedQuality)
            InfoRow("Subtitle", uiState.selectedSubtitle)
            InfoRow("Muted", if (uiState.isMuted) "🔇 Yes" else "🔊 No")

            if (uiState.isLive) {
                InfoRow("Live", "🔴 YES")
                InfoRow("Live Offset", "${uiState.liveOffset / 1000}s behind live")
            }

            uiState.errorMessage?.let {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "❌ $it",
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun TrackSelectionCard(viewModel: PlayerViewModel) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🎚️ Track Selection", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Icon(
                    if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    "Toggle"
                )
            }

            if (expanded) {
                Spacer(Modifier.height(12.dp))

                // Video quality
                Text("Video Quality", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                Button(onClick = { viewModel.setAutoQuality() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Auto (ABR)")
                }
                val videoTracks = viewModel.getVideoTracks()
                videoTracks.forEach { track ->
                    OutlinedButton(
                        onClick = { viewModel.selectVideoTrack(track.groupIndex, track.trackIndex, track.label) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = if (track.isSelected)
                            ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                        else ButtonDefaults.outlinedButtonColors()
                    ) {
                        Text(track.label + if (track.isSelected) " ✓" else "")
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Audio tracks
                Text("Audio Tracks", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                val audioTracks = viewModel.getAudioTracks()
                if (audioTracks.isEmpty()) {
                    Text("No selectable audio tracks", fontSize = 12.sp, color = Color.Gray)
                }
                audioTracks.forEach { track ->
                    OutlinedButton(
                        onClick = { viewModel.selectAudioTrack(track.groupIndex, track.trackIndex) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(track.label + if (track.isSelected) " ✓" else "")
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Subtitle tracks
                Text("Subtitles", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                Button(onClick = { viewModel.disableSubtitles() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Off")
                }
                val subtitleTracks = viewModel.getSubtitleTracks()
                subtitleTracks.forEach { track ->
                    OutlinedButton(
                        onClick = { viewModel.selectSubtitleTrack(track.groupIndex, track.trackIndex, track.label) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(track.label + if (track.isSelected) " ✓" else "")
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedSelectorCard(viewModel: PlayerViewModel, uiState: PlaybackUiState) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("⏩ Playback Speed", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                    FilterChip(
                        selected = uiState.playbackSpeed == speed,
                        onClick = { viewModel.setPlaybackSpeed(speed) },
                        label = { Text("${speed}x", fontSize = 12.sp) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BitrateControlCard(viewModel: PlayerViewModel) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("📊 Bitrate Control", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = { viewModel.forceLowestBitrate() }) {
                    Text("Lowest", fontSize = 12.sp)
                }
                OutlinedButton(onClick = { viewModel.setMaxBitrate(1_000_000) }) {
                    Text("1Mbps Cap", fontSize = 12.sp)
                }
                OutlinedButton(onClick = { viewModel.setMaxBitrate(3_000_000) }) {
                    Text("3Mbps Cap", fontSize = 12.sp)
                }
                Button(onClick = { viewModel.clearBitrateCap() }) {
                    Text("Auto", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun LandscapeOverlay(
    viewModel: PlayerViewModel,
    uiState: PlaybackUiState,
    videoItem: VideoItem,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    var qualityMenuExpanded by remember { mutableStateOf(false) }
    var subtitleMenuExpanded by remember { mutableStateOf(false) }
    val videoTracks = viewModel.getVideoTracks()
    val subtitleTracks = viewModel.getSubtitleTracks()

    // Top bar with back button and title
    Box(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.4f))
                .padding(8.dp)
                .align(Alignment.TopStart),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                (context as? Activity)?.requestedOrientation =
                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                onBackClick()
            }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
            }
            Text(videoItem.title, color = Color.White, fontWeight = FontWeight.Bold)

            Spacer(Modifier.weight(1f))

            if (uiState.isLive) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color.Red
                ) {
                    Text(
                        "● LIVE",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Bottom info bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.4f))
                .padding(8.dp)
                .align(Alignment.BottomStart),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Text("${uiState.playbackStateName}", color = Color.White, fontSize = 11.sp)
            Text("${uiState.videoSize}", color = Color.White, fontSize = 11.sp)
            Text("${uiState.playbackSpeed}x", color = Color.White, fontSize = 11.sp)
            Text(uiState.selectedQuality, color = Color.White, fontSize = 11.sp)

            Box {
                OutlinedButton(onClick = { qualityMenuExpanded = true }) {
                    Icon(Icons.Filled.HighQuality, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Quality", fontSize = 12.sp)
                }
                DropdownMenu(
                    expanded = qualityMenuExpanded,
                    onDismissRequest = { qualityMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Auto (ABR)") },
                        onClick = {
                            viewModel.setAutoQuality()
                            qualityMenuExpanded = false
                        }
                    )
                    if (videoTracks.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text("Loading tracks...") },
                            onClick = { qualityMenuExpanded = false }
                        )
                    }
                    videoTracks.forEach { track ->
                        DropdownMenuItem(
                            text = { Text(track.label + if (track.isSelected) " ✓" else "") },
                            onClick = {
                                viewModel.selectVideoTrack(track.groupIndex, track.trackIndex, track.label)
                                qualityMenuExpanded = false
                            }
                        )
                    }
                }
            }

            Box {
                OutlinedButton(onClick = { subtitleMenuExpanded = true }) {
                    Icon(Icons.Filled.Subtitles, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Subtitles", fontSize = 12.sp)
                }
                DropdownMenu(
                    expanded = subtitleMenuExpanded,
                    onDismissRequest = { subtitleMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Off") },
                        onClick = {
                            viewModel.disableSubtitles()
                            subtitleMenuExpanded = false
                        }
                    )
                    if (subtitleTracks.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text("Loading tracks...") },
                            onClick = { subtitleMenuExpanded = false }
                        )
                    }
                    subtitleTracks.forEach { track ->
                        DropdownMenuItem(
                            text = { Text(track.label + if (track.isSelected) " ✓" else "") },
                            onClick = {
                                viewModel.selectSubtitleTrack(track.groupIndex, track.trackIndex, track.label)
                                subtitleMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    if (ms <= 0) return "00:00"
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}
