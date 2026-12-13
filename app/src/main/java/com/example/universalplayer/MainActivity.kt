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

private val WikiBgDark = Color(0xFF120F0C)
private val WikiSurfaceWarm = Color(0xFF1E1915)
private val WikiIslandWarm = Color(0xFF241E19)
private val WikiGoldAccent = Color(0xFFD9A657)
private val WikiGoldPillBg = Color(0xFF473620)
private val WikiTextPrimary = Color(0xFFF3ECE2)
private val WikiTextMuted = Color(0xFFB8ACA0)

private val WikiDarkColorScheme = darkColorScheme(
    primary = WikiGoldAccent,
    onPrimary = Color(0xFF1A1207),
    primaryContainer = WikiGoldPillBg,
    onPrimaryContainer = WikiGoldAccent,
    secondary = WikiGoldAccent,
    onSecondary = Color(0xFF1A1207),
    background = WikiBgDark,
    onBackground = WikiTextPrimary,
    surface = WikiBgDark,
    onSurface = WikiTextPrimary,
    surfaceVariant = WikiSurfaceWarm,
    onSurfaceVariant = WikiTextMuted
)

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
            MaterialTheme(colorScheme = WikiDarkColorScheme) {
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
                "Loaded $host (${discoveredItems.size} total cached)"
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

    BackHandler(enabled = isPlayerExpanded) {
        isPlayerExpanded = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WikiBgDark)
    ) {
        Scaffold(
            containerColor = WikiBgDark,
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
                            shape = RoundedCornerShape(16.dp),
                            placeholder = { Text("Paste site or stream URL") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = WikiSurfaceWarm,
                                unfocusedContainerColor = WikiSurfaceWarm,
                                focusedBorderColor = WikiGoldAccent,
                                unfocusedBorderColor = Color(0xFF3A3026),
                                focusedTextColor = WikiTextPrimary,
                                unfocusedTextColor = WikiTextPrimary,
                                focusedPlaceholderColor = WikiTextMuted,
                                unfocusedPlaceholderColor = WikiTextMuted
                            )
                        )
                        IconButton(
                            onClick = { triggerSniff(urlInput) },
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(WikiGoldAccent)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Sniff URL",
                                tint = Color(0xFF1A1207)
                            )
                        }
                    }
                }
            },
            bottomBar = {
                FloatingThickIslandNavBar(
                    selectedTab = selectedTab,
                    offlineCount = offlineDownloads.size,
                    onSelectTab = { selectedTab = it }
                )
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

@Composable
private fun FloatingThickIslandNavBar(
    selectedTab: Int,
    offlineCount: Int,
    onSelectTab: (Int) -> Unit
) {
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 24.dp,
                end = 24.dp,
                bottom = navBottomPadding + 14.dp,
                top = 6.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp),
            shape = RoundedCornerShape(34.dp),
            color = WikiIslandWarm,
            tonalElevation = 4.dp,
            shadowElevation = 10.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val tabs = listOf(
                    Triple(0, Icons.Rounded.PlayArrow, "Feeds"),
                    Triple(1, Icons.Rounded.Search, "Browser"),
                    Triple(2, Icons.Rounded.KeyboardArrowDown, "Offline ($offlineCount)")
                )

                tabs.forEach { tabItem ->
                    val index = tabItem.first
                    val iconVector = tabItem.second
                    val labelText = tabItem.third
                    val isSelected = selectedTab == index

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .clickable { onSelectTab(index) }
                            .padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .height(34.dp)
                                .clip(RoundedCornerShape(17.dp))
                                .background(
                                    if (isSelected) WikiGoldPillBg else Color.Transparent
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconVector,
                                contentDescription = labelText,
                                tint = if (isSelected) WikiGoldAccent else WikiTextMuted,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = labelText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) WikiTextPrimary else WikiTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun sniffAllSources(targetUrl: String): List<SniffedMedia> {
    val combined = LinkedHashMap<String, SniffedMedia>()

    if (isDirectMediaResource(targetUrl)) {
        val directTitle = targetUrl.substringAfterLast('/').substringBefore('?').ifBlank { "Media" }
        combined[targetUrl] = SniffedMedia(
            title = directTitle,
            url = targetUrl,
            type = classifyMediaKind(targetUrl),
            sourceTag = ""
        )
    }

    runSnifferSafe(targetUrl).forEach { item ->
        combined[item.url] = item.copy(sourceTag = "")
    }

    runCatching {
        val doc = Jsoup.connect(targetUrl)
            .userAgent(DESKTOP_USER_AGENT)
            .timeout(12_000)
            .get()

        doc.select("video, audio, source, track").forEach { el ->
            val src = el.absUrl("src").ifBlank { el.attr("src") }
            if (src.isNotBlank() && isDirectMediaResource(src)) {
                val fallbackName = src.substringAfterLast('/').substringBefore('?').ifBlank { "Media" }
                combined[src] = SniffedMedia(
                    title = fallbackName,
                    url = src,
                    type = classifyMediaKind(src),
                    sourceTag = ""
                )
            }
        }

        doc.select("a[href]").forEach { link ->
            val href = link.absUrl("href").ifBlank { link.attr("href") }
            if (href.isNotBlank() && isDirectMediaResource(href)) {
                val fallbackName = href.substringAfterLast('/').substringBefore('?').ifBlank { "Stream" }
                combined[href] = SniffedMedia(
                    title = fallbackName,
                    url = href,
                    type = classifyMediaKind(href),
                    sourceTag = ""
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
            val fallbackName = extractedUrl.substringAfterLast('/').substringBefore('?').ifBlank { "Media" }
            SniffedMedia(
                title = fallbackName,
                url = extractedUrl,
                type = classifyMediaKind(extractedUrl),
                sourceTag = ""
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
                color = WikiTextMuted,
                modifier = Modifier.weight(1f)
            )
            if (isSniffing) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(20.dp),
                    color = WikiGoldAccent,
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
                Button(
                    onClick = {
                        onQuickTestUrl("https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4")
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WikiGoldPillBg,
                        contentColor = WikiGoldAccent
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
                contentPadding = PaddingValues(bottom = 220.dp),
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
                            Text(
                                text = shortHostLabel(site),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = WikiTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { onToggleSiteFocus(site) },
                                shape = RoundedCornerShape(18.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (focusedSite == site) WikiGoldAccent else WikiSurfaceWarm,
                                    contentColor = if (focusedSite == site) Color(0xFF1A1207) else WikiGoldAccent
                                )
                            ) {
                                Text(
                                    text = if (focusedSite == site) "Focused" else "Site",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(end = 6.dp)
                        ) {
                            items(siteItems, key = { item -> item.second.url }) { pair ->
                                val media = pair.second
                                Column(
                                    modifier = Modifier
                                        .width(204.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(WikiSurfaceWarm)
                                        .clickable { onPlayMedia(media) }
                                        .padding(8.dp)
                                ) {
                                    MediaThumbnailBox(
                                        mediaUrl = media.url,
                                        typeLabel = media.type.name,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(114.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { onDownloadMedia(site, media) },
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(WikiGoldPillBg)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = "Download",
                                                tint = WikiGoldAccent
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
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = WikiTextMuted,
                modifier = Modifier.size(36.dp)
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 220.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(savedMedia, key = { media -> media.url }) { media ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(WikiSurfaceWarm)
                        .clickable { onPlayMedia(media) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(WikiGoldPillBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play",
                            tint = WikiGoldAccent
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = WikiGoldAccent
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
                .padding(end = 24.dp, bottom = 116.dp)
                .size(46.dp)
                .clip(CircleShape)
                .background(WikiGoldPillBg)
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Reload",
                tint = WikiGoldAccent
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun MovableMiniVideoWindow(
    exoPlayer: ExoPlayer,
    onExpand: () -> Unit,
    onClose: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current

    val miniWidthDp = 224.dp
    val miniHeightDp = 128.dp

    val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }
    val miniWidthPx = with(density) { miniWidthDp.toPx() }
    val miniHeightPx = with(density) { miniHeightDp.toPx() }
    val marginPx = with(density) { 14.dp.toPx() }
    val bottomSafePx = with(density) { 118.dp.toPx() }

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
            .clip(RoundedCornerShape(20.dp))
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
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = onExpand,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(WikiIslandWarm.copy(alpha = 0.85f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = "Expand",
                    tint = WikiGoldAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(WikiIslandWarm.copy(alpha = 0.85f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = WikiTextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ExpandedBorderlessPlayer(
    exoPlayer: ExoPlayer,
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
                    top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 10.dp,
                    start = 14.dp,
                    end = 14.dp
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onCollapse,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(WikiIslandWarm.copy(alpha = 0.85f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Minimize",
                    tint = WikiGoldAccent
                )
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(WikiIslandWarm.copy(alpha = 0.85f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = WikiTextPrimary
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
            .clip(RoundedCornerShape(14.dp))
            .background(WikiIslandWarm),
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
                tint = WikiGoldAccent,
                modifier = Modifier.size(34.dp)
            )
        }

        Text(
            text = typeLabel,
            style = MaterialTheme.typography.labelSmall,
            color = WikiGoldAccent,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(WikiBgDark.copy(alpha = 0.82f))
                .padding(horizontal = 7.dp, vertical = 2.dp)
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