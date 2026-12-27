package com.example.universalplayer.vault

import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import java.util.Locale

data class VaultCookieEntry(
    val hostKey: String,
    val sourceUrl: String,
    val cookies: String,
    val userAgent: String,
    val updatedAtMs: Long,
    val hasHttpOnlyCaveat: Boolean = true
)

class CookieVaultManager(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun normalizeHostKey(urlOrHost: String): String {
        val raw = urlOrHost.trim()
        if (raw.isEmpty()) return ""
        val withScheme = if (raw.contains("://")) raw else "https://$raw"
        val host = runCatching { Uri.parse(withScheme).host }.getOrNull().orEmpty()
        return host.ifBlank { raw }
            .lowercase(Locale.ROOT)
            .removePrefix("www.")
            .removePrefix("m.")
            .removePrefix("amp.")
    }

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun loadAll(): MutableList<VaultCookieEntry> {
        val rawSet = prefs.getStringSet(KEY_ENTRIES, emptySet()).orEmpty()
        val byHost = LinkedHashMap<String, VaultCookieEntry>()
        rawSet.forEach { encoded ->
            val parts = encoded.split("\u001F")
            if (parts.isEmpty() || parts[0].isBlank()) return@forEach
            val url = parts[0]
            val cookies = parts.getOrElse(1) { "" }
            val ua = parts.getOrElse(2) { DEFAULT_UA }
            val updatedAt = parts.getOrElse(3) { "0" }.toLongOrNull() ?: 0L
            val hostKey = normalizeHostKey(url).ifBlank { url.lowercase(Locale.ROOT) }
            val entry = VaultCookieEntry(
                hostKey = hostKey,
                sourceUrl = url,
                cookies = cookies,
                userAgent = ua,
                updatedAtMs = updatedAt
            )
            val existing = byHost[hostKey]
            if (existing == null || entry.updatedAtMs >= existing.updatedAtMs) {
                byHost[hostKey] = entry
            }
        }
        return byHost.values.toMutableList()
    }

    fun saveAll(entries: List<VaultCookieEntry>) {
        val serialized = entries.map { e ->
            listOf(e.sourceUrl, e.cookies, e.userAgent, e.updatedAtMs.toString())
                .joinToString("\u001F")
        }.toSet()
        prefs.edit().putStringSet(KEY_ENTRIES, serialized).apply()
    }

    fun isAutoSaveEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_SAVE, true)

    fun setAutoSaveEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SAVE, enabled).apply()
    }

    fun findForUrl(entries: List<VaultCookieEntry>, targetUrl: String): VaultCookieEntry? {
        val normalized = normalizeUrl(targetUrl)
        if (normalized.isBlank()) return null
        val hostKey = normalizeHostKey(normalized)
        // Host-scoped lookup first to avoid multi-path profile collisions
        entries.firstOrNull { it.hostKey == hostKey && hostKey.isNotBlank() }?.let { return it }
        // Exact-URL match only as fallback
        return entries.firstOrNull { it.sourceUrl == normalized }
    }

    fun upsertHostCookies(
        entries: MutableList<VaultCookieEntry>,
        targetUrl: String,
        cookies: String,
        userAgent: String = DEFAULT_UA,
        nowMs: Long = System.currentTimeMillis()
    ): VaultCookieEntry? {
        val normalized = normalizeUrl(targetUrl)
        if (normalized.isBlank()) return null
        val hostKey = normalizeHostKey(normalized).ifBlank { normalized.lowercase(Locale.ROOT) }
        val entry = VaultCookieEntry(
            hostKey = hostKey,
            sourceUrl = normalized,
            cookies = cookies.trim(),
            userAgent = userAgent,
            updatedAtMs = nowMs
        )
        val idx = entries.indexOfFirst { it.hostKey == hostKey || it.sourceUrl == normalized }
        if (idx >= 0) {
            entries[idx] = entry
        } else {
            entries.add(0, entry)
        }
        saveAll(entries)
        return entry
    }

    fun clearHostCookies(
        entries: MutableList<VaultCookieEntry>,
        targetUrl: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val normalized = normalizeUrl(targetUrl)
        if (normalized.isBlank()) return
        val hostKey = normalizeHostKey(normalized)
        val idx = entries.indexOfFirst { it.hostKey == hostKey || it.sourceUrl == normalized }
        if (idx >= 0) {
            val existing = entries[idx]
            entries[idx] = existing.copy(cookies = "", updatedAtMs = nowMs)
            saveAll(entries)
        }
    }

    fun snapshotCookieManager(targetUrl: String): String = runCatching {
        val cm = CookieManager.getInstance()
        cm.flush()
        cm.getCookie(targetUrl).orEmpty().trim()
    }.getOrDefault("")

    fun applyCookiesToManager(targetUrl: String, cookieHeader: String): Boolean {
        val cleaned = cookieHeader.trim()
        val normalized = normalizeUrl(targetUrl)
        if (normalized.isBlank() || cleaned.isEmpty()) return false
        return runCatching {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            cleaned.split(';')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach { pair -> cm.setCookie(normalized, pair) }
            cm.flush()
            true
        }.getOrDefault(false)
    }

    fun captureBeforeTeardown(
        entries: MutableList<VaultCookieEntry>,
        targetUrl: String,
        fallbackCookies: String = ""
    ): String {
        val live = snapshotCookieManager(targetUrl)
        val chosen = if (live.isNotBlank()) live else fallbackCookies.trim()
        if (chosen.isNotBlank()) {
            upsertHostCookies(entries, targetUrl, chosen)
        }
        return chosen
    }

    companion object {
        private const val PREFS_NAME = "universal_player_vault"
        private const val KEY_ENTRIES = "stored_sources_v1"
        private const val KEY_AUTO_SAVE = "auto_save_cookies"
        const val DEFAULT_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
    }
}