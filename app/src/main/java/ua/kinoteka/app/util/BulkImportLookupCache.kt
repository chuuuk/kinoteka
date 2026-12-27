package ua.kinoteka.app.util

import ua.kinoteka.app.data.model.TmdbDetailedItem
import ua.kinoteka.app.data.model.TmdbEpisodeInfo
import ua.kinoteka.app.data.model.TmdbSearchResult

class BulkImportLookupCache {

    private val searchResults = mutableMapOf<String, List<TmdbSearchResult>>()
    private val details = mutableMapOf<String, TmdbDetailedItem>()
    private val episodes = mutableMapOf<String, TmdbEpisodeInfo?>()
    private val seasonEpisodes = mutableMapOf<String, List<TmdbEpisodeInfo>>()
    private val imdbFindResults = mutableMapOf<String, TmdbSearchResult?>()

    var searchCalls = 0
        private set
    var detailsCalls = 0
        private set
    var episodeCalls = 0
        private set
    var seasonEpisodeCalls = 0
        private set
    var imdbFindCalls = 0
        private set

    suspend fun search(
        key: String,
        loader: suspend () -> List<TmdbSearchResult>
    ): List<TmdbSearchResult> {
        searchResults[key]?.let { return it }
        searchCalls++
        val value = loader()
        searchResults[key] = value
        return value
    }

    suspend fun details(
        key: String,
        loader: suspend () -> TmdbDetailedItem
    ): TmdbDetailedItem {
        details[key]?.let { return it }
        detailsCalls++
        val value = loader()
        details[key] = value
        return value
    }

    suspend fun episode(
        key: String,
        loader: suspend () -> TmdbEpisodeInfo?
    ): TmdbEpisodeInfo? {
        if (episodes.containsKey(key)) return episodes[key]
        episodeCalls++
        val value = loader()
        episodes[key] = value
        return value
    }

    suspend fun seasonEpisodes(
        key: String,
        loader: suspend () -> List<TmdbEpisodeInfo>
    ): List<TmdbEpisodeInfo> {
        seasonEpisodes[key]?.let { return it }
        seasonEpisodeCalls++
        val value = loader()
        seasonEpisodes[key] = value
        return value
    }

    suspend fun findByImdb(
        key: String,
        loader: suspend () -> TmdbSearchResult?
    ): TmdbSearchResult? {
        if (imdbFindResults.containsKey(key)) return imdbFindResults[key]
        imdbFindCalls++
        val value = loader()
        imdbFindResults[key] = value
        return value
    }

    fun clear() {
        searchResults.clear()
        details.clear()
        episodes.clear()
        seasonEpisodes.clear()
        imdbFindResults.clear()
        searchCalls = 0
        detailsCalls = 0
        episodeCalls = 0
        seasonEpisodeCalls = 0
        imdbFindCalls = 0
    }
}