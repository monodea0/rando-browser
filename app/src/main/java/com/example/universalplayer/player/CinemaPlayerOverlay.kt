package com.example.universalplayer.player

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private val CinemaBg = Color(0xFF0B0906)
private val CinemaCard = Color(0xFF18130B)
private val CinemaChip = Color(0xFF231C11)
private val CinemaGold = Color(0xFFD9A33A)
private val CinemaIvory = Color(0xFFF6F1E7)
private val CinemaMuted = Color(0xFFA89F91)
private val CinemaBorder = Color(0xFF3A2F1D)

data class PlayerChapter(
    val title: String,
    val startFraction: Float,
    val endFraction: Float,
    val color: Color = CinemaGold
)

@Composable
fun CinemaPlayerOverlay(
    controller: PlayerController,
    title: String,
    subtitleBadge: String = "MEDIA3 EXOPLAYER • CUSTOM",
    techBadge: String = "HLS • ADAPTIVE",
    subtitleText: String? = null,
    translationCallout: String? = null,
    audioLabel: String = "AUDIO",
    subLabel: String = "CC",
    isOffline: Boolean = false,
    isFullscreen: Boolean = false,
    chapters: List<PlayerChapter> = defaultChapters(),
    onMinimize: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onOpenTracks: () -> Unit,
    onDownload: () -> Unit,
    onGoToSource: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val player = controller.player

    var controlsVisible by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(player.isPlaying) }
    var speed by remember { mutableFloatStateOf(controller.currentSpeed().coerceIn(0.5f, 3.0f)) }
    var showSpeedSlider by remember { mutableStateOf(false) }
    var isLocked by remember { mutableStateOf(false) }
    var isFitZoom by remember { mutableStateOf(true) }

    var brightness by remember { mutableFloatStateOf(readWindowBrightness(context)) }
    var volumeBoost by remember { mutableFloatStateOf(readSystemVolumeFraction(context)) }

    LaunchedEffect(player) {
        while (true) {
            positionMs = player.currentPosition.coerceAtLeast(0L)
            durationMs = player.duration.takeIf { it > 0L } ?: 0L
            isPlaying = player.isPlaying
            speed = player.playbackParameters.speed.coerceIn(0.5f, 3.0f)
            delay(250L)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, showSpeedSlider) {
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable {
                if (isLocked) {
                    controlsVisible = !controlsVisible
                } else {
                    controlsVisible = !controlsVisible
                    if (!controlsVisible) showSpeedSlider = false
                }
            }
    ) {
        // Subtle top/bottom cinema vignettes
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

        // Top HUD bar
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
                        color = CinemaChip.copy(alpha = 0.9f),
                        modifier = Modifier.border(1.dp, CinemaBorder, RoundedCornerShape(8.dp))
                    ) {
                        Text(
                            text = if (isOffline) "$subtitleBadge • OFFLINE" else subtitleBadge,
                            color = CinemaGold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = title.ifBlank { "Untitled Stream" },
                        color = CinemaIvory,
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
                        color = CinemaChip.copy(alpha = 0.88f),
                        modifier = Modifier.border(1.dp, CinemaBorder, RoundedCornerShape(12.dp))
                    ) {
                        Text(
                            text = techBadge,
                            color = CinemaIvory,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    SmallHudButton(icon = Icons.Rounded.Download, contentDescription = "Download", onClick = onDownload)
                    SmallHudButton(icon = Icons.Rounded.OpenInBrowser, contentDescription = "Source", onClick = onGoToSource)
                    SmallHudButton(icon = Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimize", onClick = onMinimize)
                }
            }
        }

        // Left vertical Brightness slider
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
                activeColor = CinemaIvory,
                icon = Icons.Rounded.LightMode,
                onChange = { next ->
                    brightness = next
                    applyWindowBrightness(context, next)
                }
            )
        }

        // Right vertical Volume Boost slider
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
                activeColor = CinemaGold,
                icon = Icons.Rounded.VolumeUp,
                onChange = { next ->
                    volumeBoost = next
                    applySystemVolumeFraction(context, next)
                }
            )
        }

        // Floating translation callout + subtitles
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
                    color = CinemaCard.copy(alpha = 0.96f),
                    modifier = Modifier.border(1.dp, CinemaBorder, RoundedCornerShape(8.dp))
                ) {
                    Text(
                        text = translationCallout,
                        color = CinemaIvory,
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
                        color = CinemaIvory,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Speed slider popover (replaces FPS slider)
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
                color = CinemaCard.copy(alpha = 0.97f),
                modifier = Modifier
                    .width(240.dp)
                    .border(1.dp, CinemaGold.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("PLAYBACK SPEED", color = CinemaMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(formatSpeed(speed), color = CinemaGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                            thumbColor = CinemaGold,
                            activeTrackColor = CinemaGold,
                            inactiveTrackColor = CinemaChip
                        )
                    )
                }
            }
        }

        // Bottom timeline + transport dock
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
                        Text(formatTime(positionMs), color = CinemaIvory, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)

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

                        Text(formatTime(durationMs), color = CinemaMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            BottomPill(text = "PIP", icon = Icons.Rounded.PictureInPictureAlt, onClick = onMinimize)
                            SmallHudButton(
                                icon = Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous",
                                onClick = { player.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L)) }
                            )
                            SmallHudButton(
                                icon = Icons.Rounded.Replay10,
                                contentDescription = "Rewind 10s",
                                onClick = { player.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L)) }
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = CinemaIvory,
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
                                    tint = CinemaBg,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            SmallHudButton(
                                icon = Icons.Rounded.Forward10,
                                contentDescription = "Forward 10s",
                                onClick = { player.seekTo(player.currentPosition + 10_000L) }
                            )
                            SmallHudButton(
                                icon = Icons.Rounded.SkipNext,
                                contentDescription = "Next",
                                onClick = { player.seekTo(player.currentPosition + 10_000L) }
                            )
                            BottomPill(
                                text = formatSpeed(speed),
                                active = showSpeedSlider || speed != 1.0f,
                                onClick = { showSpeedSlider = !showSpeedSlider }
                            )
                            BottomPill(text = audioLabel, icon = Icons.Rounded.MusicNote, onClick = onOpenTracks)
                            BottomPill(text = subLabel, icon = Icons.Rounded.Subtitles, onClick = onOpenTracks)
                            BottomPill(
                                text = if (isFullscreen) "FIT" else "FULL",
                                icon = Icons.Rounded.AspectRatio,
                                active = isFitZoom,
                                onClick = {
                                    isFitZoom = !isFitZoom
                                    onToggleFullscreen()
                                }
                            )
                            BottomPill(text = "LOCK", icon = Icons.Rounded.LockOpen, onClick = { isLocked = true })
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
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onChange: (Float) -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(210.dp)
                    .clip(RoundedCornerShape(21.dp))
                    .background(CinemaCard.copy(alpha = 0.9f))
                    .border(1.dp, CinemaBorder, RoundedCornerShape(21.dp))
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
                        .background(
                            Brush.verticalGradient(
                                listOf(activeColor.copy(alpha = 0.85f), activeColor)
                            )
                        )
                )
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = CinemaBg,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(20.dp)
                )
            }
            Text(
                text = label,
                color = CinemaMuted,
                fontSize = 9.sp,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(end = 2.dp)
            )
        }
        Text(text = valueText, color = CinemaIvory, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ChapterTimelineBar(
    progress: Float,
    chapters: List<PlayerChapter>,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clickable { onSeekFraction(progress) }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val midY = size.height / 2f
            val barH = 6.dp.toPx()

            // Base track
            drawLine(
                color = CinemaChip,
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = barH,
                cap = StrokeCap.Round
            )

            // Waveform/tick accents
            val tickCount = 64
            val stepX = size.width / tickCount
            for (i in 0..tickCount) {
                val x = i * stepX
                val amp = if (i % 4 == 0) 11.dp.toPx() else 5.dp.toPx()
                val col = if (x / size.width <= progress) CinemaGold.copy(alpha = 0.7f) else CinemaMuted.copy(alpha = 0.3f)
                drawLine(col, Offset(x, midY - amp), Offset(x, midY + amp), strokeWidth = 2.dp.toPx())
            }

            // Chapter segments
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

            // Scrubber thumb
            val thumbX = progress.coerceIn(0f, 1f) * size.width
            drawCircle(color = CinemaIvory, radius = 8.dp.toPx(), center = Offset(thumbX, midY))
            drawCircle(color = CinemaGold, radius = 4.dp.toPx(), center = Offset(thumbX, midY))
        }
    }
}

@Composable
private fun SmallHudButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = CinemaChip.copy(alpha = 0.88f),
        modifier = Modifier
            .size(34.dp)
            .border(1.dp, CinemaBorder, CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, tint = CinemaIvory, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun BottomPill(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (active) CinemaGold.copy(alpha = 0.22f) else CinemaChip.copy(alpha = 0.9f),
        modifier = Modifier
            .border(1.dp, if (active) CinemaGold else CinemaBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = if (active) CinemaGold else CinemaIvory, modifier = Modifier.size(14.dp))
            }
            Text(
                text = text,
                color = if (active) CinemaGold else CinemaIvory,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

private fun defaultChapters(): List<PlayerChapter> = listOf(
    PlayerChapter("Intro", 0.0f, 0.28f, CinemaGold),
    PlayerChapter("Main", 0.28f, 0.78f, CinemaIvory),
    PlayerChapter("Outro", 0.78f, 1.0f, CinemaMuted)
)

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

private fun formatSpeed(speed: Float): String {
    val trimmed = String.format(Locale.US, "%.2f", speed).trimEnd('0').trimEnd('.')
    return "${trimmed}x"
}

private fun readWindowBrightness(context: Context): Float {
    val win = (context as? Activity)?.window ?: return 0.75f
    val b = win.attributes.screenBrightness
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
    val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
    return (cur.toFloat() / max.toFloat()).coerceIn(0f, 1f)
}

private fun applySystemVolumeFraction(context: Context, fraction: Float) {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val target = (fraction.coerceIn(0f, 1f) * max).roundToInt()
    am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
}
