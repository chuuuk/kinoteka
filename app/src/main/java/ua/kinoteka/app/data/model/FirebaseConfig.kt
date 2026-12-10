package ua.kinoteka.app.data.model

import android.util.Base64
import org.json.JSONObject

data class FirebaseCustomConfig(
    val projectId: String,
    val apiKey: String,
    val appId: String,
    val storageBucket: String = ""
) {
    fun isValid(): Boolean =
        projectId.isNotBlank() && apiKey.isNotBlank() && appId.isNotBlank()

    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("project_id", projectId.trim())
        put("api_key", apiKey.trim())
        put("mobilesdk_app_id", appId.trim())
        if (storageBucket.isNotBlank()) {
            put("storage_bucket", storageBucket.trim())
        }
    }

    fun toBase64(): String {
        val json = toJsonObject()
        return Base64.encodeToString(
            json.toString().toByteArray(Charsets.UTF_8),
            Base64.NO_WRAP
        )
    }

    companion object {
        fun parseGoogleServicesJson(rawJson: String): Result<FirebaseCustomConfig> = runCatching {
            val root = JSONObject(rawJson.trim())

            // Format 1: compact config JSON (snake_case or camelCase)
            val flatProjectId = root.optString("project_id", "").trim()
                .ifBlank { root.optString("projectId", "").trim() }
            val flatApiKey = root.optString("api_key", "").trim()
                .ifBlank { root.optString("apiKey", "").trim() }
            val flatAppId = root.optString("mobilesdk_app_id", "").trim()
                .ifBlank { root.optString("appId", "").trim() }
                .ifBlank { root.optString("applicationId", "").trim() }
            val flatBucket = root.optString("storage_bucket", "").trim()
                .ifBlank { root.optString("storageBucket", "").trim() }
            if (flatProjectId.isNotBlank() && flatApiKey.isNotBlank() && flatAppId.isNotBlank()) {
                val cfg = FirebaseCustomConfig(
                    projectId = flatProjectId,
                    apiKey = flatApiKey,
                    appId = flatAppId,
                    storageBucket = flatBucket
                )
                require(cfg.isValid()) { "Неповний конфіг Firebase" }
                return@runCatching cfg
            }

            // Format 2: standard google-services.json
            val projectInfo = root.getJSONObject("project_info")
            val projectId = projectInfo.getString("project_id").trim()
            val storageBucket = projectInfo.optString("storage_bucket", "").trim()

            val clients = root.getJSONArray("client")
            require(clients.length() > 0) { "У google-services.json відсутній блок client" }

            // Prefer client matching ua.kinoteka.app if multiple exist
            var selectedClient = clients.getJSONObject(0)
            for (i in 0 until clients.length()) {
                val c = clients.getJSONObject(i)
                val pkg = c.optJSONObject("client_info")
                    ?.optJSONObject("android_client_info")
                    ?.optString("package_name", "")
                if (pkg == "ua.kinoteka.app") {
                    selectedClient = c
                    break
                }
            }

            val appId = selectedClient.getJSONObject("client_info")
                .getString("mobilesdk_app_id").trim()
            val apiKeys = selectedClient.getJSONArray("api_key")
            require(apiKeys.length() > 0) { "У google-services.json відсутній api_key" }
            val apiKey = apiKeys.getJSONObject(0).getString("current_key").trim()

            val cfg = FirebaseCustomConfig(
                projectId = projectId,
                apiKey = apiKey,
                appId = appId,
                storageBucket = storageBucket
            )
            require(cfg.isValid()) { "Некоректні поля у google-services.json" }
            cfg
        }

        fun fromBase64OrJson(input: String): Result<FirebaseCustomConfig> = runCatching {
            val trimmed = input.trim()
            require(trimmed.isNotEmpty()) { "Порожній рядок конфігурації" }
            if (trimmed.startsWith("{")) {
                return parseGoogleServicesJson(trimmed)
            }
            val decodedBytes = Base64.decode(trimmed, Base64.DEFAULT)
            val decodedJson = String(decodedBytes, Charsets.UTF_8)
            parseGoogleServicesJson(decodedJson).getOrThrow()
        }
    }
}
