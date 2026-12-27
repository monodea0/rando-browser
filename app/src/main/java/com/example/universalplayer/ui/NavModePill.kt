package com.example.universalplayer.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.universalplayer.core.TargetMode

private val PillBg = Color(0xFF18130B)
private val PillChip = Color(0xFF231C11)
private val PillBorder = Color(0xFF2E261E)
private val PillGold = Color(0xFFD9A33A)
private val PillIvory = Color(0xFFF6F1E7)
private val PillMuted = Color(0xFFA89F91)

enum class AppTab {
    FEEDS,
    VAULT,
    SETTINGS
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NavModePill(
    currentTab: AppTab,
    targetMode: TargetMode,
    onSelectTab: (AppTab) -> Unit,
    onSelectMode: (TargetMode) -> Unit,
    modifier: Modifier = Modifier
) {
    var modeMenuOpen by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .border(1.dp, PillBorder, RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = PillBg.copy(alpha = 0.96f),
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavTabChip(
                label = "Feeds",
                subtitle = targetMode.name,
                selected = currentTab == AppTab.FEEDS,
                onClick = { onSelectTab(AppTab.FEEDS) },
                onLongClick = { modeMenuOpen = true },
                modifier = Modifier.weight(1.25f)
            )
            NavTabChip(
                label = "Vault",
                subtitle = "Cookies",
                selected = currentTab == AppTab.VAULT,
                onClick = { onSelectTab(AppTab.VAULT) },
                onLongClick = { modeMenuOpen = true },
                modifier = Modifier.weight(1f)
            )
            NavTabChip(
                label = "Settings",
                subtitle = "Player",
                selected = currentTab == AppTab.SETTINGS,
                onClick = { onSelectTab(AppTab.SETTINGS) },
                onLongClick = { modeMenuOpen = true },
                modifier = Modifier.weight(1f)
            )

            Box {
                DropdownMenu(
                    expanded = modeMenuOpen,
                    onDismissRequest = { modeMenuOpen = false },
                    modifier = Modifier.background(PillChip)
                ) {
                    TargetMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = mode.name,
                                    color = if (mode == targetMode) PillGold else PillIvory,
                                    fontWeight = if (mode == targetMode) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                modeMenuOpen = false
                                onSelectMode(mode)
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NavTabChip(
    label: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clipRounded(18.dp)
            .background(if (selected) PillChip else Color.Transparent)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(vertical = 6.dp, horizontal = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (selected) PillGold else PillIvory
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = PillMuted
        )
    }
}

private fun Modifier.clipRounded(radius: androidx.compose.ui.unit.Dp): Modifier =
    this.border(
        width = 0.dp,
        color = Color.Transparent,
        shape = RoundedCornerShape(radius)
    )
