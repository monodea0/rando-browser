package com.example.universalplayer.player

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.view.ViewGroup
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private val HostBg = Color(0xFF0B0906)
private val HostCard = Color(0xFF18130B)
private val HostChip = Color(0xFF231C11)
private val HostGold = Color(0xFFD9A33A)
private val HostIvory = Color(0xFFF6F1E7)
private val HostMuted = Color(0xFFA89F91)
private val HostBorder = Color(0xFF3A2F1D)

data class PlayerChapter(
    val title: String,
    val startFraction: Float,
    val endFraction: Float,
    val color: Color = HostGold
)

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
    title: String = "Stream",
    subtitleBadge: String = "MEDIA3 EXOPLAYER • CUSTOM",
    techBadge: String = "HLS • ADAPTIVE",
    subtitleText: String? = null,
    translationCallout: String? = null,
    audioLabel: String = "AUDIO",
    subLabel: String = "CC",
    isOffline: Boolean = false,
    isFullscreen: Boolean = false,
    chapters: List<PlayerChapter> = defaultChapters(),
    onMinimize: () -> Unit = {},
    onToggleFullscreen: () -> Unit = onToggleZoom,
    onDownload: () -> Unit = {},
    onGoToSource: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val player = controller.player

    var showTracksSheet by remember { mutableStateOf(false) }
    var tracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }

    var controlsVisible by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(player.isPlaying) }
    var speed by remember { mutableFloatStateOf(controller.currentSpeed().coerceIn(0.5f, 3.0f)) }
    var showSpeedSlider by remember { mutableStateOf(false) }
    var isLocked by remember { mutableStateOf(false) }
    var isFitZoom by remember { mutableStateOf(zoomScale <= 1.02f) }

    var brightness by remember { mutableFloatStateOf(readWindowBrightness(context)) }
    var volumeBoost by remember { mutableFloatStateOf(readSystemVolumeFraction(context)) }

    LaunchedEffect(request.uri, request.referer, request.cookies) {
        controller.bind(request, onReSniffRequested)
    }

    DisposableEffect(controller) {
        onDispose {
            controller.resetSpeedToNormal()
        }
    }

    LaunchedEffect(player) {
        while (true) {
            positionMs = player.currentPosition.coerceAtLeast(0L)
            durationMs = player.duration.takeIf { it > 0L } ?: 0L
            isPlaying = player.isPlaying
            speed = player.playbackParameters.speed.coerceIn(0.5f, 3.0f)
            delay(250L)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, showSpeedSlider, isLocked) {
        if (controlsVisible && isPlaying && !showSpeedSlider && !isLocked) {
            delay(4_500L)
            controlsVisible = false
        }
    }

    val progress = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Box(modifier = modifier.fillMaxSize().background(HostBg)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    useController = false
                    resizeMode = if (zoomScale > 1.02f) {
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    } else {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                    player = controller.player
                }
            },
            update = { view ->
                view.useController = false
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

        PlayerGestureOverlay(
            mediaKey = request.uri.toString(),
            onSpeedChanged = { nextSpeed, state ->
                when (state) {
                    SpeedGestureState.IDLE -> controller.resetSpeedToNormal()
                    SpeedGestureState.RAMPING -> controller.setPlaybackSpeed(nextSpeed, lock = false)
                    SpeedGestureState.LOCKED -> controller.setPlaybackSpeed(nextSpeed, lock = true)
                }
            },
            onDoubleTapToggleZoom = onToggleZoom,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable {
                    controlsVisible = !controlsVisible
                    if (!controlsVisible) showSpeedSlider = false
                }
        )

        if (showControls) {
            AnimatedVisibility(visible = controlsVisible, enter = fadeIn(), exit = fadeOut()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.78f),
                                0.25f to Color.Transparent,
                                0.72f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.88f)
                            )
                        )
                )
            }

            AnimatedVisibility(
                visible = controlsVisible && !isLocked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = HostChip.copy(alpha = 0.9f),
                            modifier = Modifier.border(1.dp, HostBorder, RoundedCornerShape(8.dp))
                        ) {
                            Text(
                                text = if (isOffline) "$subtitleBadge • OFFLINE" else subtitleBadge,
                                color = HostGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = title.ifBlank { "Untitled Stream" },
                            color = HostIvory,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = HostChip.copy(alpha = 0.88f),
                            modifier = Modifier.border(1.dp, HostBorder, RoundedCornerShape(12.dp))
                        ) {
                            Text(
                                text = techBadge,
                                color = HostIvory,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        SmallHudButton(Icons.Rounded.Download, "Download", onDownload)
                        SmallHudButton(Icons.Rounded.OpenInBrowser, "Source", onGoToSource)
                        SmallHudButton(Icons.Rounded.KeyboardArrowDown, "Minimize", onMinimize)
                    }
                }
            }

            AnimatedVisibility(
                visible = controlsVisible && !isLocked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 14.dp)
            ) {
                VerticalLevelSlider(
                    label = "BRIGHTNESS",
                    valueText = "${(brightness * 100f).roundToInt()}%",
                    fraction = brightness,
                    activeColor = HostIvory,
                    icon = Icons.Rounded.LightMode,
                    onChange = { next ->
                        brightness = next
                        applyWindowBrightness(context, next)
                    }
                )
            }

            AnimatedVisibility(
                visible = controlsVisible && !isLocked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 14.dp)
            ) {
                VerticalLevelSlider(
                    label = "VOLUME BOOST",
                    valueText = "${(volumeBoost * 150f).roundToInt()}%",
                    fraction = volumeBoost,
                    activeColor = HostGold,
                    icon = Icons.Rounded.VolumeUp,
                    onChange = { next ->
                        volumeBoost = next
                        applySystemVolumeFraction(context, next)
                    }
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (controlsVisible) 136.dp else 34.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!translationCallout.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = HostCard.copy(alpha = 0.96f),
                        modifier = Modifier.border(1.dp, HostBorder, RoundedCornerShape(8.dp))
                    ) {
                        Text(
                            text = translationCallout,
                            color = HostIvory,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
                if (!subtitleText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.85f)
                    ) {
                        Text(
                            text = subtitleText,
                            color = HostIvory,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = controlsVisible && !isLocked && showSpeedSlider,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 78.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = HostCard.copy(alpha = 0.97f),
                    modifier = Modifier
                        .width(240.dp)
                        .border(1.dp, HostGold.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("PLAYBACK SPEED", color = HostMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(formatSpeed(speed), color = HostGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = speed,
                            onValueChange = { raw ->
                                val snapped = ((raw / 0.05f).roundToInt() * 0.05f).coerceIn(0.5f, 3.0f)
                                speed = snapped
                                controller.setPlaybackSpeed(snapped, lock = snapped != 1.0f)
                            },
                            valueRange = 0.5f..3.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = HostGold,
                                activeTrackColor = HostGold,
                                inactiveTrackColor = HostChip
                            )
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                if (isLocked) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomEnd) {
                        BottomPill(
                            text = "UNLOCK",
                            icon = Icons.Rounded.Lock,
                            active = true,
                            onClick = { isLocked = false }
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(formatTime(positionMs), color = HostIvory, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)

                            ChapterTimelineBar(
                                progress = progress,
                                chapters = chapters,
                                onSeekFraction = { frac ->
                                    if (durationMs > 0L) {
                                        val target = (frac * durationMs).toLong()
                                        player.seekTo(target)
                                        positionMs = target
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )

                            Text(formatTime(durationMs), color = HostMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                BottomPill("PIP", Icons.Rounded.PictureInPictureAlt, onClick = onMinimize)
                                SmallHudButton(Icons.Rounded.SkipPrevious, "Previous") {
                                    player.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L))
                                }
                                SmallHudButton(Icons.Rounded.Replay10, "Rewind 10s") {
                                    player.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L))
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = HostIvory,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clickable {
                                        if (player.isPlaying) player.pause() else player.play()
                                        isPlaying = player.isPlaying
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                        tint = HostBg,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                SmallHudButton(Icons.Rounded.Forward10, "Forward 10s") {
                                    player.seekTo(player.currentPosition + 10_000L)
                                }
                                SmallHudButton(Icons.Rounded.SkipNext, "Next") {
                                    player.seekTo(player.currentPosition + 10_000L)
                                }
                                BottomPill(
                                    text = formatSpeed(speed),
                                    active = showSpeedSlider || speed != 1.0f,
                                    onClick = { showSpeedSlider = !showSpeedSlider }
                                )
                                BottomPill(audioLabel, Icons.Rounded.MusicNote) {
                                    tracks = controller.listTracks()
                                    showTracksSheet = true
                                }
                                BottomPill(subLabel, Icons.Rounded.Subtitles) {
                                    tracks = controller.listTracks()
                                    showTracksSheet = true
                                }
                                BottomPill(
                                    text = if (isFullscreen) "FIT" else "FULL",
                                    icon = Icons.Rounded.AspectRatio,
                                    active = isFitZoom,
                                    onClick = {
                                        isFitZoom = !isFitZoom
                                        onToggleFullscreen()
                                    }
                                )
                                BottomPill("LOCK", Icons.Rounded.LockOpen) { isLocked = true }
                            }
                        }
                    }
                }
            }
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

@Composable
private fun VerticalLevelSlider(
    label: String,
    valueText: String,
    fraction: Float,
    activeColor: Color,
    icon: ImageVector,
    onChange: (Float) -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(210.dp)
                    .clip(RoundedCornerShape(21.dp))
                    .background(HostCard.copy(alpha = 0.9f))
                    .border(1.dp, HostBorder, RoundedCornerShape(21.dp))
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { change, dragAmount ->
                            change.consume()
                            val delta = -dragAmount / size.height.coerceAtLeast(1)
                            onChange((fraction + delta).coerceIn(0f, 1f))
                        }
                    }
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(fraction.coerceIn(0.05f, 1f))
                        .background(Brush.verticalGradient(listOf(activeColor.copy(alpha = 0.85f), activeColor)))
                )
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = HostBg,
                    modifier = Modifier.align(Alignment.Center).size(20.dp)
                )
            }
            Text(label, color = HostMuted, fontSize = 9.sp, letterSpacing = 1.sp)
        }
        Text(valueText, color = HostIvory, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ChapterTimelineBar(
    progress: Float,
    chapters: List<PlayerChapter>,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    Box(
        modifier = modifier
            .height(40.dp)
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    widthPx = size.width.coerceAtLeast(1).toFloat()
                    onSeekFraction((change.position.x / widthPx).coerceIn(0f, 1f))
                }
            }
            .clickable { onSeekFraction(progress) }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            widthPx = size.width.coerceAtLeast(1f)
            val midY = size.height / 2f
            drawLine(HostChip, Offset(0f, midY), Offset(size.width, midY), 6.dp.toPx(), StrokeCap.Round)
            val tickCount = 64
            val stepX = size.width / tickCount
            for (i in 0..tickCount) {
                val x = i * stepX
                val amp = if (i % 4 == 0) 11.dp.toPx() else 5.dp.toPx()
                val col = if (x / size.width <= progress) HostGold.copy(alpha = 0.7f) else HostMuted.copy(alpha = 0.3f)
                drawLine(col, Offset(x, midY - amp), Offset(x, midY + amp), 2.dp.toPx())
            }
            chapters.forEach { ch ->
                val startX = ch.startFraction.coerceIn(0f, 1f) * size.width
                val endX = ch.endFraction.coerceIn(0f, 1f) * size.width
                if (endX > startX) {
                    drawLine(
                        color = ch.color.copy(alpha = 0.85f),
                        start = Offset(startX, midY + 12.dp.toPx()),
                        end = Offset(endX, midY + 12.dp.toPx()),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
            val thumbX = progress.coerceIn(0f, 1f) * size.width
            drawCircle(HostIvory, 8.dp.toPx(), Offset(thumbX, midY))
            drawCircle(HostGold, 4.dp.toPx(), Offset(thumbX, midY))
        }
    }
}

@Composable
private fun SmallHudButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = HostChip.copy(alpha = 0.88f),
        modifier = Modifier
            .size(34.dp)
            .border(1.dp, HostBorder, CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, tint = HostIvory, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun BottomPill(
    text: String,
    icon: ImageVector? = null,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (active) HostGold.copy(alpha = 0.22f) else HostChip.copy(alpha = 0.9f),
        modifier = Modifier
            .border(1.dp, if (active) HostGold else HostBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = if (active) HostGold else HostIvory, modifier = Modifier.size(14.dp))
            }
            Text(text, color = if (active) HostGold else HostIvory, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

private fun defaultChapters(): List<PlayerChapter> = listOf(
    PlayerChapter("Intro", 0.0f, 0.28f, HostGold),
    PlayerChapter("Main", 0.28f, 0.78f, HostIvory),
    PlayerChapter("Outro", 0.78f, 1.0f, HostMuted)
)

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}

private fun formatSpeed(speed: Float): String {
    val trimmed = String.format(Locale.US, "%.2f", speed).trimEnd('0').trimEnd('.')
    return "${trimmed}x"
}

private fun readWindowBrightness(context: Context): Float {
    val b = (context as? Activity)?.window?.attributes?.screenBrightness ?: -1f
    return if (b < 0f) 0.75f else b.coerceIn(0f, 1f)
}

private fun applyWindowBrightness(context: Context, fraction: Float) {
    val win = (context as? Activity)?.window ?: return
    val attrs = win.attributes
    attrs.screenBrightness = fraction.coerceIn(0.05f, 1f)
    win.attributes = attrs
}

private fun readSystemVolumeFraction(context: Context): Float {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 0.6f
    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    return (am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max.toFloat()).coerceIn(0f, 1f)
}

private fun applySystemVolumeFraction(context: Context, fraction: Float) {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val target = (fraction.coerceIn(0f, 1f) * max).roundToInt()
    am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
}
