package ua.kinoteka.app.data.model

import org.json.JSONArray
import org.json.JSONObject
import ua.kinoteka.app.util.AiKeyValidator
import ua.kinoteka.app.util.SecureKeyStore

enum class AiProviderType(
    val id: String,
    val labelUk: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val defaultFallbackModels: List<String>,
    val supportsVision: Boolean,
    val guideUrl: String,
    val guideInstructionsUk: String,
    val fallbackPriority: Int
) {
    GEMINI(
        id = "gemini",
        labelUk = "Google Gemini",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta/models",
        defaultModel = "gemini-3.5-flash-lite",
        defaultFallbackModels = listOf("gemini-3.5-flash", "gemini-2.5-flash-lite"),
        supportsVision = true,
        guideUrl = "https://aistudio.google.com/apikey",
        guideInstructionsUk = "Увійдіть у Google AI Studio та натисніть «Create API key».",
        fallbackPriority = 0
    ),
    GROQ(
        id = "groq",
        labelUk = "Groq (безкоштовний резерв)",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.3-70b-versatile",
        defaultFallbackModels = listOf("llama-3.1-8b-instant"),
        supportsVision = false,
        guideUrl = "https://console.groq.com/keys",
        guideInstructionsUk = "Увійдіть на console.groq.com → API Keys → Create API Key.",
        fallbackPriority = 1
    ),
    OPENROUTER(
        id = "openrouter",
        labelUk = "OpenRouter (безкоштовний резерв)",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "openrouter/free",
        defaultFallbackModels = listOf("nvidia/nemotron-3.5-super-vl:free"),
        supportsVision = true,
        guideUrl = "https://openrouter.ai/keys",
        guideInstructionsUk = "Відкрийте openrouter.ai/keys та створіть API-ключ.",
        fallbackPriority = 2
    ),
    MISTRAL(
        id = "mistral",
        labelUk = "Mistral AI",
        defaultBaseUrl = "https://api.mistral.ai/v1",
        defaultModel = "mistral-small-latest",
        defaultFallbackModels = listOf("open-mistral-nemo"),
        supportsVision = false,
        guideUrl = "https://console.mistral.ai/api-keys/",
        guideInstructionsUk = "Створіть ключ у консолі Mistral (console.mistral.ai/api-keys).",
        fallbackPriority = 3
    ),
    OPENAI(
        id = "openai",
        labelUk = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        defaultFallbackModels = listOf("gpt-4.1-mini"),
        supportsVision = true,
        guideUrl = "https://platform.openai.com/api-keys",
        guideInstructionsUk = "Створіть секретний ключ у platform.openai.com/api-keys.",
        fallbackPriority = 4
    ),
    ANTHROPIC(
        id = "anthropic",
        labelUk = "Anthropic Claude",
        defaultBaseUrl = "https://api.anthropic.com/v1",
        defaultModel = "claude-3-5-haiku-latest",
        defaultFallbackModels = emptyList(),
        supportsVision = true,
        guideUrl = "https://console.anthropic.com/settings/keys",
        guideInstructionsUk = "Створіть ключ у console.anthropic.com/settings/keys.",
        fallbackPriority = 5
    ),
    CUSTOM(
        id = "custom",
        labelUk = "Власний (OpenAI-сумісний)",
        defaultBaseUrl = "",
        defaultModel = "",
        defaultFallbackModels = emptyList(),
        supportsVision = false,
        guideUrl = "",
        guideInstructionsUk = "Вкажіть Base URL сумісного API (наприклад, https://api.example.com/v1), назву моделі та ключ.",
        fallbackPriority = 6
    );

    companion object {
        fun fromId(raw: String?): AiProviderType? {
            val clean = raw?.trim()?.lowercase() ?: return null
            return entries.firstOrNull { it.id == clean }
        }
    }
}

data class AiProviderSettings(
    val type: AiProviderType,
    val enabled: Boolean = false,
    val apiKey: String = "",
    val model: String = type.defaultModel,
    val fallbackModels: List<String> = type.defaultFallbackModels,
    val baseUrl: String = type.defaultBaseUrl
) {
    val isConfigured: Boolean
        get() = apiKey.trim().isNotBlank() &&
            (type != AiProviderType.CUSTOM || (baseUrl.trim().isNotBlank() && model.trim().isNotBlank()))

    val isActiveForRouting: Boolean
        get() = enabled && isConfigured

    val effectiveModel: String
        get() {
            val raw = AiRoutingConfig.sanitizeModelSlug(type, model)
            if (raw.isBlank()) return type.defaultModel
            if (type == AiProviderType.OPENROUTER && AiRoutingConfig.isDeprecatedOpenRouterModel(raw)) {
                return type.defaultModel
            }
            return raw
        }

    val effectiveBaseUrl: String
        get() = baseUrl.trim().trimEnd('/').ifBlank { type.defaultBaseUrl }

    val orderedModels: List<String>
        get() = buildList {
            val primary = effectiveModel
            if (primary.isNotBlank()) add(primary)
            fallbackModels
                .map { AiRoutingConfig.sanitizeModelSlug(type, it) }
                .filter { m ->
                    m.isNotBlank() &&
                        !contains(m) &&
                        !(type == AiProviderType.OPENROUTER && AiRoutingConfig.isDeprecatedOpenRouterModel(m))
                }
                .forEach { add(it) }
        }
}

data class AiRoutingConfig(
    val providers: Map<AiProviderType, AiProviderSettings> = defaultProviders()
) {
    fun provider(type: AiProviderType): AiProviderSettings =
        providers[type] ?: AiProviderSettings(type = type, enabled = type == AiProviderType.GEMINI)

    val geminiSettings: AiProviderSettings
        get() = provider(AiProviderType.GEMINI)

    fun hasAnyConfiguredProvider(defaultGeminiKey: String = ""): Boolean {
        if (geminiSettings.apiKey.isNotBlank() || defaultGeminiKey.trim().isNotBlank()) return true
        return providers.values.any { it.type != AiProviderType.GEMINI && it.isActiveForRouting }
    }

    /**
     * Execution order: Gemini cascade FIRST, then configured backup providers ordered by
     * fallback priority (Groq -> OpenRouter -> Mistral -> OpenAI -> Anthropic -> Custom).
     */
    fun orderedExecutionProviders(
        defaultGeminiKey: String = "",
        requireVision: Boolean = false
    ): List<AiProviderSettings> {
        val result = mutableListOf<AiProviderSettings>()

        val gemini = geminiSettings
        val effGeminiKey = gemini.apiKey.trim().ifBlank { defaultGeminiKey.trim() }
        if (effGeminiKey.isNotBlank() && (gemini.enabled || gemini.apiKey.isBlank())) {
            result.add(gemini.copy(apiKey = effGeminiKey, enabled = true))
        }

        val backups = AiProviderType.entries
            .filter { it != AiProviderType.GEMINI }
            .sortedBy { it.fallbackPriority }
            .map { provider(it) }
            .filter { it.isActiveForRouting && (!requireVision || it.type.supportsVision) }
        result.addAll(backups)

        return result
    }

    fun withUpdatedProvider(updated: AiProviderSettings): AiRoutingConfig {
        val existing = provider(updated.type)
        // Protect existing saved key: never overwrite with blank/invalid key unless explicitly cleared via clearProviderKey
        val safeKey = if (updated.apiKey.isBlank()) {
            existing.apiKey
        } else {
            val validation = AiKeyValidator.validateProviderKey(updated.type, updated.apiKey)
            if (validation.isValid) validation.cleanValue else existing.apiKey
        }
        val safeBaseUrl = if (updated.type == AiProviderType.CUSTOM) {
            updated.baseUrl.trim().trimEnd('/')
        } else {
            updated.baseUrl.trim().trimEnd('/').ifBlank { updated.type.defaultBaseUrl }
        }
        val safeModel = AiRoutingConfig.sanitizeModelSlug(updated.type, updated.model)
            .ifBlank { updated.type.defaultModel }
        val merged = updated.copy(
            apiKey = safeKey,
            baseUrl = safeBaseUrl,
            model = safeModel
        )
        return copy(providers = providers + (updated.type to merged))
    }

    /**
     * Returns all providers that currently have a configured API key and are enabled,
     * in fallback priority order (used for dynamic Engineering Menu test buttons).
     */
    fun connectedProvidersForTesting(defaultGeminiKey: String = ""): List<AiProviderSettings> {
        val list = mutableListOf<AiProviderSettings>()
        val gemini = geminiSettings
        val effGeminiKey = gemini.apiKey.trim().ifBlank { defaultGeminiKey.trim() }
        if (effGeminiKey.isNotBlank() && gemini.enabled) {
            list.add(gemini.copy(apiKey = effGeminiKey))
        }
        AiProviderType.entries
            .filter { it != AiProviderType.GEMINI }
            .sortedBy { it.fallbackPriority }
            .map { provider(it) }
            .filter { it.isActiveForRouting }
            .forEach { list.add(it) }
        return list
    }

    fun clearProviderKey(type: AiProviderType): AiRoutingConfig {
        val existing = provider(type)
        return copy(providers = providers + (type to existing.copy(apiKey = "", enabled = false)))
    }

    /**
     * Merges an incoming config (from JSON import or Firestore sync) while strictly refusing
     * to overwrite valid existing keys with blank or malformed values.
     */
    fun mergePreservingExistingKeys(incoming: AiRoutingConfig, allowOverwriteWithRemote: Boolean = false): AiRoutingConfig {
        val merged = providers.toMutableMap()
        AiProviderType.entries.forEach { type ->
            val current = provider(type)
            val inc = incoming.provider(type)
            val incomingKeyValid = inc.apiKey.isNotBlank() &&
                AiKeyValidator.validateProviderKey(type, inc.apiKey).isValid
            val resolvedKey = when {
                incomingKeyValid -> inc.apiKey.trim()
                allowOverwriteWithRemote && inc.apiKey.isNotBlank() -> inc.apiKey.trim()
                else -> current.apiKey
            }
            val resolvedEnabled = when {
                incomingKeyValid -> inc.enabled
                current.apiKey.isNotBlank() -> current.enabled || inc.enabled
                else -> inc.enabled
            }
            val resolvedModel = inc.model.trim().ifBlank { current.effectiveModel }
            val resolvedBaseUrl = inc.baseUrl.trim().trimEnd('/').ifBlank { current.effectiveBaseUrl }
            val resolvedFallbacks = if (inc.fallbackModels.isNotEmpty()) inc.fallbackModels else current.fallbackModels
            merged[type] = AiProviderSettings(
                type = type,
                enabled = resolvedEnabled,
                apiKey = resolvedKey,
                model = resolvedModel,
                fallbackModels = resolvedFallbacks,
                baseUrl = resolvedBaseUrl
            )
        }
        return AiRoutingConfig(merged)
    }

    fun toJson(encryptKeys: Boolean): String {
        val root = JSONObject()
        root.put("format", "kinoteka_ai_config_v1")
        val arr = JSONObject()
        AiProviderType.entries.forEach { type ->
            val p = provider(type)
            val pObj = JSONObject().apply {
                put("enabled", p.enabled)
                val keyOut = if (p.apiKey.isBlank()) "" else if (encryptKeys) SecureKeyStore.encrypt(p.apiKey) else p.apiKey.trim()
                put("apiKey", keyOut)
                put("model", p.effectiveModel)
                put("baseUrl", p.effectiveBaseUrl)
                put("fallbackModels", JSONArray().apply {
                    p.fallbackModels.forEach { put(it) }
                })
            }
            arr.put(type.id, pObj)
        }
        root.put("providers", arr)
        return root.toString(2)
    }

    companion object {
        private val DEPRECATED_OPENROUTER_MODELS = setOf(
            "google/gemini-2.0-flash-exp:free",
            "meta-llama/llama-3.3-70b-instruct:free"
        )

        private val DUPLICATE_FREE_SUFFIX = Regex("(:free)+$", RegexOption.IGNORE_CASE)

        fun isDeprecatedOpenRouterModel(model: String): Boolean =
            sanitizeModelSlug(AiProviderType.OPENROUTER, model).lowercase() in DEPRECATED_OPENROUTER_MODELS

        /**
         * Trims whitespace and prevents duplicate OpenRouter `:free:free` suffixes
         * without mutating any other provider's model slug.
         */
        fun sanitizeModelSlug(type: AiProviderType, rawModel: String): String {
            val trimmed = rawModel.trim()
            if (trimmed.isEmpty()) return ""
            return if (type == AiProviderType.OPENROUTER) {
                trimmed.replace(DUPLICATE_FREE_SUFFIX, ":free")
            } else {
                trimmed
            }
        }

        fun defaultProviders(): Map<AiProviderType, AiProviderSettings> =
            AiProviderType.entries.associateWith { type ->
                AiProviderSettings(
                    type = type,
                    enabled = type == AiProviderType.GEMINI,
                    apiKey = "",
                    model = type.defaultModel,
                    fallbackModels = type.defaultFallbackModels,
                    baseUrl = type.defaultBaseUrl
                )
            }

        fun fromJson(raw: String?, decryptKeys: Boolean): AiRoutingConfig {
            val base = defaultProviders().toMutableMap()
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return AiRoutingConfig(base)

            runCatching {
                val root = JSONObject(trimmed)
                val providersObj = root.optJSONObject("providers") ?: root
                AiProviderType.entries.forEach { type ->
                    val obj = providersObj.optJSONObject(type.id) ?: return@forEach
                    val rawKey = obj.optString("apiKey", "").trim()
                    val decodedKey = if (rawKey.isBlank()) "" else if (decryptKeys) SecureKeyStore.decrypt(rawKey) else rawKey
                    val rawModel = sanitizeModelSlug(type, obj.optString("model", ""))
                    val model = when {
                        rawModel.isBlank() -> type.defaultModel
                        type == AiProviderType.OPENROUTER && isDeprecatedOpenRouterModel(rawModel) -> type.defaultModel
                        else -> rawModel
                    }
                    val baseUrl = obj.optString("baseUrl", "").trim().trimEnd('/').ifBlank { type.defaultBaseUrl }
                    val enabled = obj.optBoolean("enabled", decodedKey.isNotBlank())
                    val fallbacks = mutableListOf<String>()
                    val fbArr = obj.optJSONArray("fallbackModels")
                    if (fbArr != null) {
                        for (i in 0 until fbArr.length()) {
                            val m = sanitizeModelSlug(type, fbArr.optString(i, ""))
                            if (m.isNotBlank() && !(type == AiProviderType.OPENROUTER && isDeprecatedOpenRouterModel(m))) {
                                fallbacks.add(m)
                            }
                        }
                    }
                    base[type] = AiProviderSettings(
                        type = type,
                        enabled = enabled,
                        apiKey = decodedKey,
                        model = model,
                        fallbackModels = if (fallbacks.isNotEmpty()) fallbacks else type.defaultFallbackModels,
                        baseUrl = baseUrl
                    )
                }
            }
            return AiRoutingConfig(base)
        }
    }
}

sealed class AiProviderTestState {
    data object Idle : AiProviderTestState()
    data object Testing : AiProviderTestState()
    data class Success(val details: String) : AiProviderTestState()
    data class Failure(val reasonUk: String) : AiProviderTestState()
}
