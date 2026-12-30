package com.plutochannels.app.server

import com.plutochannels.app.data.AppSettings
import com.plutochannels.app.data.DataSourceType
import com.plutochannels.app.data.PlutoChannel
import com.plutochannels.app.engine.M3uAndEpgGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Date

/**
 * Lightweight embedded HTTP server exposing:
 * - GET /                     -> Modern bilingual status page
 * - GET /playlist.m3u         -> Smart Single-Source M3U (recommended for Channels DVR)
 * - GET /tuner-{n}-playlist.m3u -> Legacy multi-tuner M3U compatible with maddox/pluto-for-channels
 * - GET /stream/{id}.m3u8     -> Smart proxy redirect assigning an available tuner session
 * - GET /epg.xml              -> Shared XMLTV EPG guide
 * - GET /api/status           -> Live JSON health & tuner pool telemetry
 */
class EmbeddedHttpServer(
    private val tunerPool: TunerPoolManager,
    private val channelsProvider: () -> List<PlutoChannel>,
    private val settingsProvider: () -> AppSettings,
    private val dataSourceProvider: () -> DataSourceType,
    private val onRequestCounted: () -> Unit = {},
    private val onLog: (level: String, message: String) -> Unit = { _, _ -> }
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    @Volatile
    var isRunning: Boolean = false
        private set

    @Volatile
    var boundPort: Int = 8080
        private set

    private val tunerPlaylistRegex = Regex("^/tuner-(\\d+)-playlist\\.m3u$")
    private val streamRegex = Regex("^/stream/([^/?#]+)\\.m3u8$")

    @Synchronized
    fun start(port: Int) {
        if (isRunning && boundPort == port) return
        stop()

        val socket = ServerSocket(port, 50, InetAddress.getByName("0.0.0.0"))
        socket.reuseAddress = true
        serverSocket = socket
        boundPort = port
        isRunning = true
        onLog("INFO", "Embedded HTTP server listening on port $port")

        acceptJob = scope.launch {
            while (isActive && isRunning) {
                val client = try {
                    socket.accept()
                } catch (_: Exception) {
                    break
                }
                launch { handleClient(client) }
            }
        }
    }

    @Synchronized
    fun stop() {
        isRunning = false
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        onLog("INFO", "Embedded HTTP server stopped")
    }

    private suspend fun handleClient(socket: Socket) {
        socket.use { sock ->
            sock.soTimeout = 10_000
            val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
            val requestLine = reader.readLine() ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val rawPath = parts[1].substringBefore('?')

            // Read headers to extract Host for LAN-accurate generated playlist URLs
            var hostHeader = "${NetworkUtils.getLocalIpAddress()}:$boundPort"
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
                if (line.startsWith("Host:", ignoreCase = true)) {
                    hostHeader = line.substringAfter(":").trim()
                }
            }

            if (method != "GET" && method != "HEAD") {
                sendResponse(sock, 405, "Method Not Allowed", "text/plain; charset=utf-8", "Method Not Allowed", method == "HEAD")
                return
            }

            onRequestCounted()
            val baseUrl = "http://$hostHeader"
            val settings = settingsProvider()
            val channels = channelsProvider()
            val headOnly = method == "HEAD"

            when {
                rawPath == "/" || rawPath == "/index.html" -> {
                    val html = buildStatusHtml(baseUrl, settings, channels.size)
                    sendResponse(sock, 200, "OK", "text/html; charset=utf-8", html, headOnly)
                }

                rawPath == "/playlist.m3u" -> {
                    val m3u = M3uAndEpgGenerator.generateSmartProxyM3u(
                        channels = channels,
                        baseUrl = baseUrl,
                        startOffset = settings.startChannelOffset,
                        excludedCategories = settings.excludedCategories
                    )
                    sendResponse(sock, 200, "OK", "application/x-mpegURL; charset=utf-8", m3u, headOnly)
                }

                rawPath == "/epg.xml" -> {
                    val epg = M3uAndEpgGenerator.generateEpgXml(
                        channels = channels,
                        excludedCategories = settings.excludedCategories
                    )
                    sendResponse(sock, 200, "OK", "application/xml; charset=utf-8", epg, headOnly)
                }

                tunerPlaylistRegex.matches(rawPath) -> {
                    val tunerNum = tunerPlaylistRegex.find(rawPath)!!.groupValues[1].toIntOrNull() ?: 1
                    val session = tunerPool.getSessionForTuner(tunerNum)
                        ?: tunerPool.createDemoSession("tuner-$tunerNum")
                    val m3u = M3uAndEpgGenerator.generateTunerM3u(
                        channels = channels,
                        session = session,
                        startOffset = settings.startChannelOffset,
                        excludedCategories = settings.excludedCategories
                    )
                    sendResponse(sock, 200, "OK", "application/x-mpegURL; charset=utf-8", m3u, headOnly)
                }

                streamRegex.matches(rawPath) -> {
                    val channelId = streamRegex.find(rawPath)!!.groupValues[1]
                    val channel = channels.find { it.id == channelId }
                    if (channel == null) {
                        sendResponse(sock, 404, "Not Found", "text/plain; charset=utf-8", "Channel not found", headOnly)
                        return
                    }
                    val (_, session) = tunerPool.acquireSessionForChannel(
                        channel = channel,
                        authMode = settings.authMode,
                        username = settings.username,
                        password = settings.password
                    )
                    val targetUrl = session.buildStreamUrl(channel)
                    sendRedirect(sock, targetUrl)
                }

                rawPath == "/api/status" -> {
                    val slots = tunerPool.slots.value
                    val json = buildJsonObject {
                        put("status", "ok")
                        put("version", "2.1.0")
                        put("dataSource", dataSourceProvider().name)
                        put("channels", channels.size)
                        put("tunerCount", settings.tunerCount)
                        put("activeStreams", tunerPool.getActiveStreamCount())
                        put("smartPlaylistUrl", "$baseUrl/playlist.m3u")
                        put("epgUrl", "$baseUrl/epg.xml")
                        put("tuners", buildJsonArray {
                            slots.forEach { slot ->
                                add(buildJsonObject {
                                    put("index", slot.index)
                                    put("name", slot.tunerName)
                                    put("state", slot.state.name)
                                    put("activeChannel", slot.activeChannelName ?: "")
                                    put("requests", slot.requestCount)
                                })
                            }
                        })
                    }.toString()
                    sendResponse(sock, 200, "OK", "application/json; charset=utf-8", json, headOnly)
                }

                else -> {
                    sendResponse(sock, 404, "Not Found", "text/plain; charset=utf-8", "Not Found", headOnly)
                }
            }
        }
    }

    private fun sendResponse(
        socket: Socket,
        code: Int,
        reason: String,
        contentType: String,
        body: String,
        headOnly: Boolean
    ) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val out = BufferedOutputStream(socket.getOutputStream())
        val headers = buildString {
            append("HTTP/1.1 $code $reason\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Cache-Control: no-store\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(headers.toByteArray(Charsets.UTF_8))
        if (!headOnly) out.write(bytes)
        out.flush()
    }

    private fun sendRedirect(socket: Socket, location: String) {
        val out = BufferedOutputStream(socket.getOutputStream())
        val headers = buildString {
            append("HTTP/1.1 302 Found\r\n")
            append("Location: $location\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Cache-Control: no-store\r\n")
            append("Content-Length: 0\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(headers.toByteArray(Charsets.UTF_8))
        out.flush()
    }

    private fun buildStatusHtml(baseUrl: String, settings: AppSettings, channelCount: Int): String {
        val tunerLinks = (1..settings.tunerCount).joinToString("") { idx ->
            """<button class="tuner" onclick="copyUrl('$baseUrl/tuner-$idx-playlist.m3u', this)"><span>$idx</span>Tuner $idx</button>"""
        }
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width,initial-scale=1" />
              <title>Pluto Channels — Smart Proxy</title>
              <style>
                body{margin:0;background:#0B0D10;color:#F3F4F6;font-family:system-ui,-apple-system,sans-serif;line-height:1.5}
                .wrap{max-width:860px;margin:0 auto;padding:32px 20px}
                h1{font-size:2rem;margin:0 0 6px} .y{color:#F5E600}
                .meta{color:#9CA3AF;font-size:.9rem;margin-bottom:28px}
                .card{background:#14181E;border:1px solid #222933;border-radius:14px;padding:20px;margin-bottom:18px}
                .url{display:flex;gap:10px;align-items:center;background:#0B0D10;padding:12px;border-radius:10px;border:1px solid #222933;word-break:break-all;font-family:monospace;font-size:.88rem}
                button{background:#F5E600;color:#0B0D10;border:0;border-radius:8px;padding:8px 14px;font-weight:700;cursor:pointer}
                .grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(110px,1fr));gap:10px;margin-top:12px}
                .tuner{background:#1C222B;color:#F3F4F6;display:flex;flex-direction:column;align-items:center;gap:6px;padding:12px;border:1px solid #2A3340}
                .tuner span{background:#F5E600;color:#0B0D10;width:28px;height:28px;border-radius:50%;display:flex;align-items:center;justify-content:center;font-weight:800}
              </style>
            </head>
            <body>
              <div class="wrap">
                <h1><span class="y">Pluto</span> Channels</h1>
                <div class="meta">Android Smart Multi-Tuner Proxy &bull; $channelCount channels &bull; ${settings.tunerCount} tuners &bull; ${Date()}</div>
                <div class="card">
                  <h3>Smart Single-Source Playlist (Recommended)</h3>
                  <div class="url"><span style="flex:1">$baseUrl/playlist.m3u</span><button onclick="copyUrl('$baseUrl/playlist.m3u', this)">Copy</button></div>
                </div>
                <div class="card">
                  <h3>Shared XMLTV EPG Guide</h3>
                  <div class="url"><span style="flex:1">$baseUrl/epg.xml</span><button onclick="copyUrl('$baseUrl/epg.xml', this)">Copy</button></div>
                </div>
                <div class="card">
                  <h3>Legacy Multi-Tuner Playlists (1&ndash;${settings.tunerCount})</h3>
                  <div class="grid">$tunerLinks</div>
                </div>
              </div>
              <script>
                function copyUrl(u,btn){
                  navigator.clipboard?.writeText(u).catch(()=>{});
                  const t=btn.innerText; btn.innerText='Copied!';
                  setTimeout(()=>btn.innerText=t,1400);
                }
              </script>
            </body>
            </html>
        """.trimIndent()
    }
}
