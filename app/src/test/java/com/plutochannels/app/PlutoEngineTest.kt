package com.plutochannels.app

import com.plutochannels.app.data.AppSettings
import com.plutochannels.app.data.AuthMode
import com.plutochannels.app.data.AuthSession
import com.plutochannels.app.data.DataSourceType
import com.plutochannels.app.data.PlutoChannel
import com.plutochannels.app.data.PlutoEpisode
import com.plutochannels.app.data.PlutoSeries
import com.plutochannels.app.data.PlutoTimeline
import com.plutochannels.app.engine.DemoCatalog
import com.plutochannels.app.engine.GenreMapper
import com.plutochannels.app.engine.M3uAndEpgGenerator
import com.plutochannels.app.engine.PlutoApiClient
import com.plutochannels.app.server.EmbeddedHttpServer
import com.plutochannels.app.server.TunerPoolManager
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL

class PlutoEngineTest {

    @Test
    fun conflictingChannelSlugsArePrefixed() {
        val cnn = PlutoChannel(id = "1", slug = "cnn", name = "CNN", number = 10, isStitched = true)
        val regular = PlutoChannel(id = "2", slug = "sci-fi", name = "Sci-Fi", number = 20, isStitched = true)
        assertEquals("pluto-cnn", cnn.normalizedSlug(GenreMapper.conflictingChannels))
        assertEquals("sci-fi", regular.normalizedSlug(GenreMapper.conflictingChannels))
    }

    @Test
    fun smartProxyM3uIncludesChannelsDvrTagsAndOffset() {
        val channels = DemoCatalog.generate()
        val m3u = M3uAndEpgGenerator.generateSmartProxyM3u(
            channels = channels,
            baseUrl = "http://192.168.1.50:8080",
            startOffset = 10000
        )
        assertTrue(m3u.startsWith("#EXTM3U"))
        assertTrue(m3u.contains("channel-id=\"pluto-cnn\""))
        assertTrue(m3u.contains("tvg-chno=\"10345\""))
        assertTrue(m3u.contains("channel-number=\"10345\""))
        assertTrue(m3u.contains("tvc-guide-title=\"Pluto Sports Arena\""))
        assertTrue(m3u.contains("http://192.168.1.50:8080/stream/demo-pluto-sports.m3u8"))
    }

    @Test
    fun legacyTunerM3uBuildsAuthenticatedStitcherUrl() {
        val channel = PlutoChannel(
            id = "656535fc2c46f30008870fae",
            slug = "action",
            name = "Action",
            number = 100,
            category = "Movies",
            summary = "Action \"non-stop\"\nmovies",
            isStitched = true
        )
        val session = AuthSession(
            tunerId = "tuner-1",
            deviceId = "dev-123",
            sessionToken = "jwt-abc",
            stitcherParams = "deviceType=web&sid=1"
        )
        val m3u = M3uAndEpgGenerator.generateTunerM3u(listOf(channel), session, startOffset = 80000)
        assertTrue(m3u.contains("tvg-chno=\"80100\""))
        assertTrue(
            m3u.contains(
                "https://cfd-v4-service-channel-stitcher-use1-1.prd.pluto.tv/v2/stitch/hls/channel/" +
                    "656535fc2c46f30008870fae/master.m3u8?deviceType=web&sid=1&jwt=jwt-abc&masterJWTPassthrough=true&includeExtendedEvents=true"
            )
        )
    }

    @Test
    fun epgXmlEscapesSpecialCharactersAndMapsGenres() {
        val channel = PlutoChannel(
            id = "c1",
            slug = "newsy",
            name = "News & Talk",
            number = 55,
            category = "General News",
            isStitched = true,
            timelines = listOf(
                PlutoTimeline(
                    id = "t1",
                    start = "2026-12-30T10:00:00.000Z",
                    stop = "2026-12-30T11:00:00.000Z",
                    title = "Q&A <Live>",
                    episode = PlutoEpisode(
                        id = "ep1",
                        description = "Special report (S2E5) on space & tech",
                        genre = "General News",
                        liveBroadcast = false,
                        series = PlutoSeries(id = "ser1", type = "tv")
                    )
                )
            )
        )
        val xml = M3uAndEpgGenerator.generateEpgXml(listOf(channel))
        assertTrue(xml.contains("<channel id=\"pluto-newsy\">"))
        assertTrue(xml.contains("Q&amp;A &lt;Live&gt;"))
        assertTrue(xml.contains("<episode-num system=\"onscreen\">S2E5</episode-num>"))
        assertTrue(xml.contains("<category lang=\"en\">News</category>"))
    }

    @Test
    fun excludedCategoriesAndAnnouncementSlugsAreFiltered() {
        val channels = listOf(
            PlutoChannel(id = "1", slug = "announcement-1", name = "Notice", number = 1, isStitched = true),
            PlutoChannel(id = "2", slug = "kids-ch", name = "Kids", number = 2, category = "Kids", isStitched = true),
            PlutoChannel(id = "3", slug = "movie-ch", name = "Movies", number = 3, category = "Movies", isStitched = true)
        )
        val filtered = M3uAndEpgGenerator.filterValidChannels(channels, setOf("Kids"))
        assertEquals(1, filtered.size)
        assertEquals("movie-ch", filtered.first().slug)
    }

    @Test
    fun embeddedHttpServerServesAllEndpointsAndRedirectsStream() = runTest {
        val pool = TunerPoolManager(PlutoApiClient())
        val channels = DemoCatalog.generate()
        pool.initializePool(
            tunerCount = 4,
            authMode = AuthMode.DEMO_PREVIEW,
            username = "",
            password = ""
        )

        val testPort = 18089
        val server = EmbeddedHttpServer(
            tunerPool = pool,
            channelsProvider = { channels },
            settingsProvider = { AppSettings(tunerCount = 4, serverPort = testPort, authMode = AuthMode.DEMO_PREVIEW) },
            dataSourceProvider = { DataSourceType.DEMO_PREVIEW }
        )
        server.start(testPort)
        try {
            // 1. Smart M3U
            val m3uConn = URL("http://127.0.0.1:$testPort/playlist.m3u").openConnection() as HttpURLConnection
            assertEquals(200, m3uConn.responseCode)
            val m3uBody = m3uConn.inputStream.bufferedReader().readText()
            assertTrue(m3uBody.contains("#EXTM3U"))
            assertTrue(m3uBody.contains("/stream/demo-pluto-action.m3u8"))

            // 2. Shared EPG
            val epgConn = URL("http://127.0.0.1:$testPort/epg.xml").openConnection() as HttpURLConnection
            assertEquals(200, epgConn.responseCode)
            val epgBody = epgConn.inputStream.bufferedReader().readText()
            assertTrue(epgBody.contains("<tv"))
            assertTrue(epgBody.contains("pluto-cnn"))

            // 3. Legacy tuner playlist
            val tunerConn = URL("http://127.0.0.1:$testPort/tuner-2-playlist.m3u").openConnection() as HttpURLConnection
            assertEquals(200, tunerConn.responseCode)
            assertTrue(tunerConn.inputStream.bufferedReader().readText().contains("#EXTM3U"))

            // 4. Smart proxy redirect
            val streamConn = URL("http://127.0.0.1:$testPort/stream/demo-pluto-action.m3u8").openConnection() as HttpURLConnection
            streamConn.instanceFollowRedirects = false
            assertEquals(302, streamConn.responseCode)
            val location = streamConn.getHeaderField("Location")
            assertFalse(location.isNullOrBlank())
            assertTrue(location.endsWith(".m3u8"))

            // 5. Status JSON API
            val apiConn = URL("http://127.0.0.1:$testPort/api/status").openConnection() as HttpURLConnection
            assertEquals(200, apiConn.responseCode)
            val apiJson = apiConn.inputStream.bufferedReader().readText()
            assertTrue(apiJson.contains("\"activeStreams\":1"))
            assertTrue(apiJson.contains("\"channels\":12"))
        } finally {
            server.stop()
        }
    }
}
