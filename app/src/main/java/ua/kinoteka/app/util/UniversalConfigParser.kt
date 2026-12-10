package ua.kinoteka.app.util

import android.util.Base64
import org.json.JSONObject
import ua.kinoteka.app.data.model.FirebaseCustomConfig

data class UniversalConfigImport(
    val tmdbKey: String? = null,
    val omdbKey: String? = null,
    val geminiKey: String? = null,
    val firebaseConfig: FirebaseCustomConfig? = null,
    val email: String? = null,
    val password: String? = null,
    val displayName: String? = null
) {
    val isEmpty: Boolean
        get() = tmdbKey == null &&
            omdbKey == null &&
            geminiKey == null &&
            firebaseConfig == null &&
            email == null &&
            password == null

    val hasCredentials: Boolean
        get() = !email.isNullOrBlank() && !password.isNullOrBlank()

    fun summaryLabels(): List<String> = buildList {
        if (firebaseConfig != null) add("Firebase (${firebaseConfig.projectId})")
        if (tmdbKey != null) add("TMDB")
        if (omdbKey != null) add("OMDb")
        if (geminiKey != null) add("Gemini")
        if (!email.isNullOrBlank()) add("Акаунт ($email)")
    }
}

data class QuickSignInApplyOutcome(
    val config: UniversalConfigImport,
    val signedIn: Boolean,
    val message: String
)

object UniversalConfigParser {

    fun parse(rawInput: String): Result<UniversalConfigImport> = runCatching {
        val rawTrimmed = rawInput.trim()
        require(rawTrimmed.isNotEmpty()) { "Вміст конфігурації порожній" }

        // Support whole-payload Base64 encoded JSON quick sign-in bundle as well as raw JSON / txt
        val text = maybeDecodeBase64Json(rawTrimmed) ?: rawTrimmed

        var tmdbKey: String? = null
        var omdbKey: String? = null
        var geminiKey: String? = null
        var firebaseConfig: FirebaseCustomConfig? = null
        var email: String? = null
        var password: String? = null
        var displayName: String? = null

        // 1. Scan ALL balanced top-level JSON objects anywhere in the file
        // (supports full Master Quick Sign-In Bundle, pure google-services.json, and combined .txt files)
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
                if (email == null && fromJson.email != null) email = fromJson.email
                if (password == null && fromJson.password != null) password = fromJson.password
                if (displayName == null && fromJson.displayName != null) displayName = fromJson.displayName
            }
        }

        // 2. Also scan key=value / key:value plain-text lines (outside or alongside JSON blocks)
        val lines = text.lines()
        var idx = 0
        while (idx < lines.size) {
            val line = lines[idx].trim()
            idx++
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("//")) continue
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
                "email", "user_email", "login" -> email = value
                "password", "pass", "user_password" -> password = value
                "display_name", "name", "nickname" -> displayName = value
                "firebase", "firebase_config", "firebase_b64", "firebase_base64", "google_services" -> {
                    FirebaseCustomConfig.fromBase64OrJson(value).getOrNull()?.let {
                        firebaseConfig = it
                    }
                }
            }
        }

        // 3. Fallback: whole text might be a single Base64-encoded Firebase config
        if (tmdbKey == null && omdbKey == null && geminiKey == null && firebaseConfig == null) {
            firebaseConfig = FirebaseCustomConfig.fromBase64OrJson(rawTrimmed).getOrNull()
        }

        val result = UniversalConfigImport(
            tmdbKey = tmdbKey,
            omdbKey = omdbKey,
            geminiKey = geminiKey,
            firebaseConfig = firebaseConfig,
            email = email,
            password = password,
            displayName = displayName
        )
        require(!result.isEmpty) {
            "Не розпізнано жодних даних доступу (Firebase, API-ключі або Email/пароль). Перевірте файл або текст."
        }
        result
    }

    /**
     * Generates a clean JSON Master Quick Sign-In Bundle ready to be imported in 1 tap via «Швидкий вхід».
     */
    fun buildQuickSignInBundleJson(
        firebaseConfig: FirebaseCustomConfig,
        tmdbApiKey: String,
        omdbApiKey: String,
        geminiApiKey: String,
        email: String,
        password: String,
        displayName: String = ""
    ): String {
        val root = JSONObject().apply {
            put("format", "kinoteka_quick_signin_v1")
            put("firebase", firebaseConfig.toJsonObject())
            if (tmdbApiKey.isNotBlank()) put("tmdbApiKey", tmdbApiKey.trim())
            if (omdbApiKey.isNotBlank()) put("omdbApiKey", omdbApiKey.trim())
            if (geminiApiKey.isNotBlank()) put("geminiApiKey", geminiApiKey.trim())
            if (email.isNotBlank()) put("email", email.trim())
            if (password.isNotBlank()) put("password", password)
            if (displayName.isNotBlank()) put("displayName", displayName.trim())
        }
        return root.toString(2)
    }

    private fun maybeDecodeBase64Json(raw: String): String? {
        if (raw.startsWith("{") || raw.contains("=") && raw.contains("\n")) return null
        val compact = raw.replace(Regex("\\s+"), "")
        if (compact.length < 16) return null
        return runCatching {
            val decoded = String(Base64.decode(compact, Base64.DEFAULT), Charsets.UTF_8).trim()
            if (decoded.startsWith("{") && decoded.endsWith("}")) decoded else null
        }.getOrNull()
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

            val authObj = root.optJSONObject("auth") ?: root.optJSONObject("credentials")
            val email = firstNonBlank(root, "email", "EMAIL", "userEmail", "user_email", "login")
                ?: authObj?.let { firstNonBlank(it, "email", "EMAIL", "login") }
            val password = firstNonBlank(root, "password", "PASSWORD", "userPassword", "user_password", "pass")
                ?: authObj?.let { firstNonBlank(it, "password", "PASSWORD", "pass") }
            val displayName = firstNonBlank(root, "displayName", "display_name", "name", "nickname")
                ?: authObj?.let { firstNonBlank(it, "displayName", "display_name", "name") }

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
                firebaseConfig = fb,
                email = email,
                password = password,
                displayName = displayName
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
