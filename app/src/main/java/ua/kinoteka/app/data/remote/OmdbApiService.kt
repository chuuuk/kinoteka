package ua.kinoteka.app.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import ua.kinoteka.app.util.AppLogger
import ua.kinoteka.app.util.LogSource

class OmdbApiService(private val client: OkHttpClient) {

    suspend fun fetchImdbRating(imdbId: String?, apiKey: String): Double? = withContext(Dispatchers.IO) {
        if (imdbId.isNullOrBlank() || apiKey.isBlank()) return@withContext null
        try {
            AppLogger.info(LogSource.OMDB, "Запит IMDb рейтингу для $imdbId")
            val url = "https://www.omdbapi.com/".toHttpUrl().newBuilder()
                .addQueryParameter("i", imdbId)
                .addQueryParameter("apikey", apiKey.trim())
                .build()

            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    AppLogger.warn(LogSource.OMDB, "HTTP ${response.code} для $imdbId")
                    return@withContext null
                }
                val json = JSONObject(body)
                if (json.optString("Response") != "True") {
                    val err = json.optString("Error", "Невідома помилка")
                    AppLogger.warn(LogSource.OMDB, "OMDb для $imdbId: $err")
                    return@withContext null
                }
                val ratingStr = json.optString("imdbRating", "")
                val parsed = ratingStr.toDoubleOrNull()?.takeIf { it > 0.0 }
                AppLogger.info(LogSource.OMDB, "IMDb $imdbId -> ${parsed ?: "N/A"}")
                parsed
            }
        } catch (e: Exception) {
            AppLogger.error(LogSource.OMDB, "Помилка OMDb для $imdbId", e)
            null
        }
    }

    data class OmdbEnrichment(
        val imdbRating: Double? = null,
        val awards: String? = null
    )

    suspend fun fetchEnrichment(imdbId: String?, apiKey: String): OmdbEnrichment? = withContext(Dispatchers.IO) {
        if (imdbId.isNullOrBlank() || apiKey.isBlank()) return@withContext null
        try {
            val url = "https://www.omdbapi.com/".toHttpUrl().newBuilder()
                .addQueryParameter("i", imdbId)
                .addQueryParameter("apikey", apiKey.trim())
                .build()
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val json = JSONObject(response.body?.string().orEmpty())
                if (json.optString("Response") != "True") return@withContext null
                val rating = json.optString("imdbRating", "").toDoubleOrNull()?.takeIf { it > 0.0 }
                val awards = json.optString("Awards", "").trim().takeIf { it.isNotBlank() && !it.equals("N/A", ignoreCase = true) }
                OmdbEnrichment(imdbRating = rating, awards = awards)
            }
        } catch (_: Exception) {
            null
        }
    }
}
