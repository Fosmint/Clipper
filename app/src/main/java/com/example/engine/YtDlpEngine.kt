package com.example.engine

import com.example.logging.AppLogger
import com.example.logging.LogTag
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.util.Locale

class YtDlpEngine {

    fun downloadSection(
        url: String,
        startSec: Double,
        endSec: Double,
        workDir: File,
        processId: String,
        onProgress: (Float, String) -> Unit
    ): File {
        workDir.mkdirs()
        val outputTemplate = File(workDir, "source_section.%(ext)s").absolutePath
        val sectionArg = String.format(Locale.US, "*%.2f-%.2f", startSec, endSec)

        val request = YoutubeDLRequest(url.trim()).apply {
            addOption("--no-playlist")
            addOption("--download-sections", sectionArg)
            addOption("--force-keyframes-at-cuts")
            addOption(
                "-f",
                "bestvideo[height<=1080][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=1080]+bestaudio/best[ext=mp4]/best"
            )
            addOption("--merge-output-format", "mp4")
            addOption("--no-mtime")
            addOption("--newline")
            addOption("-o", outputTemplate)
        }

        AppLogger.i(LogTag.YTDLP, "Старт скачивания фрагмента $sectionArg: $url")
        val response = YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
            val cleanLine = line.trim()
            if (cleanLine.isNotEmpty()) {
                AppLogger.d(LogTag.YTDLP, cleanLine)
            }
            val normalized = if (progress in 0f..100f) (progress / 100f) else -1f
            val statusMsg = when {
                normalized >= 0f && etaInSeconds > 0 ->
                    "Скачивание ${progress.toInt()}% (осталось ${etaInSeconds}с)"
                normalized >= 0f ->
                    "Скачивание ${progress.toInt()}%"
                else ->
                    "Загрузка фрагмента..."
            }
            onProgress(normalized, statusMsg)
        }

        if (response.err.isNotBlank()) {
            AppLogger.w(LogTag.YTDLP, "stderr:\n${response.err.trim()}")
        }
        AppLogger.i(LogTag.YTDLP, "yt-dlp завершился с кодом ${response.exitCode} за ${response.elapsedTime} мс")

        val downloaded = workDir.listFiles()
            ?.filter { it.isFile && it.name.startsWith("source_section") && it.length() > 0L }
            ?.maxByOrNull { it.length() }
            ?: throw IllegalStateException(
                "yt-dlp не сохранил видеофайл (код ${response.exitCode}). Проверьте ссылку и таймкоды в логах."
            )

        AppLogger.i(LogTag.YTDLP, "Скачан фрагмент: ${downloaded.name} (${downloaded.length() / 1024} КБ)")
        return downloaded
    }

    fun cancel(processId: String) {
        runCatching {
            val destroyed = YoutubeDL.getInstance().destroyProcessById(processId)
            AppLogger.w(LogTag.YTDLP, "Отмена процесса yt-dlp ($processId): destroyed=$destroyed")
        }.onFailure { err ->
            AppLogger.e(LogTag.YTDLP, "Ошибка остановки yt-dlp", err)
        }
    }
}
