package com.example.universalplayer.vault

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val VaultCard = Color(0xFF18130B)
private val VaultChip = Color(0xFF231C11)
private val VaultBorder = Color(0xFF2E261E)
private val VaultGold = Color(0xFFD9A33A)
private val VaultIvory = Color(0xFFF6F1E7)
private val VaultMuted = Color(0xFFA89F91)

@Composable
fun CookieStatusBadge(
    hasCookies: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.border(
            1.dp,
            if (hasCookies) VaultGold.copy(alpha = 0.6f) else VaultBorder,
            RoundedCornerShape(10.dp)
        ),
        shape = RoundedCornerShape(10.dp),
        color = if (hasCookies) VaultChip.copy(alpha = 0.95f) else VaultChip.copy(alpha = 0.65f)
    ) {
        Text(
            text = if (hasCookies) "Saved" else "Empty",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (hasCookies) VaultGold else VaultMuted,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun CookieDrawerSheet(
    hostLabel: String,
    draftCookies: String,
    onDraftChange: (String) -> Unit,
    onSaveCookies: () -> Unit,
    onLoadAndApply: () -> Unit,
    onClearHostCookies: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, VaultBorder, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = VaultCard.copy(alpha = 0.98f),
        shadowElevation = 12.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Manage Cookies",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = VaultIvory
                    )
                    Text(
                        text = hostLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = VaultMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Cookie Drawer",
                        tint = VaultGold,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            OutlinedTextField(
                value = draftCookies,
                onValueChange = onDraftChange,
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
                placeholder = { Text("name=val; name2=val2", color = VaultMuted) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = VaultChip,
                    unfocusedContainerColor = VaultChip,
                    focusedBorderColor = VaultGold,
                    unfocusedBorderColor = VaultBorder,
                    focusedTextColor = VaultIvory,
                    unfocusedTextColor = VaultIvory
                )
            )

            Text(
                text = "HttpOnly, SameSite=Strict, and cross-domain auth cookies may not be readable or portable.",
                style = MaterialTheme.typography.labelSmall,
                color = VaultMuted
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSaveCookies,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VaultChip,
                        contentColor = VaultIvory
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Text("Save", maxLines = 1)
                }
                Button(
                    onClick = onLoadAndApply,
                    modifier = Modifier.weight(1.2f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VaultGold,
                        contentColor = Color(0xFF140E04)
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Text("Load / Apply", maxLines = 1)
                }
                Button(
                    onClick = onClearHostCookies,
                    modifier = Modifier.weight(0.9f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VaultChip.copy(alpha = 0.65f),
                        contentColor = VaultMuted
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Text("Clear", maxLines = 1)
                }
            }
        }
    }
}