package ua.kinoteka.app.data.model

import org.json.JSONArray
import org.json.JSONObject
import ua.kinoteka.app.data.local.FilmEntity

data class ImportHistoryEntry(
    val id: String,
    val timestamp: Long,
    val sourceLabel: String,
    val itemCount: Int,
    val createdKeys: List<String>,
    val targetLists: List<String> = emptyList(),
    val createdSnapshots: Map<String, Long> = emptyMap(),
    val attachedExistingKeys: List<String> = emptyList()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("timestamp", timestamp)
        put("sourceLabel", sourceLabel)
        put("itemCount", itemCount)
        put("createdKeys", JSONArray(createdKeys))
        put("targetLists", JSONArray(targetLists))
        val snapObj = JSONObject()
        createdSnapshots.forEach { (k, v) -> snapObj.put(k, v) }
        put("createdSnapshots", snapObj)
        put("attachedExistingKeys", JSONArray(attachedExistingKeys))
    }

    companion object {
        fun fromJson(obj: JSONObject): ImportHistoryEntry? {
            val id = obj.optString("id", "").trim()
            if (id.isEmpty()) return null
            val timestamp = obj.optLong("timestamp", 0L)
            val sourceLabel = obj.optString("sourceLabel", "Масовий імпорт").ifBlank { "Масовий імпорт" }
            val itemCount = obj.optInt("itemCount", 0).coerceAtLeast(0)
            val createdKeys = obj.optJSONArray("createdKeys").toStringList()
            val targetLists = obj.optJSONArray("targetLists").toStringList()
            val attachedExistingKeys = obj.optJSONArray("attachedExistingKeys").toStringList()
            val snapshots = linkedMapOf<String, Long>()
            val snapObj = obj.optJSONObject("createdSnapshots")
            if (snapObj != null) {
                val keys = snapObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    snapshots[k] = snapObj.optLong(k, 0L)
                }
            }
            return ImportHistoryEntry(
                id = id,
                timestamp = timestamp,
                sourceLabel = sourceLabel,
                itemCount = itemCount,
                createdKeys = createdKeys,
                targetLists = targetLists,
                createdSnapshots = snapshots,
                attachedExistingKeys = attachedExistingKeys
            )
        }

        fun listToJsonString(entries: List<ImportHistoryEntry>): String {
            val arr = JSONArray()
            entries.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }

        fun listFromJsonString(raw: String?): List<ImportHistoryEntry> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        fromJson(obj)?.let(::add)
                    }
                }
            }.getOrDefault(emptyList())
        }

        private fun JSONArray?.toStringList(): List<String> {
            if (this == null) return emptyList()
            return buildList {
                for (i in 0 until length()) {
                    val v = optString(i, "").trim()
                    if (v.isNotEmpty()) add(v)
                }
            }
        }
    }
}

data class ImportHistoryRollbackPlan(
    val filmsToDelete: List<FilmEntity>,
    val detachUpdates: List<Pair<FilmEntity, List<String>>>,
    val preservedModifiedCount: Int
)

object ImportHistoryRollbackPlanner {
    /**
     * Plans a safe rollback of an import batch:
     * - Only deletes items created by this batch that have NOT been manually modified since import.
     * - Detaches batch [ImportHistoryEntry.targetLists] from pre-existing items attached during import
     *   (and leaves any unrelated user lists intact).
     * - Preserves any item that was manually modified after creation (only detaching batch lists).
     */
    fun plan(
        entry: ImportHistoryEntry,
        currentFilms: List<FilmEntity>
    ): ImportHistoryRollbackPlan {
        val byId = currentFilms.associateBy { it.id }
        val targetListsSet = entry.targetLists.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val createdSet = entry.createdKeys.toSet()

        val toDelete = mutableListOf<FilmEntity>()
        val toDetach = mutableListOf<Pair<FilmEntity, List<String>>>()
        var preservedModified = 0

        entry.createdKeys.distinct().forEach { key ->
            val film = byId[key] ?: return@forEach
            val recordedUpdatedAt = entry.createdSnapshots[key]
            val isUntouched = if (recordedUpdatedAt != null && recordedUpdatedAt > 0L) {
                film.updatedAt == recordedUpdatedAt
            } else {
                film.updatedAt == film.addedAt
            }
            val listMatchesBatch = film.customLists.all { it in targetListsSet } || targetListsSet.isEmpty()
            if (isUntouched && listMatchesBatch && !film.isFavorite) {
                toDelete.add(film)
            } else {
                preservedModified++
                if (targetListsSet.isNotEmpty()) {
                    val remaining = film.customLists.filterNot { it in targetListsSet }
                    if (remaining != film.customLists) {
                        toDetach.add(film to remaining)
                    }
                }
            }
        }

        if (targetListsSet.isNotEmpty()) {
            entry.attachedExistingKeys.distinct().forEach { key ->
                if (key in createdSet) return@forEach
                val film = byId[key] ?: return@forEach
                val remaining = film.customLists.filterNot { it in targetListsSet }
                if (remaining != film.customLists) {
                    toDetach.add(film to remaining)
                }
            }
        }

        return ImportHistoryRollbackPlan(
            filmsToDelete = toDelete,
            detachUpdates = toDetach,
            preservedModifiedCount = preservedModified
        )
    }
}
