package com.example.universalplayer.player

import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

private val HostCard = Color(0xFF18130B)
private val HostChip = Color(0xFF231C11)
private val HostGold = Color(0xFFD9A33A)
private val HostIvory = Color(0xFFF6F1E7)
private val HostMuted = Color(0xFFA89F91)

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerHost(
    controller: PlayerController,
    request: PlaybackRequest,
    showControls: Boolean = true,
    zoomScale: Float = 1f,
    panX: Float = 0f,
    panY: Float = 0f,
    onToggleZoom: () -> Unit = {},
    onReSniffRequested: ((PlaybackRequest) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showTracksSheet by remember { mutableStateOf(false) }
    var tracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }

    LaunchedEffect(request.uri, request.referer, request.cookies) {
        controller.bind(request, onReSniffRequested)
    }

    DisposableEffect(controller) {
        onDispose {
            controller.resetSpeedToNormal()
        }
    }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    useController = showControls
                    resizeMode = if (zoomScale > 1.02f) {
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    } else {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                    player = controller.player
                }
            },
            update = { view ->
                view.useController = showControls
                view.resizeMode = if (zoomScale > 1.02f) {
                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                } else {
                    AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
                if (view.player !== controller.player) {
                    view.player = controller.player
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoomScale
                    scaleY = zoomScale
                    translationX = panX
                    translationY = panY
                }
        )

        // Gesture overlay sits above empty video space; keep seekbar/buttons outside or above as needed.
        PlayerGestureOverlay(
            mediaKey = request.uri.toString(),
            onSpeedChanged = { speed, state ->
                when (state) {
                    SpeedGestureState.IDLE -> controller.resetSpeedToNormal()
                    SpeedGestureState.RAMPING -> controller.setPlaybackSpeed(speed, lock = false)
                    SpeedGestureState.LOCKED -> controller.setPlaybackSpeed(speed, lock = true)
                }
            },
            onDoubleTapToggleZoom = onToggleZoom,
            modifier = Modifier.fillMaxSize()
        )

        // Compact track-selection trigger (no static speed pills)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = HostChip.copy(alpha = 0.85f),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 12.dp)
                .clickable {
                    tracks = controller.listTracks()
                    showTracksSheet = true
                }
        ) {
            Text(
                text = "Tracks",
                color = HostGold,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }

        if (showTracksSheet) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = HostCard.copy(alpha = 0.97f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Available Tracks",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = HostIvory
                        )
                        IconButton(
                            onClick = { showTracksSheet = false },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close Tracks",
                                tint = HostGold
                            )
                        }
                    }

                    if (tracks.isEmpty()) {
                        Text(
                            text = "No alternate tracks reported yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = HostMuted
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(tracks) { track ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(HostChip, RoundedCornerShape(10.dp))
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (track.isAudio) "Audio • ${track.label}" else "Video • ${track.label}",
                                        color = if (track.isSelected) HostGold else HostIvory,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (track.isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                    if (track.isSelected) {
                                        Text(
                                            text = "Active",
                                            color = HostGold,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
