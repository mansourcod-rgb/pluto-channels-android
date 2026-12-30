package com.plutochannels.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.plutochannels.app.data.AppSettings
import com.plutochannels.app.data.DataSourceType
import com.plutochannels.app.data.PlutoChannel
import com.plutochannels.app.engine.DateUtils
import com.plutochannels.app.i18n.LocalAppStrings
import com.plutochannels.app.ui.components.ChannelLogoTile
import com.plutochannels.app.ui.components.DataSourceBadge
import com.plutochannels.app.ui.components.FocusableCard
import com.plutochannels.app.ui.theme.PlutoColors

@Composable
fun ChannelsScreen(
    channels: List<PlutoChannel>,
    settings: AppSettings,
    dataSource: DataSourceType,
    isLoading: Boolean,
    isWideScreen: Boolean,
    onChannelClick: (PlutoChannel) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("ALL") }

    val categories = remember(channels) {
        channels.mapNotNull { it.category.takeIf(String::isNotBlank) }.distinct().sorted()
    }

    val filtered = remember(channels, searchQuery, selectedFilter, settings.favorites, settings.startChannelOffset) {
        val q = searchQuery.trim().lowercase()
        channels.filter { ch ->
            val matchFilter = when (selectedFilter) {
                "ALL" -> true
                "FAV" -> ch.id in settings.favorites
                else -> ch.category == selectedFilter
            }
            if (!matchFilter) return@filter false
            if (q.isEmpty()) return@filter true
            val fullNum = (settings.startChannelOffset + ch.number).toString()
            val nowTitle = DateUtils.findActiveProgram(ch)?.timeline?.title.orEmpty().lowercase()
            ch.name.lowercase().contains(q) ||
                ch.category.lowercase().contains(q) ||
                fullNum.contains(q) ||
                ch.number.toString().contains(q) ||
                nowTitle.contains(q)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PlutoColors.Background)
    ) {
        // Search & summary row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(s.searchPlaceholder, color = PlutoColors.TextMuted, maxLines = 1)
                },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = PlutoColors.TextSecondary)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = PlutoColors.TextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = PlutoColors.Surface,
                    unfocusedContainerColor = PlutoColors.Surface,
                    focusedBorderColor = PlutoColors.Yellow,
                    unfocusedBorderColor = PlutoColors.Border,
                    focusedTextColor = PlutoColors.TextPrimary,
                    unfocusedTextColor = PlutoColors.TextPrimary
                ),
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PlutoColors.Surface)
                    .border(1.dp, PlutoColors.Border, RoundedCornerShape(12.dp))
                    .clickable(enabled = !isLoading, onClick = onRefresh),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = PlutoColors.Yellow,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = s.refresh, tint = PlutoColors.Yellow)
                }
            }
        }

        // Category filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = selectedFilter == "ALL",
                onClick = { selectedFilter = "ALL" },
                label = { Text("${s.filterAll} (${channels.size})") },
                colors = chipColors()
            )
            FilterChip(
                selected = selectedFilter == "FAV",
                onClick = { selectedFilter = "FAV" },
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Favorite,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                },
                label = { Text("${s.filterFavorites} (${settings.favorites.size})") },
                colors = chipColors()
            )
            categories.forEach { cat ->
                FilterChip(
                    selected = selectedFilter == cat,
                    onClick = { selectedFilter = cat },
                    label = { Text(cat) },
                    colors = chipColors()
                )
            }
        }

        // Subtle status bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = s.channelCountFmt(filtered.size),
                style = MaterialTheme.typography.bodySmall,
                color = PlutoColors.TextSecondary
            )
            DataSourceBadge(dataSource)
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Rounded.Tv,
                        contentDescription = null,
                        tint = PlutoColors.TextMuted,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        s.noChannelsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = PlutoColors.TextPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        s.noChannelsBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = PlutoColors.TextSecondary
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = if (isWideScreen) GridCells.Adaptive(minSize = 300.dp) else GridCells.Fixed(1),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { channel ->
                    ChannelCard(
                        channel = channel,
                        mappedNumber = settings.startChannelOffset + channel.number,
                        isFavorite = channel.id in settings.favorites,
                        onClick = { onChannelClick(channel) },
                        onToggleFavorite = { onToggleFavorite(channel.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelCard(
    channel: PlutoChannel,
    mappedNumber: Int,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val activeProgram = remember(channel) { DateUtils.findActiveProgram(channel) }
    val s = LocalAppStrings.current

    FocusableCard(onClick = onClick) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                ChannelLogoTile(channel = channel, size = 54.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "$mappedNumber",
                            color = PlutoColors.Yellow,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(
                            text = channel.category,
                            color = PlutoColors.TextMuted,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = channel.name,
                        color = PlutoColors.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeProgram?.timeline?.title ?: channel.summary,
                        color = PlutoColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = if (isFavorite) PlutoColors.Yellow else PlutoColors.TextMuted
                    )
                }
            }

            if (activeProgram != null) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${DateUtils.formatClockTime(activeProgram.startMs)} – ${DateUtils.formatClockTime(activeProgram.stopMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PlutoColors.TextMuted
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = PlutoColors.Yellow,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = s.watchNow,
                            style = MaterialTheme.typography.labelSmall,
                            color = PlutoColors.Yellow
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { activeProgram.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = PlutoColors.Yellow,
                    trackColor = PlutoColors.SurfaceHover
                )
            }
        }
    }
}

@Composable
private fun chipColors() = FilterChipDefaults.filterChipColors(
    containerColor = PlutoColors.Surface,
    labelColor = PlutoColors.TextSecondary,
    iconColor = PlutoColors.TextSecondary,
    selectedContainerColor = PlutoColors.Yellow,
    selectedLabelColor = PlutoColors.OnYellow,
    selectedLeadingIconColor = PlutoColors.OnYellow
)
