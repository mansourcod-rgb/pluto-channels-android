package com.plutochannels.app.engine

/**
 * Genre and conflicting channel slug rules ported directly from
 * maddox/pluto-for-channels (PlutoIPTV/index.js) for optimal
 * Channels DVR Server compatibility.
 */
object GenreMapper {

    val conflictingChannels: Set<String> = setOf(
        "cnn",
        "dabl",
        "heartland",
        "newsy",
        "buzzr"
    )

    private val kidsGenres = setOf(
        "Kids", "Children & Family", "Kids' TV", "Cartoons",
        "Animals", "Family Animation", "Ages 2-4", "Ages 11-12"
    )

    private val newsGenres = setOf(
        "News + Opinion", "General News"
    )

    private val sportsGenres = setOf(
        "Sports", "Sports & Sports Highlights", "Sports Documentaries"
    )

    private val dramaGenres = setOf(
        "Crime", "Action & Adventure", "Thrillers", "Romance",
        "Sci-Fi & Fantasy", "Teen Dramas", "Film Noir", "Romantic Comedies",
        "Indie Dramas", "Romance Classics", "Crime Action", "Action Sci-Fi & Fantasy",
        "Action Thrillers", "Crime Thrillers", "Political Thrillers", "Classic Thrillers",
        "Classic Dramas", "Sci-Fi Adventure", "Romantic Dramas", "Mystery",
        "Psychological Thrillers", "Foreign Classic Dramas", "Classic Westerns", "Westerns",
        "Sci-Fi Dramas", "Supernatural Thrillers", "Mobster", "Action Classics",
        "African-American Action", "Suspense", "Family Dramas", "Alien Sci-Fi",
        "Sci-Fi Cult Classics"
    )

    private val movieGenreMap: List<Pair<String, Set<String>>> = listOf(
        "Action" to setOf(
            "Action & Adventure", "Crime Action", "Action Sci-Fi & Fantasy",
            "Action Thrillers", "Action Classics", "African-American Action"
        ),
        "Adventure" to setOf("Action & Adventure", "Sci-Fi Adventure"),
        "Crime" to setOf("Crime Action", "Crime Thrillers"),
        "Documentary" to setOf("Documentaries"),
        "Thriller" to setOf(
            "Thrillers", "Action Thrillers", "Crime Thrillers",
            "Political Thrillers", "Classic Thrillers", "Psychological Thrillers",
            "Supernatural Thrillers"
        ),
        "Science fiction" to setOf(
            "Sci-Fi & Fantasy", "Action Sci-Fi & Fantasy", "Sci-Fi Adventure",
            "Sci-Fi Dramas", "Alien Sci-Fi", "Sci-Fi Cult Classics"
        ),
        "Fantasy" to setOf("Sci-Fi & Fantasy", "Action Sci-Fi & Fantasy"),
        "Drama" to setOf(
            "Teen Dramas", "Indie Dramas", "Classic Dramas",
            "Romantic Dramas", "Sci-Fi Dramas", "Family Dramas"
        ),
        "Romantic comedy" to setOf("Romantic Comedies"),
        "Romance" to setOf("Romance", "Romance Classics", "Romantic Dramas"),
        "Western" to setOf("Classic Westerns", "Westerns"),
        "Mystery" to setOf("Suspense")
    )

    private val seriesGenreMap: List<Pair<String, Set<String>>> = listOf(
        "Animated" to setOf("Family Animation", "Cartoons"),
        "Educational" to setOf("Education & Guidance", "Instructional & Educational"),
        "News" to setOf("News and Information", "General News"),
        "History" to setOf("History & Social Studies"),
        "Politics" to setOf("Politics"),
        "Action" to setOf(
            "Action & Adventure", "Action Classics", "Martial Arts",
            "Crime Action", "Family Adventures"
        ),
        "Adventure" to setOf("Action & Adventure", "Adventures", "Sci-Fi Adventure"),
        "Reality" to setOf(
            "Reality", "Reality Drama", "Courtroom Reality",
            "Occupational Reality", "Celebrity Reality"
        ),
        "Documentary" to setOf(
            "Documentaries", "Social & Cultural Documentaries",
            "Science and Nature Documentaries", "Miscellaneous Documentaries",
            "Crime Documentaries", "Travel & Adventure Documentaries",
            "Sports Documentaries", "Military Documentaries",
            "Political Documentaries", "Foreign Documentaries",
            "Religion & Mythology Documentaries", "Historical Documentaries",
            "Biographical Documentaries", "Faith & Spirituality Documentaries"
        ),
        "Biography" to setOf("Biographical Documentaries", "Inspirational Biographies"),
        "Thriller" to setOf("Sci-Fi Thrillers", "Thrillers", "Crime Thrillers"),
        "Talk" to setOf("Talk & Variety", "Talk Show"),
        "Variety" to setOf("Sketch Comedies"),
        "Home Improvement" to setOf("Art & Design", "DIY & How To", "Home Improvement"),
        "House/garden" to setOf("Home & Garden"),
        "Science" to setOf("Science and Nature Documentaries"),
        "Nature" to setOf("Science and Nature Documentaries", "Animals"),
        "Cooking" to setOf("Cooking Instruction", "Food & Wine", "Food Stories"),
        "Travel" to setOf("Travel & Adventure Documentaries", "Travel"),
        "Western" to setOf("Westerns", "Classic Westerns"),
        "LGBTQ" to setOf("Gay & Lesbian", "Gay & Lesbian Dramas", "Gay"),
        "Game show" to setOf("Game Show"),
        "Military" to setOf("Classic War Stories"),
        "Comedy" to setOf(
            "Cult Comedies", "Spoofs and Satire", "Slapstick",
            "Classic Comedies", "Stand-Up", "Sports Comedies",
            "African-American Comedies", "Showbiz Comedies", "Sketch Comedies",
            "Teen Comedies", "Latino Comedies", "Family Comedies"
        ),
        "Crime" to setOf("Crime Action", "Crime Drama", "Crime Documentaries"),
        "Crime drama" to setOf("Crime Drama"),
        "Drama" to setOf(
            "Classic Dramas", "Family Drama", "Indie Drama",
            "Romantic Drama", "Crime Drama"
        )
    )

    private val allGenreRules: List<Pair<String, Set<String>>> =
        movieGenreMap + seriesGenreMap + listOf(
            "Children" to kidsGenres,
            "News" to newsGenres,
            "Sports" to sportsGenres,
            "Drama" to dramaGenres
        )

    fun mapGenres(episodeGenre: String, episodeSubGenre: String, channelCategory: String): List<String> {
        val matched = LinkedHashSet<String>()
        for ((targetGenre, sourceSet) in allGenreRules) {
            if (episodeGenre in sourceSet ||
                episodeSubGenre in sourceSet ||
                channelCategory in sourceSet
            ) {
                matched.add(targetGenre)
            }
        }
        return matched.toList()
    }
}
