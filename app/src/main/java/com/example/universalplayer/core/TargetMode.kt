package com.example.universalplayer.core

enum class TargetMode(val label: String) {
    AUTO("Auto"),
    VIDEO("Video"),
    AUDIO("Audio"),
    BOOKS("Books"),
    FILES("Files");

    fun next(): TargetMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class FeedLane {
    DIRECT_MEDIA,
    PAGE_LINK
}

enum class FailureReason {
    NONE,
    RATE_LIMITED,
    COOLDOWN,
    AUTH_REQUIRED,
    DEAD_OR_BLOCKED,
    BROWSER_FALLBACK,
    NETWORK_ERROR
}

data class LinkScore(
    val url: String,
    val tier: Int,
    val score: Int,
    val reason: String,
    val lane: FeedLane
)