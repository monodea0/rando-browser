package com.example.universalplayer

import android.annotation.SuppressLint
import android.content.Context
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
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

enum class MediaKind {
    VIDEO,
    AUDIO,
    STREAM
}

data class SniffedMedia(
    val title: String,
    val url: String,
    val type: MediaKind = MediaKind.VIDEO,
    val sourceTag: String = "Sniffed"
)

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
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    UniversalPlayerApp()
                }
            }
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

    var selectedTab by remember { mutableIntStateOf(0) }
    var urlInput by remember { mutableStateOf("") }
    var activeWebUrl by remember { mutableStateOf<String?>(null) }
    var focusedSite by remember { mutableStateOf<String?>(null) }
    var statusText by remember { mutableStateOf("Ready to sniff or browse") }
    var isSniffing by remember { mutableStateOf(false) }

    val discoveredItems = remember { mutableStateListOf<Pair<String, SniffedMedia>>() }
    val offlineDownloads = remember { mutableStateMapOf<String, String>() }

    var activeMedia by remember { mutableStateOf<SniffedMedia?>(null) }
    var isPlayerExpanded by remember { mutableStateOf(false) }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            exoPlayer.release()
        }
    }

    LaunchedEffect(activeMedia) {
        val media = activeMedia
        if (media != null) {
            val localPath = offlineDownloads[media.url]
            val targetUri = if (localPath != null && File(localPath).exists()) {
                Uri.fromFile(File(localPath))
            } else {
                Uri.parse(media.url)
            }
            exoPlayer.setMediaItem(MediaItem.fromUri(targetUri))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        } else {
            exoPlayer.pause()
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

    fun triggerSniff(rawUrl: String) {
        val normalized = normalizeUrl(rawUrl)
        if (normalized.isBlank()) return
        urlInput = normalized
        activeWebUrl = normalized
        isSniffing = true
        statusText = "Sniffing $normalized..."

        scope.launch {
            val found: List<SniffedMedia> = withContext(Dispatchers.IO) {
                sniffAllSources(normalized)
            }
            val host = shortHostLabel(normalized)
            var addedCount = 0
            found.forEach { item: SniffedMedia ->
                if (discoveredItems.none { existing: Pair<String, SniffedMedia> -> existing.second.url == item.url }) {
                    val entryPair: Pair<String, SniffedMedia> = host to item
                    discoveredItems.add(0, entryPair)
                    addedCount++
                }
            }
            isSniffing = false
            statusText = if (addedCount > 0) {
                "Found $addedCount new item(s) on $host"
            } else {
                "Loaded $host in Browser tab (${discoveredItems.size} cached)"
            }
        }
    }

    fun downloadMediaOffline(site: String, media: SniffedMedia) {
        if (offlineDownloads.containsKey(media.url)) {
            statusText = "Already saved offline: ${media.title}"
            return
        }
        statusText = "Downloading ${media.title}..."
        scope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                downloadToAppStorage(context, site, media)
            }
            if (savedPath != null) {
                offlineDownloads[media.url] = savedPath
                statusText = "Saved offline: ${media.title}"
            } else {
                statusText = "Download failed for ${media.title}"
            }
        }
    }

    BackHandler(enabled = isPlayerExpanded) {
        isPlayerExpanded = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp,
                            start = 16.dp,
                            end = 16.dp,
                            bottom = 8.dp
                        )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = { Text("Paste site or stream URL") }
                        )
                        IconButton(
                            onClick = { triggerSniff(urlInput) },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Sniff URL",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Rounded.PlayArrow, contentDescription = "Feeds") },
                        label = { Text("Feeds") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Rounded.Search, contentDescription = "Browser") },
                        label = { Text("Browser") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Offline") },
                        label = { Text("Offline (${offlineDownloads.size})") }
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
                        focusedSite = focusedSite,
                        onToggleSiteFocus = { site ->
                            focusedSite = if (focusedSite == site) null else site
                        },
                        onPlayMedia = { media ->
                            activeMedia = media
                            isPlayerExpanded = false
                        },
                        onDownloadMedia = { site, media ->
                            downloadMediaOffline(site, media)
                        },
                        onQuickTestUrl = { sampleUrl ->
                            triggerSniff(sampleUrl)
                        }
                    )

                    1 -> PersistentSiteWebViewer(
                        targetUrl = activeWebUrl ?: "https://example.com",
                        onMediaIntercepted = { mediaUrl ->
                            val host = shortHostLabel(activeWebUrl ?: mediaUrl)
                            if (discoveredItems.none { existing: Pair<String, SniffedMedia> -> existing.second.url == mediaUrl }) {
                                val detected = SniffedMedia(
                                    title = mediaUrl.substringAfterLast('/').substringBefore('?').ifBlank { "Stream" },
                                    url = mediaUrl,
                                    type = classifyMediaKind(mediaUrl),
                                    sourceTag = "WebView Sniff"
                                )
                                val itemPair: Pair<String, SniffedMedia> = host to detected
                                discoveredItems.add(0, itemPair)
                                statusText = "Captured stream from $host"
                            }
                        }
                    )

                    2 -> OfflineDownloadsTab(
                        discoveredItems = discoveredItems,
                        offlineDownloads = offlineDownloads,
                        onPlayMedia = { media ->
                            activeMedia = media
                            isPlayerExpanded = false
                        }
                    )
                }
            }
        }

        val currentMedia = activeMedia
        if (currentMedia != null && !isPlayerExpanded) {
            MovableMiniVideoWindow(
                exoPlayer = exoPlayer,
                media = currentMedia,
                onExpand = { isPlayerExpanded = true },
                onClose = {
                    exoPlayer.stop()
                    activeMedia = null
                }
            )
        }

        if (currentMedia != null && isPlayerExpanded) {
            ExpandedBorderlessPlayer(
                exoPlayer = exoPlayer,
                media = currentMedia,
                onCollapse = { isPlayerExpanded = false },
                onClose = {
                    exoPlayer.stop()
                    activeMedia = null
                    isPlayerExpanded = false
                }
            )
        }
    }
}

private fun sniffAllSources(targetUrl: String): List<SniffedMedia> {
    val combined = LinkedHashMap<String, SniffedMedia>()

    if (isDirectMediaResource(targetUrl)) {
        val directTitle = targetUrl.substringAfterLast('/').substringBefore('?').ifBlank { "Direct Media" }
        combined[targetUrl] = SniffedMedia(
            title = directTitle,
            url = targetUrl,
            type = classifyMediaKind(targetUrl),
            sourceTag = "Direct URL"
        )
    }

    runSnifferSafe(targetUrl).forEach { item ->
        combined[item.url] = item
    }

    runCatching {
        val doc = Jsoup.connect(targetUrl)
            .userAgent(DESKTOP_USER_AGENT)
            .timeout(12_000)
            .get()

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
                    sourceTag = "HTML Tag"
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
                    sourceTag = "Page Link"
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
                sourceTag = extractedTag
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
    focusedSite: String?,
    onToggleSiteFocus: (String) -> Unit,
    onPlayMedia: (SniffedMedia) -> Unit,
    onDownloadMedia: (String, SniffedMedia) -> Unit,
    onQuickTestUrl: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            if (isSniffing) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(20.dp),
                    strokeWidth = 2.dp
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (groupedSections.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "No sniffed feeds yet",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Paste a page or direct video/stream URL above, or load a sample stream to test the mini & full-screen player.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        onQuickTestUrl("https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4")
                    }
                ) {
                    Text("Load Sample MP4")
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 204.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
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
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${siteItems.size} item(s) - $site",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { onToggleSiteFocus(site) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (focusedSite == site) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    contentColor = if (focusedSite == site) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            ) {
                                Text(
                                    text = if (focusedSite == site) "Showing Feed" else "Site Feed",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(end = 6.dp)
                        ) {
                            items(siteItems, key = { item -> item.second.url }) { pair ->
                                val media = pair.second
                                Column(
                                    modifier = Modifier
                                        .width(196.dp)
                                        .clickable { onPlayMedia(media) }
                                ) {
                                    MediaThumbnailBox(
                                        mediaUrl = media.url,
                                        typeLabel = media.type.name,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(112.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = media.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = media.sourceTag,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDownloadMedia(site, media) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = "Download Item",
                                                tint = MaterialTheme.colorScheme.primary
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
private fun OfflineDownloadsTab(
    discoveredItems: List<Pair<String, SniffedMedia>>,
    offlineDownloads: Map<String, String>,
    onPlayMedia: (SniffedMedia) -> Unit
) {
    val savedMedia = remember(discoveredItems.size, offlineDownloads.size) {
        discoveredItems
            .map { item -> item.second }
            .filter { media -> offlineDownloads.containsKey(media.url) }
            .distinctBy { media -> media.url }
    }

    if (savedMedia.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "No offline media saved yet",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(savedMedia, key = { media -> media.url }) { media ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onPlayMedia(media) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play Offline",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = media.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Saved locally",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PersistentSiteWebViewer(
    targetUrl: String,
    onMediaIntercepted: (String) -> Unit
) {
    val context = LocalContext.current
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
            webViewClient = object : WebViewClient() {
                override fun onLoadResource(view: WebView?, url: String?) {
                    super.onLoadResource(view, url)
                    if (url != null && isDirectMediaResource(url)) {
                        onMediaIntercepted(url)
                    }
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

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { webView },
            modifier = Modifier.fillMaxSize()
        )
        IconButton(
            onClick = { webView.reload() },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Reload Page")
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun MovableMiniVideoWindow(
    exoPlayer: ExoPlayer,
    media: SniffedMedia,
    onExpand: () -> Unit,
    onClose: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current

    val miniWidthDp = 220.dp
    val miniHeightDp = 124.dp

    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }
    val miniWidthPx = with(density) { miniWidthDp.toPx() }
    val miniHeightPx = with(density) { miniHeightDp.toPx() }
    val marginPx = with(density) { 12.dp.toPx() }
    val bottomSafePx = with(density) { 96.dp.toPx() }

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
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val maxX = (screenWidthPx - miniWidthPx - marginPx).coerceAtLeast(marginPx)
                    val maxY = (screenHeightPx - miniHeightPx - bottomSafePx).coerceAtLeast(marginPx)
                    offsetX = (offsetX + dragAmount.x).coerceIn(marginPx, maxX)
                    offsetY = (offsetY + dragAmount.y).coerceIn(marginPx, maxY)
                }
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .clickable { onExpand() }
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = onExpand,
                modifier = Modifier
                    .size(28.dp)
                    .background(Color.Black.copy(alpha = 0.65f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = "Expand Player",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(28.dp)
                    .background(Color.Black.copy(alpha = 0.65f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close Mini Player",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Text(
            text = media.title,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ExpandedBorderlessPlayer(
    exoPlayer: ExoPlayer,
    media: SniffedMedia,
    onCollapse: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current

    DisposableEffect(Unit) {
        val window = (context as? ComponentActivity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(
                    top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp,
                    start = 12.dp,
                    end = 12.dp
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onCollapse,
                modifier = Modifier
                    .size(40.dp)
                    .background(Color.Black.copy(alpha = 0.55f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Minimize Player",
                    tint = Color.White
                )
            }

            Text(
                text = media.title,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            )

            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(40.dp)
                    .background(Color.Black.copy(alpha = 0.55f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close Player",
                    tint = Color.White
                )
            }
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
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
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
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(32.dp)
            )
        }

        Text(
            text = typeLabel,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.7f))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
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

private fun isDirectMediaResource(url: String): Boolean {
    val clean = url.substringBefore('?').lowercase()
    return clean.endsWith(".mp4") ||
        clean.endsWith(".m3u8") ||
        clean.endsWith(".mpd") ||
        clean.endsWith(".webm") ||
        clean.endsWith(".mp3") ||
        clean.endsWith(".aac")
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