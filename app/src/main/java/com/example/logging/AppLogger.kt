package com.example.logging

import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

enum class LogLevel(val label: String) {
    DEBUG("DBG"),
    INFO("INF"),
    WARN("WRN"),
    ERROR("ERR")
}

enum class LogTag(val label: String) {
    APP("APP"),
    YTDLP("YT-DLP"),
    FFMPEG("FFMPEG"),
    SERVICE("SERVICE"),
    NETWORK("NET")
}

data class LogEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val tag: LogTag,
    val message: String
) {
    fun formatLine(): String = "[$timestamp] [${level.label}] [${tag.label}] $message"
}

object AppLogger {
    private const val MAX_ENTRIES = 1500
    private val idGenerator = AtomicLong(1L)
    private val lock = Any()
    private val timeFormat = ThreadLocal.withInitial {
        SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    }

    private val _entries = MutableStateFlow<List<LogEntry>>(emptyList())
    val entries: StateFlow<List<LogEntry>> = _entries.asStateFlow()

    fun d(tag: LogTag, message: String) = log(LogLevel.DEBUG, tag, message)
    fun i(tag: LogTag, message: String) = log(LogLevel.INFO, tag, message)
    fun w(tag: LogTag, message: String) = log(LogLevel.WARN, tag, message)
    fun e(tag: LogTag, message: String, throwable: Throwable? = null) {
        val full = if (throwable != null) {
            "$message\n${Log.getStackTraceString(throwable).trim()}"
        } else {
            message
        }
        log(LogLevel.ERROR, tag, full)
    }

    private fun log(level: LogLevel, tag: LogTag, rawMessage: String) {
        val trimmed = rawMessage.trimEnd()
        if (trimmed.isEmpty()) return

        val ts = timeFormat.get()?.format(Date()) ?: "--:--:--"
        val entry = LogEntry(
            id = idGenerator.getAndIncrement(),
            timestamp = ts,
            level = level,
            tag = tag,
            message = trimmed
        )

        when (level) {
            LogLevel.DEBUG -> Log.d("Clipper/${tag.label}", trimmed)
            LogLevel.INFO -> Log.i("Clipper/${tag.label}", trimmed)
            LogLevel.WARN -> Log.w("Clipper/${tag.label}", trimmed)
            LogLevel.ERROR -> Log.e("Clipper/${tag.label}", trimmed)
        }

        synchronized(lock) {
            val current = _entries.value
            val updated = if (current.size >= MAX_ENTRIES) {
                current.drop(current.size - MAX_ENTRIES + 1) + entry
            } else {
                current + entry
            }
            _entries.value = updated
        }
    }

    fun clear() {
        synchronized(lock) {
            _entries.value = emptyList()
        }
        i(LogTag.APP, "Логи очищены")
    }

    fun buildDiagnosticDump(context: Context, lastCrash: String?): String {
        val sb = StringBuilder()
        sb.appendLine("=== КЛИППЕР ДИАГНОСТИЧЕСКИЙ ОТЧЁТ ===")
        sb.appendLine("Устройство: ${Build.MANUFACTURER} ${Build.MODEL}")
        sb.appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        sb.appendLine("ABI: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
        sb.appendLine("Пакет: ${context.packageName}")
        sb.appendLine()

        if (!lastCrash.isNullOrBlank()) {
            sb.appendLine("=== ПОСЛЕДНИЙ КРАШ ===")
            sb.appendLine(lastCrash.trim())
            sb.appendLine()
        }

        sb.appendLine("=== ЛОГИ (${_entries.value.size}) ===")
        _entries.value.forEach { entry ->
            sb.appendLine(entry.formatLine())
        }
        return sb.toString()
    }
}
