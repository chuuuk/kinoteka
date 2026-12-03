package ua.kinoteka.app.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalTime
import java.time.format.DateTimeFormatter

enum class LogSource(val label: String) {
    FIREBASE("Firebase"),
    TMDB("TMDB"),
    OMDB("OMDb"),
    GEMINI("Gemini"),
    SECURITY("Security"),
    APP("App")
}

enum class LogLevel {
    INFO,
    WARN,
    ERROR
}

data class LogEntry(
    val id: Long,
    val timestamp: String,
    val source: LogSource,
    val level: LogLevel,
    val message: String
)

object AppLogger {
    private const val MAX_ENTRIES = 250
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
    private var counter = 0L

    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    @Synchronized
    fun log(source: LogSource, message: String, level: LogLevel = LogLevel.INFO) {
        val entry = LogEntry(
            id = ++counter,
            timestamp = LocalTime.now().format(timeFormatter),
            source = source,
            level = level,
            message = message
        )
        _logs.update { current ->
            (listOf(entry) + current).take(MAX_ENTRIES)
        }
    }

    fun info(source: LogSource, message: String) = log(source, message, LogLevel.INFO)
    fun warn(source: LogSource, message: String) = log(source, message, LogLevel.WARN)
    fun error(source: LogSource, message: String, throwable: Throwable? = null) {
        val tMsg = throwable?.message?.trim()?.takeIf { it.isNotBlank() }
        val detail = if (tMsg != null && !message.contains(tMsg)) "$message: $tMsg" else message
        log(source, detail, LogLevel.ERROR)
    }

    fun formatForClipboard(): String {
        val list = _logs.value
        if (list.isEmpty()) return "Логи Кінотеки порожні."
        return list.reversed().joinToString("\n") { entry ->
            "[${entry.timestamp}] [${entry.source.label}/${entry.level.name}] ${entry.message}"
        }
    }

    fun clear() {
        _logs.value = emptyList()
    }
}
