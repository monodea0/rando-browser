package com.example.universalplayer.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.universalplayer.core.TargetMode
import com.example.universalplayer.search.SearchBlockReport

data class FeedEntry(
    val id: String,
    val title: String,
    val url: String,
    val host: String,
    val isSavedLane: Boolean = false
)

private val FeedBg = Color(0xFF0E0B07)
private val FeedCard = Color(0xFF18130B)
private val FeedChip = Color(0xFF231C11)
private val FeedBorder = Color(0xFF2E261E)
private val FeedGold = Color(0xFFD9A33A)
private val FeedIvory = Color(0xFFF6F1E7)
private val FeedMuted = Color(0xFFA89F91)
private val FeedWarn = Color(0xFFE07A5F)

@Composable
fun FeedsScreen(
    targetMode: TargetMode,
    primaryLane: List<FeedEntry>,
    secondaryLane: List<FeedEntry>,
    blockReport: SearchBlockReport?,
    onSubmitSearch: (query: String, mode: TargetMode) -> Unit,
    onOpenEntry: (FeedEntry) -> Unit,
    onOpenOverlay: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var activeLaneIndex by remember { mutableStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(FeedBg)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top bar row with Search button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Universal Player",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = FeedIvory
                )
                Text(
                    text = "Mode: ${targetMode.name}",
                    style = MaterialTheme.typography.labelSmall,
                    color = FeedGold
                )
            }

            IconButton(
                onClick = { searchExpanded = !searchExpanded },
                modifier = Modifier
                    .size(42.dp)
                    .background(FeedChip, RoundedCornerShape(14.dp))
                    .border(1.dp, FeedBorder, RoundedCornerShape(14.dp))
            ) {
                Icon(
                    imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = FeedGold
                )
            }
        }

        AnimatedVisibility(visible = searchExpanded) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text("Search ${targetMode.name.lowercase()}...", color = FeedMuted) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = FeedChip,
                        unfocusedContainerColor = FeedChip,
                        focusedBorderColor = FeedGold,
                        unfocusedBorderColor = FeedBorder,
                        focusedTextColor = FeedIvory,
                        unfocusedTextColor = FeedIvory
                    )
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = FeedGold,
                    modifier = Modifier.clickable {
                        if (query.isNotBlank()) {
                            onSubmitSearch(query.trim(), targetMode)
                        }
                    }
                ) {
                    Text(
                        text = "Go",
                        color = Color(0xFF140E04),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                }
            }
        }

        if (blockReport?.isBlocked == true) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = FeedCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, FeedWarn.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = blockReport.message,
                        color = FeedWarn,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Overlay",
                        color = FeedGold,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier
                            .padding(start = 10.dp)
                            .clickable { onOpenOverlay("https://example.com") }
                    )
                }
            }
        }

        // Two-lane switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LaneChip(
                title = "Lane 1 • Discover",
                count = primaryLane.size,
                selected = activeLaneIndex == 0,
                onClick = { activeLaneIndex = 0 },
                modifier = Modifier.weight(1f)
            )
            LaneChip(
                title = "Lane 2 • Saved",
                count = secondaryLane.size,
                selected = activeLaneIndex == 1,
                onClick = { activeLaneIndex = 1 },
                modifier = Modifier.weight(1f)
            )
        }

        val visibleItems = if (activeLaneIndex == 0) primaryLane else secondaryLane
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 84.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(visibleItems, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = FeedCard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, FeedBorder, RoundedCornerShape(16.dp))
                        .clickable { onOpenEntry(item) }
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = item.title.ifBlank { item.url },
                            color = FeedIvory,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.host,
                            color = FeedMuted,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LaneChip(
    title: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) FeedChip else FeedCard,
        modifier = modifier
            .border(
                1.dp,
                if (selected) FeedGold.copy(alpha = 0.75f) else FeedBorder,
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Text(
            text = "$title ($count)",
            color = if (selected) FeedGold else FeedMuted,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        )
    }
}
