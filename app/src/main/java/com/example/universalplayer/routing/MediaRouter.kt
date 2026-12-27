package com.example.universalplayer.routing

import com.example.universalplayer.core.FeedLane
import com.example.universalplayer.core.LinkClassifier
import com.example.universalplayer.core.TargetMode

enum class RouteDestination {
    VIDEO_PLAYER,
    AUDIO_QUEUE,
    BOOK_READER,
    FILE_MANAGER,
    PAGE_BROWSER
}

data class RoutableItem(
    val id: String,
    val title: String,
    val url: String,
    val sourcePageUrl: String = "",
    val mimeType: String? = null,
    val isPageLinkOnly: Boolean = false
)

object MediaRouter {

    fun resolveLane(item: RoutableItem): FeedLane {
        if (item.isPageLinkOnly) return FeedLane.PAGE_LINK
        val mime = item.mimeType?.lowercase().orEmpty()
        if (mime.startsWith("video/") || mime.startsWith("audio/") ||
            mime.contains("mpegurl") || mime.contains("dash+xml")
        ) {
            return FeedLane.DIRECT_MEDIA
        }
        return if (LinkClassifier.isDirectMedia(item.url)) {
            FeedLane.DIRECT_MEDIA
        } else {
            FeedLane.PAGE_LINK
        }
    }

    fun route(item: RoutableItem): RouteDestination {
        val lane = resolveLane(item)
        if (lane == FeedLane.PAGE_LINK) {
            return RouteDestination.PAGE_BROWSER
        }
        val mime = item.mimeType?.lowercase().orEmpty()
        val lowerUrl = item.url.lowercase()

        return when {
            mime.startsWith("audio/") || lowerUrl.substringBefore('?').endsWith(".mp3") ||
                lowerUrl.substringBefore('?').endsWith(".m4a") || lowerUrl.substringBefore('?').endsWith(".aac") ||
                lowerUrl.substringBefore('?').endsWith(".ogg") || lowerUrl.substringBefore('?').endsWith(".wav") ||
                lowerUrl.substringBefore('?').endsWith(".flac") -> RouteDestination.AUDIO_QUEUE

            mime.contains("epub") || mime.contains("pdf") || LinkClassifier.isBookOrDoc(item.url) ->
                RouteDestination.BOOK_READER

            mime.startsWith("video/") || lowerUrl.contains(".m3u8") || lowerUrl.contains(".mpd") ||
                lowerUrl.substringBefore('?').endsWith(".mp4") || lowerUrl.substringBefore('?').endsWith(".webm") ||
                lowerUrl.substringBefore('?').endsWith(".mkv") || lowerUrl.substringBefore('?').endsWith(".mov") ->
                RouteDestination.VIDEO_PLAYER

            else -> RouteDestination.FILE_MANAGER
        }
    }

    fun matchesTargetMode(item: RoutableItem, mode: TargetMode): Boolean {
        if (mode == TargetMode.AUTO) return true
        val dest = route(item)
        return when (mode) {
            TargetMode.AUTO -> true
            TargetMode.VIDEO -> dest == RouteDestination.VIDEO_PLAYER
            TargetMode.AUDIO -> dest == RouteDestination.AUDIO_QUEUE
            TargetMode.BOOKS -> dest == RouteDestination.BOOK_READER
            TargetMode.FILES -> dest == RouteDestination.FILE_MANAGER || dest == RouteDestination.AUDIO_QUEUE
        }
    }
}