package com.example.universalplayer.search

import java.util.Locale

enum class SearchBlockReason {
    NONE,
    RATE_LIMITED,
    CHALLENGE_PAGE,
    ACCESS_DENIED,
    EMPTY_RESPONSE
}

data class SearchBlockReport(
    val isBlocked: Boolean,
    val reason: SearchBlockReason,
    val statusCode: Int? = null,
    val message: String = ""
)

object SearchBlockDetector {

    private val challengeMarkers = listOf(
        "cf-browser-verification",
        "checking your browser",
        "attention required! | cloudflare",
        "g-recaptcha",
        "hcaptcha",
        "captcha",
        "verify you are human",
        "ddos-guard",
        "px-captcha",
        "unusual traffic from your computer"
    )

    fun inspect(
        statusCode: Int?,
        bodySnippet: String,
        resultCount: Int = -1
    ): SearchBlockReport {
        val lowered = bodySnippet.lowercase(Locale.ROOT)

        if (statusCode == 429) {
            return SearchBlockReport(
                isBlocked = true,
                reason = SearchBlockReason.RATE_LIMITED,
                statusCode = statusCode,
                message = "Search rate-limited (HTTP 429). Back off or switch source."
            )
        }

        if (statusCode == 403 || statusCode == 451) {
            return SearchBlockReport(
                isBlocked = true,
                reason = SearchBlockReason.ACCESS_DENIED,
                statusCode = statusCode,
                message = "Search blocked (HTTP $statusCode). Open site overlay to verify cookies."
            )
        }

        if (challengeMarkers.any { lowered.contains(it) }) {
            return SearchBlockReport(
                isBlocked = true,
                reason = SearchBlockReason.CHALLENGE_PAGE,
                statusCode = statusCode,
                message = "Bot challenge / CAPTCHA detected instead of search results."
            )
        }

        if (resultCount == 0 && (statusCode == null || statusCode >= 400 || lowered.isBlank())) {
            return SearchBlockReport(
                isBlocked = true,
                reason = SearchBlockReason.EMPTY_RESPONSE,
                statusCode = statusCode,
                message = "No usable search results returned."
            )
        }

        return SearchBlockReport(
            isBlocked = false,
            reason = SearchBlockReason.NONE,
            statusCode = statusCode,
            message = ""
        )
    }
}
