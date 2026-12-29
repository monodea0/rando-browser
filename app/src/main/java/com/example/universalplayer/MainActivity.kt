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
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.example.universalplayer.player.PlaybackRequest
import com.example.universalplayer.player.PlayerController
import com.example.universalplayer.player.VideoPlayerHost
import com.example.universalplayer.sniffer.MediaSniffer
import com.example.universalplayer.sniffer.SniffedMedia as JavaSniffedMedia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.jsoup.Jsoup
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebExtension
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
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

internal object AppSessionHolder {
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
    @Volatile
    private var sharedPlayerController: PlayerController? = null

    @androidx.annotation.OptIn(UnstableApi::class)
    fun getOrCreatePlayerController(context: Context): PlayerController {
        val existing = sharedPlayerController
        if (existing != null) return existing
        return PlayerController(
            context = context.applicationContext,
            onStatusEvent = { msg -> statusText = msg }
        ).also {
            sharedPlayerController = it
            sharedExoPlayer = it.player
        }
    }
    private val currentReferer = AtomicReference<String?>(null)
    private val currentCookies = AtomicReference<String?>(null)
    private val currentAcceptLanguage = AtomicReference<String?>(null)

    fun setReferer(referer: String?) {
        currentReferer.set(referer)
    }

    fun setCookies(cookies: String?) {
        currentCookies.set(cookies)
    }

    fun setAcceptLanguage(acceptLanguage: String?) {
        currentAcceptLanguage.set(acceptLanguage)
    }

    fun getOrCreateExoPlayer(context: Context): ExoPlayer {
        val existing = sharedExoPlayer
        if (existing != null) return existing
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(DESKTOP_USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
        val wrappedFactory = object : DataSource.Factory {
            override fun createDataSource(): DataSource {
                val ref = currentReferer.get().orEmpty()
                val ck = currentCookies.get().orEmpty()
                val al = currentAcceptLanguage.get().orEmpty()
                val props = mutableMapOf<String, String>()
                if (ref.isNotBlank()) props["Referer"] = ref
                if (ck.isNotBlank()) props["Cookie"] = ck
                if (al.isNotBlank()) props["Accept-Language"] = al
                httpFactory.setDefaultRequestProperties(props)
                return httpFactory.createDataSource()
            }
        }
        return ExoPlayer.Builder(context.applicationContext)
            .setMediaSourceFactory(DefaultMediaSourceFactory(wrappedFactory))
            .build().apply {
                playWhenReady = true
                addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        val msg = "${error.errorCodeName}: ${error.cause?.localizedMessage ?: error.message}"
                        try {
                            Toast.makeText(context.applicationContext, "Playback error: $msg", Toast.LENGTH_SHORT).show()
                        } catch (_: Exception) {
                        }
                    }
                })
                sharedExoPlayer = this
            }
    }

    fun bindMedia(
        context: Context,
        uri: Uri,
        referer: String? = null,
        cookies: String = "",
        acceptLanguage: String = ""
    ) {
        setReferer(referer)
        setCookies(if (cookies.isBlank()) null else cookies)
        setAcceptLanguage(if (acceptLanguage.isBlank()) null else acceptLanguage)
        val player = getOrCreateExoPlayer(context)
        val uriStr = uri.toString()
        val lower = uriStr.lowercase()
        val builder = MediaItem.Builder().setUri(uri)
        if (lower.contains("m3u8") || lower.contains("hls")) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        } else if (lower.contains("mpd") || lower.contains("dash")) {
            builder.setMimeType(MimeTypes.APPLICATION_MPD)
        }
        val mediaItem = builder.build()
        runCatching {
            val currentStr = player.currentMediaItem?.localConfiguration?.uri?.toString()
            if (currentMediaUrl != uriStr || currentStr != uriStr) {
                val seekTarget = if (currentMediaUrl == uriStr && savedPositionMs > 0L) savedPositionMs else 0L
                currentMediaUrl = uriStr
                player.setMediaItem(mediaItem)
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

    fun releasePlayer() {
        currentMediaUrl = null
        savedPositionMs = 0L
        runCatching {
            sharedExoPlayer?.release()
        }
        sharedExoPlayer = null
    }

    @Volatile
    private var sharedGeckoRuntime: GeckoRuntime? = null
    @Volatile
    private var snifferExtensionInstalled = false

    fun getOrCreateGeckoRuntime(context: Context): GeckoRuntime {
        val existing = sharedGeckoRuntime
        if (existing != null) return existing
        return GeckoRuntime.create(context.applicationContext).also { runtime ->
            sharedGeckoRuntime = runtime
            installMediaSnifferExtension(runtime)
        }
    }

    private fun installMediaSnifferExtension(runtime: GeckoRuntime) {
        if (snifferExtensionInstalled) return
        snifferExtensionInstalled = true
        runtime.webExtensionController.installBuiltIn(
            "resource://android/assets/media_sniffer_ext/"
        ).accept(
            { extension: WebExtension? ->
                extension?.setMessageDelegate(
                    object : WebExtension.MessageDelegate {
                        override fun onMessage(
                            nativeApp: String,
                            message: Any,
                            sender: WebExtension.MessageSender
                        ): GeckoResult<Any?> {
                            if (nativeApp != "universalSniffer") {
                                return GeckoResult.fromValue(null)
                            }
                            processWebExtensionMessage(message)
                            return GeckoResult.fromValue(null)
                        }
                    },
                    "universalSniffer"
                )
            },
            { _: Throwable? -> }
        )
    }

    private fun processWebExtensionMessage(message: Any) {
        val obj = message as? JSONObject ?: return
        val kind = obj.optString("kind", "")
        val url = obj.optString("url", "")
        val pageUrl = obj.optString("pageUrl", "")
        val title = obj.optString("title", "")
        if (url.isBlank()) return

        if (kind == "video_page") {
            val host = shortHostLabel(pageUrl.ifBlank { url })
            val media = SniffedMedia(
                title = title.ifBlank { url.substringAfterLast('/').substringBefore('?').ifBlank { "Video Page" } },
                url = url,
                type = MediaKind.VIDEO,
                sourceTag = "Video Page",
                sourcePageUrl = pageUrl
            )
            if (!discoveredItems.any { it.second.url == url }) {
                discoveredItems.add(0, host to media)
            }
            return
        }

        val host = shortHostLabel(pageUrl.ifBlank { url })
        val media = SniffedMedia(
            title = title.ifBlank {
                url.substringAfterLast('/')
                    .substringBefore('?')
                    .ifBlank { "Media" }
            },
            url = url,
            type = classifyMediaKind(url),
            sourceTag = "WebExtension Sniff",
            sourcePageUrl = pageUrl
        )

        if (!discoveredItems.any { it.second.url == url }) {
            discoveredItems.add(0, host to media)
        }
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

private fun snapshotCookiesSafe(targetUrl: String): String = runCatching {
    val cm = CookieManager.getInstance()
    cm.flush()
    cm.getCookie(targetUrl).orEmpty().trim()
}.getOrDefault("")

private fun applyCookiesSafe(targetUrl: String, cookieHeader: String): Boolean {
    val cleaned = cookieHeader.trim()
    if (targetUrl.isBlank() || cleaned.isEmpty()) return false
    return runCatching {
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        cleaned.split(';')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { pair -> cm.setCookie(targetUrl, pair) }
        cm.flush()
        true
    }.getOrDefault(false)
}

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
    var openVideoSiteFullscreen by remember { mutableStateOf(false) }
    var videoSiteUrl by remember { mutableStateOf("") }
    var videoGoBackAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var videoCanGoBack by remember { mutableStateOf(false) }

    LaunchedEffect(
        selectedTab, urlInput, activeWebUrl, statusText,
        activeMedia, activeSite, playerMode, openWebInSettingsTrigger
    ) {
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
        val capturedCookies = customCookies ?: snapshotCookiesSafe(normalized)
        val existingIdx = storedSources.indexOfFirst {
            it.url == normalized || normalizedHostKey(it.url) == normalizedHostKey(normalized)
        }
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
        if (media == null) {
            AppSessionHolder.capturePosition()
            runCatching { AppSessionHolder.getOrCreatePlayerController(context).player.pause() }
        }
    }

    val groupedSections = remember(discoveredItems.size, focusedSite) {
            val grouped = discoveredItems.groupBy { it.first }
            val filtered = if (focusedSite != null && grouped.containsKey(focusedSite)) {
                grouped.filterKeys { it == focusedSite }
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
            val found = withContext(Dispatchers.IO) {
                sniffAllSources(normalized, overrideCookies, normalized, "en-US,en;q=0.9")
            }
            val host = shortHostLabel(normalized)
            var addedCount = 0
            found.forEach { item ->
                val enriched = if (item.sourcePageUrl.isBlank()) item.copy(sourcePageUrl = normalized) else item
                val cleanUrl = cleanAndValidateUrl(enriched.url)
                if (cleanUrl.isBlank()) return@forEach
                val cleanItem = enriched.copy(url = cleanUrl)
                val existingIdx = discoveredItems.indexOfFirst { it.first == host && it.second.url == cleanUrl }
                if (existingIdx >= 0) {
                    discoveredItems[existingIdx] = host to cleanItem
                } else if (discoveredItems.none { it.second.url == cleanUrl }) {
                    discoveredItems.add(0, host to cleanItem)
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
                val referer = media.sourcePageUrl.ifBlank { media.url }
                val sourcesSnapshot = storedSources.toList()
                val storedCookies = findStoredSourceFor(sourcesSnapshot, referer)?.cookies.orEmpty()
                downloadToAppStorage(
                    context = context,
                    site = site,
                    media = media,
                    referer = referer,
                    cookies = storedCookies,
                    acceptLanguage = "en-US,en;q=0.9"
                )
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
            }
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
                            triggerSniff(target.ifBlank { "https://www.nasa.gov" })
                        },
                        onPlayMedia = { site, media ->
                            activeSite = site
                            activeMedia = media
                            openVideoSiteFullscreen = false
                            playerMode = PlayerMode.NORMAL
                            forceActivityOrientation(context, landscape = false)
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
                            openVideoSiteFullscreen = false
                            playerMode = PlayerMode.NORMAL
                            forceActivityOrientation(context, landscape = false)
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
                            applyCookiesSafe(profile.url, profile.cookies)
                            selectedTab = 0
                            triggerSniff(profile.url, profile.cookies)
                        },
                        onOpenSourceInWebView = { profile ->
                            applyCookiesSafe(profile.url, profile.cookies)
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
                            if (discoveredItems.none { it.second.url == mediaUrl }) {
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
                            if (discoveredItems.none { it.second.url == item.url }) {
                                discoveredItems.add(0, host to item)
                            }
                            statusText = "Downloaded: ${item.title}"
                        },
                        onStatusMessage = { msg ->
                            statusText = msg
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

        if (openVideoSiteFullscreen && videoSiteUrl.isNotBlank()) {
            PersistentSiteWebViewer(
                targetUrl = videoSiteUrl,
                onMediaIntercepted = { mediaUrl ->
                    val host = shortHostLabel(videoSiteUrl)
                    if (discoveredItems.none { it.second.url == mediaUrl }) {
                        val detected = SniffedMedia(
                            title = mediaUrl.substringAfterLast('/').substringBefore('?').ifBlank { "Stream" },
                            url = mediaUrl,
                            type = classifyMediaKind(mediaUrl),
                            sourceTag = "Video Page Stream",
                            sourcePageUrl = videoSiteUrl
                        )
                        discoveredItems.add(0, host to detected)
                    }
                },
                onLongPressMediaDetected = { detectedUrl ->
                    val host = shortHostLabel(videoSiteUrl)
                    val item = SniffedMedia(
                        title = detectedUrl.substringAfterLast('/').substringBefore('?').ifBlank { "Media" },
                        url = detectedUrl,
                        type = classifyMediaKind(detectedUrl),
                        sourceTag = "Long Press Media",
                        sourcePageUrl = videoSiteUrl
                    )
                    if (discoveredItems.none { it.second.url == item.url }) {
                        discoveredItems.add(0, host to item)
                    }
                },
                onWebViewReady = { goBackFn, canBack ->
                    videoGoBackAction = goBackFn
                    videoCanGoBack = canBack
                },
                storedSources = storedSources.toList(),
                onSaveSourceCookies = { url, cookies ->
                    saveSourceWithCookies(url, cookies)
                },
                onStatusMessage = { msg ->
                    statusText = msg
                },
                modifier = Modifier.fillMaxSize()
            )

            IconButton(
                onClick = { openVideoSiteFullscreen = false },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 14.dp, end = 14.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(EspressoCard.copy(alpha = 0.78f))
                    .border(1.dp, IslandBorder.copy(alpha = 0.7f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close Site",
                    tint = AmberGold,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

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
                    val controller = remember(context) {
                        AppSessionHolder.getOrCreatePlayerController(context)
                    }
                    val localPath = offlineDownloads[currentMedia.url]
                    val targetUri = if (localPath != null && File(localPath).exists()) {
                        Uri.fromFile(File(localPath))
                    } else {
                        Uri.parse(currentMedia.url)
                    }
                    val sourcePage = currentMedia.sourcePageUrl.ifBlank { currentMedia.url }
                    val storedCookies = findStoredSourceFor(storedSources.toList(), sourcePage)?.cookies.orEmpty()
                    val playbackRequest = remember(targetUri, sourcePage, storedCookies) {
                        PlaybackRequest(
                            uri = targetUri,
                            referer = sourcePage,
                            cookies = storedCookies,
                            acceptLanguage = "en-US,en;q=0.9",
                            userAgent = DESKTOP_USER_AGENT
                        )
                    }
                    var zoomScale by remember { mutableFloatStateOf(1f) }
                    val hostSite = activeSite.ifBlank { shortHostLabel(currentMedia.url) }

                    LaunchedEffect(isFs) {
                        forceActivityOrientation(context, landscape = isFs)
                    }

                    DisposableEffect(Unit) {
                        onDispose {
                            forceActivityOrientation(context, landscape = false)
                        }
                    }

                    if (isFs) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(ObsidianCanvas)
                        ) {
                            VideoPlayerHost(
                                controller = controller,
                                request = playbackRequest,
                                showControls = true,
                                zoomScale = zoomScale,
                                onToggleZoom = {
                                    zoomScale = if (zoomScale > 1.02f) 1f else 1.15f
                                },
                                title = currentMedia.title.ifBlank { hostSite },
                                subtitleBadge = if (offlineDownloads.containsKey(currentMedia.url)) "MEDIA3 EXOPLAYER • OFFLINE" else "MEDIA3 EXOPLAYER • CUSTOM",
                                techBadge = currentMedia.type.name,
                                isOffline = offlineDownloads.containsKey(currentMedia.url),
                                isFullscreen = true,
                                onMinimize = {
                                    forceActivityOrientation(context, landscape = false)
                                    playerMode = PlayerMode.MINI
                                },
                                onToggleFullscreen = {
                                    forceActivityOrientation(context, landscape = false)
                                    playerMode = PlayerMode.NORMAL
                                },
                                onDownload = {
                                    downloadMediaOffline(hostSite, currentMedia)
                                },
                                onGoToSource = {
                                    forceActivityOrientation(context, landscape = false)
                                    val targetSource = currentMedia.sourcePageUrl.ifBlank { currentMedia.url }
                                    urlInput = targetSource
                                    activeWebUrl = targetSource
                                    playerMode = PlayerMode.MINI
                                    selectedTab = 2
                                    openWebInSettingsTrigger++
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(ObsidianCanvas)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .background(Color.Black)
                            ) {
                                VideoPlayerHost(
                                    controller = controller,
                                    request = playbackRequest,
                                    showControls = true,
                                    zoomScale = zoomScale,
                                    onToggleZoom = {
                                        zoomScale = if (zoomScale > 1.02f) 1f else 1.15f
                                    },
                                    title = currentMedia.title.ifBlank { hostSite },
                                    subtitleBadge = if (offlineDownloads.containsKey(currentMedia.url)) "MEDIA3 EXOPLAYER • OFFLINE" else "MEDIA3 EXOPLAYER • CUSTOM",
                                    techBadge = currentMedia.type.name,
                                    isOffline = offlineDownloads.containsKey(currentMedia.url),
                                    isFullscreen = false,
                                    onMinimize = { playerMode = PlayerMode.MINI },
                                    onToggleFullscreen = {
                                        forceActivityOrientation(context, landscape = true)
                                        playerMode = PlayerMode.FULLSCREEN
                                    },
                                    onDownload = {
                                        downloadMediaOffline(hostSite, currentMedia)
                                    },
                                    onGoToSource = {
                                        val targetSource = currentMedia.sourcePageUrl.ifBlank { currentMedia.url }
                                        urlInput = targetSource
                                        activeWebUrl = targetSource
                                        playerMode = PlayerMode.MINI
                                        selectedTab = 2
                                        openWebInSettingsTrigger++
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { downloadMediaOffline(hostSite, currentMedia) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EspressoChip,
                                        contentColor = AmberGold
                                    )
                                ) {
                                    Text(if (offlineDownloads.containsKey(currentMedia.url)) "Saved Offline" else "Download")
                                }
                                Button(
                                    onClick = {
                                        val targetSource = currentMedia.sourcePageUrl.ifBlank { currentMedia.url }
                                        urlInput = targetSource
                                        activeWebUrl = targetSource
                                        playerMode = PlayerMode.MINI
                                        selectedTab = 2
                                        openWebInSettingsTrigger++
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EspressoChip,
                                        contentColor = WarmIvory
                                    )
                                ) {
                                    Text("Go to Source")
                                }
                            }

                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(horizontal = 14.dp),
                                contentPadding = PaddingValues(bottom = 110.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(recommendations, key = { "rec_${it.second.url}" }) { (recSite, recMedia) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(EspressoCard)
                                            .clickable {
                                                activeSite = recSite
                                                activeMedia = recMedia
                                            }
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MediaThumbnailBox(
                                            mediaUrl = recMedia.url,
                                            typeLabel = recMedia.type.name,
                                            modifier = Modifier
                                                .width(128.dp)
                                                .height(74.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = recMedia.title.ifBlank { recMedia.sourceTag },
                                                color = WarmIvory,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = recSite,
                                                color = WarmMuted,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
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
private fun SignatureFloatingIslandBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = navBottomPadding + 10.dp),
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

                navItems.forEach { (index, icon, desc) ->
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

private fun sniffAllSources(
    targetUrl: String,
    cookies: String = "",
    referer: String = "",
    acceptLanguage: String = ""
): List<SniffedMedia> {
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

    runSnifferSafe(targetUrl, referer, cookies, acceptLanguage).forEach { item ->
        combined[item.url] = item.copy(sourcePageUrl = targetUrl)
    }

    runCatching {
        val conn = Jsoup.connect(targetUrl)
            .userAgent(DESKTOP_USER_AGENT)
            .timeout(12_000)
        if (cookies.isNotBlank()) conn.header("Cookie", cookies)
        if (referer.isNotBlank()) conn.header("Referer", referer)
        if (acceptLanguage.isNotBlank()) conn.header("Accept-Language", acceptLanguage)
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

private fun runSnifferSafe(
    targetUrl: String,
    referer: String,
    cookies: String,
    acceptLanguage: String
): List<SniffedMedia> {
    return try {
        MediaSniffer().sniffUrl(targetUrl, referer, cookies, acceptLanguage).map { item ->
            SniffedMedia(
                title = item.title,
                url = item.url,
                type = mapJavaMediaType(item.type),
                sourceTag = item.sourceTag,
                sourcePageUrl = targetUrl
            )
        }
    } catch (_: Throwable) {
        emptyList()
    }
}

private fun mapJavaMediaType(javaType: JavaSniffedMedia.MediaType): MediaKind {
    return when (javaType) {
        JavaSniffedMedia.MediaType.HLS,
        JavaSniffedMedia.MediaType.DASH -> MediaKind.STREAM
        JavaSniffedMedia.MediaType.AUDIO -> MediaKind.AUDIO
        else -> MediaKind.VIDEO
    }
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
        stackedSiteFeed?.let { target -> groupedSections.firstOrNull { it.key == target } }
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
                        Text(
                            text = media.url.take(60),
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
        if (!isSniffing) pullOffsetPx = 0f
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

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f && !isSniffing) {
                    pullOffsetPx = (pullOffsetPx + available.y * 0.55f).coerceAtMost(pullThresholdPx * 1.4f)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pullOffsetPx >= pullThresholdPx && !isSniffing) {
                    pullOffsetPx = pullThresholdPx * 0.65f
                    onRefresh()
                } else {
                    pullOffsetPx = 0f
                }
                return Velocity.Zero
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
                    modifier = Modifier.padding(start = 8.dp).size(20.dp),
                    color = AmberGold,
                    strokeWidth = 2.dp
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (groupedSections.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(vertical = 24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Button(
                    onClick = { onQuickTestUrl("https://www.nasa.gov") },
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EspressoChip,
                        contentColor = AmberGold
                    )
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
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
                items(groupedSections, key = { it.key }) { entry ->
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
                                Text("Site Feed", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(end = 6.dp)
                        ) {
                            items(siteItems, key = { it.second.url }) { pair ->
                                val media = pair.second
                                Column(
                                    modifier = Modifier
                                        .width(228.dp)
                                        .clickable { onPlayMedia(site, media) }
                                ) {
                                    MediaThumbnailBox(
                                        mediaUrl = media.url,
                                        typeLabel = media.type.name,
                                        modifier = Modifier.fillMaxWidth().height(132.dp)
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
        discoveredItems.filter { offlineDownloads.containsKey(it.second.url) }.distinctBy { it.second.url }
    }
    val queuedMedia = remember(discoveredItems.size, offlineDownloads.size) {
        discoveredItems.filter { !offlineDownloads.containsKey(it.second.url) }.distinctBy { it.second.url }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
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
            items(savedMedia, key = { "saved_${it.second.url}" }) { (site, media) ->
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
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play Offline", tint = AmberGold, modifier = Modifier.size(26.dp))
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = WarmMuted)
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
            items(queuedMedia, key = { "avail_${it.second.url}" }) { (site, media) ->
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
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play Stream", tint = WarmIvory, modifier = Modifier.size(26.dp))
                    IconButton(
                        onClick = { onDownloadMedia(site, media) },
                        modifier = Modifier.size(38.dp).clip(CircleShape).background(EspressoChip)
                    ) {
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Save Offline", tint = AmberGold)
                    }
                }
            }
        }

        if (savedMedia.isEmpty() && queuedMedia.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Menu, contentDescription = null, tint = WarmMuted, modifier = Modifier.size(40.dp))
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
    onLongPressMediaDownloaded: (String, SniffedMedia, String) -> Unit = { _, _, _ -> },
    onStatusMessage: (String) -> Unit = {}
) {
    val ctx = LocalContext.current
    var manualUrl by remember { mutableStateOf(activeWebUrl ?: currentUrlInput) }
    var browserUrl by remember { mutableStateOf(activeWebUrl ?: currentUrlInput.ifBlank { "https://www.nasa.gov" }) }
    var manualCookies by remember { mutableStateOf("") }
    var openSiteFullscreen by remember { mutableStateOf(false) }
    var goBackAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var canWebViewGoBack by remember { mutableStateOf(false) }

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

    DisposableEffect(openSiteFullscreen) {
        val activity = ctx as? ComponentActivity
        val window = activity?.window
        val controller = window?.let {
            runCatching { WindowCompat.getInsetsController(it, it.decorView) }.getOrNull()
        }
        if (openSiteFullscreen) {
            runCatching {
                controller?.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller?.hide(WindowInsetsCompat.Type.systemBars())
            }
        } else {
            runCatching { controller?.show(WindowInsetsCompat.Type.systemBars()) }
        }
        onDispose {
            runCatching { controller?.show(WindowInsetsCompat.Type.systemBars()) }
        }
    }

    BackHandler(enabled = openSiteFullscreen) {
        if (canWebViewGoBack && goBackAction != null) {
            goBackAction?.invoke()
        } else {
            openSiteFullscreen = false
        }
    }

    if (openSiteFullscreen) {
        val coroutineScope = rememberCoroutineScope()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianCanvas)
        ) {
            PersistentSiteWebViewer(
                targetUrl = browserUrl,
                onMediaIntercepted = onMediaIntercepted,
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
                        val saved = downloadAnyContentToAppStorage(ctx, host, item, storedSources)
                        if (saved != null) {
                            withContext(Dispatchers.Main) {
                                onLongPressMediaDownloaded(host, item, saved)
                            }
                        }
                    }
                },
                onWebViewReady = { goBackFn, canBack ->
                    goBackAction = goBackFn
                    canWebViewGoBack = canBack
                },
                storedSources = storedSources,
                onSaveSourceCookies = onSaveCurrentSource,
                onStatusMessage = onStatusMessage,
                modifier = Modifier.fillMaxSize()
            )

            IconButton(
                onClick = { openSiteFullscreen = false },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 14.dp, end = 14.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(EspressoCard.copy(alpha = 0.78f))
                    .border(1.dp, IslandBorder.copy(alpha = 0.7f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close Site",
                    tint = AmberGold,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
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
                                onSaveCurrentSource(normalized, manualCookies.ifBlank { null })
                                manualCookies = ""
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EspressoChip,
                            contentColor = AmberGold
                        )
                    ) {
                        Text("Save Source")
                    }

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

        items(storedSources, key = { it.url }) { profile ->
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
                    IconButton(onClick = { onDeleteSource(profile) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Remove Stored Source", tint = WarmMuted)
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
    onWebViewReady: ((() -> Unit)?, Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    storedSources: List<StoredSourceProfile> = emptyList(),
    onCookiesSaved: (String) -> Unit = {},
    onSaveSourceCookies: (String, String?) -> Unit = { _, _ -> },
    onStatusMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val currentLongPressCallback by rememberUpdatedState(onLongPressMediaDetected)
    val currentWebViewReady by rememberUpdatedState(onWebViewReady)
    val currentSaveCookies by rememberUpdatedState(onSaveSourceCookies)
    val currentStatusMessage by rememberUpdatedState(onStatusMessage)
    var canGoBackState by remember { mutableStateOf(false) }
    var lastLoadedUrl by remember { mutableStateOf("") }
    var cookieEditorVisible by remember { mutableStateOf(false) }
    var editorCookies by remember { mutableStateOf("") }

    val runtime = remember(context) {
        AppSessionHolder.getOrCreateGeckoRuntime(context)
    }

    val session = remember(runtime) {
        GeckoSession().apply {
            navigationDelegate = object : GeckoSession.NavigationDelegate {
                override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                    canGoBackState = canGoBack
                    currentWebViewReady({ session.goBack() }, canGoBack)
                }

                override fun onLocationChange(
                    session: GeckoSession,
                    url: String?,
                    perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                    hasUserGesture: Boolean
                ) {
                    if (!url.isNullOrBlank()) {
                        lastLoadedUrl = url
                    }
                }
            }

            contentDelegate = object : GeckoSession.ContentDelegate {
                override fun onContextMenu(
                    session: GeckoSession,
                    screenX: Int,
                    screenY: Int,
                    contextElement: GeckoSession.ContentDelegate.ContextElement
                ) {
                    val candidate = (contextElement.srcUri ?: contextElement.linkUri).orEmpty().trim()
                    if (candidate.isNotBlank() && isDownloadableMediaContent(candidate)) {
                        currentLongPressCallback(candidate)
                    }
                }
            }

            open(runtime)
        }
    }

    val geckoView = remember(context, session) {
        GeckoView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setSession(session)
        }
    }

    LaunchedEffect(targetUrl) {
        val normalized = normalizeUrl(targetUrl)
        if (normalized.isNotBlank() && normalized != lastLoadedUrl) {
            lastLoadedUrl = normalized
            session.loadUri(normalized)
        }
        currentWebViewReady({ session.goBack() }, canGoBackState)
    }

    DisposableEffect(session, targetUrl, storedSources) {
        onDispose {
            runCatching {
                val normalized = normalizeUrl(targetUrl)
                val liveCookies = snapshotCookiesSafe(normalized)
                if (liveCookies.isNotBlank()) {
                    currentSaveCookies(normalized, liveCookies)
                    onCookiesSaved(liveCookies)
                }
                session.close()
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = { geckoView },
            update = { view ->
                if (view.session !== session) {
                    view.setSession(session)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        val currentCookieProfile = findStoredSourceFor(storedSources, targetUrl)
        val effectiveCookies = currentCookieProfile?.cookies.orEmpty()
        val hasSavedCookies = effectiveCookies.isNotBlank()

        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = if (hasSavedCookies) "Cookies Saved" else "Cookies Empty",
                style = MaterialTheme.typography.labelSmall,
                color = if (hasSavedCookies) AmberGold else WarmMuted,
                modifier = Modifier
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .background(if (hasSavedCookies) EspressoChip.copy(alpha = 0.9f) else EspressoChip.copy(alpha = 0.5f))
                    .clip(RoundedCornerShape(8.dp))
            )
            Button(
                onClick = {
                    editorCookies = effectiveCookies
                    cookieEditorVisible = true
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EspressoChip,
                    contentColor = WarmIvory
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text("Manage Cookies")
            }
        }

        if (cookieEditorVisible) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .background(EspressoCard.copy(alpha = 0.98f))
                    .clip(RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = "Manage Cookies",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = WarmIvory
                )
                OutlinedTextField(
                    value = editorCookies,
                    onValueChange = { editorCookies = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    placeholder = { Text("Paste or edit cookies") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = EspressoChip.copy(alpha = 0.9f),
                        unfocusedContainerColor = EspressoChip.copy(alpha = 0.7f),
                        focusedBorderColor = AmberGold,
                        unfocusedBorderColor = IslandBorder,
                        focusedTextColor = WarmIvory,
                        unfocusedTextColor = WarmIvory
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val normalized = normalizeUrl(targetUrl)
                            applyCookiesSafe(normalized, editorCookies)
                            cookieEditorVisible = false
                            currentStatusMessage("Cookies applied to session")
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberGold,
                            contentColor = Color(0xFF140E04)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("Load / Apply")
                    }
                    Button(
                        onClick = {
                            val normalized = normalizeUrl(targetUrl)
                            currentSaveCookies(normalized, editorCookies.ifBlank { null })
                            cookieEditorVisible = false
                            onCookiesSaved(editorCookies)
                            currentStatusMessage("Cookies saved for ${shortHostLabel(normalized)}")
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EspressoChip,
                            contentColor = WarmIvory
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("Save")
                    }
                    Button(
                        onClick = {
                            editorCookies = ""
                            cookieEditorVisible = false
                            onCookiesSaved("")
                            currentStatusMessage("Cookies cleared")
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EspressoChip.copy(alpha = 0.6f),
                            contentColor = WarmMuted
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("Clear")
                    }
                    IconButton(
                        onClick = { cookieEditorVisible = false },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Cookie Editor",
                            tint = AmberGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        IconButton(
            onClick = { session.reload() },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(EspressoChip)
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Reload", tint = AmberGold)
        }
    }
}

@Composable
internal fun MediaThumbnailBox(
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
        modifier = modifier.clip(RoundedCornerShape(18.dp)).background(EspressoCard),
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
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = AmberGold, modifier = Modifier.size(36.dp))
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
    return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "https://$trimmed"
}

private fun cleanAndValidateUrl(url: String): String {
    val trimmed = url.trim()
        .replace("\\/", "/")
        .replace("\\u0026", "&")
        .replace(Regex("['\"\\\\<>]+$"), "")
        .trim()
    if (trimmed.isBlank()) return ""
    val lower = trimmed.lowercase()
    if (lower.startsWith("blob:") || lower.startsWith("data:")) return ""
    val path = lower.substringBefore('?').substringBefore('#')
    val nonMedia = listOf(
        ".js", ".css", ".json", ".html", ".htm", ".png", ".jpg", ".jpeg",
        ".webp", ".svg", ".gif", ".woff", ".woff2", ".ttf", ".otf", ".xml"
    )
    if (nonMedia.any { path.endsWith(it) }) return ""
    return trimmed
}

internal fun shortHostLabel(urlOrHost: String): String {
    return runCatching {
        val withScheme = if (urlOrHost.startsWith("http")) urlOrHost else "https://$urlOrHost"
        Uri.parse(withScheme).host?.removePrefix("www.") ?: urlOrHost
    }.getOrDefault(urlOrHost)
}

private fun normalizedHostKey(url: String): String {
    return runCatching {
        val withScheme = if (url.startsWith("http")) url else "https://$url"
        Uri.parse(withScheme).host?.removePrefix("www.")?.removePrefix("m.") ?: url
    }.getOrDefault(url)
}

private fun findStoredSourceFor(storedSources: List<StoredSourceProfile>, url: String): StoredSourceProfile? {
    val normalized = normalizeUrl(url)
    if (normalized.isBlank()) return null
    val hostKey = normalizedHostKey(normalized)
    return storedSources.firstOrNull { it.url == normalized || normalizedHostKey(it.url) == hostKey }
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

private fun downloadAnyContentToAppStorage(
    context: Context,
    site: String,
    media: SniffedMedia,
    storedSources: List<StoredSourceProfile> = emptyList()
): String? {
    val resolvedUrl = normalizeUrl(media.url)
    if (resolvedUrl.isBlank()) return null
    val referer = media.sourcePageUrl.ifBlank { media.url }
    val storedCookies = findStoredSourceFor(storedSources, referer)?.cookies.orEmpty()
    return downloadToAppStorage(
        context = context,
        site = site,
        media = media.copy(url = resolvedUrl),
        referer = referer,
        cookies = storedCookies,
        acceptLanguage = "en-US,en;q=0.9"
    )
}

private fun downloadToAppStorage(
    context: Context,
    site: String,
    media: SniffedMedia,
    referer: String = "",
    cookies: String = "",
    acceptLanguage: String = ""
): String? {
    return runCatching {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
        val requestBuilder = Request.Builder()
            .url(media.url)
            .header("User-Agent", DESKTOP_USER_AGENT)
        if (referer.isNotBlank()) requestBuilder.header("Referer", referer)
        if (cookies.isNotBlank()) requestBuilder.header("Cookie", cookies)
        if (acceptLanguage.isNotBlank()) requestBuilder.header("Accept-Language", acceptLanguage)

        client.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body ?: return null
            val safeName = media.title.replace(Regex("[^A-Za-z0-9._-]"), "_").take(40)
            val ext = media.url.substringBefore('?').substringAfterLast('.', "mp4").take(5)
            val outDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), shortHostLabel(site))
            if (!outDir.exists()) outDir.mkdirs()
            val outFile = File(outDir, "${safeName}_${System.currentTimeMillis()}.$ext")
            body.byteStream().use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
            }
            outFile.absolutePath
        }
    }.getOrNull()
}
private fun forceActivityOrientation(context: Context, isFullscreen: Boolean) {
    val activity = context as? ComponentActivity ?: return
    runCatching {
        activity.requestedOrientation = if (isFullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }
}