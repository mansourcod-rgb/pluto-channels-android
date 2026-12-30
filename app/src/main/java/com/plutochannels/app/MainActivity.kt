package com.plutochannels.app

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarViewWeek
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.plutochannels.app.data.PlutoChannel
import com.plutochannels.app.i18n.LocalAppStrings
import com.plutochannels.app.i18n.stringsFor
import com.plutochannels.app.ui.screens.ChannelsScreen
import com.plutochannels.app.ui.screens.GuideScreen
import com.plutochannels.app.ui.screens.LivePlayerScreen
import com.plutochannels.app.ui.screens.SettingsScreen
import com.plutochannels.app.ui.screens.TunersScreen
import com.plutochannels.app.ui.theme.PlutoChannelsTheme
import com.plutochannels.app.ui.theme.PlutoColors

private enum class AppTab(val icon: ImageVector) {
    CHANNELS(Icons.Rounded.LiveTv),
    GUIDE(Icons.Rounded.CalendarViewWeek),
    TUNERS(Icons.Rounded.Router),
    SETTINGS(Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val controller = (application as PlutoChannelsApp).controller

        setContent {
            val settings by controller.settings.collectAsState()
            val channels by controller.channels.collectAsState()
            val isLoading by controller.isLoading.collectAsState()
            val dataSource by controller.dataSource.collectAsState()
            val serverStatus by controller.serverStatus.collectAsState()
            val tuners by controller.tunerPool.slots.collectAsState()
            val logs by controller.logs.collectAsState()

            val strings = remember(settings.language) { stringsFor(settings.language) }
            val layoutDir = if (settings.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

            var currentTab by remember { mutableStateOf(AppTab.CHANNELS) }
            var playingChannel by remember { mutableStateOf<PlutoChannel?>(null) }
            val context = LocalContext.current

            // SAF Export launchers for M3U and EPG XML
            val exportM3uLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("audio/x-mpegurl")
            ) { uri ->
                uri ?: return@rememberLauncherForActivityResult
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(controller.buildSmartM3uText().toByteArray(Charsets.UTF_8))
                    }
                    Toast.makeText(context, "Saved playlist.m3u", Toast.LENGTH_SHORT).show()
                }
            }

            val exportEpgLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/xml")
            ) { uri ->
                uri ?: return@rememberLauncherForActivityResult
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(controller.buildEpgXmlText().toByteArray(Charsets.UTF_8))
                    }
                    Toast.makeText(context, "Saved epg.xml", Toast.LENGTH_SHORT).show()
                }
            }

            val availableCategories = remember(channels) {
                channels.mapNotNull { it.category.takeIf(String::isNotBlank) }.distinct().sorted()
            }

            CompositionLocalProvider(
                LocalAppStrings provides strings,
                LocalLayoutDirection provides layoutDir
            ) {
                PlutoChannelsTheme {
                    if (playingChannel != null) {
                        BackHandler { playingChannel = null }
                        LivePlayerScreen(
                            channel = playingChannel!!,
                            startOffset = settings.startChannelOffset,
                            dataSource = dataSource,
                            resolveStreamUrl = { ch -> controller.resolvePlaybackUrl(ch) },
                            onPreviousChannel = {
                                val idx = channels.indexOfFirst { it.id == playingChannel?.id }
                                if (channels.isNotEmpty()) {
                                    val prev = if (idx <= 0) channels.lastIndex else idx - 1
                                    playingChannel = channels[prev]
                                }
                            },
                            onNextChannel = {
                                val idx = channels.indexOfFirst { it.id == playingChannel?.id }
                                if (channels.isNotEmpty()) {
                                    val next = (idx + 1) % channels.size
                                    playingChannel = channels[next]
                                }
                            },
                            onBack = { playingChannel = null }
                        )
                    } else {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(PlutoColors.Background)
                                .safeDrawingPadding()
                        ) {
                            val isWideScreen = maxWidth >= 700.dp

                            val tabLabel: (AppTab) -> String = { tab ->
                                when (tab) {
                                    AppTab.CHANNELS -> strings.navChannels
                                    AppTab.GUIDE -> strings.navGuide
                                    AppTab.TUNERS -> strings.navTuners
                                    AppTab.SETTINGS -> strings.navSettings
                                }
                            }

                            val contentBody: @Composable (Modifier) -> Unit = { mod ->
                                when (currentTab) {
                                    AppTab.CHANNELS -> ChannelsScreen(
                                        channels = channels,
                                        settings = settings,
                                        dataSource = dataSource,
                                        isLoading = isLoading,
                                        isWideScreen = isWideScreen,
                                        onChannelClick = { playingChannel = it },
                                        onToggleFavorite = { controller.settingsStore.toggleFavorite(it) },
                                        onRefresh = { controller.triggerRefresh(true) },
                                        modifier = mod
                                    )
                                    AppTab.GUIDE -> GuideScreen(
                                        channels = channels,
                                        settings = settings,
                                        onChannelClick = { playingChannel = it },
                                        modifier = mod
                                    )
                                    AppTab.TUNERS -> TunersScreen(
                                        serverStatus = serverStatus,
                                        settings = settings,
                                        tuners = tuners,
                                        logs = logs,
                                        isLoading = isLoading,
                                        onToggleServer = {
                                            if (serverStatus.isRunning) controller.stopServer()
                                            else controller.startServer()
                                        },
                                        onRefreshPool = { controller.triggerRefresh(true) },
                                        onReleaseLeases = { controller.releaseLeases() },
                                        onExportM3u = { exportM3uLauncher.launch("pluto-playlist.m3u") },
                                        onExportEpg = { exportEpgLauncher.launch("pluto-epg.xml") },
                                        onShareM3u = {
                                            val share = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, "Pluto Channels M3U URLs")
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    "M3U: ${serverStatus.smartPlaylistUrl}\nEPG: ${serverStatus.epgUrl}"
                                                )
                                            }
                                            context.startActivity(Intent.createChooser(share, strings.shareM3u))
                                        },
                                        modifier = mod
                                    )
                                    AppTab.SETTINGS -> SettingsScreen(
                                        settings = settings,
                                        availableCategories = availableCategories,
                                        onSaveSettings = { updated ->
                                            controller.settingsStore.update { updated }
                                            controller.triggerRefresh(true)
                                            if (updated.serverPort != serverStatus.port && serverStatus.isRunning) {
                                                controller.stopServerInternal()
                                                controller.startServerInternal()
                                            }
                                            Toast.makeText(context, strings.savedToast, Toast.LENGTH_SHORT).show()
                                        },
                                        onLanguageChange = { lang ->
                                            controller.settingsStore.update { it.copy(language = lang) }
                                        },
                                        onToggleCategoryExcluded = { cat ->
                                            controller.settingsStore.toggleCategoryExcluded(cat)
                                        },
                                        modifier = mod
                                    )
                                }
                            }

                            if (isWideScreen) {
                                // Android TV / Tablet Navigation Rail layout
                                Row(modifier = Modifier.fillMaxSize()) {
                                    NavigationRail(
                                        containerColor = PlutoColors.Surface,
                                        modifier = Modifier.fillMaxHeight()
                                    ) {
                                        Spacer(Modifier.padding(top = 12.dp))
                                        AppTab.entries.forEach { tab ->
                                            NavigationRailItem(
                                                selected = currentTab == tab,
                                                onClick = { currentTab = tab },
                                                icon = { Icon(tab.icon, contentDescription = tabLabel(tab)) },
                                                label = { Text(tabLabel(tab), maxLines = 1) },
                                                colors = NavigationRailItemDefaults.colors(
                                                    selectedIconColor = PlutoColors.OnYellow,
                                                    selectedTextColor = PlutoColors.Yellow,
                                                    indicatorColor = PlutoColors.Yellow,
                                                    unselectedIconColor = PlutoColors.TextSecondary,
                                                    unselectedTextColor = PlutoColors.TextMuted
                                                )
                                            )
                                        }
                                        Spacer(Modifier.weight(1f))
                                        LanguageTogglePill(
                                            label = strings.langToggleButton,
                                            onClick = { controller.settingsStore.toggleLanguage() },
                                            modifier = Modifier.padding(bottom = 16.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        TopAppHeader(
                                            title = strings.appTitle,
                                            subtitle = strings.appSubtitle,
                                            langLabel = strings.langToggleButton,
                                            showLangToggle = false,
                                            onToggleLang = { controller.settingsStore.toggleLanguage() }
                                        )
                                        contentBody(Modifier.weight(1f))
                                    }
                                }
                            } else {
                                // Phone Bottom Navigation layout
                                Scaffold(
                                    containerColor = PlutoColors.Background,
                                    topBar = {
                                        TopAppHeader(
                                            title = strings.appTitle,
                                            subtitle = strings.appSubtitle,
                                            langLabel = strings.langToggleButton,
                                            showLangToggle = true,
                                            onToggleLang = { controller.settingsStore.toggleLanguage() }
                                        )
                                    },
                                    bottomBar = {
                                        NavigationBar(
                                            containerColor = PlutoColors.Surface,
                                            tonalElevation = 0.dp
                                        ) {
                                            AppTab.entries.forEach { tab ->
                                                NavigationBarItem(
                                                    selected = currentTab == tab,
                                                    onClick = { currentTab = tab },
                                                    icon = { Icon(tab.icon, contentDescription = tabLabel(tab)) },
                                                    label = { Text(tabLabel(tab), maxLines = 1) },
                                                    colors = NavigationBarItemDefaults.colors(
                                                        selectedIconColor = PlutoColors.OnYellow,
                                                        selectedTextColor = PlutoColors.Yellow,
                                                        indicatorColor = PlutoColors.Yellow,
                                                        unselectedIconColor = PlutoColors.TextSecondary,
                                                        unselectedTextColor = PlutoColors.TextMuted
                                                    )
                                                )
                                            }
                                        }
                                    }
                                ) { innerPadding ->
                                    contentBody(Modifier.padding(innerPadding))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopAppHeader(
    title: String,
    subtitle: String,
    langLabel: String,
    showLangToggle: Boolean,
    onToggleLang: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PlutoColors.Background)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = PlutoColors.TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = PlutoColors.TextSecondary
            )
        }
        if (showLangToggle) {
            Spacer(Modifier.width(8.dp))
            LanguageTogglePill(label = langLabel, onClick = onToggleLang)
        }
    }
}

@Composable
private fun LanguageTogglePill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(PlutoColors.Surface)
            .border(1.dp, PlutoColors.Border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                Icons.Rounded.Translate,
                contentDescription = null,
                tint = PlutoColors.Yellow,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                color = PlutoColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }
    }
}
