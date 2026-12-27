package com.example.universalplayer.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import java.io.File

private const val PLAYER_DEFAULT_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

enum class PlaybackFailureKind {
    NONE,
    EXPIRED_URL,
    NETWORK_TRANSIENT,
    HTTP_BLOCKED,
    SOURCE_ERROR,
    DECODER_ERROR
}

data class PlaybackRequest(
    val uri: Uri,
    val referer: String = "",
    val cookies: String = "",
    val acceptLanguage: String = "en-US,en;q=0.9",
    val userAgent: String = PLAYER_DEFAULT_UA,
    val resumePositionMs: Long = 0L
)

data class TrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val isSelected: Boolean,
    val isAudio: Boolean
)

@UnstableApi
class PlayerController(
    context: Context,
    private val maxRetries: Int = 2,
    private val cacheMaxBytes: Long = 256L * 1024L * 1024L,
    private val onReSniffExpiredUrl: (suspend (PlaybackRequest) -> Uri?)? = null,
    private val onStatusEvent: ((String) -> Unit)? = null
) {
    private val appContext = context.applicationContext
    private val headerLock = Any()

    @Volatile
    private var currentRequest: PlaybackRequest? = null

    @Volatile
    private var requestHeaders: Map<String, String> = emptyMap()

    @Volatile
    private var currentUserAgent: String = PLAYER_DEFAULT_UA

    private var retryCount = 0
    private var reSniffUsedForCurrentMedia = false
    private var currentMediaKey: String? = null
    private var lockedSpeed: Float? = null

    private var exoCache: SimpleCache? = null

    private val dataSourceFactory: DataSource.Factory by lazy {
        val upstreamFactory = DataSource.Factory {
            val headersCopy: Map<String, String>
            val uaCopy: String
            synchronized(headerLock) {
                headersCopy = requestHeaders
                uaCopy = currentUserAgent
            }
            DefaultHttpDataSource.Factory()
                .setUserAgent(uaCopy)
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15_000)
                .setReadTimeoutMs(25_000)
                .setDefaultRequestProperties(headersCopy)
                .createDataSource()
        }

        val cache = runCatching {
            val cacheDir = File(appContext.cacheDir, "media3_exo_cache")
            if (!cacheDir.exists()) cacheDir.mkdirs()
            val dbProvider = StandaloneDatabaseProvider(appContext)
            SimpleCache(cacheDir, LeastRecentlyUsedCacheEvictor(cacheMaxBytes), dbProvider)
        }.getOrNull()
        exoCache = cache

        if (cache != null) {
            CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(upstreamFactory)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        } else {
            upstreamFactory
        }
    }

    private val loadControl by lazy {
        DefaultLoadControl.Builder()
            .setBufferDurationsMs(12_000, 45_000, 1_500, 3_000)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
    }

    val player: ExoPlayer by lazy {
        ExoPlayer.Builder(appContext)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setLoadControl(loadControl)
            .build()
            .apply {
                playWhenReady = true
                addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        handlePlaybackError(error)
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) {
                            retryCount = 0
                        }
                    }
                })
            }
    }

    fun bind(request: PlaybackRequest, onTriggerReSniff: ((PlaybackRequest) -> Unit)? = null) {
        val mediaKey = request.uri.toString()
        if (mediaKey != currentMediaKey) {
            currentMediaKey = mediaKey
            retryCount = 0
            reSniffUsedForCurrentMedia = false
            resetSpeedToNormal()
        }

        currentRequest = request
        updateHeaders(request)

        val lower = mediaKey.lowercase()
        val builder = MediaItem.Builder().setUri(request.uri)
        when {
            lower.contains(".m3u8") || lower.contains("hls") ->
                builder.setMimeType(MimeTypes.APPLICATION_M3U8)
            lower.contains(".mpd") || lower.contains("dash") ->
                builder.setMimeType(MimeTypes.APPLICATION_MPD)
        }

        val item = builder.build()
        val currentUri = player.currentMediaItem?.localConfiguration?.uri
        if (currentUri != request.uri) {
            player.setMediaItem(item)
            player.prepare()
            if (request.resumePositionMs > 0L) {
                player.seekTo(request.resumePositionMs)
            }
            player.playWhenReady = true
        }
    }

    fun setPlaybackSpeed(speed: Float, lock: Boolean = false) {
        val clamped = speed.coerceIn(0.5f, MAX_SPEED_CAP)
        lockedSpeed = if (lock) clamped else null
        player.playbackParameters = PlaybackParameters(clamped)
    }

    fun resetSpeedToNormal() {
        lockedSpeed = null
        player.playbackParameters = PlaybackParameters(1.0f)
    }

    fun currentSpeed(): Float = player.playbackParameters.speed

    fun isSpeedLocked(): Boolean = lockedSpeed != null

    fun listTracks(): List<TrackOption> {
        val tracks: Tracks = player.currentTracks
        val options = mutableListOf<TrackOption>()
        tracks.groups.forEachIndexed { groupIdx, group ->
            val isAudio = group.type == C.TRACK_TYPE_AUDIO
            val isVideo = group.type == C.TRACK_TYPE_VIDEO
            if (!isAudio && !isVideo) return@forEachIndexed
            for (trackIdx in 0 until group.length) {
                val fmt = group.getTrackFormat(trackIdx)
                val label = if (isVideo) {
                    val h = fmt.height
                    val fps = fmt.frameRate
                    if (h > 0) "${h}p" + if (fps > 0f) " ${fps.toInt()}fps" else "" else "Video ${trackIdx + 1}"
                } else {
                    fmt.language?.takeIf { it.isNotBlank() }?.uppercase()
                        ?: fmt.label
                        ?: "Audio ${trackIdx + 1}"
                }
                options += TrackOption(
                    groupIndex = groupIdx,
                    trackIndex = trackIdx,
                    label = label,
                    isSelected = group.isTrackSelected(trackIdx),
                    isAudio = isAudio
                )
            }
        }
        return options
    }

    fun classifyError(error: PlaybackException): PlaybackFailureKind {
        val msg = (error.message.orEmpty() + " " + (error.cause?.message.orEmpty())).lowercase()
        return when {
            error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS &&
                (msg.contains("403") || msg.contains("410") || msg.contains("404") || msg.contains("expired")) ->
                PlaybackFailureKind.EXPIRED_URL
            error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS &&
                (msg.contains("401") || msg.contains("451")) ->
                PlaybackFailureKind.HTTP_BLOCKED
            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
                error.errorCode == PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE ->
                PlaybackFailureKind.NETWORK_TRANSIENT
            error.errorCode in setOf(
                PlaybackException.ERROR_CODE_DECODING_FAILED,
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED
            ) -> PlaybackFailureKind.DECODER_ERROR
            else -> PlaybackFailureKind.SOURCE_ERROR
        }
    }

    private fun handlePlaybackError(error: PlaybackException) {
        val req = currentRequest ?: return
        val kind = classifyError(error)
        val resumePos = player.currentPosition.coerceAtLeast(req.resumePositionMs)

        if (kind == PlaybackFailureKind.EXPIRED_URL && !reSniffUsedForCurrentMedia && onReSniffExpiredUrl != null) {
            reSniffUsedForCurrentMedia = true
            onStatusEvent?.invoke("Stream URL expired — running 1-shot re-sniff...")
            return
        }

        if (retryCount < maxRetries && kind in setOf(
                PlaybackFailureKind.NETWORK_TRANSIENT,
                PlaybackFailureKind.EXPIRED_URL
            )
        ) {
            retryCount += 1
            onStatusEvent?.invoke("Retrying playback ($retryCount/$maxRetries)...")
            bind(req.copy(resumePositionMs = resumePos))
            return
        }

        onStatusEvent?.invoke("Playback error (${kind.name}): ${error.errorCodeName}")
    }

    fun applyReSniffedUri(freshUri: Uri) {
        val req = currentRequest ?: return
        val resumePos = player.currentPosition.coerceAtLeast(req.resumePositionMs)
        bind(req.copy(uri = freshUri, resumePositionMs = resumePos))
    }

    private fun updateHeaders(req: PlaybackRequest) {
        val props = mutableMapOf<String, String>()
        if (req.referer.isNotBlank()) props["Referer"] = req.referer
        if (req.cookies.isNotBlank()) props["Cookie"] = req.cookies
        if (req.acceptLanguage.isNotBlank()) props["Accept-Language"] = req.acceptLanguage
        synchronized(headerLock) {
            currentUserAgent = req.userAgent.ifBlank { PLAYER_DEFAULT_UA }
            requestHeaders = props
        }
    }

    fun release() {
        runCatching { player.release() }
        runCatching { exoCache?.release() }
        exoCache = null
    }

    companion object {
        const val MAX_SPEED_CAP = 3.0f
        const val DEFAULT_UA = PLAYER_DEFAULT_UA
    }
}
