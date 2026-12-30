package com.plutochannels.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.plutochannels.app.data.PlutoChannel
import com.plutochannels.app.data.PlutoTimeline
import com.plutochannels.app.engine.DateUtils
import com.plutochannels.app.engine.M3uAndEpgGenerator
import com.plutochannels.app.i18n.LocalAppStrings
import com.plutochannels.app.ui.components.ChannelLogoTile
import com.plutochannels.app.ui.components.FocusableCard
import com.plutochannels.app.ui.components.StatusBadge
import com.plutochannels.app.ui.theme.PlutoColors

@Composable
fun GuideScreen(
    channels: List<PlutoChannel>,
    settings: AppSettings,
    onChannelClick: (PlutoChannel) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    var selectedDetail by remember { mutableStateOf<Pair<PlutoChannel, PlutoTimeline>?>(null) }
    val nowMs = remember(channels) { System.currentTimeMillis() }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PlutoColors.Background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(channels, key = { it.id }) { channel ->
            val mappedNumber = settings.startChannelOffset + channel.number
            val upcoming = remember(channel, nowMs) {
                channel.timelines.filter { tl ->
                    val stop = DateUtils.parseIsoToMillis(tl.stop) ?: return@filter false
                    stop >= nowMs
                }.take(6)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(PlutoColors.Surface)
                    .border(1.dp, PlutoColors.Border, RoundedCornerShape(14.dp))
                    .padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ChannelLogoTile(channel = channel, size = 40.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = PlutoColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "#$mappedNumber · ${channel.category}",
                            style = MaterialTheme.typography.labelSmall,
                            color = PlutoColors.Yellow,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    TextButton(onClick = { onChannelClick(channel) }) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.watchNow)
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    upcoming.forEach { tl ->
                        val startMs = DateUtils.parseIsoToMillis(tl.start) ?: 0L
                        val stopMs = DateUtils.parseIsoToMillis(tl.stop) ?: 0L
                        val isNow = nowMs in startMs until stopMs
                        val progress = if (isNow) {
                            ((nowMs - startMs).toFloat() / (stopMs - startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
                        } else 0f
                        val epCode = M3uAndEpgGenerator.resolveEpisodeNumber(
                            tl.episode.description,
                            tl.episode.season,
                            tl.episode.number
                        )

                        FocusableCard(
                            onClick = { selectedDetail = channel to tl },
                            containerColor = if (isNow) PlutoColors.SurfaceElevated else PlutoColors.Background,
                            modifier = Modifier.width(230.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${DateUtils.formatClockTime(startMs)} – ${DateUtils.formatClockTime(stopMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isNow) PlutoColors.Yellow else PlutoColors.TextMuted
                                    )
                                    if (isNow) {
                                        StatusBadge(
                                            text = if (tl.episode.liveBroadcast) s.liveBadge else s.nowPlaying,
                                            dotColor = PlutoColors.LiveGreen,
                                            backgroundColor = PlutoColors.LiveGreenSoft
                                        )
                                    } else if (!epCode.isNullOrBlank()) {
                                        Text(
                                            text = epCode,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PlutoColors.InfoBlue,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = tl.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PlutoColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = tl.episode.description.ifBlank { tl.episode.genre },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PlutoColors.TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                                if (isNow) {
                                    Spacer(Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = { progress },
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
                }
            }
        }
    }

    selectedDetail?.let { (channel, tl) ->
        AlertDialog(
            onDismissRequest = { selectedDetail = null },
            containerColor = PlutoColors.SurfaceElevated,
            title = {
                Column {
                    Text(tl.title, color = PlutoColors.TextPrimary, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${channel.name} · #${settings.startChannelOffset + channel.number}",
                        color = PlutoColors.Yellow,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val startMs = DateUtils.parseIsoToMillis(tl.start)
                    val stopMs = DateUtils.parseIsoToMillis(tl.stop)
                    if (startMs != null && stopMs != null) {
                        Text(
                            "${DateUtils.formatClockTime(startMs)} – ${DateUtils.formatClockTime(stopMs)}",
                            color = PlutoColors.InfoBlue,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    if (tl.episode.name.isNotBlank() && tl.episode.name != tl.title) {
                        Text(
                            "${s.episodeLabel}: ${tl.episode.name}",
                            color = PlutoColors.TextPrimary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Text(
                        tl.episode.description.ifBlank { channel.summary },
                        color = PlutoColors.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        selectedDetail = null
                        onChannelClick(channel)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PlutoColors.Yellow,
                        contentColor = PlutoColors.OnYellow
                    )
                ) {
                    Text(s.watchNow)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedDetail = null }) {
                    Text(s.close, color = PlutoColors.TextSecondary)
                }
            }
        )
    }
}
