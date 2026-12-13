package ua.kinoteka.app.util

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import ua.kinoteka.app.data.model.AiProviderType
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore AES-256-GCM helper for protecting API keys persisted locally.
 * Migrates legacy plaintext values transparently on read without losing saved keys.
 */
object SecureKeyStore {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "kinoteka_api_key_master_v1"
    private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val ENC_PREFIX = "enc_v1:"
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    @Synchronized
    private fun getOrCreateSecretKey(): SecretKey? = runCatching {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return@runCatching existing

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        keyGen.generateKey()
    }.onFailure { err ->
        AppLogger.warn(LogSource.APP, "Keystore init fallback: ${err.message}")
    }.getOrNull()

    fun encrypt(plainText: String): String {
        val clean = plainText.trim()
        if (clean.isEmpty()) return ""
        if (clean.startsWith(ENC_PREFIX)) return clean
        val secretKey = getOrCreateSecretKey() ?: return clean
        return runCatching {
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val encrypted = cipher.doFinal(clean.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + encrypted.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
            ENC_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
        }.getOrElse { clean }
    }

    fun decrypt(storedValue: String?): String {
        val raw = storedValue?.trim().orEmpty()
        if (raw.isEmpty()) return ""
        if (!raw.startsWith(ENC_PREFIX)) {
            // Transparent backward compatibility for existing plaintext values
            return raw
        }
        val secretKey = getOrCreateSecretKey() ?: return ""
        return runCatching {
            val payload = Base64.decode(raw.removePrefix(ENC_PREFIX), Base64.NO_WRAP)
            if (payload.size <= GCM_IV_BYTES) return@runCatching ""
            val iv = payload.copyOfRange(0, GCM_IV_BYTES)
            val cipherText = payload.copyOfRange(GCM_IV_BYTES, payload.size)
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherText), Charsets.UTF_8).trim()
        }.onFailure { err ->
            AppLogger.warn(LogSource.APP, "Помилка розшифрування локального ключа: ${err.message}")
        }.getOrDefault("")
    }

    fun maskKey(plainKey: String): String {
        val clean = plainKey.trim()
        if (clean.isEmpty()) return ""
        if (clean.length <= 8) return "••••${clean.takeLast(2)}"
        return "${clean.take(4)}••••${clean.takeLast(4)}"
    }
}

data class KeyValidationResult(
    val isValid: Boolean,
    val cleanValue: String = "",
    val errorMessage: String? = null
)

/**
 * Validates and sanitizes service and AI provider API keys / base URLs so empty, malformed,
 * or placeholder strings can never overwrite a working saved encrypted key.
 */
object AiKeyValidator {

    private val PLACEHOLDER_PATTERNS = listOf(
        "your_", "replace_", "example", "placeholder", "api_key_here", "insert_", "xxxx", "••••"
    )

    fun validateServiceKey(raw: String, serviceName: String): KeyValidationResult {
        val clean = raw.trim()
        if (clean.isEmpty()) {
            return KeyValidationResult(false, "", "Ключ $serviceName порожній")
        }
        if (clean.any { it.isWhitespace() || it.isISOControl() }) {
            return KeyValidationResult(false, "", "Ключ $serviceName містить пробіли або службові символи")
        }
        if (clean.length < 6) {
            return KeyValidationResult(false, "", "Ключ $serviceName занадто короткий")
        }
        val lower = clean.lowercase()
        if (PLACEHOLDER_PATTERNS.any { lower.contains(it) }) {
            return KeyValidationResult(false, "", "Ключ $serviceName схожий на шаблон-заглушку")
        }
        return KeyValidationResult(true, clean)
    }

    fun validateProviderKey(provider: AiProviderType, raw: String): KeyValidationResult {
        val clean = raw.trim()
        if (clean.isEmpty()) {
            return KeyValidationResult(false, "", "API-ключ не задано")
        }
        if (clean.any { it.isWhitespace() || it.isISOControl() }) {
            return KeyValidationResult(false, "", "Ключ містить пробіли або переноси рядків")
        }
        val lower = clean.lowercase()
        if (PLACEHOLDER_PATTERNS.any { lower.contains(it) }) {
            return KeyValidationResult(false, "", "Ключ схожий на шаблон-заглушку")
        }
        if (clean.length < 12) {
            return KeyValidationResult(false, "", "Ключ занадто короткий (мін. 12 символів)")
        }
        when (provider) {
            AiProviderType.GEMINI -> {
                if (!clean.startsWith("AIza") || clean.length < 30) {
                    return KeyValidationResult(false, "", "Ключ Gemini зазвичай починається з «AIza» (від 30 символів)")
                }
            }
            AiProviderType.GROQ -> {
                if (!clean.startsWith("gsk_") || clean.length < 24) {
                    return KeyValidationResult(false, "", "Ключ Groq має починатися з «gsk_»")
                }
            }
            AiProviderType.OPENROUTER -> {
                if (!clean.startsWith("sk-or-") || clean.length < 24) {
                    return KeyValidationResult(false, "", "Ключ OpenRouter має починатися з «sk-or-»")
                }
            }
            AiProviderType.ANTHROPIC -> {
                if (!clean.startsWith("sk-ant-") || clean.length < 24) {
                    return KeyValidationResult(false, "", "Ключ Anthropic має починатися з «sk-ant-»")
                }
            }
            AiProviderType.OPENAI -> {
                if (!clean.startsWith("sk-") || clean.length < 20) {
                    return KeyValidationResult(false, "", "Ключ OpenAI має починатися з «sk-»")
                }
            }
            AiProviderType.MISTRAL, AiProviderType.CUSTOM -> {
                // Mistral / custom OpenAI-compatible tokens have varied formats; length + charset already checked
            }
        }
        return KeyValidationResult(true, clean)
    }

    fun validateBaseUrl(raw: String): KeyValidationResult {
        val clean = raw.trim().trimEnd('/')
        if (clean.isEmpty()) {
            return KeyValidationResult(false, "", "Вкажіть базову адресу (Base URL)")
        }
        if (!clean.startsWith("https://") && !clean.startsWith("http://")) {
            return KeyValidationResult(false, "", "Base URL має починатися з https:// або http://")
        }
        if (clean.any { it.isWhitespace() || it.isISOControl() }) {
            return KeyValidationResult(false, "", "Base URL не може містити пробілів")
        }
        return KeyValidationResult(true, clean)
    }
}
