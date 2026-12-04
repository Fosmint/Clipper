package com.example.data

import android.net.Uri
import kotlin.math.roundToInt

data class CropRegion(
    val x: Float = 0.68f,
    val y: Float = 0.65f,
    val width: Float = 0.30f,
    val height: Float = 0.34f
) {
    fun normalized(): CropRegion {
        val w = width.coerceIn(0.08f, 1f)
        val h = height.coerceIn(0.08f, 1f)
        return copy(x = x.coerceIn(0f, 1f - w), y = y.coerceIn(0f, 1f - h), width = w, height = h)
    }
}

enum class SourceType {
    URL,
    LOCAL_FILE
}

enum class FrameLayoutMode(val title: String, val shortTitle: String) {
    CENTER_9_16("По центру (9:16)", "По центру"),
    WEBCAM_TOP_GAMEPLAY_BOTTOM("Вебка сверху + геймплей", "Вебка + игра")
}

enum class WebcamCorner(val label: String, val shortLabel: String) {
    TOP_LEFT("Верх-Лево", "↖ Верх-Л"),
    TOP_RIGHT("Верх-Право", "↗ Верх-П"),
    BOTTOM_LEFT("Низ-Лево", "↙ Низ-Л"),
    BOTTOM_RIGHT("Низ-Право", "↘ Низ-П")
}

enum class RenderProfile(
    val title: String,
    val subtitle: String,
    val width: Int,
    val height: Int,
    val fps: Int,
    val preset: String,
    val crf: Int
) {
    FULL_HD_30_FAST(
        title = "1080×1920 · 30 fps · veryfast",
        subtitle = "Рекомендуется: чёткая картинка и быстрый рендер на смартфоне",
        width = 1080,
        height = 1920,
        fps = 30,
        preset = "veryfast",
        crf = 22
    ),
    HD_30_ULTRAFAST(
        title = "720×1280 · 30 fps · ultrafast",
        subtitle = "Максимальная скорость, минимальный нагрев и размер файла",
        width = 720,
        height = 1280,
        fps = 30,
        preset = "ultrafast",
        crf = 24
    ),
    FULL_HD_60_QUALITY(
        title = "1080×1920 · 60 fps · medium",
        subtitle = "Максимум плавности и качества, дольше кодирование",
        width = 1080,
        height = 1920,
        fps = 60,
        preset = "medium",
        crf = 20
    );

    /**
     * Height of the top webcam block (~35%) aligned to an even pixel value for libx264 yuv420p.
     */
    val webcamHeight: Int
        get() = ((height * 0.35f).roundToInt() / 2) * 2

    /**
     * Remaining height (~65%) for gameplay block.
     */
    val gameplayHeight: Int
        get() = height - webcamHeight
}

data class ClipRequest(
    val sourceType: SourceType,
    val url: String = "",
    val localUri: String = "",
    val localFileName: String = "",
    val startSec: Double,
    val endSec: Double,
    val frameMode: FrameLayoutMode,
    val webcamCorner: WebcamCorner,
    val renderProfile: RenderProfile,
    val cropRegion: CropRegion = CropRegion()
) {
    val durationSec: Double
        get() = (endSec - startSec).coerceAtLeast(0.0)

    val displaySourceLabel: String
        get() = when (sourceType) {
            SourceType.URL -> url.trim().removePrefix("https://").removePrefix("http://").take(42)
            SourceType.LOCAL_FILE -> localFileName.ifBlank { "Локальное видео" }
        }
}

data class SavedClip(
    val id: Long,
    val contentUri: Uri,
    val displayName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val width: Int,
    val height: Int
)

data class AppSettings(
    val groqApiKey: String = "",
    val renderProfile: RenderProfile = RenderProfile.FULL_HD_30_FAST,
    val defaultFrameMode: FrameLayoutMode = FrameLayoutMode.CENTER_9_16,
    val defaultWebcamCorner: WebcamCorner = WebcamCorner.BOTTOM_RIGHT,
    val defaultCropRegion: CropRegion = CropRegion()
)

enum class ClipJobStage(val title: String) {
    PREPARING("Подготовка"),
    DOWNLOADING("Скачивание фрагмента"),
    EXTRACTING("Подготовка исходника"),
    RENDERING("Рендер 9:16 (FFmpeg)"),
    SAVING("Сохранение в галерею")
}

sealed interface ClipJobState {
    data object Idle : ClipJobState
    data class Running(
        val stage: ClipJobStage,
        val progress: Float,
        val statusText: String,
        val sourceLabel: String
    ) : ClipJobState

    data class Completed(
        val clipUri: Uri,
        val displayName: String
    ) : ClipJobState

    data class Failed(
        val message: String
    ) : ClipJobState

    data object Cancelled : ClipJobState
}

sealed interface EngineInitState {
    data object NotStarted : EngineInitState
    data object Initializing : EngineInitState
    data class Ready(val detail: String) : EngineInitState
    data class Error(val message: String) : EngineInitState
}

data class EnginesStatus(
    val ytDlp: EngineInitState = EngineInitState.NotStarted,
    val ffmpeg: EngineInitState = EngineInitState.NotStarted,
    val isUpdatingYtDlp: Boolean = false,
    val lastUpdateMessage: String? = null
)

object TimecodeParser {
    /**
     * Parses timecodes in formats:
     * - "90" or "90.5" (seconds)
     * - "MM:SS" or "MM:SS.ms"
     * - "HH:MM:SS" or "HH:MM:SS.ms"
     */
    fun parseToSeconds(raw: String): Double? {
        val text = raw.trim().replace(',', '.')
        if (text.isEmpty()) return null

        val parts = text.split(":")
        return try {
            when (parts.size) {
                1 -> {
                    val sec = parts[0].toDouble()
                    if (sec >= 0.0) sec else null
                }
                2 -> {
                    val min = parts[0].toInt()
                    val sec = parts[1].toDouble()
                    if (min >= 0 && sec >= 0.0 && sec < 60.0) min * 60.0 + sec else null
                }
                3 -> {
                    val hrs = parts[0].toInt()
                    val min = parts[1].toInt()
                    val sec = parts[2].toDouble()
                    if (hrs >= 0 && min in 0..59 && sec >= 0.0 && sec < 60.0) {
                        hrs * 3600.0 + min * 60.0 + sec
                    } else null
                }
                else -> null
            }
        } catch (_: NumberFormatException) {
            null
        }
    }

    fun formatSeconds(totalSeconds: Double): String {
        val clamped = totalSeconds.coerceAtLeast(0.0).toLong()
        val hours = clamped / 3600
        val minutes = (clamped % 3600) / 60
        val seconds = clamped % 60
        return if (hours > 0) {
            "%02d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%02d:%02d".format(minutes, seconds)
        }
    }

    fun formatDurationMs(durationMs: Long): String {
        return formatSeconds((durationMs / 1000.0).coerceAtLeast(0.0))
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 МБ"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 100.0) {
            "%.0f МБ".format(mb)
        } else {
            "%.1f МБ".format(mb)
        }
    }
}
