package com.example.universalplayer

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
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
import java.net.URL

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

private fun loadWebsites(context: Context): List<String> {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val raw = prefs.getString(KEY_SITES, null) ?: return listOf(
        "https://archive.org/details/BigBuckBunny_328"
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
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
    var feedSearch by remember { mutableStateOf("") }
    var downloadSearch by remember { mutableStateOf("") }
    var downloads by remember { mutableStateOf(loadDownloads(context)) }

    var activeTitle by remember { mutableStateOf<String?>(null) }
    var activeUri by remember { mutableStateOf<String?>(null) }
    var isSniffing by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Ready to sniff site feeds.") }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build()
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer.release()
        }
    }

    fun playUri(title: String, uri: String) {
        activeTitle = title
        activeUri = uri
        exoPlayer.setMediaItem(MediaItem.fromUri(uri))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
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
            val merged = (listOf(shared) + websites).distinct()
            websites = merged
            saveWebsites(context, merged)
            sniffWebsites(merged, switchToFeeds = true)
        } else if (websites.isNotEmpty() && feedItems.isEmpty()) {
            sniffWebsites(websites, switchToFeeds = false)
        }
    }

    val filteredFeed = remember(feedItems, feedSearch) {
        val q = feedSearch.trim().lowercase()
        if (q.isEmpty()) {
            feedItems
        } else {
            feedItems.filter { (site, media) ->
                media.title.lowercase().contains(q) ||
                    media.url.lowercase().contains(q) ||
                    media.type.name.lowercase().contains(q) ||
                    site.lowercase().contains(q)
            }
        }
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

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            val sectionTitle = when (selectedTab) {
                0 -> "Downloads"
                1 -> "Feeds"
                else -> "Settings"
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = sectionTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                if (selectedTab == 1) {
                    IconButton(
                        onClick = { sniffWebsites(websites, switchToFeeds = false) },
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

            if (activeUri != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(
                            text = "Playing: ${activeTitle ?: "Stream"}",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = exoPlayer
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (selectedTab) {
                0 -> {
                    OutlinedTextField(
                        value = downloadSearch,
                        onValueChange = { downloadSearch = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Search downloads") },
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (filteredDownloads.isEmpty()) {
                            item {
                                Text(
                                    text = "No downloads yet. Tap the download icon on any item in Feeds.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                    modifier = Modifier.padding(top = 12.dp)
                                )
                            }
                        } else {
                            items(filteredDownloads, key = { it.url }) { item ->
                                val localFile = item.localPath?.let { File(it) }
                                val playbackTarget = if (localFile != null && localFile.exists()) {
                                    localFile.absolutePath
                                } else {
                                    item.url
                                }
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { playUri(item.title, playbackTarget) },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "[${item.typeName}] ${item.title}",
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
                                        IconButton(
                                            onClick = {
                                                val updated = downloads.filterNot { it.url == item.url }
                                                downloads = updated
                                                saveDownloads(context, updated)
                                            }
                                        ) {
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

                1 -> {
                    OutlinedTextField(
                        value = feedSearch,
                        onValueChange = { feedSearch = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Search sniffed feed") },
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(8.dp))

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

                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredFeed, key = { it.second.url }) { (site, media) ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { playUri(media.title, media.url) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "[${media.type.name}] ${media.title}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = media.url,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Site: $site • ${media.sourceTag}",
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    IconButton(onClick = { queueDownload(site, media) }) {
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

                else -> {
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
                                text = "Add website URLs to sniff and turn into feed items.",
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
                                    onValueChange = { newSiteInput = it },
                                    modifier = Modifier.weight(1f),
                                    label = { Text("https://example.com") },
                                    singleLine = true
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        val normalized = normalizeUrl(newSiteInput)
                                        if (normalized.isNotEmpty() && !websites.contains(normalized)) {
                                            val updated = websites + normalized
                                            websites = updated
                                            saveWebsites(context, updated)
                                            newSiteInput = ""
                                            sniffWebsites(listOf(normalized), switchToFeeds = false)
                                        }
                                    },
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

                            Button(
                                onClick = { sniffWebsites(websites, switchToFeeds = true) },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !isSniffing && websites.isNotEmpty()
                            ) {
                                Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isSniffing) "Sniffing Feeds..." : "Sniff All Websites Into Feed")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(websites, key = { it }) { site ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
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
                                    IconButton(
                                        onClick = {
                                            val updated = websites.filterNot { it == site }
                                            websites = updated
                                            saveWebsites(context, updated)
                                        }
                                    ) {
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
        }

        // Iconic floating rounded bottom island
        FloatingNavIsland(
            selectedTab = selectedTab,
            onSelectTab = { selectedTab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 14.dp)
        )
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
