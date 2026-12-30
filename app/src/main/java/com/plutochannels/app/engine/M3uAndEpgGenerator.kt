package com.plutochannels.app.engine

import com.plutochannels.app.data.ActiveProgram
import com.plutochannels.app.data.AuthSession
import com.plutochannels.app.data.PlutoChannel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DateUtils {
    private val parsePatterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd HH:mm:ss.SSSZ"
    )

    fun parseIsoToMillis(iso: String?): Long? {
        if (iso.isNullOrBlank()) return null
        val normalized = if (iso.endsWith("Z")) iso.dropLast(1) + "+00:00" else iso
        for (pattern in parsePatterns) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = fmt.parse(if (pattern.contains("'Z'")) iso else normalized)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return null
    }

    fun formatXmltvTime(millis: Long): String {
        val fmt = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(millis))
    }

    fun formatXmltvDate(millis: Long): String {
        val fmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(millis))
    }

    fun formatPlutoQueryParam(millis: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:00:00.000Z", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(millis))
    }

    fun formatClockTime(millis: Long): String {
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        return fmt.format(Date(millis))
    }

    fun findActiveProgram(channel: PlutoChannel, nowMs: Long = System.currentTimeMillis()): ActiveProgram? {
        for (item in channel.timelines) {
            val start = parseIsoToMillis(item.start) ?: continue
            val stop = parseIsoToMillis(item.stop) ?: continue
            if (nowMs in start until stop) {
                val duration = (stop - start).coerceAtLeast(1L).toFloat()
                val progress = ((nowMs - start).toFloat() / duration).coerceIn(0f, 1f)
                return ActiveProgram(item, start, stop, progress)
            }
        }
        return null
    }
}

object M3uAndEpgGenerator {

    private val EPISODE_REGEX = Regex("\\(([Ss](\\d+)[Ee](\\d+))\\)")
    private val SKIP_SLUG_REGEX = Regex("^(announcement|privacy-policy)")

    fun filterValidChannels(
        channels: List<PlutoChannel>,
        excludedCategories: Set<String> = emptySet()
    ): List<PlutoChannel> {
        val seenNumbers = HashSet<Int>()
        return channels
            .sortedBy { it.number }
            .filter { ch ->
                if (!seenNumbers.add(ch.number)) return@filter false
                if (!ch.isStitched) return@filter false
                if (SKIP_SLUG_REGEX.containsMatchIn(ch.slug)) return@filter false
                if (ch.category in excludedCategories) return@filter false
                true
            }
    }

    /**
     * Smart Single-Source M3U pointing every channel to the embedded proxy server.
     * Channels DVR Server adds only 1 custom source and the app handles multi-tuner pooling.
     */
    fun generateSmartProxyM3u(
        channels: List<PlutoChannel>,
        baseUrl: String,
        startOffset: Int = 10000,
        excludedCategories: Set<String> = emptySet()
    ): String {
        val cleanBase = baseUrl.trimEnd('/')
        return buildM3u(channels, startOffset, excludedCategories) { channel ->
            "$cleanBase/stream/${channel.id}.m3u8"
        }
    }

    /**
     * Legacy tuner-specific M3U compatible with maddox/pluto-for-channels
     * (`tuner-1-playlist.m3u` .. `tuner-12-playlist.m3u`).
     */
    fun generateTunerM3u(
        channels: List<PlutoChannel>,
        session: AuthSession,
        startOffset: Int = 10000,
        excludedCategories: Set<String> = emptySet()
    ): String {
        return buildM3u(channels, startOffset, excludedCategories) { channel ->
            session.buildStreamUrl(channel)
        }
    }

    private inline fun buildM3u(
        channels: List<PlutoChannel>,
        startOffset: Int,
        excludedCategories: Set<String>,
        urlProvider: (PlutoChannel) -> String
    ): String {
        val valid = filterValidChannels(channels, excludedCategories)
        val sb = StringBuilder("#EXTM3U\n\n")
        for (channel in valid) {
            val slug = channel.normalizedSlug(GenreMapper.conflictingChannels)
            val channelNumber = startOffset + channel.number
            val logo = sanitizeAttr(channel.safeLogoUrl)
            val art = sanitizeAttr(channel.safeArtUrl)
            val name = sanitizeAttr(channel.name)
            val group = sanitizeAttr(channel.category.ifBlank { "General" })
            val guideDesc = sanitizeAttr(
                channel.summary
                    .replace(Regex("[\\r\\n]+"), " ")
                    .replace("\"", "")
                    .replace("\u201D", "")
                    .trim()
            )
            val streamUrl = urlProvider(channel)

            sb.append(
                "#EXTINF:0 channel-id=\"$slug\" tvg-chno=\"$channelNumber\" " +
                    "channel-number=\"$channelNumber\" tvg-logo=\"$logo\" " +
                    "tvc-guide-art=\"$art\" tvc-guide-title=\"$name\" " +
                    "tvc-guide-description=\"$guideDesc\" group-title=\"$group\", $name\n"
            )
            sb.append(streamUrl).append("\n\n")
        }
        return sb.toString()
    }

    /**
     * Generates a shared XMLTV EPG document optimized for Channels DVR Server.
     */
    fun generateEpgXml(
        channels: List<PlutoChannel>,
        excludedCategories: Set<String> = emptySet()
    ): String {
        val valid = filterValidChannels(channels, excludedCategories)
        val sb = StringBuilder(valid.size * 512)
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<tv generator-info-name=\"PlutoChannels Android\">\n")

        for (channel in valid) {
            val slug = channel.normalizedSlug(GenreMapper.conflictingChannels)
            sb.append("  <channel id=\"${escapeXml(slug)}\">\n")
            sb.append("    <display-name>${escapeXml(channel.name)}</display-name>\n")
            sb.append("    <display-name>${channel.number}</display-name>\n")
            if (channel.summary.isNotBlank()) {
                sb.append("    <desc>${escapeXml(channel.summary)}</desc>\n")
            }
            if (channel.safeLogoUrl.isNotBlank()) {
                sb.append("    <icon src=\"${escapeXml(channel.safeLogoUrl)}\" />\n")
            }
            sb.append("  </channel>\n")
        }

        for (channel in valid) {
            val slug = channel.normalizedSlug(GenreMapper.conflictingChannels)
            for (programme in channel.timelines) {
                val startMs = DateUtils.parseIsoToMillis(programme.start) ?: continue
                val stopMs = DateUtils.parseIsoToMillis(programme.stop) ?: continue
                val ep = programme.episode
                val isMovie = ep.series?.type == "film"
                val isLive = ep.liveBroadcast

                val episodeNumber = resolveEpisodeNumber(ep.description, ep.season, ep.number)
                val art = if (isMovie && !ep.poster?.path.isNullOrBlank()) {
                    ep.poster!!.path
                } else {
                    ep.series?.tile?.path
                        ?.replace("w=660", "w=900")
                        ?.replace("h=660", "h=900")
                        ?.ifBlank { channel.safeArtUrl }
                        ?: channel.safeArtUrl
                }

                val mappedGenres = GenreMapper.mapGenres(ep.genre, ep.subGenre, channel.category)

                sb.append(
                    "  <programme start=\"${DateUtils.formatXmltvTime(startMs)}\" " +
                        "stop=\"${DateUtils.formatXmltvTime(stopMs)}\" " +
                        "channel=\"${escapeXml(slug)}\">\n"
                )
                sb.append("    <title lang=\"en\">${escapeXml(programme.title)}</title>\n")
                if (art.isNotBlank()) {
                    sb.append("    <icon src=\"${escapeXml(art)}\" />\n")
                }

                val oad = ep.clip?.originalReleaseDate
                val oadMs = DateUtils.parseIsoToMillis(oad)
                if (oadMs != null) {
                    sb.append("    <date>${DateUtils.formatXmltvDate(oadMs)}</date>\n")
                }
                sb.append("    <category lang=\"en\">${if (isMovie) "Movie" else "Series"}</category>\n")
                if (!ep.series?.id.isNullOrBlank()) {
                    sb.append("    <series-id system=\"pluto\">${escapeXml(ep.series!!.id)}</series-id>\n")
                }
                if (ep.description.isNotBlank() && ep.description != "No information available") {
                    sb.append("    <desc lang=\"en\">${escapeXml(ep.description)}</desc>\n")
                }
                if (ep.genre.isNotBlank() && ep.genre != "No information available") {
                    sb.append("    <category lang=\"en\">${escapeXml(ep.genre)}</category>\n")
                }
                if (ep.subGenre.isNotBlank() && ep.subGenre != "No information available") {
                    sb.append("    <category lang=\"en\">${escapeXml(ep.subGenre)}</category>\n")
                }
                if (episodeNumber != null && !isMovie && !isLive) {
                    sb.append("    <episode-num system=\"onscreen\">${escapeXml(episodeNumber)}</episode-num>\n")
                }
                if (!isMovie && !isLive && ep.id.isNotBlank()) {
                    sb.append("    <episode-num system=\"pluto\">${escapeXml(ep.id)}</episode-num>\n")
                }
                if (isLive) {
                    sb.append("    <live />\n")
                    sb.append("    <episode-num system=\"original-air-date\">${DateUtils.formatXmltvTime(startMs)}</episode-num>\n")
                } else if (!oad.isNullOrBlank()) {
                    sb.append("    <episode-num system=\"original-air-date\">${escapeXml(oad)}</episode-num>\n")
                }
                for (genre in mappedGenres) {
                    sb.append("    <category lang=\"en\">${escapeXml(genre)}</category>\n")
                }
                val subTitle = if (programme.title == ep.name) "" else ep.name
                if (!isMovie && subTitle.isNotBlank()) {
                    sb.append("    <sub-title lang=\"en\">${escapeXml(subTitle)}</sub-title>\n")
                }
                sb.append("  </programme>\n")
            }
        }

        sb.append("</tv>\n")
        return sb.toString()
    }

    fun resolveEpisodeNumber(description: String, season: Int, number: Int): String? {
        val match = EPISODE_REGEX.find(description)
        return when {
            match != null -> match.groupValues[1].uppercase(Locale.US)
            season > 0 && number > 0 -> "S${season}E${number}"
            number > 0 -> "$number"
            else -> null
        }
    }

    private fun sanitizeAttr(value: String): String =
        value.replace(Regex("[\\r\\n]+"), " ").replace("\"", "'").trim()

    fun escapeXml(input: String): String = buildString(input.length) {
        for (ch in input) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }
}
