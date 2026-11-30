package ua.kinoteka.app.util

import org.json.JSONObject
import ua.kinoteka.app.data.model.FirebaseCustomConfig

data class UniversalConfigImport(
    val tmdbKey: String? = null,
    val omdbKey: String? = null,
    val geminiKey: String? = null,
    val firebaseConfig: FirebaseCustomConfig? = null
) {
    val isEmpty: Boolean
        get() = tmdbKey == null && omdbKey == null && geminiKey == null && firebaseConfig == null

    fun summaryLabels(): List<String> = buildList {
        if (tmdbKey != null) add("TMDB")
        if (omdbKey != null) add("OMDb")
        if (geminiKey != null) add("Gemini")
        if (firebaseConfig != null) add("Firebase (${firebaseConfig.projectId})")
    }
}

object UniversalConfigParser {

    fun parse(rawInput: String): Result<UniversalConfigImport> = runCatching {
        val text = rawInput.trim()
        require(text.isNotEmpty()) { "Вміст конфігурації порожній" }

        var tmdbKey: String? = null
        var omdbKey: String? = null
        var geminiKey: String? = null
        var firebaseConfig: FirebaseCustomConfig? = null

        // 1. Scan ALL balanced top-level JSON objects anywhere in the file
        // (supports pure JSON files AND combined kinoteka_config.txt + raw google-services.json!)
        val embeddedJsonBlocks = extractTopLevelJsonBlocks(text)
        for (block in embeddedJsonBlocks) {
            val fromJson = parseJsonObject(block)
            if (fromJson != null) {
                if (tmdbKey == null && fromJson.tmdbKey != null) tmdbKey = fromJson.tmdbKey
                if (omdbKey == null && fromJson.omdbKey != null) omdbKey = fromJson.omdbKey
                if (geminiKey == null && fromJson.geminiKey != null) geminiKey = fromJson.geminiKey
                if (firebaseConfig == null && fromJson.firebaseConfig != null) {
                    firebaseConfig = fromJson.firebaseConfig
                }
            }
        }

        // 2. Also scan key=value / key:value plain-text lines (outside or alongside JSON blocks)
        val lines = text.lines()
        var idx = 0
        while (idx < lines.size) {
            val line = lines[idx].trim()
            idx++
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) continue
            // Skip lines that look like JSON object properties when already inside JSON
            if (line.startsWith("\"") || line.startsWith("{") || line.startsWith("}") || line.startsWith("[") || line.startsWith("]")) {
                continue
            }

            val sepIdx = findKeySeparator(line)
            if (sepIdx <= 0) continue

            val rawKey = line.substring(0, sepIdx).trim().lowercase().replace("-", "_")
            var rawVal = line.substring(sepIdx + 1).trim()

            // Support multi-line JSON value after FIREBASE={ ... }
            if (isFirebaseKey(rawKey) && rawVal.startsWith("{") && !isBalancedJson(rawVal)) {
                val sb = StringBuilder(rawVal)
                while (idx < lines.size && !isBalancedJson(sb.toString())) {
                    sb.append("\n").append(lines[idx])
                    idx++
                }
                rawVal = sb.toString().trim()
            }

            val value = stripQuotes(rawVal).trim()
            if (value.isEmpty()) continue

            when (rawKey) {
                "tmdb", "tmdb_key", "tmdb_api_key", "tmdb_token" -> tmdbKey = value
                "omdb", "omdb_key", "omdb_api_key" -> omdbKey = value
                "gemini", "gemini_key", "gemini_api_key" -> geminiKey = value
                "firebase", "firebase_config", "firebase_b64", "firebase_base64", "google_services" -> {
                    FirebaseCustomConfig.fromBase64OrJson(value).getOrNull()?.let {
                        firebaseConfig = it
                    }
                }
            }
        }

        // 3. Fallback: whole text might be a single Base64-encoded Firebase config
        if (tmdbKey == null && omdbKey == null && geminiKey == null && firebaseConfig == null) {
            firebaseConfig = FirebaseCustomConfig.fromBase64OrJson(text).getOrNull()
        }

        val result = UniversalConfigImport(
            tmdbKey = tmdbKey,
            omdbKey = omdbKey,
            geminiKey = geminiKey,
            firebaseConfig = firebaseConfig
        )
        require(!result.isEmpty) {
            "Не знайдено жодного ключа (TMDB, OMDB, GEMINI або FIREBASE / google-services.json). Перевірте формат файлу."
        }
        result
    }

    private fun extractTopLevelJsonBlocks(text: String): List<String> {
        val blocks = mutableListOf<String>()
        var depth = 0
        var startIdx = -1
        var inString = false
        var escaped = false

        for (i in text.indices) {
            val c = text[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (c == '\\' && inString) {
                escaped = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == '{') {
                    if (depth == 0) startIdx = i
                    depth++
                } else if (c == '}') {
                    if (depth > 0) {
                        depth--
                        if (depth == 0 && startIdx >= 0) {
                            blocks.add(text.substring(startIdx, i + 1))
                            startIdx = -1
                        }
                    }
                }
            }
        }
        return blocks
    }

    private fun parseJsonObject(text: String): UniversalConfigImport? {
        return runCatching {
            val root = JSONObject(text)

            val directFb = FirebaseCustomConfig.parseGoogleServicesJson(text).getOrNull()
            val tmdb = firstNonBlank(root, "TMDB", "tmdb", "tmdb_key", "tmdbApiKey", "tmdb_api_key")
            val omdb = firstNonBlank(root, "OMDB", "omdb", "omdb_key", "omdbApiKey", "omdb_api_key")
            val gemini = firstNonBlank(root, "GEMINI", "gemini", "gemini_key", "geminiApiKey", "gemini_api_key")

            var fb = directFb
            if (fb == null) {
                val fbKey = listOf("FIREBASE", "firebase", "firebase_config", "firebaseConfig", "google_services")
                    .firstOrNull { root.has(it) && !root.isNull(it) }
                if (fbKey != null) {
                    val fbVal = root.opt(fbKey)
                    fb = when (fbVal) {
                        is String -> FirebaseCustomConfig.fromBase64OrJson(fbVal).getOrNull()
                        is JSONObject -> FirebaseCustomConfig.parseGoogleServicesJson(fbVal.toString()).getOrNull()
                        else -> null
                    }
                }
            }

            UniversalConfigImport(
                tmdbKey = tmdb,
                omdbKey = omdb,
                geminiKey = gemini,
                firebaseConfig = fb
            )
        }.getOrNull()
    }

    private fun firstNonBlank(obj: JSONObject, vararg keys: String): String? {
        for (k in keys) {
            if (obj.has(k) && !obj.isNull(k)) {
                val v = obj.optString(k, "").trim()
                if (v.isNotEmpty()) return v
            }
        }
        return null
    }

    private fun findKeySeparator(line: String): Int {
        val eq = line.indexOf('=')
        if (eq > 0) return eq
        val colon = line.indexOf(':')
        if (colon > 0 && !line.substring(0, colon).contains(' ')) return colon
        return -1
    }

    private fun isFirebaseKey(key: String): Boolean =
        key in setOf("firebase", "firebase_config", "firebase_b64", "firebase_base64", "google_services")

    private fun stripQuotes(s: String): String {
        if (s.length >= 2 && ((s.startsWith("\"") && s.endsWith("\"")) || (s.startsWith("'") && s.endsWith("'")))) {
            return s.substring(1, s.length - 1)
        }
        return s
    }

    private fun isBalancedJson(s: String): Boolean {
        var depth = 0
        var inString = false
        var escaped = false
        for (c in s) {
            if (escaped) {
                escaped = false
                continue
            }
            if (c == '\\' && inString) {
                escaped = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == '{') depth++
                else if (c == '}') depth--
            }
        }
        return depth == 0 && s.contains('}')
    }
}
