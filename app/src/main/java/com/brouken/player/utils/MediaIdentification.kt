package com.brouken.player.utils

/** Media identity that is independent from intro-skip availability. */
object MediaIdentification {
    private val IMDB_ID = Regex("\\btt\\d{7,10}\\b", RegexOption.IGNORE_CASE)

    enum class Type { MOVIE, SERIES, UNKNOWN }

    data class Parsed(
        val imdbId: String?,
        val title: String,
        val year: Int?,
        val season: Int?,
        val episode: Int?,
        val typeHint: Type
    )

    fun explicitImdbId(value: String?): String? =
        value?.let { IMDB_ID.find(it)?.value?.lowercase() }

    fun parse(title: String): Parsed {
        val cleaned = NameCleaner.clean(title)
        val isEpisode = cleaned.season != null && cleaned.episode != null
        return Parsed(
            imdbId = explicitImdbId(title),
            title = cleaned.showName,
            year = cleaned.year,
            season = cleaned.season,
            episode = cleaned.episode,
            typeHint = if (isEpisode) Type.SERIES else Type.UNKNOWN
        )
    }
}
