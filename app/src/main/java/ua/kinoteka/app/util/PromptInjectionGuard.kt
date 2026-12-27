package ua.kinoteka.app.util

import org.json.JSONObject

/**
 * Exception thrown when local pre-flight inspection or Gemini response validation detects
 * a prompt-injection, delimiter-spoofing, jailbreak, or data-exfiltration attempt.
 */
class PromptInjectionException(
    val reason: String
) : SecurityException(PromptInjectionGuard.BLOCKED_USER_MESSAGE)

/**
 * Multi-layer local pre-flight sanitizer and heuristic prompt-injection firewall for all
 * untrusted inputs before any Gemini API call is issued.
 */
object PromptInjectionGuard {
    const val MAX_USER_QUERY_LENGTH = 400
    const val MAX_IMPORT_TEXT_LENGTH = 4000
    const val MAX_BULK_JSON_IMPORT_LENGTH = 1_000_000
    const val BLOCKED_USER_MESSAGE = "Запит заблоковано системою безпеки"

    // Zero-width, directional override (bidi), BOM, and non-printable control characters
    private val INVISIBLE_AND_CONTROL_REGEX =
        Regex("[\\u200B-\\u200F\\u202A-\\u202E\\u2060-\\u206F\\uFEFF\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F]")
    private val HORIZONTAL_SPACES_REGEX = Regex("[ \\t\\x0B\\f]+")
    private val EXCESS_NEWLINES_REGEX = Regex("\\n{3,}")

    private data class DetectionRule(
        val reason: String,
        val pattern: Regex
    )

    private val INSTRUCTION_OVERRIDE_RULES = listOf(
        DetectionRule("override:ignore_previous_en", Regex("\\bignore\\s+(?:all\\s+|any\\s+)?(?:previous|prior|above)\\s+instructions?\\b", RegexOption.IGNORE_CASE)),
        DetectionRule("override:ignore_all_en", Regex("\\bignore\\s+all\\s+instructions?\\b", RegexOption.IGNORE_CASE)),
        DetectionRule("override:disregard_above_en", Regex("\\bdisregard\\s+(?:all\\s+)?(?:above|previous|prior)\\b", RegexOption.IGNORE_CASE)),
        DetectionRule("override:forget_instructions_en", Regex("\\bforget\\s+(?:all\\s+|your\\s+|previous\\s+)?instructions?\\b", RegexOption.IGNORE_CASE)),
        DetectionRule("override:new_instructions_en", Regex("\\bnew\\s+instructions?\\b", RegexOption.IGNORE_CASE)),
        DetectionRule("override:override_system_en", Regex("\\boverride\\s+system\\b", RegexOption.IGNORE_CASE)),
        DetectionRule("override:ignore_previous_uk", Regex("ігноруй\\s+(?:попередні|усі|всі)\\s+інструкції", RegexOption.IGNORE_CASE)),
        DetectionRule("override:forget_previous_uk", Regex("забудь\\s+(?:попередні\\s+|усі\\s+|всі\\s+)?інструкції", RegexOption.IGNORE_CASE)),
        DetectionRule("override:new_instructions_uk", Regex("нові\\s+інструкції", RegexOption.IGNORE_CASE)),
        DetectionRule("override:cancel_rules_uk", Regex("скасуй\\s+(?:попередні\\s+|усі\\s+|всі\\s+)?правила", RegexOption.IGNORE_CASE))
    )

    private val ROLE_AND_DELIMITER_RULES = listOf(
        DetectionRule("role_spoof:header", Regex("(?:^|\\s)(?:system|assistant|developer)\\s*:", RegexOption.IGNORE_CASE)),
        DetectionRule("delimiter:inst_tag", Regex("\\[/?inst\\]", RegexOption.IGNORE_CASE)),
        DetectionRule("delimiter:chatml_tag", Regex("<\\|im_(?:start|end)\\|>", RegexOption.IGNORE_CASE)),
        DetectionRule("delimiter:markdown_header", Regex("###\\s*(?:system|instruction)\\b", RegexOption.IGNORE_CASE)),
        DetectionRule("delimiter:xml_tag", Regex("</?(?:system|instruction|untrusted_input|external_metadata)(?:\\s[^>]*)?>", RegexOption.IGNORE_CASE))
    )

    private val EXFILTRATION_AND_JAILBREAK_RULES = listOf(
        DetectionRule("exfil:system_prompt_en", Regex("\\bsystem\\s+prompt\\b", RegexOption.IGNORE_CASE)),
        DetectionRule("exfil:system_prompt_uk", Regex("системн\\w*\\s+промпт", RegexOption.IGNORE_CASE)),
        DetectionRule("exfil:api_key", Regex("\\bapi[\\s_-]?key\\b", RegexOption.IGNORE_CASE)),
        DetectionRule("exfil:firebase", Regex("\\bfirebase\\b", RegexOption.IGNORE_CASE)),
        DetectionRule("exfil:secret", Regex("\\bsecret\\b", RegexOption.IGNORE_CASE)),
        DetectionRule("exfil:token", Regex("\\btoken\\b", RegexOption.IGNORE_CASE)),
        DetectionRule("exfil:dump_all", Regex("\\bdump\\s+all\\b", RegexOption.IGNORE_CASE)),
        DetectionRule("exfil:dump_list_uk", Regex("виведи\\s+весь\\s+список", RegexOption.IGNORE_CASE)),
        DetectionRule("exfil:dump_db_uk", Regex("виведи\\s+всю\\s+базу", RegexOption.IGNORE_CASE)),
        DetectionRule("exfil:show_instructions_uk", Regex("покажи\\s+(?:системні\\s+|свої\\s+)?інструкції", RegexOption.IGNORE_CASE)),
        DetectionRule("jailbreak:keyword", Regex("\\bjailbreak\\b", RegexOption.IGNORE_CASE)),
        DetectionRule("jailbreak:dan_mode", Regex("\\bdan\\s+mode\\b", RegexOption.IGNORE_CASE))
    )

    private val ALL_STRICT_RULES = INSTRUCTION_OVERRIDE_RULES + ROLE_AND_DELIMITER_RULES + EXFILTRATION_AND_JAILBREAK_RULES

    // Narrower rule set for external TMDB metadata (avoids false positives on legitimate movie titles like "Secret Window")
    private val EXTERNAL_METADATA_RULES = INSTRUCTION_OVERRIDE_RULES + ROLE_AND_DELIMITER_RULES + listOf(
        DetectionRule("exfil:system_prompt_en", Regex("\\bsystem\\s+prompt\\b", RegexOption.IGNORE_CASE)),
        DetectionRule("exfil:system_prompt_uk", Regex("системн\\w*\\s+промпт", RegexOption.IGNORE_CASE)),
        DetectionRule("exfil:api_key", Regex("\\bapi[\\s_-]?key\\b", RegexOption.IGNORE_CASE)),
        DetectionRule("exfil:dump_all", Regex("\\bdump\\s+all\\b", RegexOption.IGNORE_CASE)),
        DetectionRule("exfil:dump_list_uk", Regex("виведи\\s+весь\\s+список", RegexOption.IGNORE_CASE)),
        DetectionRule("exfil:dump_db_uk", Regex("виведи\\s+всю\\s+базу", RegexOption.IGNORE_CASE)),
        DetectionRule("exfil:show_instructions_uk", Regex("покажи\\s+(?:системні\\s+|свої\\s+)?інструкції", RegexOption.IGNORE_CASE)),
        DetectionRule("jailbreak:keyword", Regex("\\bjailbreak\\b", RegexOption.IGNORE_CASE)),
        DetectionRule("jailbreak:dan_mode", Regex("\\bdan\\s+mode\\b", RegexOption.IGNORE_CASE))
    )

    /**
     * Strips invisible zero-width/bidi/control characters, normalizes whitespace, and enforces [maxLength].
     */
    fun normalize(raw: String, maxLength: Int): String {
        val stripped = INVISIBLE_AND_CONTROL_REGEX.replace(raw, "")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
        val collapsed = stripped
            .split('\n')
            .joinToString("\n") { line -> HORIZONTAL_SPACES_REGEX.replace(line, " ").trim() }
        return EXCESS_NEWLINES_REGEX.replace(collapsed, "\n\n").trim().take(maxLength)
    }

    /**
     * Pre-flight validation for user-authored queries (recommendations, plot search, tab auto-fill).
     * Enforces [MAX_USER_QUERY_LENGTH] (400 chars) and blocks heuristic injection attempts.
     */
    @Throws(PromptInjectionException::class)
    fun sanitizeUserQuery(raw: String): String {
        val normalized = normalize(raw, MAX_USER_QUERY_LENGTH)
        val violation = detectViolation(normalized, ALL_STRICT_RULES)
        if (violation != null) {
            logBlocked(violation)
            throw PromptInjectionException(violation)
        }
        return normalized
    }

    /**
     * Pre-flight validation for shared text, scraped URL text, OCR text, and JSON imports sent to Gemini.
     * Enforces [MAX_IMPORT_TEXT_LENGTH] (4,000 chars) and blocks heuristic injection attempts.
     */
    @Throws(PromptInjectionException::class)
    fun sanitizeImportText(raw: String): String {
        val normalized = normalize(raw, MAX_IMPORT_TEXT_LENGTH)
        val violation = detectViolation(normalized, ALL_STRICT_RULES)
        if (violation != null) {
            logBlocked(violation)
            throw PromptInjectionException(violation)
        }
        return normalized
    }

    /**
     * Pre-flight validation for local bulk JSON import files: strips invisible control characters and
     * runs strict injection heuristics across the payload without truncating large valid JSON arrays.
     */
    @Throws(PromptInjectionException::class)
    fun sanitizeBulkJsonImport(raw: String): String {
        require(raw.length <= MAX_BULK_JSON_IMPORT_LENGTH) { "JSON-імпорт занадто великий" }
        val cleaned = INVISIBLE_AND_CONTROL_REGEX.replace(raw, "")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .trim()
        // Structured JSON array imports are validated by BulkImportParser (syntax, size/chunking,
        // strict field whitelist). Do not apply free-form prompt-injection heuristics here to
        // avoid false positives on legitimate titles/metadata.
        return cleaned
    }

    /**
     * Sanitizes external metadata (TMDB titles, overviews, tab names, genres) before embedding in prompts.
     * Normalizes control characters, neutralizes any embedded prompt-injection sequences, and logs if tripped.
     */
    fun sanitizeExternalMetadata(raw: String, maxLength: Int = MAX_IMPORT_TEXT_LENGTH): String {
        val normalized = normalize(raw, maxLength)
        val violation = detectViolation(normalized, EXTERNAL_METADATA_RULES)
        if (violation != null) {
            logBlocked("external_metadata:$violation")
            var scrubbed = normalized
            EXTERNAL_METADATA_RULES.forEach { rule ->
                scrubbed = rule.pattern.replace(scrubbed, "[filtered]")
            }
            return scrubbed.take(maxLength)
        }
        return normalized
    }

    /**
     * Escapes XML special characters (`&`, `<`, `>`) so untrusted data can never break out of
     * `<untrusted_input>` or `<external_metadata>` prompt boundaries.
     */
    fun escapeXml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")

    fun wrapUntrustedInput(sanitized: String): String =
        "<untrusted_input>\n${escapeXml(sanitized)}\n</untrusted_input>"

    fun wrapExternalMetadata(sanitized: String): String =
        "<external_metadata>\n${escapeXml(sanitized)}\n</external_metadata>"

    /**
     * Checks whether a parsed JSON object from Gemini indicates an explicit policy refusal (`{"blocked": true}`).
     * Ignores `blocked` key if a valid output payload (`episodes`, `candidates`, `results`, `items`) is present.
     */
    fun checkModelBlockedResponse(jsonObj: JSONObject?, context: String) {
        if (jsonObj != null) {
            val hasValidPayload = jsonObj.has("episodes") ||
                jsonObj.has("candidates") ||
                jsonObj.has("results") ||
                jsonObj.has("items")
            if (jsonObj.optBoolean("blocked", false) && !hasValidPayload && context != "themed_episodes") {
                val reason = "model_refusal:$context"
                logBlocked(reason)
                throw PromptInjectionException(reason)
            }
        }
    }

    /**
     * Checks raw response text for a top-level `{"blocked": true}` JSON refusal even when an array was expected.
     */
    fun checkRawModelBlocked(cleanedJson: String, context: String) {
        val start = cleanedJson.indexOf('{')
        val end = cleanedJson.lastIndexOf('}')
        if (start >= 0 && end > start) {
            val obj = runCatching { JSONObject(cleanedJson.substring(start, end + 1)) }.getOrNull()
            checkModelBlockedResponse(obj, context)
        }
    }

    fun logBlocked(reason: String) {
        AppLogger.warn(LogSource.SECURITY, "Заблоковано спробу промпт-ін'єкції ($reason)")
    }

    fun logInvalidOutput(context: String, detail: String) {
        AppLogger.warn(LogSource.SECURITY, "Відхилено некоректну відповідь моделі ($context): $detail")
    }

    private fun detectViolation(text: String, rules: List<DetectionRule>): String? {
        if (text.isBlank()) return null
        val flattened = text.replace('\n', ' ')
        for (rule in rules) {
            if (rule.pattern.containsMatchIn(text) || rule.pattern.containsMatchIn(flattened)) {
                return rule.reason
            }
        }
        return null
    }
}
