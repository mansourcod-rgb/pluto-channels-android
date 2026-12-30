package com.plutochannels.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PlutoImage(
    val path: String = ""
)

@Serializable
data class PlutoClip(
    val originalReleaseDate: String? = null
)

@Serializable
data class PlutoSeries(
    @SerialName("_id") val id: String = "",
    val name: String = "",
    val type: String = "",
    val tile: PlutoImage? = null
)

@Serializable
data class PlutoEpisode(
    @SerialName("_id") val id: String = "",
    val number: Int = 0,
    val season: Int = 0,
    val description: String = "",
    val name: String = "",
    val genre: String = "",
    val subGenre: String = "",
    val liveBroadcast: Boolean = false,
    val poster: PlutoImage? = null,
    val clip: PlutoClip? = null,
    val series: PlutoSeries? = null
)

@Serializable
data class PlutoTimeline(
    @SerialName("_id") val id: String = "",
    val start: String = "",
    val stop: String = "",
    val title: String = "",
    val episode: PlutoEpisode = PlutoEpisode()
)

@Serializable
data class PlutoChannel(
    @SerialName("_id") val id: String = "",
    val slug: String = "",
    val name: String = "",
    val number: Int = 0,
    val summary: String = "",
    val category: String = "",
    val isStitched: Boolean = true,
    val colorLogoPNG: PlutoImage? = null,
    val featuredImage: PlutoImage? = null,
    val logo: PlutoImage? = null,
    val timelines: List<PlutoTimeline> = emptyList(),
    // Used exclusively in Preview/Demo mode for public HLS test playback
    val demoStreamUrl: String? = null
) {
    val safeLogoUrl: String
        get() = colorLogoPNG?.path?.ifBlank { logo?.path.orEmpty() }
            ?: logo?.path.orEmpty()

    val safeArtUrl: String
        get() = (featuredImage?.path ?: safeLogoUrl)
            .replace("w=1600", "w=1000")
            .replace("h=900", "h=562")

    fun normalizedSlug(conflictingSlugs: Set<String>): String =
        if (slug in conflictingSlugs) "pluto-$slug" else slug
}

@Serializable
data class PlutoBootResponse(
    val sessionToken: String? = null,
    val stitcherParams: String? = null,
    val stitcher: String? = null
)

data class AuthSession(
    val tunerId: String,
    val deviceId: String,
    val sessionToken: String,
    val stitcherParams: String,
    val stitcherHost: String = DEFAULT_STITCHER_HOST,
    val createdAtMs: Long = System.currentTimeMillis(),
    val expiresAtMs: Long = System.currentTimeMillis() + TOKEN_TTL_MS,
    val isAnonymous: Boolean = false
) {
    fun isExpired(bufferMs: Long = 5 * 60 * 1000L): Boolean =
        System.currentTimeMillis() + bufferMs >= expiresAtMs

    fun buildStreamUrl(channel: PlutoChannel): String {
        if (!channel.demoStreamUrl.isNullOrBlank()) {
            return channel.demoStreamUrl
        }
        val params = buildString {
            if (stitcherParams.isNotBlank()) {
                append(stitcherParams.trimStart('?', '&'))
                append('&')
            }
            append("jwt=").append(sessionToken)
            append("&masterJWTPassthrough=true&includeExtendedEvents=true")
        }
        return "$stitcherHost/v2/stitch/hls/channel/${channel.id}/master.m3u8?$params"
    }

    companion object {
        const val DEFAULT_STITCHER_HOST =
            "https://cfd-v4-service-channel-stitcher-use1-1.prd.pluto.tv"
        const val TOKEN_TTL_MS = 24L * 60L * 60L * 1000L
    }
}

enum class TunerState {
    IDLE,
    REFRESHING,
    READY,
    ACTIVE,
    ERROR
}

data class TunerSlot(
    val index: Int,
    val tunerName: String = "tuner-$index",
    val state: TunerState = TunerState.IDLE,
    val deviceId: String = "",
    val activeChannelId: String? = null,
    val activeChannelName: String? = null,
    val leaseUpdatedAtMs: Long = 0L,
    val expiresAtMs: Long = 0L,
    val requestCount: Int = 0,
    val lastError: String? = null
)

enum class AppLanguage(val code: String, val isRtl: Boolean) {
    AR("ar", true),
    EN("en", false)
}

enum class StreamMode {
    SMART_PROXY,
    LEGACY_MULTI_TUNER
}

enum class AuthMode {
    CREDENTIALS,
    ANONYMOUS,
    DEMO_PREVIEW
}

enum class DataSourceType {
    LIVE_API,
    CACHED_API,
    DEMO_PREVIEW
}

data class AppSettings(
    val language: AppLanguage = AppLanguage.AR,
    val authMode: AuthMode = AuthMode.ANONYMOUS,
    val username: String = "",
    val password: String = "",
    val startChannelOffset: Int = 10000,
    val tunerCount: Int = 12,
    val serverPort: Int = 8080,
    val refreshIntervalHours: Int = 3,
    val streamMode: StreamMode = StreamMode.SMART_PROXY,
    val autoStartServer: Boolean = true,
    val useDemoFallback: Boolean = true,
    val favorites: Set<String> = emptySet(),
    val excludedCategories: Set<String> = emptySet()
)

data class ServerStatus(
    val isRunning: Boolean = false,
    val hostIp: String = "127.0.0.1",
    val port: Int = 8080,
    val totalRequests: Long = 0L,
    val activeStreams: Int = 0,
    val lastGeneratedAtMs: Long = 0L,
    val lastError: String? = null
) {
    val baseUrl: String get() = "http://$hostIp:$port"
    val smartPlaylistUrl: String get() = "$baseUrl/playlist.m3u"
    val epgUrl: String get() = "$baseUrl/epg.xml"
    fun tunerPlaylistUrl(index: Int): String = "$baseUrl/tuner-$index-playlist.m3u"
}

data class ActiveProgram(
    val timeline: PlutoTimeline,
    val startMs: Long,
    val stopMs: Long,
    val progress: Float
)

data class AppLogEntry(
    val timestampMs: Long = System.currentTimeMillis(),
    val level: String = "INFO",
    val message: String
)
