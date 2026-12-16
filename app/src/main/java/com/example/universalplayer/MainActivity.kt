package com.example.universalplayer

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

private val ObsidianCanvas = Color(0xFF0B0906)
private val EspressoCard = Color(0xFF18130B)
private val EspressoChip = Color(0xFF231C11)
private val IslandShell = Color(0xFF1E1914)
private val IslandBorder = Color(0xFF2E261E)
private val AmberGold = Color(0xFFD9A33A)
private val AmberGoldDeep = Color(0xFF8C6214)
private val WarmIvory = Color(0xFFF6F1E7)
private val WarmMuted = Color(0xFFA89F91)

private val SignatureDarkColorScheme = darkColorScheme(
    primary = AmberGold,
    onPrimary = Color(0xFF140E04),
    primaryContainer = AmberGoldDeep,
    onPrimaryContainer = WarmIvory,
    secondary = AmberGold,
    onSecondary = Color(0xFF140E04),
    background = ObsidianCanvas,
    onBackground = WarmIvory,
    surface = ObsidianCanvas,
    onSurface = WarmIvory,
    surfaceVariant = EspressoCard,
    onSurfaceVariant = WarmMuted
)

enum class MediaKind {
    VIDEO,
    AUDIO,
    STREAM
}

enum class PlayerMode {
    MINI,
    NORMAL,
    FULLSCREEN
}

data class SniffedMedia(
    val title: String,
    val url: String,
    val type: MediaKind = MediaKind.VIDEO,
    val sourceTag: String = "Direct URL",
    val sourcePageUrl: String = ""
)

data class StoredSourceProfile(
    val url: String,
    val cookies: String,
    val userAgent: String = DESKTOP_USER_AGENT
)


private object AppSessionHolder {
    var selectedTab: Int = 0
    var urlInput: String = ""
    var activeWebUrl: String? = null
    var statusText: String = "Ready to sniff or browse"
    var activeMedia: SniffedMedia? = null
    var activeSite: String = ""
    var playerMode: PlayerMode = PlayerMode.NORMAL
    var openWebInSettingsTrigger: Int = 0

    val discoveredItems = mutableStateListOf<Pair<String, SniffedMedia>>()
    val offlineDownloads = mutableStateMapOf<String, String>()

    var currentMediaUrl: String? = null
    var savedPositionMs: Long = 0L

    @Volatile
    private var sharedExoPlayer: ExoPlayer? = null

    fun getOrCreateExoPlayer(context: Context): ExoPlayer {
        val existing = sharedExoPlayer
        if (existing != null) return existing
        return ExoPlayer.Builder(context.applicationContext).build().apply {
            playWhenReady = true
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    // Prevent unhandled playback errors from crashing across rotation or stream changes
                }
            })
            sharedExoPlayer = this
        }
    }

    fun bindMedia(context: Context, uri: Uri) {
        val player = getOrCreateExoPlayer(context)
        val uriStr = uri.toString()
        runCatching {
            val currentStr = player.currentMediaItem?.localConfiguration?.uri?.toString()
            if (currentMediaUrl != uriStr || currentStr != uriStr) {
                val seekTarget = if (currentMediaUrl == uriStr && savedPositionMs > 0L) savedPositionMs else 0L
                currentMediaUrl = uriStr
                player.setMediaItem(MediaItem.fromUri(uri))
                player.prepare()
                if (seekTarget > 0L) {
                    player.seekTo(seekTarget)
                }
            } else if (savedPositionMs > 0L && kotlin.math.abs(player.currentPosition - savedPositionMs) > 1500L) {
                player.seekTo(savedPositionMs)
            }
            player.playWhenReady = true
        }
    }

    fun capturePosition() {
        runCatching {
            val p = sharedExoPlayer ?: return
            val pos = p.currentPosition
            if (pos > 0L) {
                savedPositionMs = pos
            }
        }
    }

    fun stopAndClearVideo() {
        currentMediaUrl = null
        savedPositionMs = 0L
        activeMedia = null
        runCatching {
            sharedExoPlayer?.stop()
            sharedExoPlayer?.clearMediaItems()
        }
    }

    fun applyOrientationForMode(context: Context, isFullscreen: Boolean) {
        val activity = context as? ComponentActivity ?: return
        runCatching {
            activity.requestedOrientation = if (isFullscreen) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    fun releasePlayer() {
        currentMediaUrl = null
        savedPositionMs = 0L
        runCatching {
            sharedExoPlayer?.release()
        }
        sharedExoPlayer = null
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme(colorScheme = SignatureDarkColorScheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = ObsidianCanvas
                ) {
                    UniversalPlayerApp()
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (!isChangingConfigurations) {
            AppSessionHolder.releasePlayer()
        }
    }
}

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

@OptIn(UnstableApi::class)
@Composable
fun UniversalPlayerApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("universal_player_vault", Context.MODE_PRIVATE) }

    var selectedTab by remember { mutableIntStateOf(AppSessionHolder.selectedTab) }
    var urlInput by remember { mutableStateOf(AppSessionHolder.urlInput) }
    var activeWebUrl by remember { mutableStateOf(AppSessionHolder.activeWebUrl) }
    var focusedSite by remember { mutableStateOf<String?>(null) }
    var statusText by remember { mutableStateOf(AppSessionHolder.statusText) }
    var isSniffing by remember { mutableStateOf(false) }
    var autoSaveCookies by remember {
        mutableStateOf(prefs.getBoolean("auto_save_cookies", true))
    }

    val discoveredItems = AppSessionHolder.discoveredItems
    val offlineDownloads = AppSessionHolder.offlineDownloads
    val storedSources = remember { mutableStateListOf<StoredSourceProfile>() }

    var activeMedia by remember { mutableStateOf(AppSessionHolder.activeMedia) }
    var activeSite by remember { mutableStateOf(AppSessionHolder.activeSite) }
    var playerMode by remember { mutableStateOf(AppSessionHolder.playerMode) }
    var openWebInSettingsTrigger by remember { mutableIntStateOf(AppSessionHolder.openWebInSettingsTrigger) }

    LaunchedEffect(selectedTab, urlInput, activeWebUrl, statusText, activeMedia, activeSite, playerMode, openWebInSettingsTrigger) {
        AppSessionHolder.selectedTab = selectedTab
        AppSessionHolder.urlInput = urlInput
        AppSessionHolder.activeWebUrl = activeWebUrl
        AppSessionHolder.statusText = statusText
        AppSessionHolder.activeMedia = activeMedia
        AppSessionHolder.activeSite = activeSite
        AppSessionHolder.playerMode = playerMode
        AppSessionHolder.openWebInSettingsTrigger = openWebInSettingsTrigger
    }



    LaunchedEffect(Unit) {
        val rawSaved = prefs.getStringSet("stored_sources_v1", emptySet()).orEmpty()
        rawSaved.forEach { encoded ->
            val parts = encoded.split("\u001F")
            if (parts.isNotEmpty() && parts[0].isNotBlank()) {
                val u = parts[0]
                val c = parts.getOrElse(1) { "" }
                val ua = parts.getOrElse(2) { DESKTOP_USER_AGENT }
                if (storedSources.none { it.url == u }) {
                    storedSources.add(StoredSourceProfile(url = u, cookies = c, userAgent = ua))
                }
            }
        }
    }

    fun persistSources() {
        val serialized = storedSources.map { profile ->
            listOf(profile.url, profile.cookies, profile.userAgent).joinToString("\u001F")
        }.toSet()
        prefs.edit()
            .putStringSet("stored_sources_v1", serialized)
            .putBoolean("auto_save_cookies", autoSaveCookies)
            .apply()
    }

    fun saveSourceWithCookies(targetUrl: String, customCookies: String? = null) {
        val normalized = normalizeUrl(targetUrl)
        if (normalized.isBlank()) return
        val cookieManager = CookieManager.getInstance()
        cookieManager.flush()
        val capturedCookies = customCookies ?: (cookieManager.getCookie(normalized).orEmpty())
        val existingIdx = storedSources.indexOfFirst { it.url == normalized }
        val updated = StoredSourceProfile(
            url = normalized,
            cookies = capturedCookies,
            userAgent = DESKTOP_USER_AGENT
        )
        if (existingIdx >= 0) {
            storedSources[existingIdx] = updated
        } else {
            storedSources.add(0, updated)
        }
        persistSources()
    }



    LaunchedEffect(activeMedia?.url, offlineDownloads[activeMedia?.url]) {
        val media = activeMedia
        if (media != null) {
            val localPath = offlineDownloads[media.url]
            val targetUri = if (localPath != null && File(localPath).exists()) {
                Uri.fromFile(File(localPath))
            } else {
                Uri.parse(media.url)
            }
            AppSessionHolder.bindMedia(context, targetUri)
        } else {
            AppSessionHolder.capturePosition()
            runCatching { AppSessionHolder.getOrCreateExoPlayer(context).pause() }
        }
    }

    val groupedSections: List<Map.Entry<String, List<Pair<String, SniffedMedia>>>> =
        remember(discoveredItems.size, focusedSite) {
            val grouped: Map<String, List<Pair<String, SniffedMedia>>> =
                discoveredItems.groupBy { entry: Pair<String, SniffedMedia> -> entry.first }
            val filtered: Map<String, List<Pair<String, SniffedMedia>>> =
                if (focusedSite != null && grouped.containsKey(focusedSite)) {
                    grouped.filterKeys { key: String -> key == focusedSite }
                } else {
                    grouped
                }
            filtered.entries.toList()
        }

    fun triggerSniff(rawUrl: String, overrideCookies: String = "") {
        val normalized = normalizeUrl(rawUrl)
        if (normalized.isBlank()) return
        urlInput = normalized
        activeWebUrl = normalized
        isSniffing = true
        statusText = "Sniffing ${shortHostLabel(normalized)}..."

        if (autoSaveCookies) {
            saveSourceWithCookies(normalized, overrideCookies.ifBlank { null })
        }

        scope.launch {
            val found: List<SniffedMedia> = withContext(Dispatchers.IO) {
                sniffAllSources(normalized, overrideCookies)
            }
            val host = shortHostLabel(normalized)
            var addedCount = 0
            found.forEach { item: SniffedMedia ->
                val enriched = if (item.sourcePageUrl.isBlank()) item.copy(sourcePageUrl = normalized) else item
                if (discoveredItems.none { existing: Pair<String, SniffedMedia> -> existing.second.url == enriched.url }) {
                    val entryPair: Pair<String, SniffedMedia> = host to enriched
                    discoveredItems.add(0, entryPair)
                    addedCount++
                }
            }
            isSniffing = false
            val siteCount = discoveredItems.map { it.first }.distinct().size.coerceAtLeast(1)
            statusText = if (addedCount > 0) {
                "Feed updated: $addedCount item(s) from $siteCount site(s)"
            } else {
                "Feed synced: ${discoveredItems.size} item(s) from $siteCount site(s)"
            }
        }
    }

    fun downloadMediaOffline(site: String, media: SniffedMedia) {
        if (offlineDownloads.containsKey(media.url)) {
            statusText = "Saved offline (${offlineDownloads.size})"
            return
        }
        statusText = "Downloading..."
        scope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                downloadToAppStorage(context, site, media)
            }
            if (savedPath != null) {
                offlineDownloads[media.url] = savedPath
                statusText = "Saved offline (${offlineDownloads.size})"
            } else {
                statusText = "Download failed"
            }
        }
    }

    BackHandler(enabled = activeMedia != null && playerMode != PlayerMode.MINI) {
        playerMode = when (playerMode) {
            PlayerMode.FULLSCREEN -> PlayerMode.NORMAL
            PlayerMode.NORMAL -> PlayerMode.MINI
            PlayerMode.MINI -> PlayerMode.MINI
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianCanvas)
    ) {
        Scaffold(
            containerColor = ObsidianCanvas,
            topBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 10.dp,
                            start = 16.dp,
                            end = 16.dp,
                            bottom = 8.dp
                        )
                ) {
                    Text(
                        text = when (selectedTab) {
                            0 -> "Feeds"
                            1 -> "Downloads"
                            else -> "Settings"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = WarmIvory
                    )
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (selectedTab) {
                    0 -> FeedsTabContent(
                        statusText = statusText,
                        isSniffing = isSniffing,
                        groupedSections = groupedSections,
                        onRefresh = {
                            val target = urlInput.ifBlank { activeWebUrl ?: "" }
                            if (target.isNotBlank()) {
                                triggerSniff(target)
                            } else {
                                triggerSniff("https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4")
                            }
                        },
                        onPlayMedia = { site, media ->
                            activeSite = site
                            activeMedia = media
                            playerMode = PlayerMode.NORMAL
                        },
                        onDownloadMedia = { site, media ->
                            downloadMediaOffline(site, media)
                        },
                        onQuickTestUrl = { sampleUrl ->
                            triggerSniff(sampleUrl)
                        }
                    )

                    1 -> DownloadsTabContent(
                        discoveredItems = discoveredItems,
                        offlineDownloads = offlineDownloads,
                        onPlayMedia = { site, media ->
                            activeSite = site
                            activeMedia = media
                            playerMode = PlayerMode.NORMAL
                        },
                        onDownloadMedia = { site, media ->
                            downloadMediaOffline(site, media)
                        }
                    )

                    else -> SettingsAndVaultTabContent(
                        currentUrlInput = urlInput,
                        activeWebUrl = activeWebUrl,
                        storedSources = storedSources,
                        autoSaveCookies = autoSaveCookies,
                        openWebTrigger = openWebInSettingsTrigger,
                        onToggleAutoSaveCookies = { enabled ->
                            autoSaveCookies = enabled
                            persistSources()
                        },
                        onSaveCurrentSource = { rawUrl, cookies ->
                            saveSourceWithCookies(rawUrl, cookies)
                            statusText = "Saved source & cookies: ${shortHostLabel(rawUrl)}"
                        },
                        onFetchSourceFeed = { profile ->
                            applyCookiesToManager(profile.url, profile.cookies)
                            selectedTab = 0
                            triggerSniff(profile.url, profile.cookies)
                        },
                        onOpenSourceInWebView = { profile ->
                            applyCookiesToManager(profile.url, profile.cookies)
                            urlInput = profile.url
                            activeWebUrl = profile.url
                        },
                        onDeleteSource = { profile ->
                            storedSources.removeAll { it.url == profile.url }
                            persistSources()
                        },
                        onMediaIntercepted = { mediaUrl ->
                            val pageUrl = activeWebUrl ?: mediaUrl
                            val host = shortHostLabel(pageUrl)
                            if (discoveredItems.none { existing: Pair<String, SniffedMedia> -> existing.second.url == mediaUrl }) {
                                val detected = SniffedMedia(
                                    title = mediaUrl.substringAfterLast('/').substringBefore('?').ifBlank { "Stream" },
                                    url = mediaUrl,
                                    type = classifyMediaKind(mediaUrl),
                                    sourceTag = "WebView Sniff",
                                    sourcePageUrl = pageUrl
                                )
                                discoveredItems.add(0, host to detected)
                                statusText = "Captured stream from $host"
                            }
                        },
                        onLongPressMediaDownloaded = { host, item, savedPath ->
                            offlineDownloads[item.url] = savedPath
                            if (discoveredItems.none { pair -> pair.second.url == item.url }) {
                                discoveredItems.add(0, host to item)
                            }
                            statusText = "Downloaded: ${item.title}"
                        }
                    )
                }
            }
        }

        SignatureFloatingIslandBar(
            selectedTab = selectedTab,
            onSelectTab = { selectedTab = it },
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        val currentMedia = activeMedia
        if (currentMedia != null) {
            when (playerMode) {
                PlayerMode.MINI -> {
                    MovableMiniVideoWindow(
                        onExpand = { playerMode = PlayerMode.NORMAL },
                        onDismiss = {
                            AppSessionHolder.stopAndClearVideo()
                            activeMedia = null
                        }
                    )
                }

                PlayerMode.NORMAL, PlayerMode.FULLSCREEN -> {
                    val isFs = playerMode == PlayerMode.FULLSCREEN
                    val recommendations = remember(discoveredItems.size, currentMedia.url) {
                        discoveredItems.filter { it.second.url != currentMedia.url }
                    }
                    val resolvedPlayUri = remember(currentMedia.url, offlineDownloads[currentMedia.url]) {
                        val localPath = offlineDownloads[currentMedia.url]
                        if (localPath != null && File(localPath).exists()) {
                            Uri.fromFile(File(localPath))
                        } else {
                            Uri.parse(currentMedia.url)
                        }
                    }
                    YouTubeNormalWatchScreen(
                        playUri = resolvedPlayUri,
                        media = currentMedia,
                        site = activeSite,
                        isDownloaded = offlineDownloads.containsKey(currentMedia.url),
                        isFullscreen = isFs,
                        recommendations = recommendations,
                        onMinimize = {
                            AppSessionHolder.applyOrientationForMode(context, false)
                            playerMode = PlayerMode.MINI
                        },
                        onToggleFullscreen = {
                            val nextFs = !isFs
                            AppSessionHolder.applyOrientationForMode(context, nextFs)
                            playerMode = if (nextFs) PlayerMode.FULLSCREEN else PlayerMode.NORMAL
                        },
                        onDownload = {
                            downloadMediaOffline(activeSite.ifBlank { shortHostLabel(currentMedia.url) }, currentMedia)
                        },
                        onGoToSource = {
                            val targetSource = currentMedia.sourcePageUrl.ifBlank { currentMedia.url }
                            urlInput = targetSource
                            activeWebUrl = targetSource
                            playerMode = PlayerMode.MINI
                            selectedTab = 2
                            openWebInSettingsTrigger++
                        },
                        onSelectRecommendation = { recSite, recMedia ->
                            activeSite = recSite
                            activeMedia = recMedia
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SignatureFloatingIslandBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                bottom = navBottomPadding + 10.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .width(216.dp)
                .height(64.dp)
                .border(1.dp, IslandBorder.copy(alpha = 0.65f), RoundedCornerShape(32.dp)),
            shape = RoundedCornerShape(32.dp),
            color = IslandShell.copy(alpha = 0.72f),
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val navItems = listOf(
                    Triple(0, Icons.Rounded.KeyboardArrowDown, "Feeds"),
                    Triple(1, Icons.Rounded.Menu, "Downloads"),
                    Triple(2, Icons.Rounded.Settings, "Settings")
                )

                navItems.forEach { entry ->
                    val index = entry.first
                    val icon = entry.second
                    val desc = entry.third
                    val active = selectedTab == index

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(if (active) AmberGold else Color.Transparent)
                            .clickable { onSelectTab(index) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = desc,
                            tint = if (active) Color(0xFF140E04) else WarmIvory,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MovableMiniVideoWindow(
    onExpand: () -> Unit,
    onDismiss: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current

    val miniWidthDp = 216.dp
    val miniHeightDp = 122.dp

    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }
    val miniWidthPx = with(density) { miniWidthDp.toPx() }
    val miniHeightPx = with(density) { miniHeightDp.toPx() }
    val marginPx = with(density) { 14.dp.toPx() }
    val bottomSafePx = with(density) { 104.dp.toPx() }

    var offsetX by remember {
        mutableFloatStateOf((screenWidthPx - miniWidthPx - marginPx).coerceAtLeast(marginPx))
    }
    var offsetY by remember {
        mutableFloatStateOf((screenHeightPx - miniHeightPx - bottomSafePx).coerceAtLeast(marginPx))
    }

    Box(
        modifier = Modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .size(width = miniWidthDp, height = miniHeightDp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.Black)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        if (offsetY > screenHeightPx - miniHeightPx - marginPx * 0.5f) {
                            onDismiss()
                        }
                    }
                ) { change, dragAmount ->
                    change.consume()
                    val maxX = (screenWidthPx - miniWidthPx - marginPx).coerceAtLeast(marginPx)
                    val maxY = (screenHeightPx - miniHeightPx).coerceAtLeast(marginPx)
                    offsetX = (offsetX + dragAmount.x).coerceIn(marginPx, maxX)
                    offsetY = (offsetY + dragAmount.y).coerceIn(marginPx, maxY)
                }
            }
            .clickable { onExpand() }
    ) {
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = "Expand Player",
            tint = AmberGold,
            modifier = Modifier
                .align(Alignment.Center)
                .size(34.dp)
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun NativeMediaVideoSurface(
    uri: Uri,
    showControls: Boolean,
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

    AndroidView(
        factory = { ctx ->
            val exo = AppSessionHolder.getOrCreateExoPlayer(ctx)
            AppSessionHolder.bindMedia(ctx, uri)
            PlayerView(ctx).apply {
                playerViewRef = this
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                useController = showControls
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                player = exo
            }
        },
        update = { view ->
            playerViewRef = view
            val exo = AppSessionHolder.getOrCreateExoPlayer(context)
            AppSessionHolder.bindMedia(context, uri)
            view.useController = showControls
            view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            if (view.player !== exo) {
                runCatching { view.player = exo }
            }
        },
        modifier = modifier
    )
}

@Composable
private fun YouTubeNormalWatchScreen(
    playUri: Uri,
    media: SniffedMedia,
    site: String,
    isDownloaded: Boolean,
    isFullscreen: Boolean,
    recommendations: List<Pair<String, SniffedMedia>>,
    onMinimize: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onDownload: () -> Unit,
    onGoToSource: () -> Unit,
    onSelectRecommendation: (String, SniffedMedia) -> Unit
) {
    val context = LocalContext.current
    val statusTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    DisposableEffect(isFullscreen) {
        val activity = context as? ComponentActivity
        val window = activity?.window
        val controller = window?.let {
            runCatching { WindowCompat.getInsetsController(it, it.decorView) }.getOrNull()
        }
        AppSessionHolder.applyOrientationForMode(context, isFullscreen)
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
            .background(ObsidianCanvas)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isFullscreen) Modifier.weight(1f)
                    else Modifier.height(statusTopPadding + 228.dp)
                )
                .background(Color.Black)
        ) {
            NativeMediaVideoSurface(
                uri = playUri,
                showControls = true,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = if (isFullscreen) 0.dp else statusTopPadding)
            )

            if (!isFullscreen) {
                IconButton(
                    onClick = onMinimize,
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
                        tint = WarmIvory,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            IconButton(
                onClick = onToggleFullscreen,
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
                        tint = WarmIvory,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    FullscreenCornerIcon(
                        tint = WarmIvory,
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
                        containerColor = if (isDownloaded) AmberGold else EspressoChip,
                        contentColor = if (isDownloaded) Color(0xFF140E04) else WarmIvory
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
                        containerColor = EspressoChip,
                        contentColor = AmberGold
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
                            color = WarmMuted,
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

        // Top-left
        drawLine(tint, Offset(0f, 0f), Offset(len, 0f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(0f, 0f), Offset(0f, len), strokeWidth = stroke, cap = StrokeCap.Round)
        // Top-right
        drawLine(tint, Offset(w, 0f), Offset(w - len, 0f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(w, 0f), Offset(w, len), strokeWidth = stroke, cap = StrokeCap.Round)
        // Bottom-left
        drawLine(tint, Offset(0f, h), Offset(len, h), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(0f, h), Offset(0f, h - len), strokeWidth = stroke, cap = StrokeCap.Round)
        // Bottom-right
        drawLine(tint, Offset(w, h), Offset(w - len, h), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, Offset(w, h), Offset(w, h - len), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

private fun applyCookiesToManager(targetUrl: String, cookieHeader: String) {
    if (cookieHeader.isBlank()) return
    val cookieManager = CookieManager.getInstance()
    cookieManager.setAcceptCookie(true)
    cookieHeader.split(";").map { it.trim() }.filter { it.isNotEmpty() }.forEach { cookiePair ->
        cookieManager.setCookie(targetUrl, cookiePair)
    }
    cookieManager.flush()
}

private fun sniffAllSources(targetUrl: String, cookies: String = ""): List<SniffedMedia> {
    val combined = LinkedHashMap<String, SniffedMedia>()

    if (isDirectMediaResource(targetUrl)) {
        val directTitle = targetUrl.substringAfterLast('/').substringBefore('?').ifBlank { "Media" }
        combined[targetUrl] = SniffedMedia(
            title = directTitle,
            url = targetUrl,
            type = classifyMediaKind(targetUrl),
            sourceTag = "Direct URL",
            sourcePageUrl = targetUrl
        )
    }

    runSnifferSafe(targetUrl).forEach { item ->
        combined[item.url] = item.copy(sourcePageUrl = targetUrl)
    }

    runCatching {
        val conn = Jsoup.connect(targetUrl)
            .userAgent(DESKTOP_USER_AGENT)
            .timeout(12_000)
        if (cookies.isNotBlank()) {
            conn.header("Cookie", cookies)
        }
        val doc = conn.get()

        doc.select("video, audio, source, track").forEach { el ->
            val src = el.absUrl("src").ifBlank { el.attr("src") }
            if (src.isNotBlank() && isDirectMediaResource(src)) {
                val title = el.attr("title")
                    .ifBlank { el.parent()?.selectFirst("h1, h2, h3, a")?.text() ?: "" }
                    .ifBlank { src.substringAfterLast('/').substringBefore('?').ifBlank { "Media" } }
                combined[src] = SniffedMedia(
                    title = title,
                    url = src,
                    type = classifyMediaKind(src),
                    sourceTag = "DOM Media Tag",
                    sourcePageUrl = targetUrl
                )
            }
        }

        doc.select("a[href]").forEach { link ->
            val href = link.absUrl("href").ifBlank { link.attr("href") }
            if (href.isNotBlank() && isDirectMediaResource(href)) {
                val title = link.text().trim()
                    .ifBlank { href.substringAfterLast('/').substringBefore('?').ifBlank { "Stream Link" } }
                combined[href] = SniffedMedia(
                    title = title,
                    url = href,
                    type = classifyMediaKind(href),
                    sourceTag = "Link",
                    sourcePageUrl = targetUrl
                )
            }
        }
    }

    return combined.values.toList()
}

private fun runSnifferSafe(targetUrl: String): List<SniffedMedia> {
    return try {
        val snifferClass = Class.forName("com.example.universalplayer.MediaSniffer")
        val method = snifferClass.methods.firstOrNull { m ->
            m.name == "sniff" && m.parameterTypes.size == 1 && m.parameterTypes[0] == String::class.java
        } ?: return emptyList()

        val rawResult = method.invoke(null, targetUrl) as? Iterable<*> ?: return emptyList()
        rawResult.mapNotNull { element ->
            if (element == null) return@mapNotNull null
            if (element is SniffedMedia) return@mapNotNull element

            val cls = element.javaClass
            val extractedUrl = readStringProp(cls, element, "url", "getUrl", "mediaUrl", "getMediaUrl")
                ?: return@mapNotNull null
            val extractedTitle = readStringProp(cls, element, "title", "getTitle", "name", "getName")
                ?: extractedUrl.substringAfterLast('/').substringBefore('?').ifBlank { "Media Item" }
            val extractedTag = readStringProp(cls, element, "sourceTag", "getSourceTag", "tag", "getTag")
                ?: "MediaSniffer"
            SniffedMedia(
                title = extractedTitle,
                url = extractedUrl,
                type = classifyMediaKind(extractedUrl),
                sourceTag = extractedTag,
                sourcePageUrl = targetUrl
            )
        }
    } catch (_: Throwable) {
        emptyList()
    }
}

private fun readStringProp(cls: Class<*>, instance: Any, vararg names: String): String? {
    for (name in names) {
        try {
            val method = cls.getMethod(name)
            val value = method.invoke(instance) as? String
            if (!value.isNullOrBlank()) return value
        } catch (_: Throwable) {
        }
        try {
            val field = cls.getField(name)
            val value = field.get(instance) as? String
            if (!value.isNullOrBlank()) return value
        } catch (_: Throwable) {
        }
    }
    return null
}

@Composable
private fun FeedsTabContent(
    statusText: String,
    isSniffing: Boolean,
    groupedSections: List<Map.Entry<String, List<Pair<String, SniffedMedia>>>>,
    onRefresh: () -> Unit,
    onPlayMedia: (String, SniffedMedia) -> Unit,
    onDownloadMedia: (String, SniffedMedia) -> Unit,
    onQuickTestUrl: (String) -> Unit
) {
    var stackedSiteFeed by remember { mutableStateOf<String?>(null) }
    val activeStackedEntry = remember(stackedSiteFeed, groupedSections) {
        stackedSiteFeed?.let { target ->
            groupedSections.firstOrNull { it.key == target }
        }
    }

    BackHandler(enabled = activeStackedEntry != null) {
        stackedSiteFeed = null
    }

    if (activeStackedEntry != null) {
        val site = activeStackedEntry.key
        val siteItems = activeStackedEntry.value
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = shortHostLabel(site),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = WarmIvory,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${siteItems.size} video(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmMuted
                    )
                }
                IconButton(
                    onClick = { stackedSiteFeed = null },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(EspressoChip)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Back to Feeds",
                        tint = AmberGold
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                contentPadding = PaddingValues(top = 6.dp, bottom = 180.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                items(siteItems, key = { item -> "stacked_${site}_${item.second.url}" }) { pair ->
                    val media = pair.second
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(EspressoCard)
                            .clickable { onPlayMedia(site, media) }
                            .padding(10.dp)
                    ) {
                        MediaThumbnailBox(
                            mediaUrl = media.url,
                            typeLabel = media.type.name,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = media.title.ifBlank { media.sourceTag },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = WarmIvory,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onDownloadMedia(site, media) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Download Item",
                                    tint = AmberGold
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }

    val density = LocalDensity.current
    val pullThresholdPx = with(density) { 84.dp.toPx() }
    var pullOffsetPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isSniffing) {
        if (!isSniffing) {
            pullOffsetPx = 0f
        }
    }

    val pullRefreshConnection = remember(isSniffing, pullThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y < 0f && pullOffsetPx > 0f) {
                    val consumed = available.y.coerceAtLeast(-pullOffsetPx)
                    pullOffsetPx = (pullOffsetPx + consumed).coerceAtLeast(0f)
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f && !isSniffing) {
                    pullOffsetPx = (pullOffsetPx + available.y * 0.55f).coerceAtMost(pullThresholdPx * 1.4f)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                if (pullOffsetPx >= pullThresholdPx && !isSniffing) {
                    pullOffsetPx = pullThresholdPx * 0.65f
                    onRefresh()
                } else {
                    pullOffsetPx = 0f
                }
                return androidx.compose.ui.unit.Velocity.Zero
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(pullRefreshConnection)
            .padding(horizontal = 16.dp)
    ) {
        if (pullOffsetPx > 4f || isSniffing) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(with(density) { (pullOffsetPx.coerceAtLeast(36f)).toDp() }),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = AmberGold,
                    strokeWidth = 2.dp
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = WarmIvory,
                modifier = Modifier.weight(1f)
            )
            if (isSniffing) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(20.dp),
                    color = AmberGold,
                    strokeWidth = 2.dp
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (groupedSections.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Button(
                    onClick = {
                        onQuickTestUrl("https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4")
                    },
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EspressoChip,
                        contentColor = AmberGold
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sample")
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 180.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                items(groupedSections, key = { item -> item.key }) { entry ->
                    val site = entry.key
                    val siteItems = entry.value

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = shortHostLabel(site),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = WarmIvory,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${siteItems.size} item(s) • $site",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WarmMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Button(
                                onClick = { stackedSiteFeed = site },
                                shape = RoundedCornerShape(22.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EspressoChip,
                                    contentColor = AmberGold
                                )
                            ) {
                                Text(
                                    text = "Site Feed",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(end = 6.dp)
                        ) {
                            items(siteItems, key = { item -> item.second.url }) { pair ->
                                val media = pair.second
                                Column(
                                    modifier = Modifier
                                        .width(228.dp)
                                        .clickable { onPlayMedia(site, media) }
                                ) {
                                    MediaThumbnailBox(
                                        mediaUrl = media.url,
                                        typeLabel = media.type.name,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(132.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = media.sourceTag,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = WarmMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { onDownloadMedia(site, media) },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = "Download Item",
                                                tint = AmberGold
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
}

@Composable
private fun DownloadsTabContent(
    discoveredItems: List<Pair<String, SniffedMedia>>,
    offlineDownloads: Map<String, String>,
    onPlayMedia: (String, SniffedMedia) -> Unit,
    onDownloadMedia: (String, SniffedMedia) -> Unit
) {
    val savedMedia = remember(discoveredItems.size, offlineDownloads.size) {
        discoveredItems
            .filter { pair -> offlineDownloads.containsKey(pair.second.url) }
            .distinctBy { pair -> pair.second.url }
    }

    val queuedMedia = remember(discoveredItems.size, offlineDownloads.size) {
        discoveredItems
            .filter { pair -> !offlineDownloads.containsKey(pair.second.url) }
            .distinctBy { pair -> pair.second.url }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 180.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (savedMedia.isNotEmpty()) {
            item {
                Text(
                    text = "Offline (${savedMedia.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = WarmIvory
                )
            }
            items(savedMedia, key = { pair -> "saved_${pair.second.url}" }) { pair ->
                val site = pair.first
                val media = pair.second
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(EspressoCard)
                        .clickable { onPlayMedia(site, media) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play Offline",
                        tint = AmberGold,
                        modifier = Modifier.size(26.dp)
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = WarmMuted
                    )
                }
            }
        }

        if (queuedMedia.isNotEmpty()) {
            item {
                Text(
                    text = "Available (${queuedMedia.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = WarmIvory
                )
            }
            items(queuedMedia, key = { pair -> "avail_${pair.second.url}" }) { pair ->
                val site = pair.first
                val media = pair.second
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(EspressoCard)
                        .clickable { onPlayMedia(site, media) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play Stream",
                        tint = WarmIvory,
                        modifier = Modifier.size(26.dp)
                    )
                    IconButton(
                        onClick = { onDownloadMedia(site, media) },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(EspressoChip)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Save Offline",
                            tint = AmberGold
                        )
                    }
                }
            }
        }

        if (savedMedia.isEmpty() && queuedMedia.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Menu,
                        contentDescription = null,
                        tint = WarmMuted,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SettingsAndVaultTabContent(
    currentUrlInput: String,
    activeWebUrl: String?,
    storedSources: List<StoredSourceProfile>,
    autoSaveCookies: Boolean,
    openWebTrigger: Int,
    onToggleAutoSaveCookies: (Boolean) -> Unit,
    onSaveCurrentSource: (String, String?) -> Unit,
    onFetchSourceFeed: (StoredSourceProfile) -> Unit,
    onOpenSourceInWebView: (StoredSourceProfile) -> Unit,
    onDeleteSource: (StoredSourceProfile) -> Unit,
    onMediaIntercepted: (String) -> Unit,
    onLongPressMediaDownloaded: (String, SniffedMedia, String) -> Unit = { _, _, _ -> }
) {
    var manualUrl by remember { mutableStateOf(activeWebUrl ?: currentUrlInput) }
    var browserUrl by remember { mutableStateOf(activeWebUrl ?: currentUrlInput.ifBlank { "https://example.com" }) }
    var manualCookies by remember { mutableStateOf("") }
    var openSiteFullscreen by remember { mutableStateOf(false) }

    LaunchedEffect(activeWebUrl, openWebTrigger) {
        val target = activeWebUrl
        if (!target.isNullOrBlank()) {
            manualUrl = target
            browserUrl = target
            if (openWebTrigger > 0) {
                openSiteFullscreen = true
            }
        }
    }

    BackHandler(enabled = openSiteFullscreen) {
        openSiteFullscreen = false
    }

    if (openSiteFullscreen) {
        val ctx = LocalContext.current
        val coroutineScope = rememberCoroutineScope()
        val topPad = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianCanvas)
        ) {
            PersistentSiteWebViewer(
                targetUrl = browserUrl,
                onMediaIntercepted = {},
                onLongPressMediaDetected = { detectedUrl ->
                    coroutineScope.launch(Dispatchers.IO) {
                        val host = shortHostLabel(detectedUrl.ifBlank { browserUrl })
                        val item = SniffedMedia(
                            title = detectedUrl.substringAfterLast('/').substringBefore('?').ifBlank { "Media" },
                            url = detectedUrl,
                            type = classifyMediaKind(detectedUrl),
                            sourceTag = "Long Press Media",
                            sourcePageUrl = browserUrl
                        )
                        val saved = downloadAnyContentToAppStorage(ctx, host, item)
                        if (saved != null) {
                            withContext(Dispatchers.Main) {
                                onLongPressMediaDownloaded(host, item, saved)
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topPad + 52.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EspressoCard)
                    .padding(top = topPad + 6.dp, start = 14.dp, end = 10.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = shortHostLabel(browserUrl),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = WarmIvory,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { openSiteFullscreen = false },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Site",
                        tint = AmberGold
                    )
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 180.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(EspressoCard)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "URL & Cookie Vault",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = WarmIvory
                    )
                    Button(
                        onClick = { onToggleAutoSaveCookies(!autoSaveCookies) },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (autoSaveCookies) AmberGold else EspressoChip,
                            contentColor = if (autoSaveCookies) Color(0xFF140E04) else WarmMuted
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (autoSaveCookies) "Cookies Auto" else "Cookies Manual",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                OutlinedTextField(
                    value = manualUrl,
                    onValueChange = { manualUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    placeholder = { Text("Enter URL") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = EspressoChip,
                        unfocusedContainerColor = EspressoChip,
                        focusedBorderColor = AmberGold,
                        unfocusedBorderColor = IslandBorder,
                        focusedTextColor = WarmIvory,
                        unfocusedTextColor = WarmIvory
                    )
                )

                OutlinedTextField(
                    value = manualCookies,
                    onValueChange = { manualCookies = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    placeholder = { Text("Cookies (optional)") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = EspressoChip,
                        unfocusedContainerColor = EspressoChip,
                        focusedBorderColor = AmberGold,
                        unfocusedBorderColor = IslandBorder,
                        focusedTextColor = WarmIvory,
                        unfocusedTextColor = WarmIvory
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val normalized = normalizeUrl(manualUrl)
                            if (normalized.isNotBlank()) {
                                manualUrl = normalized
                                browserUrl = normalized
                                onSaveCurrentSource(normalized, manualCookies.ifBlank { null })
                                manualCookies = ""
                                openSiteFullscreen = true
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberGold,
                            contentColor = Color(0xFF140E04)
                        )
                    ) {
                        Text("Open Site")
                    }
                }
            }
        }

        items(storedSources, key = { item -> item.url }) { profile ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(EspressoCard)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = shortHostLabel(profile.url),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = WarmIvory,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = profile.url,
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { onDeleteSource(profile) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Remove Stored Source",
                            tint = WarmMuted
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { onFetchSourceFeed(profile) },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberGold,
                            contentColor = Color(0xFF140E04)
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("Get Feed")
                    }
                    Button(
                        onClick = {
                            manualUrl = profile.url
                            browserUrl = profile.url
                            onOpenSourceInWebView(profile)
                            openSiteFullscreen = true
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EspressoChip,
                            contentColor = WarmIvory
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("Load Cookies")
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = if (profile.cookies.isNotBlank()) "Cookies saved" else "No cookies",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (profile.cookies.isNotBlank()) AmberGold else WarmMuted
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PersistentSiteWebViewer(
    targetUrl: String,
    onMediaIntercepted: (String) -> Unit,
    onLongPressMediaDetected: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentLongPressCallback by androidx.compose.runtime.rememberUpdatedState(onLongPressMediaDetected)
    val webView = remember {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, true)

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                userAgentString = DESKTOP_USER_AGENT
                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }

            webChromeClient = WebChromeClient()
            setOnLongClickListener { view ->
                val wv = view as? WebView ?: return@setOnLongClickListener false
                val hitExtra = wv.hitTestResult.extra?.trim().orEmpty()
                if (hitExtra.isNotBlank() && isDownloadableMediaContent(hitExtra)) {
                    currentLongPressCallback(hitExtra)
                    return@setOnLongClickListener true
                }
                val js = "(function(){var els=document.querySelectorAll('video,audio,source,a');for(var i=0;i<els.length;i++){var s=els[i].currentSrc||els[i].src||els[i].href||'';if(/\\.(mp4|mp3|m3u8|webm|m4a|aac|ogg|wav|mov|mkv|flac)(\\?|$)/i.test(s))return s;}var m=document.querySelector('video,audio,source');return m?(m.currentSrc||m.src||''):'';})()"
                wv.evaluateJavascript(js) { rawJson ->
                    val cleaned = rawJson?.trim()?.removeSurrounding("\"")?.replace("\\/", "/")?.trim().orEmpty()
                    if (cleaned.isNotBlank() && isDownloadableMediaContent(cleaned)) {
                        currentLongPressCallback(cleaned)
                    }
                }
                false
            }
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    CookieManager.getInstance().flush()
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    return false
                }
            }
        }
    }

    LaunchedEffect(targetUrl) {
        if (targetUrl.isNotBlank() && webView.url != targetUrl) {
            webView.loadUrl(targetUrl)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = { webView },
            modifier = Modifier.fillMaxSize()
        )
        IconButton(
            onClick = { webView.reload() },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(EspressoChip)
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Reload",
                tint = AmberGold
            )
        }
    }
}

@Composable
private fun MediaThumbnailBox(
    mediaUrl: String,
    typeLabel: String,
    modifier: Modifier = Modifier
) {
    val thumbnail by produceState<Bitmap?>(initialValue = null, mediaUrl) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(mediaUrl, HashMap())
                    retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } finally {
                    retriever.release()
                }
            }.getOrNull()
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(EspressoCard),
        contentAlignment = Alignment.Center
    ) {
        val bmp = thumbnail
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = AmberGold,
                modifier = Modifier.size(36.dp)
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(EspressoChip.copy(alpha = 0.92f))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = typeLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = AmberGold
            )
        }
    }
}

private fun classifyMediaKind(url: String): MediaKind {
    val clean = url.substringBefore('?').lowercase()
    return when {
        clean.endsWith(".m3u8") || clean.endsWith(".mpd") -> MediaKind.STREAM
        clean.endsWith(".mp3") || clean.endsWith(".aac") || clean.endsWith(".wav") || clean.endsWith(".ogg") -> MediaKind.AUDIO
        else -> MediaKind.VIDEO
    }
}

private fun normalizeUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
        trimmed
    } else {
        "https://$trimmed"
    }
}

private fun shortHostLabel(urlOrHost: String): String {
    return runCatching {
        val withScheme = if (urlOrHost.startsWith("http")) urlOrHost else "https://$urlOrHost"
        Uri.parse(withScheme).host?.removePrefix("www.") ?: urlOrHost
    }.getOrDefault(urlOrHost)
}

private fun isDownloadableMediaContent(url: String): Boolean {
    val clean = url.substringBefore('?').lowercase()
    return isDirectMediaResource(clean) ||
        clean.endsWith(".m4a") ||
        clean.endsWith(".ogg") ||
        clean.endsWith(".wav") ||
        clean.endsWith(".mov") ||
        clean.endsWith(".mkv") ||
        clean.endsWith(".flac")
}

private fun isDirectMediaResource(url: String): Boolean {
    val clean = url.substringBefore('?').lowercase()
    return clean.endsWith(".mp4") ||
        clean.endsWith(".m3u8") ||
        clean.endsWith(".mpd") ||
        clean.endsWith(".webm") ||
        clean.endsWith(".mp3") ||
        clean.endsWith(".aac")
}

private fun downloadAnyContentToAppStorage(context: Context, site: String, media: SniffedMedia): String? {
    val resolvedUrl = normalizeUrl(media.url)
    if (resolvedUrl.isBlank()) return null
    return downloadToAppStorage(context, site, media.copy(url = resolvedUrl))
}

private fun downloadToAppStorage(context: Context, site: String, media: SniffedMedia): String? {
    return runCatching {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
        val request = Request.Builder()
            .url(media.url)
            .header("User-Agent", DESKTOP_USER_AGENT)
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body ?: return null
            val safeName = media.title.replace(Regex("[^A-Za-z0-9._-]"), "_").take(40)
            val ext = media.url.substringBefore('?').substringAfterLast('.', "mp4").take(5)
            val outDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), shortHostLabel(site))
            if (!outDir.exists()) outDir.mkdirs()
            val outFile = File(outDir, "${safeName}_${System.currentTimeMillis()}.$ext")
            body.byteStream().use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            }
            outFile.absolutePath
        }
    }.getOrNull()
}