package ua.kinoteka.app.util

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import ua.kinoteka.app.data.local.CustomListEntity
import ua.kinoteka.app.data.local.FilmEntity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupListEntry(
    val id: String,
    val name: String
)

data class BackupMovieEntry(
    val tmdbId: Int,
    val imdbId: String?,
    val mediaType: String,
    val title: String,
    val isWatched: Boolean,
    val isRewatch: Boolean,
    val listIds: List<String>,
    val collectionId: Int?,
    val collectionName: String?,
    val addedAt: Long
)

data class KinotekaBackupPayload(
    val version: Int,
    val exportedAt: Long,
    val lists: List<BackupListEntry>,
    val movies: List<BackupMovieEntry>
)

data class AutoBackupInfo(
    val exists: Boolean,
    val lastModified: Long,
    val sizeBytes: Long
)

data class BackupRestoreSummary(
    val restoredLists: Int,
    val restoredMovies: Int,
    val skippedMovies: Int
)

/**
 * Lightweight JSON backup (~30–50 KB) storing only essential IDs, flags, lists, and collection links.
 * Full metadata (posters, overviews, ratings) is hydrated in the background from TMDB upon restore.
 */
object BackupManager {
    private const val BACKUP_VERSION = 1
    private const val AUTO_BACKUP_FILENAME = "kinoteka_autobackup.json"

    fun defaultExportFilename(): String {
        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return "kinoteka-backup-$dateStr.json"
    }

    fun autoBackupFile(context: Context): File = File(context.filesDir, AUTO_BACKUP_FILENAME)

    fun getAutoBackupInfo(context: Context): AutoBackupInfo? {
        val file = autoBackupFile(context)
        if (!file.exists() || file.length() <= 2L) return null
        return AutoBackupInfo(
            exists = true,
            lastModified = file.lastModified(),
            sizeBytes = file.length()
        )
    }

    fun serialize(
        films: List<FilmEntity>,
        lists: List<CustomListEntity>
    ): String {
        val personalFilms = films.filter { it.isPersonal }
        val root = JSONObject().apply {
            put("version", BACKUP_VERSION)
            put("exportedAt", System.currentTimeMillis())

            val listsArr = JSONArray()
            lists.forEach { list ->
                listsArr.put(
                    JSONObject()
                        .put("id", list.name)
                        .put("name", list.name)
                )
            }
            put("lists", listsArr)

            val moviesArr = JSONArray()
            personalFilms.forEach { film ->
                val listIdsArr = JSONArray()
                film.customLists.forEach { listIdsArr.put(it) }
                val mObj = JSONObject()
                    .put("tmdbId", film.tmdbId)
                    .put("imdbId", film.imdbId ?: JSONObject.NULL)
                    .put("mediaType", film.mediaType)
                    .put("title", film.titleUk)
                    .put("isWatched", film.isWatched)
                    .put("isRewatch", film.isRewatch)
                    .put("listIds", listIdsArr)
                    .put("collectionId", film.collectionId ?: JSONObject.NULL)
                    .put("collectionName", film.collectionName ?: JSONObject.NULL)
                    .put("addedAt", film.addedAt)
                moviesArr.put(mObj)
            }
            put("movies", moviesArr)
        }
        return root.toString()
    }

    fun parse(rawJson: String): Result<KinotekaBackupPayload> = runCatching {
        val root = JSONObject(rawJson.trim())
        val version = root.optInt("version", 1)
        val exportedAt = root.optLong("exportedAt", System.currentTimeMillis())

        val lists = mutableListOf<BackupListEntry>()
        val listsArr = root.optJSONArray("lists")
        if (listsArr != null) {
            for (i in 0 until listsArr.length()) {
                val obj = listsArr.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                val id = obj.optString("id", name).trim().ifBlank { name }
                if (name.isNotBlank()) {
                    lists.add(BackupListEntry(id = id, name = name))
                }
            }
        }
        val listIdToName = lists.associate { it.id to it.name }

        val movies = mutableListOf<BackupMovieEntry>()
        val moviesArr = root.optJSONArray("movies")
        if (moviesArr != null) {
            for (i in 0 until moviesArr.length()) {
                val obj = moviesArr.optJSONObject(i) ?: continue
                val tmdbId = obj.optInt("tmdbId", -1)
                if (tmdbId <= 0) continue
                val mediaType = obj.optString("mediaType", "movie").lowercase()
                    .let { if (it == "tv") "tv" else "movie" }
                val title = obj.optString("title", "").trim().ifBlank { "#$tmdbId" }
                val imdbId = obj.optString("imdbId", "").takeIf { it.isNotBlank() && it != "null" }
                val listIdsArr = obj.optJSONArray("listIds")
                val resolvedLists = mutableListOf<String>()
                if (listIdsArr != null) {
                    for (j in 0 until listIdsArr.length()) {
                        val rawId = listIdsArr.optString(j, "").trim()
                        if (rawId.isNotBlank()) {
                            resolvedLists.add(listIdToName[rawId] ?: rawId)
                        }
                    }
                }
                val colId = if (obj.has("collectionId") && !obj.isNull("collectionId")) {
                    obj.optInt("collectionId", -1).takeIf { it > 0 }
                } else null
                val colName = obj.optString("collectionName", "")
                    .takeIf { it.isNotBlank() && it != "null" }

                movies.add(
                    BackupMovieEntry(
                        tmdbId = tmdbId,
                        imdbId = imdbId,
                        mediaType = mediaType,
                        title = title,
                        isWatched = obj.optBoolean("isWatched", false),
                        isRewatch = obj.optBoolean("isRewatch", false),
                        listIds = resolvedLists.distinct(),
                        collectionId = colId,
                        collectionName = colName,
                        addedAt = obj.optLong("addedAt", System.currentTimeMillis())
                    )
                )
            }
        }

        require(lists.isNotEmpty() || movies.isNotEmpty()) {
            "Файл бекапу порожній або має невірний формат"
        }

        KinotekaBackupPayload(
            version = version,
            exportedAt = exportedAt,
            lists = lists,
            movies = movies
        )
    }

    fun writeAutoBackup(
        context: Context,
        films: List<FilmEntity>,
        lists: List<CustomListEntity>
    ) {
        val personalFilms = films.filter { it.isPersonal }
        if (personalFilms.isEmpty() && lists.isEmpty()) return
        runCatching {
            val json = serialize(personalFilms, lists)
            val target = autoBackupFile(context)
            val tmp = File(context.filesDir, "$AUTO_BACKUP_FILENAME.tmp")
            tmp.writeText(json, Charsets.UTF_8)
            tmp.renameTo(target)
        }.onFailure { err ->
            AppLogger.warn(LogSource.APP, "Не вдалося записати локальний автобекап: ${err.message}")
        }
    }
}
