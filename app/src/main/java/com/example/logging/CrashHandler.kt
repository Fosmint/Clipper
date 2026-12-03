package com.example.logging

import android.content.Context
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CrashHandler {
    private const val CRASH_FILE_NAME = "last_crash.txt"

    private val _lastCrash = MutableStateFlow<String?>(null)
    val lastCrash: StateFlow<String?> = _lastCrash.asStateFlow()

    fun install(context: Context) {
        val appContext = context.applicationContext
        _lastCrash.value = readCrashFile(appContext)

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val report = formatCrashReport(thread, throwable)
                File(appContext.filesDir, CRASH_FILE_NAME).writeText(report, Charsets.UTF_8)
            } catch (_: Throwable) {
                // Never swallow original crash if disk write fails
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    fun clearLastCrash(context: Context) {
        runCatching {
            val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
            if (file.exists()) file.delete()
        }
        _lastCrash.value = null
        AppLogger.i(LogTag.APP, "Сохранённый краш-отчёт очищен")
    }

    private fun readCrashFile(context: Context): String? = runCatching {
        val file = File(context.filesDir, CRASH_FILE_NAME)
        if (file.exists() && file.length() > 0) file.readText(Charsets.UTF_8) else null
    }.getOrNull()

    private fun formatCrashReport(thread: Thread, throwable: Throwable): String {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        return buildString {
            appendLine("Время: $dateStr")
            appendLine("Поток: ${thread.name} (id=${thread.id})")
            appendLine("Устройство: ${Build.MANUFACTURER} ${Build.MODEL} / Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("ABI: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
            appendLine("Исключение: ${throwable::class.java.name}: ${throwable.message}")
            appendLine("--- Stacktrace ---")
            append(sw.toString())
        }
    }
}
