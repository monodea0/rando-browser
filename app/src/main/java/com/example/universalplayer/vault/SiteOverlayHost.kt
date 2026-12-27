package com.example.universalplayer.vault

import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView

private val OverlayCard = Color(0xFF18130B)
private val OverlayChip = Color(0xFF231C11)
private val OverlayBorder = Color(0xFF2E261E)
private val OverlayGold = Color(0xFFD9A33A)
private val OverlayIvory = Color(0xFFF6F1E7)

@Composable
fun SiteOverlayHost(
    targetUrl: String,
    runtime: GeckoRuntime,
    vaultManager: CookieVaultManager,
    entries: MutableList<VaultCookieEntry>,
    onLongPressMediaDetected: (String) -> Unit,
    onWebViewReady: ((() -> Unit)?, Boolean) -> Unit,
    onCloseOverlay: () -> Unit,
    onStatusMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentLongPress by rememberUpdatedState(onLongPressMediaDetected)
    val currentReady by rememberUpdatedState(onWebViewReady)
    val currentStatus by rememberUpdatedState(onStatusMessage)
    val currentClose by rememberUpdatedState(onCloseOverlay)

    val topPad = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val normalizedUrl = remember(targetUrl) { vaultManager.normalizeUrl(targetUrl) }
    val hostKey = remember(normalizedUrl) { vaultManager.normalizeHostKey(normalizedUrl) }

    var canGoBack by remember { mutableStateOf(false) }
    var lastLoadedUrl by remember { mutableStateOf("") }
    var drawerOpen by remember { mutableStateOf(false) }
    var draftCookies by remember { mutableStateOf("") }
    var hasSavedCookies by remember(hostKey, entries.size) {
        mutableStateOf(vaultManager.findForUrl(entries, normalizedUrl)?.cookies?.isNotBlank() == true)
    }

    val session = remember(runtime) {
        GeckoSession().apply {
            navigationDelegate = object : GeckoSession.NavigationDelegate {
                override fun onCanGoBack(session: GeckoSession, canBack: Boolean) {
                    canGoBack = canBack
                    currentReady({ session.goBack() }, canBack)
                }

                override fun onLocationChange(
                    session: GeckoSession,
                    url: String?,
                    perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                    hasUserGesture: Boolean
                ) {
                    if (!url.isNullOrBlank()) {
                        lastLoadedUrl = url
                    }
                }
            }

            contentDelegate = object : GeckoSession.ContentDelegate {
                override fun onContextMenu(
                    session: GeckoSession,
                    screenX: Int,
                    screenY: Int,
                    contextElement: GeckoSession.ContentDelegate.ContextElement
                ) {
                    val candidate = (contextElement.srcUri ?: contextElement.linkUri).orEmpty().trim()
                    if (candidate.isNotBlank()) {
                        currentLongPress(candidate)
                    }
                }
            }

            open(runtime)
        }
    }

    val geckoView = remember(context, session) {
        GeckoView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setSession(session)
        }
    }

    LaunchedEffect(normalizedUrl) {
        if (normalizedUrl.isNotBlank() && normalizedUrl != lastLoadedUrl) {
            val saved = vaultManager.findForUrl(entries, normalizedUrl)
            if (saved != null && saved.cookies.isNotBlank()) {
                vaultManager.applyCookiesToManager(normalizedUrl, saved.cookies)
            }
            lastLoadedUrl = normalizedUrl
            session.loadUri(normalizedUrl)
        }
        currentReady({ session.goBack() }, canGoBack)
    }

    // Capture-before-teardown: never wipes saved cookies when closing/backing out
    DisposableEffect(session, normalizedUrl) {
        onDispose {
            runCatching {
                val existing = vaultManager.findForUrl(entries, normalizedUrl)?.cookies.orEmpty()
                val captured = vaultManager.captureBeforeTeardown(entries, normalizedUrl, existing)
                hasSavedCookies = captured.isNotBlank()
                session.close()
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = { geckoView },
            update = { view ->
                if (view.session !== session) {
                    view.setSession(session)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Non-overlapping top bar: left badge + Manage Cookies, right Close X
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = topPad + 10.dp, start = 12.dp, end = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CookieStatusBadge(hasCookies = hasSavedCookies)
                Button(
                    onClick = {
                        val live = vaultManager.snapshotCookieManager(normalizedUrl)
                        val saved = vaultManager.findForUrl(entries, normalizedUrl)?.cookies.orEmpty()
                        draftCookies = if (live.isNotBlank()) live else saved
                        drawerOpen = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OverlayChip.copy(alpha = 0.94f),
                        contentColor = OverlayIvory
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("Manage Cookies", style = MaterialTheme.typography.labelMedium)
                }
            }

            IconButton(
                onClick = {
                    val existing = vaultManager.findForUrl(entries, normalizedUrl)?.cookies.orEmpty()
                    val captured = vaultManager.captureBeforeTeardown(entries, normalizedUrl, existing)
                    hasSavedCookies = captured.isNotBlank()
                    currentClose()
                },
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(OverlayCard.copy(alpha = 0.88f))
                    .border(1.dp, OverlayBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close Site",
                    tint = OverlayGold,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (drawerOpen) {
            CookieDrawerSheet(
                hostLabel = hostKey.ifBlank { normalizedUrl },
                draftCookies = draftCookies,
                onDraftChange = { draftCookies = it },
                onSaveCookies = {
                    val live = vaultManager.snapshotCookieManager(normalizedUrl)
                    val valueToSave = draftCookies.trim().ifBlank { live }
                    vaultManager.upsertHostCookies(entries, normalizedUrl, valueToSave)
                    hasSavedCookies = valueToSave.isNotBlank()
                    drawerOpen = false
                    currentStatus("Cookies saved for $hostKey")
                },
                onLoadAndApply = {
                    val applied = vaultManager.applyCookiesToManager(normalizedUrl, draftCookies)
                    if (applied) {
                        vaultManager.upsertHostCookies(entries, normalizedUrl, draftCookies)
                        hasSavedCookies = true
                        session.reload()
                        currentStatus("Cookies applied to $hostKey")
                    } else {
                        currentStatus("No cookies to apply")
                    }
                    drawerOpen = false
                },
                onClearHostCookies = {
                    vaultManager.clearHostCookies(entries, normalizedUrl)
                    draftCookies = ""
                    hasSavedCookies = false
                    drawerOpen = false
                    currentStatus("Cleared saved cookies for $hostKey")
                },
                onDismiss = { drawerOpen = false },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 12.dp, end = 12.dp, bottom = 76.dp)
            )
        }

        IconButton(
            onClick = { session.reload() },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(14.dp)
                .size(44.dp)
                .clip(CircleShape)
                .background(OverlayChip)
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Reload", tint = OverlayGold)
        }
    }
}