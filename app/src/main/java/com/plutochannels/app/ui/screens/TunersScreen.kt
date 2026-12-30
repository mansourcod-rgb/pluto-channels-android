package com.plutochannels.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.plutochannels.app.data.AppLogEntry
import com.plutochannels.app.data.AppSettings
import com.plutochannels.app.data.ServerStatus
import com.plutochannels.app.data.TunerSlot
import com.plutochannels.app.data.TunerState
import com.plutochannels.app.engine.DateUtils
import com.plutochannels.app.i18n.LocalAppStrings
import com.plutochannels.app.ui.components.CopyUrlRow
import com.plutochannels.app.ui.components.SectionHeader
import com.plutochannels.app.ui.components.StatusBadge
import com.plutochannels.app.ui.theme.PlutoColors

@Composable
fun TunersScreen(
    serverStatus: ServerStatus,
    settings: AppSettings,
    tuners: List<TunerSlot>,
    logs: List<AppLogEntry>,
    isLoading: Boolean,
    onToggleServer: () -> Unit,
    onRefreshPool: () -> Unit,
    onReleaseLeases: () -> Unit,
    onExportM3u: () -> Unit,
    onExportEpg: () -> Unit,
    onShareM3u: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val activeCount = tuners.count { it.state == TunerState.ACTIVE }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PlutoColors.Background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Server Control Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(PlutoColors.Surface)
                    .border(1.dp, PlutoColors.Border, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            s.serverTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = PlutoColors.TextPrimary
                        )
                        Text(
                            serverStatus.baseUrl,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = PlutoColors.TextSecondary
                        )
                    }
                    StatusBadge(
                        text = if (serverStatus.isRunning) s.serverRunning else s.serverStopped,
                        dotColor = if (serverStatus.isRunning) PlutoColors.LiveGreen else PlutoColors.ErrorRed,
                        backgroundColor = if (serverStatus.isRunning) PlutoColors.LiveGreenSoft else PlutoColors.ErrorRedSoft
                    )
                }

                // Compact telemetry row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        label = s.activeStreamsLabel,
                        value = "$activeCount / ${settings.tunerCount}",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = s.requestsLabel,
                        value = "${serverStatus.totalRequests}",
                        modifier = Modifier.weight(1f)
                    )
                }

                serverStatus.lastError?.let { err ->
                    Text(
                        err,
                        style = MaterialTheme.typography.bodySmall,
                        color = PlutoColors.ErrorRed
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onToggleServer,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (serverStatus.isRunning) PlutoColors.SurfaceElevated else PlutoColors.Yellow,
                            contentColor = if (serverStatus.isRunning) PlutoColors.TextPrimary else PlutoColors.OnYellow
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (serverStatus.isRunning) s.stopServer else s.startServer)
                    }
                    OutlinedButton(
                        onClick = onRefreshPool,
                        enabled = !isLoading,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp), tint = PlutoColors.Yellow)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isLoading) s.refreshing else s.refresh, color = PlutoColors.TextPrimary)
                    }
                }
            }
        }

        // Smart Single-Source & EPG URLs
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(PlutoColors.Surface)
                    .border(1.dp, PlutoColors.Border, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeader(title = s.smartProxyTitle, subtitle = s.smartProxyDesc)
                CopyUrlRow(url = serverStatus.smartPlaylistUrl)

                Spacer(Modifier.height(4.dp))
                SectionHeader(title = s.epgUrlTitle, subtitle = s.epgUrlDesc)
                CopyUrlRow(url = serverStatus.epgUrl)

                // File Export / Share Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onExportM3u, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp), tint = PlutoColors.Yellow)
                        Spacer(Modifier.width(4.dp))
                        Text(s.exportM3u, color = PlutoColors.TextPrimary, maxLines = 1, fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = onExportEpg, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp), tint = PlutoColors.Yellow)
                        Spacer(Modifier.width(4.dp))
                        Text(s.exportEpg, color = PlutoColors.TextPrimary, maxLines = 1, fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = onShareM3u, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = PlutoColors.Yellow)
                        Spacer(Modifier.width(4.dp))
                        Text(s.shareM3u, color = PlutoColors.TextPrimary, maxLines = 1, fontSize = 12.sp)
                    }
                }
            }
        }

        // Tuner Pool Grid Monitor
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(PlutoColors.Surface)
                    .border(1.dp, PlutoColors.Border, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeader(
                    title = s.tunerMonitorTitle,
                    subtitle = s.tunerCountLabel(activeCount, settings.tunerCount),
                    trailing = {
                        TextButton(onClick = onReleaseLeases) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.releaseLeases, fontSize = 12.sp)
                        }
                    }
                )

                val displayTuners = if (tuners.isEmpty()) {
                    (1..settings.tunerCount).map { TunerSlot(index = it) }
                } else tuners

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    displayTuners.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { slot ->
                                TunerSlotCard(slot = slot, modifier = Modifier.weight(1f))
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Legacy 12-Tuner URLs (compatible with maddox/pluto-for-channels)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(PlutoColors.Surface)
                    .border(1.dp, PlutoColors.Border, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SectionHeader(title = s.legacyTunersTitle, subtitle = s.legacyTunersDesc)
                for (i in 1..settings.tunerCount) {
                    CopyUrlRow(url = serverStatus.tunerPlaylistUrl(i))
                }
            }
        }

        // Channels DVR Setup Instructions
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(PlutoColors.Surface)
                    .border(1.dp, PlutoColors.Border, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader(title = s.setupGuideTitle)
                SetupStep(1, s.setupStep1)
                SetupStep(2, s.setupStep2)
                SetupStep(3, s.setupStep3)
            }
        }

        // Activity Log
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(PlutoColors.Surface)
                    .border(1.dp, PlutoColors.Border, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SectionHeader(title = s.logsTitle)
                if (logs.isEmpty()) {
                    Text(s.noLogs, style = MaterialTheme.typography.bodySmall, color = PlutoColors.TextMuted)
                } else {
                    logs.take(15).forEach { entry ->
                        val color = when (entry.level) {
                            "ERROR" -> PlutoColors.ErrorRed
                            "WARN" -> PlutoColors.WarnAmber
                            else -> PlutoColors.TextSecondary
                        }
                        Text(
                            text = "[${DateUtils.formatClockTime(entry.timestampMs)}] ${entry.level}: ${entry.message}",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = color,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(PlutoColors.Background)
            .border(1.dp, PlutoColors.Border, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = PlutoColors.TextMuted)
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            fontFamily = FontFamily.Monospace,
            color = PlutoColors.Yellow
        )
    }
}

@Composable
private fun TunerSlotCard(slot: TunerSlot, modifier: Modifier = Modifier) {
    val s = LocalAppStrings.current
    val (label, dotColor, bgColor) = when (slot.state) {
        TunerState.ACTIVE -> Triple(s.tunerActive, PlutoColors.Yellow, PlutoColors.YellowSoft)
        TunerState.READY -> Triple(s.tunerReady, PlutoColors.LiveGreen, PlutoColors.LiveGreenSoft)
        TunerState.REFRESHING -> Triple(s.tunerRefreshing, PlutoColors.InfoBlue, PlutoColors.InfoBlueSoft)
        TunerState.ERROR -> Triple(s.tunerError, PlutoColors.ErrorRed, PlutoColors.ErrorRedSoft)
        TunerState.IDLE -> Triple(s.tunerIdle, PlutoColors.TextMuted, PlutoColors.SurfaceHover)
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(PlutoColors.Background)
            .border(1.dp, PlutoColors.Border, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                slot.tunerName.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = PlutoColors.TextPrimary
            )
            StatusBadge(text = label, dotColor = dotColor, backgroundColor = bgColor)
        }
        Text(
            text = slot.activeChannelName ?: slot.deviceId.take(8).ifBlank { "—" },
            style = MaterialTheme.typography.bodySmall,
            color = PlutoColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${s.requestsLabel}: ${slot.requestCount}",
            style = MaterialTheme.typography.labelSmall,
            color = PlutoColors.TextMuted
        )
    }
}

@Composable
private fun SetupStep(number: Int, text: String) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(PlutoColors.Yellow),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "$number",
                color = PlutoColors.OnYellow,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp
            )
        }
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = PlutoColors.TextSecondary,
            modifier = Modifier.padding(top = 3.dp)
        )
    }
}
