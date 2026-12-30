package com.plutochannels.app.engine

import com.plutochannels.app.data.PlutoChannel
import com.plutochannels.app.data.PlutoClip
import com.plutochannels.app.data.PlutoEpisode
import com.plutochannels.app.data.PlutoImage
import com.plutochannels.app.data.PlutoSeries
import com.plutochannels.app.data.PlutoTimeline
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Curated preview catalog used when Preview/Demo mode is selected or when Pluto TV's
 * US/regional API is unreachable from the user's network. Includes live-anchored
 * schedules relative to the current time and public HLS test streams.
 */
object DemoCatalog {

    private const val STREAM_MUX = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"
    private const val STREAM_AKAMAI = "https://cph-p2p-msl.akamaized.net/hls/live/2000341/test/master.m3u8"
    private const val STREAM_BIPBOP = "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8"
    private const val STREAM_SINTEL = "https://bitdash-a.akamaihd.net/content/sintel/hls/playlist.m3u8"

    private fun isoUtc(ms: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(ms))
    }

    private fun buildTimelines(
        channelId: String,
        shows: List<Triple<String, String, String>>,
        genre: String,
        isMovie: Boolean = false,
        isLive: Boolean = false
    ): List<PlutoTimeline> {
        val base = (System.currentTimeMillis() / (30 * 60 * 1000L)) * (30 * 60 * 1000L) - 15 * 60 * 1000L
        return shows.mapIndexed { idx, (title, subTitle, desc) ->
            val start = base + idx * 45L * 60L * 1000L
            val stop = start + 45L * 60L * 1000L
            PlutoTimeline(
                id = "$channelId-tl-$idx",
                start = isoUtc(start),
                stop = isoUtc(stop),
                title = title,
                episode = PlutoEpisode(
                    id = "$channelId-ep-$idx",
                    season = 1,
                    number = idx + 1,
                    name = subTitle,
                    description = desc,
                    genre = genre,
                    subGenre = genre,
                    liveBroadcast = isLive && idx == 0,
                    clip = PlutoClip(originalReleaseDate = "2025-05-12T00:00:00.000Z"),
                    series = PlutoSeries(
                        id = "$channelId-series",
                        name = title,
                        type = if (isMovie) "film" else "tv"
                    )
                )
            )
        }
    }

    fun generate(): List<PlutoChannel> = listOf(
        PlutoChannel(
            id = "demo-pluto-action",
            slug = "pluto-tv-action",
            name = "Pluto TV Action",
            number = 50,
            summary = "Non-stop blockbuster action, high-speed chases, and tactical thrillers 24/7.",
            category = "Movies",
            isStitched = true,
            demoStreamUrl = STREAM_SINTEL,
            timelines = buildTimelines(
                "demo-action",
                listOf(
                    Triple("Sintel: Director's Cut", "Featured Action", "A young warrior journeys across perilous lands to rescue a dragon."),
                    Triple("Midnight Protocol", "S1E2", "An agent races to stop a satellite hijack before dawn."),
                    Triple("Iron Horizon", "Featured Action", "Deep-sea salvage crew uncovers a cold war mystery."),
                    Triple("Night Pursuit", "S1E4", "Cross-country chase through mountain highways.")
                ),
                genre = "Action & Adventure",
                isMovie = true
            )
        ),
        PlutoChannel(
            id = "demo-pluto-spotlight",
            slug = "pluto-tv-spotlight",
            name = "Pluto TV Spotlight",
            number = 100,
            summary = "Award-winning cinema, timeless classics, and curated weekend marathons.",
            category = "Movies",
            isStitched = true,
            demoStreamUrl = STREAM_MUX,
            timelines = buildTimelines(
                "demo-spotlight",
                listOf(
                    Triple("Big Buck Cinema Showcase", "Featured Film", "A playful animated feature presented in full adaptive HLS quality."),
                    Triple("The Last Harbor", "Featured Film", "Two siblings reunite to restore an old lighthouse."),
                    Triple("City Lights After Rain", "Featured Film", "Jazz musicians navigate one unforgettable night in Tokyo."),
                    Triple("Glass Architecture", "Featured Film", "Behind the world's most daring skyscrapers.")
                ),
                genre = "Classic Dramas",
                isMovie = true
            )
        ),
        PlutoChannel(
            id = "demo-pluto-news",
            slug = "cnn",
            name = "Global News Live",
            number = 210,
            summary = "Breaking international news, live briefings, and in-depth analysis around the clock.",
            category = "News + Opinion",
            isStitched = true,
            demoStreamUrl = STREAM_AKAMAI,
            timelines = buildTimelines(
                "demo-news",
                listOf(
                    Triple("World Desk Live", "Live Coverage", "Real-time headlines, market updates, and weather across continents."),
                    Triple("Tech & Economy Today", "Live Briefing", "Special report on AI hardware, broadcast streaming, and green energy."),
                    Triple("Nightly Global Wrap", "Edition", "Top stories and interviews from field correspondents.")
                ),
                genre = "General News",
                isLive = true
            )
        ),
        PlutoChannel(
            id = "demo-pluto-sports",
            slug = "pluto-tv-sports",
            name = "Pluto Sports Arena",
            number = 345,
            summary = "Live highlights, classic matches, motorsport specials, and sports documentaries.",
            category = "Sports",
            isStitched = true,
            demoStreamUrl = STREAM_BIPBOP,
            timelines = buildTimelines(
                "demo-sports",
                listOf(
                    Triple("Champions Replay", "S1E1", "Tactical breakdown of the most dramatic comebacks of the decade."),
                    Triple("Endurance Rally 24H", "S1E2", "Desert stages and night pit stops from the cockpit."),
                    Triple("Matchday Studio", "Live", "Expert commentary and live scoreboard tracker.")
                ),
                genre = "Sports",
                isLive = true
            )
        ),
        PlutoChannel(
            id = "demo-pluto-scifi",
            slug = "pluto-tv-sci-fi",
            name = "Sci-Fi Odyssey",
            number = 410,
            summary = "Space epics, time-travel mysteries, and futuristic cult classics.",
            category = "Sci-Fi & Fantasy",
            isStitched = true,
            demoStreamUrl = STREAM_SINTEL,
            timelines = buildTimelines(
                "demo-scifi",
                listOf(
                    Triple("Orbital Station Nine", "S2E5", "A mysterious radio beacon pulls a crew toward an uncharted moon."),
                    Triple("Chrono Signal", "S1E8", "Physicists receive messages sent 12 hours into the future."),
                    Triple("Solar Drift", "S3E1", "Solar sails fail halfway across the asteroid belt.")
                ),
                genre = "Sci-Fi & Fantasy"
            )
        ),
        PlutoChannel(
            id = "demo-pluto-docs",
            slug = "pluto-tv-documentaries",
            name = "Earth & Science Docs",
            number = 520,
            summary = "Explore oceans, wildlife migrations, space telescopes, and engineering marvels.",
            category = "Documentaries",
            isStitched = true,
            demoStreamUrl = STREAM_MUX,
            timelines = buildTimelines(
                "demo-docs",
                listOf(
                    Triple("Deep Blue Atlas", "S1E3", "Hydrothermal vents and bioluminescent ecosystems four kilometers down."),
                    Triple("Saharan Skies", "S1E4", "Stargazing expeditions beneath North Africa's clearest desert skies."),
                    Triple("Engineering Megastructures", "S2E1", "Suspension bridges built to withstand extreme winds.")
                ),
                genre = "Science and Nature Documentaries"
            )
        ),
        PlutoChannel(
            id = "demo-pluto-comedy",
            slug = "pluto-tv-comedy",
            name = "Comedy Central Hits",
            number = 615,
            summary = "Stand-up specials, classic sitcom marathons, and late-night laughs.",
            category = "Comedy",
            isStitched = true,
            demoStreamUrl = STREAM_BIPBOP,
            timelines = buildTimelines(
                "demo-comedy",
                listOf(
                    Triple("Stand-Up Spotlight", "S4E2", "An evening of sharp observational comedy recorded live."),
                    Triple("Apartment 4B", "S2E11", "A surprise dinner party spins completely out of control."),
                    Triple("Office Chaos", "S1E6", "When the Wi-Fi goes out for an entire afternoon.")
                ),
                genre = "Classic Comedies"
            )
        ),
        PlutoChannel(
            id = "demo-pluto-kids",
            slug = "pluto-tv-kids",
            name = "Kids & Animation",
            number = 710,
            summary = "Wholesome cartoons, nature adventures, and family-friendly animated movies.",
            category = "Kids",
            isStitched = true,
            demoStreamUrl = STREAM_MUX,
            timelines = buildTimelines(
                "demo-kids",
                listOf(
                    Triple("Forest Friends", "S1E1", "A curious bunny protects the meadow from cheeky squirrels."),
                    Triple("Robo Builders", "S2E4", "Young inventors team up to fix the town's clock tower."),
                    Triple("Cloud Explorers", "S1E7", "Airship adventures above floating islands.")
                ),
                genre = "Family Animation"
            )
        ),
        PlutoChannel(
            id = "demo-pluto-drama",
            slug = "heartland",
            name = "Drama Showcase",
            number = 805,
            summary = "Gripping courtroom dramas, mystery miniseries, and acclaimed indie films.",
            category = "Drama",
            isStitched = true,
            demoStreamUrl = STREAM_SINTEL,
            timelines = buildTimelines(
                "demo-drama",
                listOf(
                    Triple("The North Bridge Case", "S1E3", "A forgotten photograph reshapes a high-profile trial."),
                    Triple("Letters from Algiers", "S1E2", "A family uncovers stories spanning three generations."),
                    Triple("Harbor Watch", "S2E5", "Storm warnings bring rival crews together.")
                ),
                genre = "Crime Drama"
            )
        ),
        PlutoChannel(
            id = "demo-pluto-history",
            slug = "pluto-tv-history",
            name = "History Chronicles",
            number = 890,
            summary = "Ancient civilizations, maritime trade routes, and pivotal moments in history.",
            category = "History",
            isStitched = true,
            demoStreamUrl = STREAM_AKAMAI,
            timelines = buildTimelines(
                "demo-history",
                listOf(
                    Triple("Mediterranean Trade", "S1E1", "How ports connected Africa, Europe, and Asia for millennia."),
                    Triple("Astronomy Pioneers", "S1E4", "Astrolabes, observatories, and the mapping of the night sky."),
                    Triple("Lost Libraries", "S2E2", "Rediscovering scrolls preserved inside desert monasteries.")
                ),
                genre = "History & Social Studies"
            )
        ),
        PlutoChannel(
            id = "demo-pluto-cooking",
            slug = "pluto-tv-food",
            name = "Culinary Kitchen",
            number = 940,
            summary = "Global street food, artisan baking, and chef masterclasses.",
            category = "Lifestyle",
            isStitched = true,
            demoStreamUrl = STREAM_BIPBOP,
            timelines = buildTimelines(
                "demo-cooking",
                listOf(
                    Triple("Spice Markets", "S3E2", "Aromatic blends, slow-cooked tagines, and flatbread traditions."),
                    Triple("Artisan Sourdough", "S1E5", "Fermentation techniques for crisp crusts at home."),
                    Triple("Coastal Plates", "S2E3", "Simple grilled seafood recipes from family kitchens.")
                ),
                genre = "Cooking Instruction"
            )
        ),
        PlutoChannel(
            id = "demo-pluto-music",
            slug = "pluto-tv-music",
            name = "Live Concerts & Lounge",
            number = 990,
            summary = "Acoustic sessions, festival replays, and ambient music visuals 24 hours a day.",
            category = "Music",
            isStitched = true,
            demoStreamUrl = STREAM_AKAMAI,
            timelines = buildTimelines(
                "demo-music",
                listOf(
                    Triple("Rooftop Jazz Sessions", "Live", "Intimate late-evening quartets performed live."),
                    Triple("Mediterranean Acoustic", "S1E3", "Oud, guitar, and percussion fusion under the stars."),
                    Triple("Synthwave Horizon", "Mix", "Relaxing instrumental grooves for late-night viewing.")
                ),
                genre = "Music",
                isLive = true
            )
        )
    )
}
