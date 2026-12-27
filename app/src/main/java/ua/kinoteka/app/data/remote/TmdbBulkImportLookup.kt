package ua.kinoteka.app.data.remote

import ua.kinoteka.app.data.model.TmdbDetailedItem
import ua.kinoteka.app.data.model.TmdbEpisodeInfo
import ua.kinoteka.app.data.model.TmdbSearchResult
import ua.kinoteka.app.util.BulkImportLookup

class TmdbBulkImportLookup(
    private val api: TmdbApiService
) : BulkImportLookup {

    override suspend fun search(
        query: String,
        mediaType: String,
        year: Int?,
        apiKey: String
    ): List<TmdbSearchResult> = api.searchTyped(query, mediaType, year, apiKey)

    override suspend fun findByImdbId(imdbId: String, apiKey: String): TmdbSearchResult? =
        api.findByImdbId(imdbId, apiKey)

    override suspend fun fetchDetails(
        tmdbId: Int,
        mediaType: String,
        apiKey: String
    ): TmdbDetailedItem = api.fetchDetails(tmdbId, mediaType, apiKey)

    override suspend fun fetchEpisode(
        seriesTmdbId: Int,
        seasonNumber: Int,
        episodeNumber: Int,
        apiKey: String
    ): TmdbEpisodeInfo? = api.fetchEpisode(seriesTmdbId, seasonNumber, episodeNumber, apiKey)

    override suspend fun fetchSeasonEpisodes(
        seriesTmdbId: Int,
        seasonNumber: Int,
        apiKey: String
    ): List<TmdbEpisodeInfo> = api.fetchSeasonEpisodeList(seriesTmdbId, seasonNumber, apiKey)
}