package com.example.universalplayer

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.universalplayer.sniffer.MediaSniffer
import com.example.universalplayer.sniffer.SniffedMedia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

private const val PREFS_NAME = "universal_player_prefs"
private const val KEY_SITES = "feed_websites_json"
private const val KEY_DOWNLOADS = "saved_downloads_json"

data class SavedDownloadItem(
    val title: String,
    val url: String,
    val typeName: String,
    val sourceSite: String,
    val localPath: String?
)

private fun normalizeUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
        trimmed
    } else {
        "https://$trimmed"
    }
}

private fun shortHostLabel(siteUrl: String): String {
    return try {
        val host = URL(normalizeUrl(siteUrl)).host.orEmpty()
        val clean = host.removePrefix("www.")
        val path = URL(normalizeUrl(siteUrl)).path.orEmpty().trim('/')
        if (path.isEmpty()) clean else "$clean/${path.substringAfterLast('/')}"
    } catch (_: Exception) {
        siteUrl
    }
}

private fun loadWebsites(context: Context): List<String> {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_SITES, null) ?: return listOf(
        "https://archive.org/details/BigBuckBunny_328",
        "https://www.nasa.gov"
    )
    return try {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val s = arr.optString(i).trim()
                if (s.isNotEmpty()) add(s)
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun saveWebsites(context: Context, sites: List<String>) {
    val arr = JSONArray()
    sites.forEach { arr.put(it) }
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_SITES, arr.toString())
        .apply()
}

private fun loadDownloads(context: Context): List<SavedDownloadItem> {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_DOWNLOADS, null) ?: return emptyList()
    return try {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    SavedDownloadItem(
                        title = obj.optString("title", "Untitled"),
                        url = obj.optString("url", ""),
                        typeName = obj.optString("typeName", "VIDEO"),
                        sourceSite = obj.optString("sourceSite", ""),
                        localPath = obj.optString("localPath").ifBlank { null }
                    )
                )
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun saveDownloads(context: Context, downloads: List<SavedDownloadItem>) {
    val arr = JSONArray()
    downloads.forEach { item ->
        arr.put(
            JSONObject().apply {
                put("title", item.title)
                put("url", item.url)
                put("typeName", item.typeName)
                put("sourceSite", item.sourceSite)
                put("localPath", item.localPath ?: "")
            }
        )
    }
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_DOWNLOADS, arr.toString())
        .apply()
}

private fun tryFetchMediaBitmap(mediaUrl: String): Bitmap? {
    if (mediaUrl.isBlank()) return null

    val localFile = File(mediaUrl)
    if (localFile.exists() && localFile.isFile) {
        BitmapFactory.decodeFile(localFile.absolutePath)?.let { return it }
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(localFile.absolutePath)
            retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
        } catch (_: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    val lower = mediaUrl.lowercase()
    val looksLikeImage = lower.contains(".jpg") || lower.contains(".jpeg") ||
        lower.contains(".png") || lower.contains(".webp") || lower.contains(".gif")

    if (looksLikeImage) {
        try {
            val conn = (URL(mediaUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 4000
                readTimeout = 5000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }
            conn.inputStream.use { stream ->
                BitmapFactory.decodeStream(stream)?.let { return it }
            }
        } catch (_: Exception) {
        }
    }

    val retriever = MediaMetadataRetriever()
    return try {
        if (mediaUrl.startsWith("http://") || mediaUrl.startsWith("https://")) {
            retriever.setDataSource(mediaUrl, mapOf("User-Agent" to "Mozilla/5.0"))
        } else {
            retriever.setDataSource(mediaUrl)
        }
        retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.frameAtTime
    } catch (_: Exception) {
        null
    } finally {
        try {
            retriever.release()
        } catch (_: Exception) {
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val sharedUrl = extractSharedUrl(intent)

        setContent {
            val warmDarkColors = darkColorScheme(
                background = Color(0xFF14110E),
                surface = Color(0xFF211B16),
                surfaceVariant = Color(0xFF2B231C),
                primary = Color(0xFFE5A93C),
                onPrimary = Color(0xFF1A1205),
                onBackground = Color(0xFFF5EFE6),
                onSurface = Color(0xFFF5EFE6),
                outline = Color(0xFF4A3F35)
            )

            MaterialTheme(colorScheme = warmDarkColors) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    UniversalPlayerApp(initialSharedUrl = sharedUrl)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (extractSharedUrl(intent) != null) {
            recreate()
        }
    }

    private fun extractSharedUrl(intent: Intent?): String? {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim() ?: return null
            val urlRegex = Regex("https?://\\S+")
            return urlRegex.find(text)?.value ?: text
        }
        return null
    }
}

@Composable
fun UniversalPlayerApp(initialSharedUrl: String?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sniffer = remember { MediaSniffer() }

    // 0 = Downloads, 1 = Feeds, 2 = Settings
    var selectedTab by remember { mutableIntStateOf(1) }

    var websites by remember { mutableStateOf(loadWebsites(context)) }
    var newSiteInput by remember { mutableStateOf("") }

    var feedItems by remember { mutableStateOf<List<Pair<String, SniffedMedia>>>(emptyList()) }
    var focusedSite by remember { mutableStateOf<String?>(null) }
    var downloadSearch by remember { mutableStateOf("") }
    var downloads by remember { mutableStateOf(loadDownloads(context)) }

    var webViewerUrl by remember { mutableStateOf<String?>(null) }

    var activeTitle by remember { mutableStateOf<String?>(null) }
    var activeUri by remember { mutableStateOf<String?>(null) }
    var isPlayerExpanded by remember { mutableStateOf(false) }
    var isSniffing by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Ready to sniff site feeds.") }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build()
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                // Keep listener attached for future playback state hooks
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    fun playUri(title: String, uri: String, expandImmediately: Boolean = false) {
        activeTitle = title
        activeUri = uri
        isPlayerExpanded = expandImmediately
        exoPlayer.setMediaItem(MediaItem.fromUri(uri))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    fun stopPlayer() {
        exoPlayer.stop()
        activeUri = null
        activeTitle = null
        isPlayerExpanded = false
    }

    fun registerAndSniffSite(rawUrl: String, switchToFeeds: Boolean = true) {
        val normalized = normalizeUrl(rawUrl)
        if (normalized.isEmpty()) return
        val updated = (listOf(normalized) + websites).distinct()
        websites = updated
        saveWebsites(context, updated)
        focusedSite = normalized

        scope.launch {
            isSniffing = true
            if (switchToFeeds) selectedTab = 1
            statusText = "Sniffing ${shortHostLabel(normalized)}..."
            try {
                val found = withContext(Dispatchers.IO) { sniffer.sniffUrl(normalized) }
                val existingByUrl = feedItems.associateBy { it.second.url }.toMutableMap()
                for (media in found) {
                    existingByUrl[media.url] = normalized to media
                }
                feedItems = existingByUrl.values.toList()
                statusText = if (found.isEmpty()) {
                    "No playable streams found on ${shortHostLabel(normalized)}."
                } else {
                    "Sniffed ${found.size} item(s) from ${shortHostLabel(normalized)}."
                }
            } catch (_: Exception) {
                statusText = "Could not sniff ${shortHostLabel(normalized)}."
            } finally {
                isSniffing = false
            }
        }
    }

    fun sniffWebsites(sitesToSniff: List<String>, switchToFeeds: Boolean = false) {
        val cleanSites = sitesToSniff.map { normalizeUrl(it) }.filter { it.isNotEmpty() }.distinct()
        if (cleanSites.isEmpty()) {
            statusText = "Add at least one website in Settings first."
            return
        }
        if (switchToFeeds) {
            selectedTab = 1
        }
        isSniffing = true
        statusText = "Sniffing ${cleanSites.size} site(s)..."

        scope.launch {
            val aggregated = mutableListOf<Pair<String, SniffedMedia>>()
            val seenUrls = linkedSetOf<String>()
            var errors = 0

            for (site in cleanSites) {
                try {
                    val found = withContext(Dispatchers.IO) { sniffer.sniffUrl(site) }
                    for (media in found) {
                        if (seenUrls.add(media.url)) {
                            aggregated.add(site to media)
                        }
                    }
                } catch (_: Exception) {
                    errors++
                }
            }

            feedItems = aggregated
            isSniffing = false
            statusText = if (aggregated.isEmpty()) {
                "No playable streams found across ${cleanSites.size} site(s)."
            } else {
                val errNote = if (errors > 0) " ($errors site error(s))" else ""
                "Feed updated: ${aggregated.size} item(s) from ${cleanSites.size} site(s)$errNote"
            }
        }
    }

    fun queueDownload(site: String, media: SniffedMedia) {
        if (downloads.any { it.url == media.url }) {
            statusText = "Already in Downloads: ${media.title}"
            return
        }
        val initialEntry = SavedDownloadItem(
            title = media.title,
            url = media.url,
            typeName = media.type.name,
            sourceSite = site,
            localPath = null
        )
        val updatedList = listOf(initialEntry) + downloads
        downloads = updatedList
        saveDownloads(context, updatedList)
        statusText = "Downloading: ${media.title}..."

        scope.launch {
            val savedFilePath = withContext(Dispatchers.IO) {
                try {
                    val dir = File(context.filesDir, "downloads").apply { mkdirs() }
                    val safeName = media.title.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(40)
                    val ext = when (media.type) {
                        SniffedMedia.MediaType.HLS -> ".m3u8"
                        SniffedMedia.MediaType.DASH -> ".mpd"
                        SniffedMedia.MediaType.AUDIO -> ".mp3"
                        else -> ".mp4"
                    }
                    val outFile = File(dir, "${safeName}_${System.currentTimeMillis()}$ext")
                    URL(media.url).openStream().use { input ->
                        FileOutputStream(outFile).use { output ->
                            val buffer = ByteArray(8192)
                            var read: Int
                            while (input.read(buffer).also { read = it } != -1) {
                                output.write(buffer, 0, read)
                            }
                        }
                    }
                    outFile.absolutePath
                } catch (_: Exception) {
                    null
                }
            }

            val finalized = downloads.map {
                if (it.url == media.url) it.copy(localPath = savedFilePath) else it
            }
            downloads = finalized
            saveDownloads(context, finalized)
            statusText = if (savedFilePath != null) {
                "Downloaded offline: ${media.title}"
            } else {
                "Saved stream link to Downloads: ${media.title}"
            }
        }
    }

    LaunchedEffect(initialSharedUrl) {
        val shared = normalizeUrl(initialSharedUrl ?: "")
        if (shared.isNotEmpty()) {
            registerAndSniffSite(shared, switchToFeeds = true)
        } else if (websites.isNotEmpty() && feedItems.isEmpty()) {
            sniffWebsites(websites, switchToFeeds = false)
        }
    }

    val filteredFeed = remember(feedItems, focusedSite) {
        if (focusedSite == null) feedItems else feedItems.filter { it.first == focusedSite }
    }

    val groupedFeedSections = remember(filteredFeed) {
        filteredFeed.groupBy { it.first }.entries.toList()
    }

    val filteredDownloads = remember(downloads, downloadSearch) {
        val q = downloadSearch.trim().lowercase()
        if (q.isEmpty()) {
            downloads
        } else {
            downloads.filter { item ->
                item.title.lowercase().contains(q) ||
                    item.url.lowercase().contains(q) ||
                    item.typeName.lowercase().contains(q) ||
                    item.sourceSite.lowercase().contains(q)
            }
        }
    }

    val showTopExpandedPlayer = activeUri != null && isPlayerExpanded

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (showTopExpandedPlayer) {
                ExpandedBorderlessPlayer(
                    title = activeTitle ?: "Stream",
                    exoPlayer = exoPlayer,
                    onMinimize = { isPlayerExpanded = false },
                    onClose = { stopPlayer() }
                )
                Spacer(modifier = Modifier.height(8.dp))
            } else {
                ScreenHeader(
                    selectedTab = selectedTab,
                    focusedSite = focusedSite,
                    isSniffing = isSniffing,
                    onClearFocusedSite = { focusedSite = null },
                    onRefreshFeeds = { sniffWebsites(websites, switchToFeeds = false) },
                    onOpenWebViewer = {
                        webViewerUrl = focusedSite ?: websites.firstOrNull() ?: "https://www.nasa.gov"
                    }
                )
            }

            when (selectedTab) {
                0 -> {
                    DownloadsTabContent(
                        downloads = filteredDownloads,
                        searchQuery = downloadSearch,
                        onSearchChange = { downloadSearch = it },
                        onPlayItem = { title, target -> playUri(title, target, expandImmediately = false) },
                        onDeleteItem = { targetUrl ->
                            val updated = downloads.filterNot { it.url == targetUrl }
                            downloads = updated
                            saveDownloads(context, updated)
                        }
                    )
                }

                1 -> {
                    FeedsTabContent(
                        statusText = statusText,
                        isSniffing = isSniffing,
                        groupedSections = groupedFeedSections,
                        focusedSite = focusedSite,
                        onToggleSiteFocus = { site ->
                            focusedSite = if (focusedSite == site) null else site
                        },
                        onPlayMedia = { media ->
                            playUri(media.title, media.url, expandImmediately = false)
                        },
                        onDownloadMedia = { site, media ->
                            queueDownload(site, media)
                        }
                    )
                }

                else -> {
                    SettingsTabContent(
                        websites = websites,
                        newSiteInput = newSiteInput,
                        isSniffing = isSniffing,
                        onNewSiteInputChange = { newSiteInput = it },
                        onAddSite = {
                            val normalized = normalizeUrl(newSiteInput)
                            if (normalized.isNotEmpty() && !websites.contains(normalized)) {
                                val updated = websites + normalized
                                websites = updated
                                saveWebsites(context, updated)
                                newSiteInput = ""
                                sniffWebsites(listOf(normalized), switchToFeeds = false)
                            }
                        },
                        onSniffAll = { sniffWebsites(websites, switchToFeeds = true) },
                        onOpenWebViewer = { site -> webViewerUrl = site },
                        onSelectSiteFeed = { site ->
                            focusedSite = site
                            selectedTab = 1
                        },
                        onDeleteSite = { site ->
                            val updated = websites.filterNot { it == site }
                            websites = updated
                            saveWebsites(context, updated)
                            if (focusedSite == site) focusedSite = null
                        }
                    )
                }
            }
        }

        if (activeUri != null && !isPlayerExpanded) {
            MovableMiniVideoWindow(
                exoPlayer = exoPlayer,
                onExpand = { isPlayerExpanded = true },
                onClose = { stopPlayer() }
            )
        }

        FloatingNavIsland(
            selectedTab = selectedTab,
            onSelectTab = { selectedTab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 10.dp)
        )

        val currentWebUrl = webViewerUrl
        if (currentWebUrl != null) {
            PersistentSiteWebViewer(
                initialUrl = currentWebUrl,
                onClose = { webViewerUrl = null },
                onSniffPageUrl = { pageUrl ->
                    webViewerUrl = null
                    registerAndSniffSite(pageUrl, switchToFeeds = true)
                }
            )
        }
    }
}

@Composable
private fun ExpandedBorderlessPlayer(
    title: String,
    exoPlayer: ExoPlayer,
    onMinimize: () -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(276.dp)
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                }
            },
            update = { view ->
                view.player = exoPlayer
            },
            modifier = Modifier.fillMaxSize()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0x99000000), Color.Transparent)
                    )
                )
                .padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onMinimize,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Minimize Player",
                    tint = Color.White
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.size(34.dp)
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
private fun ScreenHeader(
    selectedTab: Int,
    focusedSite: String?,
    isSniffing: Boolean,
    onClearFocusedSite: () -> Unit,
    onRefreshFeeds: () -> Unit,
    onOpenWebViewer: () -> Unit
) {
    val sectionTitle = when (selectedTab) {
        0 -> "Downloads"
        1 -> if (focusedSite != null) "Feed • ${shortHostLabel(focusedSite)}" else "Feeds"
        else -> "Settings"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = sectionTitle,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selectedTab == 1) {
            if (focusedSite != null) {
                OutlinedButton(
                    onClick = onClearFocusedSite,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    Text("All Sites", style = MaterialTheme.typography.labelMedium)
                }
            }
            IconButton(
                onClick = onOpenWebViewer
            ) {
                Icon(
                    imageVector = Icons.Rounded.Language,
                    contentDescription = "Open WebViewer",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = onRefreshFeeds,
                enabled = !isSniffing
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Refresh Feeds",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun DownloadsTabContent(
    downloads: List<SavedDownloadItem>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onPlayItem: (String, String) -> Unit,
    onDeleteItem: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Search downloads") },
            singleLine = true
        )
        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 196.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (downloads.isEmpty()) {
                item {
                    Text(
                        text = "No downloads yet. Tap the download icon on any item in Feeds.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            } else {
                items(downloads, key = { it.url }) { item ->
                    val localFile = item.localPath?.let { File(it) }
                    val playbackTarget = if (localFile != null && localFile.exists()) {
                        localFile.absolutePath
                    } else {
                        item.url
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPlayItem(item.title, playbackTarget) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MediaThumbnailBox(
                            mediaUrl = playbackTarget,
                            typeLabel = item.typeName,
                            modifier = Modifier.size(width = 88.dp, height = 56.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (item.localPath != null) "Offline file ready" else "Stream saved",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { onDeleteItem(item.url) }) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Remove Download"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedsTabContent(
    statusText: String,
    isSniffing: Boolean,
    groupedSections: List>>>,
    focusedSite: String?,
    onToggleSiteFocus: (String) -> Unit,
    onPlayMedia: (SniffedMedia) -> Unit,
    onDownloadMedia: (String, SniffedMedia) -> Unit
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

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 204.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            items(groupedSections, key = { it.key }) { (site, siteItems) ->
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
                                text = "${siteItems.size} item(s) • $site",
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
                        items(siteItems, key = { it.second.url }) { (_, media) ->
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

@Composable
private fun SettingsTabContent(
    websites: List<String>,
    newSiteInput: String,
    isSniffing: Boolean,
    onNewSiteInputChange: (String) -> Unit,
    onAddSite: () -> Unit,
    onSniffAll: () -> Unit,
    onOpenWebViewer: (String) -> Unit,
    onSelectSiteFeed: (String) -> Unit,
    onDeleteSite: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Website Feed Menu",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Add URLs or open the built-in WebViewer to log in / clear captchas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newSiteInput,
                        onValueChange = onNewSiteInputChange,
                        modifier = Modifier.weight(1f),
                        label = { Text("https://example.com") },
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onAddSite,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onSniffAll,
                        modifier = Modifier.weight(1f),
                        enabled = !isSniffing && websites.isNotEmpty()
                    ) {
                        Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isSniffing) "Sniffing..." else "Sniff All")
                    }
                    OutlinedButton(
                        onClick = { onOpenWebViewer(websites.firstOrNull() ?: "https://www.nasa.gov") }
                    ) {
                        Icon(imageVector = Icons.Rounded.Language, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("WebViewer")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 196.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(websites, key = { it }) { site ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectSiteFeed(site) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = site,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onOpenWebViewer(site) }) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = "Login / View Site in WebViewer",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { onDeleteSite(site) }) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Delete Site"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MovableMiniVideoWindow(
    exoPlayer: ExoPlayer,
    onExpand: () -> Unit,
    onClose: () -> Unit
) {
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(-130f) }

    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .size(width = 188.dp, height = 112.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    offsetX += dragAmount.x
                    offsetY += dragAmount.y
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onExpand() })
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
            update = { view ->
                view.player = exoPlayer
            },
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(26.dp)
                .clip(CircleShape)
                .background(Color(0x99000000))
                .clickable { onClose() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close Player",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PersistentSiteWebViewer(
    initialUrl: String,
    onClose: () -> Unit,
    onSniffPageUrl: (String) -> Unit
) {
    var addressInput by remember(initialUrl) { mutableStateOf(initialUrl) }
    var currentLoadedUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = addressInput,
                    onValueChange = { addressInput = it },
                    modifier = Modifier.weight(1f),
                    label = { Text("Site URL (log in / captcha)") },
                    singleLine = true
                )
                Spacer(modifier = Modifier.width(6.dp))
                IconButton(
                    onClick = {
                        val target = normalizeUrl(addressInput)
                        if (target.isNotEmpty()) {
                            currentLoadedUrl = target
                            webViewRef?.loadUrl(target)
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Go to URL",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close WebViewer"
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            val cookieManager = CookieManager.getInstance()
                            cookieManager.setAcceptCookie(true)
                            cookieManager.setAcceptThirdPartyCookies(this, true)
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    val loaded = url.orEmpty()
                                    if (loaded.isNotEmpty()) {
                                        currentLoadedUrl = loaded
                                        addressInput = loaded
                                    }
                                    cookieManager.flush()
                                }
                            }
                            loadUrl(initialUrl)
                            webViewRef = this
                        }
                    },
                    onRelease = { view ->
                        CookieManager.getInstance().flush()
                        view.destroy()
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = {
                    val urlToSniff = webViewRef?.url ?: currentLoadedUrl
                    CookieManager.getInstance().flush()
                    onSniffPageUrl(urlToSniff)
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Use & Sniff Current Page")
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
    var bitmap by remember(mediaUrl) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(mediaUrl) {
        bitmap = withContext(Dispatchers.IO) { tryFetchMediaBitmap(mediaUrl) }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF2B2219), Color(0xFF17130F))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = typeLabel,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color(0xFFE5A93C).copy(alpha = 0.85f),
                modifier = Modifier.size(28.dp)
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp)
                .clip(CircleShape)
                .background(Color(0xB814110E))
                .padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
            Text(
                text = typeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFE5A93C),
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun FloatingNavIsland(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(36.dp),
        color = Color(0xFF2B2219).copy(alpha = 0.96f),
        border = BorderStroke(1.dp, Color(0xFF4F4031)),
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavIslandSlot(
                selected = selectedTab == 0,
                onClick = { onSelectTab(0) },
                contentDescription = "Downloads"
            ) { tint ->
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Downloads",
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }

            NavIslandSlot(
                selected = selectedTab == 1,
                onClick = { onSelectTab(1) },
                contentDescription = "Feeds"
            ) { tint ->
                Icon(
                    imageVector = Icons.Rounded.List,
                    contentDescription = "Feeds",
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }

            NavIslandSlot(
                selected = selectedTab == 2,
                onClick = { onSelectTab(2) },
                contentDescription = "Settings"
            ) { tint ->
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun NavIslandSlot(
    selected: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    icon: @Composable (Color) -> Unit
) {
    val bgColor = if (selected) Color(0xFFE5A93C) else Color.Transparent
    val iconTint = if (selected) Color(0xFF1A1205) else Color(0xFFE6DDD2)

    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        icon(iconTint)
    }
}
