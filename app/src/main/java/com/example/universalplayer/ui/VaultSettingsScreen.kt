package com.example.universalplayer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.universalplayer.vault.CookieStatusBadge
import com.example.universalplayer.vault.VaultCookieEntry

private val SetBg = Color(0xFF0E0B07)
private val SetCard = Color(0xFF18130B)
private val SetChip = Color(0xFF231C11)
private val SetBorder = Color(0xFF2E261E)
private val SetGold = Color(0xFFD9A33A)
private val SetIvory = Color(0xFFF6F1E7)
private val SetMuted = Color(0xFFA89F91)

@Composable
fun VaultSettingsScreen(
    autoSaveCookies: Boolean,
    onToggleAutoSave: (Boolean) -> Unit,
    entries: List<VaultCookieEntry>,
    onClearHost: (VaultCookieEntry) -> Unit,
    onOpenHostOverlay: (VaultCookieEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SetBg)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Cookie Vault & Settings",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = SetIvory
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = SetCard,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, SetBorder, RoundedCornerShape(16.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto-capture before teardown",
                        color = SetIvory,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Snapshots cookies on overlay close without wiping saved entries.",
                        color = SetMuted,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Switch(
                    checked = autoSaveCookies,
                    onCheckedChange = onToggleAutoSave,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF140E04),
                        checkedTrackColor = SetGold
                    )
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(entries, key = { it.hostKey }) { entry ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SetCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SetBorder, RoundedCornerShape(16.dp))
                        .clickable { onOpenHostOverlay(entry) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.hostKey,
                                color = SetIvory,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = entry.sourceUrl,
                                color = SetMuted,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CookieStatusBadge(hasCookies = entry.cookies.isNotBlank())
                            Text(
                                text = "Clear",
                                color = SetGold,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .background(SetChip, RoundedCornerShape(10.dp))
                                    .clickable { onClearHost(entry) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
