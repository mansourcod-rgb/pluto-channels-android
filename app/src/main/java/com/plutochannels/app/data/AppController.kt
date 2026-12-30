package com.plutochannels.app.data

import android.content.Context
import com.plutochannels.app.engine.DemoCatalog
import com.plutochannels.app.engine.M3uAndEpgGenerator
import com.plutochannels.app.engine.PlutoApiClient
import com.plutochannels.app.server.EmbeddedHttpServer
import com.plutochannels.app.server.NetworkUtils
import com.plutochannels.app.server.ProxyForegroundService
import com.plutochannels.app.server.TunerPoolManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AppController(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val settingsStore = SettingsStore(context)
    val settings: StateFlow<AppSettings> = settingsStore.settings

    private val apiClient = PlutoApiClient()

    private val _logs = MutableStateFlow<List<AppLogEntry>>(emptyList())
    val logs: StateFlow<List<AppLogEntry>> = _logs.asStateFlow()

    val tunerPool = TunerPoolManager(apiClient, onLog = ::appendLog)

    private val _channels = MutableStateFlow<List<PlutoChannel>>(emptyList())
    val channels: StateFlow<List<PlutoChannel>> = _channels.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _dataSource = MutableStateFlow(DataSourceType.DEMO_PREVIEW)
    val dataSource: StateFlow<DataSourceType> = _dataSource.asStateFlow()

    private val _serverStatus = MutableStateFlow(
        ServerStatus(
            isRunning = false,
            hostIp = NetworkUtils.getLocalIpAddress(),
            port = settings.value.serverPort
        )
    )
    val serverStatus: StateFlow<ServerStatus> = _serverStatus.asStateFlow()

    private val httpServer = EmbeddedHttpServer(
        tunerPool = tunerPool,
        channelsProvider = { _channels.value },
        settingsProvider = { settings.value },
        dataSourceProvider = { _dataSource.value },
        onRequestCounted = {
            _serverStatus.value = _serverStatus.value.copy(
                totalRequests = _serverStatus.value.totalRequests + 1,
                activeStreams = tunerPool.getActiveStreamCount()
            )
        },
        onLog = ::appendLog
    )

    private var refreshJob: Job? = null

    init {
        scope.launch {
            refreshAll(forceRefresh = false)
            if (settings.value.autoStartServer) {
                runCatching { ProxyForegroundService.start(context) }
                    .onFailure { startServerInternal() }
            }
            schedulePeriodicRefresh()
        }
    }

    fun triggerRefresh(forceRefresh: Boolean = true) {
        scope.launch {
            refreshAll(forceRefresh)
        }
    }

    suspend fun refreshAll(forceRefresh: Boolean = false) {
        _isLoading.value = true
        _errorMessage.value = null
        val current = settings.value
        appendLog("INFO", "Starting sync (mode=${current.authMode}, tuners=${current.tunerCount})")

        try {
            // 1. Initialize tuner sessions
            tunerPool.initializePool(
                tunerCount = current.tunerCount,
                authMode = current.authMode,
                username = current.username,
                password = current.password,
                forceRefresh = forceRefresh
            )

            // 2. Fetch channels & EPG
            if (current.authMode == AuthMode.DEMO_PREVIEW) {
                _channels.value = DemoCatalog.generate()
                _dataSource.value = DataSourceType.DEMO_PREVIEW
                appendLog("INFO", "Loaded preview catalog (${_channels.value.size} channels)")
            } else {
                try {
                    val (loaded, fromCache) = apiClient.fetchChannels(
                        cacheFile = settingsStore.cacheFile,
                        forceRefresh = forceRefresh
                    )
                    _channels.value = loaded
                    _dataSource.value = if (fromCache) DataSourceType.CACHED_API else DataSourceType.LIVE_API
                    appendLog(
                        "INFO",
                        "Loaded ${loaded.size} Pluto TV channels (${if (fromCache) "cache" else "live API"})"
                    )
                } catch (e: Exception) {
                    appendLog("WARN", "Live Pluto API unreachable: ${e.message}")
                    if (current.useDemoFallback) {
                        _channels.value = DemoCatalog.generate()
                        _dataSource.value = DataSourceType.DEMO_PREVIEW
                        _errorMessage.value = e.message
                        appendLog("INFO", "Fallback active: preview catalog loaded for UI/proxy testing")
                    } else {
                        _errorMessage.value = e.message
                    }
                }
            }

            // 3. Persist generated snapshot files locally for quick offline export
            writeSnapshotFiles()
            _serverStatus.value = _serverStatus.value.copy(
                hostIp = NetworkUtils.getLocalIpAddress(),
                port = current.serverPort,
                lastGeneratedAtMs = System.currentTimeMillis(),
                activeStreams = tunerPool.getActiveStreamCount()
            )
        } finally {
            _isLoading.value = false
        }
    }

    fun startServer() {
        runCatching { ProxyForegroundService.start(context) }
            .onFailure { startServerInternal() }
    }

    fun stopServer() {
        runCatching { ProxyForegroundService.stop(context) }
        stopServerInternal()
    }

    fun startServerInternal(): Boolean {
        val port = settings.value.serverPort
        return try {
            httpServer.start(port)
            _serverStatus.value = _serverStatus.value.copy(
                isRunning = true,
                hostIp = NetworkUtils.getLocalIpAddress(),
                port = port,
                lastError = null
            )
            true
        } catch (e: Exception) {
            appendLog("ERROR", "Failed to bind port $port: ${e.message}")
            _serverStatus.value = _serverStatus.value.copy(
                isRunning = false,
                hostIp = NetworkUtils.getLocalIpAddress(),
                port = port,
                lastError = e.message
            )
            false
        }
    }

    fun stopServerInternal() {
        httpServer.stop()
        _serverStatus.value = _serverStatus.value.copy(
            isRunning = false,
            activeStreams = 0
        )
    }

    fun releaseLeases() {
        scope.launch {
            tunerPool.releaseAllLeases()
            _serverStatus.value = _serverStatus.value.copy(activeStreams = 0)
            appendLog("INFO", "Released all active tuner leases")
        }
    }

    suspend fun resolvePlaybackUrl(channel: PlutoChannel): String {
        val current = settings.value
        val (_, session) = tunerPool.acquireSessionForChannel(
            channel = channel,
            authMode = current.authMode,
            username = current.username,
            password = current.password
        )
        _serverStatus.value = _serverStatus.value.copy(
            activeStreams = tunerPool.getActiveStreamCount()
        )
        return session.buildStreamUrl(channel)
    }

    fun buildSmartM3uText(): String {
        val status = _serverStatus.value
        val current = settings.value
        return M3uAndEpgGenerator.generateSmartProxyM3u(
            channels = _channels.value,
            baseUrl = status.baseUrl,
            startOffset = current.startChannelOffset,
            excludedCategories = current.excludedCategories
        )
    }

    fun buildEpgXmlText(): String {
        return M3uAndEpgGenerator.generateEpgXml(
            channels = _channels.value,
            excludedCategories = settings.value.excludedCategories
        )
    }

    private fun writeSnapshotFiles() {
        runCatching {
            val dir = settingsStore.playlistDir
            java.io.File(dir, "playlist.m3u").writeText(buildSmartM3uText())
            java.io.File(dir, "epg.xml").writeText(buildEpgXmlText())
        }
    }

    private fun schedulePeriodicRefresh() {
        refreshJob?.cancel()
        refreshJob = scope.launch {
            while (isActive) {
                val hours = settings.value.refreshIntervalHours.coerceIn(1, 24)
                delay(hours * 60L * 60L * 1000L)
                refreshAll(forceRefresh = true)
            }
        }
    }

    fun appendLog(level: String, message: String) {
        val next = (listOf(AppLogEntry(level = level, message = message)) + _logs.value).take(60)
        _logs.value = next
    }
}
