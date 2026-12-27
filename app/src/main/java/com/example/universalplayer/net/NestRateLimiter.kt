package com.example.universalplayer.net

import android.net.Uri
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class HostTelemetrySnapshot(
    val host: String,
    val burstUsed: Int,
    val burstLimit: Int,
    val cooldownUntilMs: Long,
    val consecutiveBlocks: Int,
    val lastStatusCode: Int?,
    val lastReason: String
) {
    fun remainingCooldownMs(nowMs: Long = System.currentTimeMillis()): Long =
        (cooldownUntilMs - nowMs).coerceAtLeast(0L)
}

sealed interface RateLimitDecision {
    data object Allowed : RateLimitDecision
    data class Denied(
        val host: String,
        val remainingMs: Long,
        val reason: String
    ) : RateLimitDecision
}

class NestRateLimiter(
    private val burstLimit: Int = 4,
    private val burstWindowMs: Long = 15_000L,
    private val baseCooldownMs: Long = 30_000L,
    private val maxCooldownMs: Long = 10 * 60_000L
) {
    private class HostState(val host: String) {
        val recentRequestTimestampsMs = ArrayDeque<Long>()
        var cooldownUntilMs: Long = 0L
        var consecutiveBlocks: Int = 0
        var lastStatusCode: Int? = null
        var lastReason: String = "idle"
    }

    private val states = ConcurrentHashMap<String, HostState>()

    fun normalizeHost(urlOrHost: String): String {
        val raw = urlOrHost.trim()
        if (raw.isEmpty()) return "unknown"
        val withScheme = if (raw.contains("://")) raw else "https://$raw"
        val host = runCatching { Uri.parse(withScheme).host }.getOrNull().orEmpty()
        return host.ifBlank { raw }
            .lowercase(Locale.ROOT)
            .removePrefix("www.")
            .removePrefix("m.")
    }

    fun tryAcquire(
        urlOrHost: String,
        isScrollOrUserIntent: Boolean,
        isBackgroundNestFetch: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): RateLimitDecision {
        val host = normalizeHost(urlOrHost)
        if (isBackgroundNestFetch && !isScrollOrUserIntent) {
            return RateLimitDecision.Denied(
                host = host,
                remainingMs = 0L,
                reason = "gated_no_scroll_intent"
            )
        }

        val state = states.computeIfAbsent(host) { HostState(host) }
        synchronized(state) {
            if (state.cooldownUntilMs > nowMs) {
                return RateLimitDecision.Denied(
                    host = host,
                    remainingMs = state.cooldownUntilMs - nowMs,
                    reason = state.lastReason
                )
            }

            while (state.recentRequestTimestampsMs.isNotEmpty() &&
                nowMs - state.recentRequestTimestampsMs.first() > burstWindowMs
            ) {
                state.recentRequestTimestampsMs.removeFirst()
            }

            if (state.recentRequestTimestampsMs.size >= burstLimit) {
                val oldest = state.recentRequestTimestampsMs.first()
                val waitMs = (burstWindowMs - (nowMs - oldest)).coerceAtLeast(1_000L)
                state.cooldownUntilMs = nowMs + waitMs
                state.lastReason = "burst_cooldown"
                return RateLimitDecision.Denied(
                    host = host,
                    remainingMs = waitMs,
                    reason = "burst_cooldown"
                )
            }

            state.recentRequestTimestampsMs.addLast(nowMs)
            state.lastReason = "ok"
            return RateLimitDecision.Allowed
        }
    }

    fun recordResponse(
        urlOrHost: String,
        httpCode: Int,
        isChallengePage: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val host = normalizeHost(urlOrHost)
        val state = states.computeIfAbsent(host) { HostState(host) }
        synchronized(state) {
            state.lastStatusCode = httpCode
            when {
                httpCode == 429 || httpCode == 403 || isChallengePage -> {
                    state.consecutiveBlocks += 1
                    val factor = 1L shl (state.consecutiveBlocks - 1).coerceAtMost(5)
                    val cooldown = (baseCooldownMs * factor).coerceAtMost(maxCooldownMs)
                    state.cooldownUntilMs = maxOf(state.cooldownUntilMs, nowMs + cooldown)
                    state.lastReason = when {
                        httpCode == 429 -> "http_429"
                        isChallengePage -> "challenge_detected"
                        else -> "http_403"
                    }
                }
                httpCode in 200..299 -> {
                    state.consecutiveBlocks = 0
                    state.lastReason = "ok"
                }
                else -> {
                    state.lastReason = "http_$httpCode"
                }
            }
        }
    }

    fun snapshot(nowMs: Long = System.currentTimeMillis()): Map<String, HostTelemetrySnapshot> {
        return states.mapValues { (host, state) ->
            synchronized(state) {
                while (state.recentRequestTimestampsMs.isNotEmpty() &&
                    nowMs - state.recentRequestTimestampsMs.first() > burstWindowMs
                ) {
                    state.recentRequestTimestampsMs.removeFirst()
                }
                HostTelemetrySnapshot(
                    host = host,
                    burstUsed = state.recentRequestTimestampsMs.size,
                    burstLimit = burstLimit,
                    cooldownUntilMs = state.cooldownUntilMs,
                    consecutiveBlocks = state.consecutiveBlocks,
                    lastStatusCode = state.lastStatusCode,
                    lastReason = state.lastReason
                )
            }
        }
    }
}