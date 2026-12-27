package com.example.universalplayer.core

import android.net.Uri
import java.util.Locale

object LinkClassifier {

    private val TIER_1_TOKENS = setOf(
        "watch", "vid", "video", "short", "shorts", "reel", "reels", "clip", "episode", "v"
    )

    private val BLOCKED_AUTH_TOKENS = setOf(
        "login", "signin", "sign-in", "signup", "sign-up", "auth", "oauth",
        "account", "accounts", "logout", "register", "password", "reset"
    )

    private val STATIC_EXTENSIONS = setOf(
        ".js", ".css", ".png", ".jpg", ".jpeg", ".webp", ".woff2", ".svg", ".ico",
        ".woff", ".ttf", ".otf", ".eot", ".map", ".xml", ".json"
    )

    private val DIRECT_MEDIA_EXTENSIONS = setOf(
        ".mp4", ".m3u8", ".mpd", ".webm", ".m4v", ".mp3", ".m4a", ".aac", ".ogg", ".wav", ".flac", ".mkv", ".mov"
    )

    private val BOOK_EXTENSIONS = setOf(
        ".epub", ".pdf", ".mobi", ".azw3", ".fb2", ".cbz", ".cbr"
    )

    private val FILE_EXTENSIONS = setOf(
        ".zip", ".rar", ".7z", ".tar", ".gz", ".apk", ".iso", ".csv", ".txt", ".doc", ".docx", ".xls", ".xlsx"
    )

    fun isStaticAsset(url: String): Boolean {
        val path = extractPath(url)
        return STATIC_EXTENSIONS.any { path.endsWith(it) }
    }

    fun isDirectMedia(url: String): Boolean {
        val path = extractPath(url)
        return DIRECT_MEDIA_EXTENSIONS.any { path.endsWith(it) }
    }

    fun isBookOrDoc(url: String): Boolean {
        val path = extractPath(url)
        return BOOK_EXTENSIONS.any { path.endsWith(it) }
    }

    fun isDownloadableFile(url: String): Boolean {
        val path = extractPath(url)
        return isDirectMedia(url) || isBookOrDoc(url) || FILE_EXTENSIONS.any { path.endsWith(it) }
    }

    fun isAuthOrAccountRoute(url: String): Boolean {
        val segments = extractSegments(url)
        return segments.any { it in BLOCKED_AUTH_TOKENS }
    }

    fun isBareRoot(url: String): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return true
        val path = uri.encodedPath.orEmpty().trim('/')
        return path.isEmpty() && uri.encodedQuery.isNullOrBlank()
    }

    fun classify(url: String, allowRootSeed: Boolean = false): LinkScore? {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase(Locale.ROOT)
        if (lower.startsWith("blob:") || lower.startsWith("data:") || lower.startsWith("javascript:")) {
            return null
        }
        if (isStaticAsset(trimmed)) return null
        if (isAuthOrAccountRoute(trimmed)) return null
        if (!allowRootSeed && isBareRoot(trimmed)) return null

        if (isDirectMedia(trimmed)) {
            return LinkScore(
                url = trimmed,
                tier = 0,
                score = 100,
                reason = "direct_media",
                lane = FeedLane.DIRECT_MEDIA
            )
        }

        val segments = extractSegments(trimmed)
        val queryKeys = extractQueryKeys(trimmed)

        val tier1Hit = segments.firstOrNull { it in TIER_1_TOKENS }
        if (tier1Hit != null) {
            val queryBonus = if (queryKeys.any { it in setOf("v", "watch", "id", "episode", "clip") }) 15 else 0
            return LinkScore(
                url = trimmed,
                tier = 1,
                score = 70 + queryBonus,
                reason = "tier1_segment:$tier1Hit",
                lane = FeedLane.PAGE_LINK
            )
        }

        val hasOpaqueId = segments.any { seg ->
            seg.length >= 6 && seg.any { it.isDigit() } && seg.all { it.isLetterOrDigit() || it == '-' || it == '_' }
        }
        val tier2Score = (if (hasOpaqueId) 35 else 20) + (if (queryKeys.isNotEmpty()) 5 else 0)

        return LinkScore(
            url = trimmed,
            tier = 2,
            score = tier2Score,
            reason = if (hasOpaqueId) "tier2_opaque_id" else "tier2_path",
            lane = FeedLane.PAGE_LINK
        )
    }

    fun rankCandidates(urls: Iterable<String>, allowRootSeed: Boolean = false): List<LinkScore> {
        return urls
            .mapNotNull { classify(it, allowRootSeed = allowRootSeed) }
            .sortedWith(
                compareBy<LinkScore> { it.tier }
                    .thenByDescending { it.score }
            )
    }

    fun normalizedHostKey(url: String): String {
        return runCatching {
            val withScheme = if (url.startsWith("://") || url.contains("://")) url else "https://$url"
            val host = Uri.parse(withScheme).host.orEmpty().lowercase(Locale.ROOT)
            host.removePrefix("www.").removePrefix("m.").removePrefix("amp.")
        }.getOrDefault(url.lowercase(Locale.ROOT))
    }

    private fun extractPath(url: String): String {
        val uri = runCatching { Uri.parse(url) }.getOrNull()
        val rawPath = uri?.path ?: url.substringBefore('?').substringBefore('#')
        return rawPath.lowercase(Locale.ROOT)
    }

    private fun extractSegments(url: String): List<String> {
        return extractPath(url)
            .split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    private fun extractQueryKeys(url: String): Set<String> {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return emptySet()
        return runCatching {
            uri.queryParameterNames.map { it.lowercase(Locale.ROOT) }.toSet()
        }.getOrDefault(emptySet())
    }
}