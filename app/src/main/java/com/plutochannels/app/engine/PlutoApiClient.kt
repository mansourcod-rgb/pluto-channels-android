package com.plutochannels.app.engine

import com.plutochannels.app.data.AuthSession
import com.plutochannels.app.data.PlutoBootResponse
import com.plutochannels.app.data.PlutoChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

class PlutoApiClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    /**
     * Authenticates a tuner session with Pluto TV's v4 boot endpoint.
     * Supports both authenticated Pluto TV accounts and anonymous guest sessions.
     */
    suspend fun authenticate(
        tunerName: String,
        username: String? = null,
        password: String? = null,
        deviceId: String = UUID.randomUUID().toString()
    ): AuthSession = withContext(Dispatchers.IO) {
        val urlBuilder = "https://boot.pluto.tv/v4/start".toHttpUrl().newBuilder()
            .addQueryParameter("appName", "web")
            .addQueryParameter("appVersion", "8.0.0-111b2b9dc00bd0bea9030b30662159ed9e7c8bc6")
            .addQueryParameter("deviceVersion", "122.0.0")
            .addQueryParameter("deviceModel", "web")
            .addQueryParameter("deviceMake", "chrome")
            .addQueryParameter("deviceType", "web")
            .addQueryParameter("clientID", deviceId)
            .addQueryParameter("clientModelNumber", "1.0.0")
            .addQueryParameter("serverSideAds", "false")
            .addQueryParameter("drmCapabilities", "widevine:L3")

        val isAnonymous = username.isNullOrBlank() || password.isNullOrBlank()
        if (!isAnonymous) {
            urlBuilder.addQueryParameter("username", username)
            urlBuilder.addQueryParameter("password", password)
        }

        val request = Request.Builder()
            .url(urlBuilder.build())
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Pluto auth HTTP ${response.code}: ${body.take(160)}")
            }
            val parsed = json.decodeFromString<PlutoBootResponse>(body)
            val token = parsed.sessionToken
            if (token.isNullOrBlank()) {
                throw IOException("Pluto auth succeeded without sessionToken")
            }
            val stitcherHost = parsed.stitcher
                ?.takeIf { it.startsWith("http") }
                ?.trimEnd('/')
                ?: AuthSession.DEFAULT_STITCHER_HOST

            AuthSession(
                tunerId = tunerName,
                deviceId = deviceId,
                sessionToken = token,
                stitcherParams = parsed.stitcherParams.orEmpty(),
                stitcherHost = stitcherHost,
                isAnonymous = isAnonymous
            )
        }
    }

    /**
     * Fetches 24 hours of channels & timelines in four 6-hour windows, matching
     * maddox/pluto-for-channels, with 30-minute disk caching and retry logic.
     */
    suspend fun fetchChannels(
        cacheFile: File? = null,
        forceRefresh: Boolean = false
    ): Pair<List<PlutoChannel>, Boolean> = withContext(Dispatchers.IO) {
        if (!forceRefresh && cacheFile != null && cacheFile.exists()) {
            val ageMs = System.currentTimeMillis() - cacheFile.lastModified()
            if (ageMs <= CACHE_TTL_MS) {
                runCatching {
                    val cached = json.decodeFromString<List<PlutoChannel>>(cacheFile.readText())
                    if (cached.isNotEmpty()) return@withContext cached to true
                }
            }
        }

        val now = System.currentTimeMillis()
        val sixHoursMs = 6L * 60L * 60L * 1000L
        val windows = (0 until 4).map { idx ->
            val start = now + idx * sixHoursMs
            val stop = start + sixHoursMs
            start to stop
        }

        val results = coroutineScope {
            windows.map { (start, stop) ->
                async {
                    val url = "https://api.pluto.tv/v2/channels".toHttpUrl().newBuilder()
                        .addQueryParameter("start", DateUtils.formatPlutoQueryParam(start))
                        .addQueryParameter("stop", DateUtils.formatPlutoQueryParam(stop))
                        .build()
                        .toString()
                    fetchWindowWithRetry(url)
                }
            }.awaitAll()
        }

        val merged = LinkedHashMap<String, PlutoChannel>()
        for (windowList in results) {
            for (channel in windowList) {
                val existing = merged[channel.id]
                if (existing == null) {
                    merged[channel.id] = channel
                } else {
                    val seenTimelines = existing.timelines.map { "${it.start}_${it.title}" }.toSet()
                    val extra = channel.timelines.filter { "${it.start}_${it.title}" !in seenTimelines }
                    merged[channel.id] = existing.copy(timelines = existing.timelines + extra)
                }
            }
        }

        val sorted = merged.values.sortedBy { it.number }
        if (sorted.isEmpty()) {
            throw IOException("Pluto TV returned an empty channel list")
        }

        if (cacheFile != null) {
            runCatching { cacheFile.writeText(json.encodeToString(sorted)) }
        }
        sorted to false
    }

    private suspend fun fetchWindowWithRetry(url: String, maxRetries: Int = 2): List<PlutoChannel> {
        var lastError: Throwable? = null
        for (attempt in 0..maxRetries) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .get()
                    .build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw IOException("Pluto channels HTTP ${response.code}")
                    }
                    return json.decodeFromString<List<PlutoChannel>>(body)
                }
            } catch (e: Throwable) {
                lastError = e
                if (attempt < maxRetries) {
                    delay(1200L * (attempt + 1))
                }
            }
        }
        throw lastError ?: IOException("Failed to fetch Pluto TV window")
    }

    companion object {
        const val CACHE_TTL_MS = 30L * 60L * 1000L
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"
    }
}
