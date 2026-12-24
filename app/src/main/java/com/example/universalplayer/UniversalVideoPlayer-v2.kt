package com.example.universalplayer

import android.content.Context
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import java.io.File

private val PlayerCanvas = Color(0xFF0B0906)
private val PlayerChip = Color(0xFF231C11)
private val PlayerGold = Color(0xFFD9A33A)
private val PlayerIvory = Color(0xFFF6F1E7)
private val PlayerMuted = Color(0xFFA89F91)

fun forceActivityOrientation(context: Context, isFullscreen: Boolean) {
    val activity = context as? ComponentActivity ?: return
    runCatching {
        // SCREEN_ORIENTATION_LANDSCAPE forces landscape directly even if system auto-rotate is off
        activity.requestedOrientation = if (isFullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun NativeMediaVideoSurface(
    uri: Uri,
    showControls: Boolean,
    zoomScale: Float = 1f,
    panOffset: Offset = Offset.Zero,
    referer: String? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            AppSessionHolder.capturePosition()
            val pv = playerViewRef
            if (pv != null) {
                runCatching { pv.player = null }
            }
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(0.dp))
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                val exo = AppSessionHolder.getOrCreateExoPlayer(ctx)
                AppSessionHolder.bindMedia(ctx, uri, referer)
                PlayerView(ctx).apply {
                    playerViewRef = this
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    useController = showControls
                    // ZOOM fills the viewport when zoomed in; FIT keeps full frame when at 1x
                    resizeMode = if (zoomScale > 1.02f) {
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    } else {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                    player = exo
                }
            },
            update = { view ->
                playerViewRef = view
                val exo = AppSessionHolder.getOrCreateExoPlayer(context)
                AppSessionHolder.bindMedia(context, uri, referer)
                view.useController = showControls
                view.resizeMode = if (zoomScale > 1.02f) {
                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                } else {
                    AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
                if (view.player !== exo) {
                    runCatching { view.player = exo }
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoomScale
                    scaleY = zoomScale
                    translationX = panOffset.x
                    translationY = panOffset.y
                }
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
fun UniversalVideoWatchScreen(
    media: SniffedMedia,
    site: String,
    isDownloaded: Boolean,
    isFullscreen: Boolean,
    recommendations: List<Pair<String, SniffedMedia>>,
    offlineDownloads: Map<String, String>,
    onMinimize: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onDownload: () -> Unit,
    onGoToSource: () -> Unit,
    onSelectRecommendation: (String, SniffedMedia) -> Unit
) {
    val context = LocalContext.current
    val statusTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val playUri = remember(media.url, offlineDownloads[media.url]) {
        val localPath = offlineDownloads[media.url]
        if (localPath != null && File(localPath).exists()) {
            Uri.fromFile(File(localPath))
        } else {
            Uri.parse(media.url)
        }
    }

    var normalSpeed by remember { mutableFloatStateOf(1.0f) }
    var isHoldingSpeedBoost by remember { mutableStateOf(false) }
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    fun applyPlaybackSpeed(speed: Float) {
        runCatching {
            AppSessionHolder.getOrCreateExoPlayer(context).playbackParameters =
                PlaybackParameters(speed)
        }
    }

    // Reset zoom & pan when switching videos or leaving fullscreen
    DisposableEffect(media.url, isFullscreen) {
        zoomScale = 1.0f
        panOffset = Offset.Zero
        onDispose {}
    }

    // Automatically force landscape & hide system bars when maximized; restore on exit
    DisposableEffect(isFullscreen) {
        val activity = context as? ComponentActivity
        val window = activity?.window
        val controller = window?.let {
            runCatching { WindowCompat.getInsetsController(it, it.decorView) }.getOrNull()
        }
        forceActivityOrientation(context, isFullscreen)
        if (isFullscreen) {
            runCatching {
                controller?.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller?.hide(WindowInsetsCompat.Type.systemBars())
            }
        } else {
            runCatching {
                controller?.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            AppSessionHolder.capturePosition()
            if (isHoldingSpeedBoost) {
                isHoldingSpeedBoost = false
                applyPlaybackSpeed(normalSpeed)
            }
            if (isFullscreen) {
                runCatching {
                    controller?.show(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PlayerCanvas)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isFullscreen) Modifier.weight(1f)
                    else Modifier.height(statusTopPadding + 228.dp)
                )
                .background(Color.Black)
                .pointerInput(isFullscreen) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextZoom = (zoomScale * zoom).coerceIn(1.0f, 3.5f)
                        zoomScale = nextZoom
                        if (nextZoom <= 1.01f) {
                            panOffset = Offset.Zero
                        } else {
                            val maxPanX = size.width * (nextZoom - 1f) * 0.5f
                            val maxPanY = size.height * (nextZoom - 1f) * 0.5f
                            panOffset = Offset(
                                x = (panOffset.x + pan.x).coerceIn(-maxPanX, maxPanX),
                                y = (panOffset.y + pan.y).coerceIn(-maxPanY, maxPanY)
                            )
                        }
                    }
                }
                .pointerInput(normalSpeed) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (zoomScale > 1.05f) {
                                zoomScale = 1.0f
                                panOffset = Offset.Zero
                            } else {
                                zoomScale = 2.0f
                            }
                        },
                        onLongPress = {
                            isHoldingSpeedBoost = true
                            applyPlaybackSpeed(2.0f)
                        },
                        onPress = {
                            try {
                                tryAwaitRelease()
                            } finally {
                                if (isHoldingSpeedBoost) {
                                    isHoldingSpeedBoost = false
                                    applyPlaybackSpeed(normalSpeed)
                                }
                            }
                        }
                    )
                }
        ) {
            NativeMediaVideoSurface(
                uri = playUri,
                showControls = true,
                zoomScale = zoomScale,
                panOffset = panOffset,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = if (isFullscreen) 0.dp else statusTopPadding)
            )

            // Speed boost badge while long-pressing
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (isFullscreen) 16.dp else statusTopPadding + 10.dp)
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = isHoldingSpeedBoost,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = PlayerChip.copy(alpha = 0.92f)
                    ) {
                        Text(
                            text = "2.0x Speed",
                            color = PlayerGold,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Zoom reset pill when zoomed in
            if (zoomScale > 1.05f) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PlayerChip.copy(alpha = 0.9f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 12.dp, bottom = 12.dp)
                        .clickable {
                            zoomScale = 1.0f
                            panOffset = Offset.Zero
                        }
                ) {
                    Text(
                        text = "${String.format("%.1f", zoomScale)}x • Reset",
                        color = PlayerIvory,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Speed selector pill in fullscreen or normal watch view
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = 12.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                val speeds = listOf(1.0f, 1.25f, 1.5f, 2.0f)
                speeds.forEach { spd ->
                    val selected = !isHoldingSpeedBoost && normalSpeed == spd
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) PlayerGold else Color.Transparent)
                            .clickable {
                                normalSpeed = spd
                                if (!isHoldingSpeedBoost) {
                                    applyPlaybackSpeed(spd)
                                }
                            }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (spd == 1.0f) "1x" else "${spd}x",
                            color = if (selected) Color(0xFF140E04) else PlayerIvory,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (!isFullscreen) {
                IconButton(
                    onClick = {
                        forceActivityOrientation(context, false)
                        onMinimize()
                    },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = statusTopPadding + 4.dp, start = 8.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Minimize",
                        tint = PlayerIvory,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            IconButton(
                onClick = {
                    val nextFs = !isFullscreen
                    forceActivityOrientation(context, nextFs)
                    onToggleFullscreen()
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(
                        top = if (isFullscreen) 12.dp else statusTopPadding + 4.dp,
                        end = 8.dp
                    )
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
            ) {
                if (isFullscreen) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Exit Fullscreen",
                        tint = PlayerIvory,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    FullscreenCornerIcon(
                        tint = PlayerIvory,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (!isFullscreen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onDownload,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDownloaded) PlayerGold else PlayerChip,
                        contentColor = if (isDownloaded) Color(0xFF140E04) else PlayerIvory
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isDownloaded) "Downloaded" else "Download",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Button(
                    onClick = onGoToSource,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PlayerChip,
                        contentColor = PlayerGold
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Go to Source",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(recommendations, key = { item -> "rec_${item.second.url}" }) { pair ->
                    val recSite = pair.first
                    val recMedia = pair.second
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectRecommendation(recSite, recMedia) }
                    ) {
                        MediaThumbnailBox(
                            mediaUrl = recMedia.url,
                            typeLabel = recMedia.type.name,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = shortHostLabel(recSite),
                            style = MaterialTheme.typography.bodySmall,
                            color = PlayerMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FullscreenCornerIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val stroke = 2.dp.toPx()
        val len = size.minDimension * 0.34f
        val w = size.width
        val h = size.height

        drawLine(tint, Offset(0f, 0f), Offset(len, 0f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(0f, 0f), Offset(0f, len), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(w, 0f), Offset(w - len, 0f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(w, 0f), Offset(w, len), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(0f, h), Offset(len, h), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(0f, h), Offset(0f, h - len), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(w, h), Offset(w - len, h), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(w, h), Offset(w, h - len), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}