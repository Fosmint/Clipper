package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ClipperApplication
import com.example.data.ClipJobState
import com.example.logging.AppLogger
import com.example.logging.LogTag
import com.example.service.ClipJobCoordinator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class EditorFont(val label: String, val systemFamily: String) {
    ROBOTO("Roboto", "sans-serif"),
    SERIF("Serif", "serif"),
    CONDENSED("Condensed", "sans-serif-condensed"),
    MONO("Mono", "monospace")
}

enum class EditorTextColor(val label: String, val argb: Int) {
    WHITE("Белый", android.graphics.Color.WHITE),
    YELLOW("Жёлтый", android.graphics.Color.YELLOW),
    RED("Красный", android.graphics.Color.RED),
    BLACK("Чёрный", android.graphics.Color.BLACK)
}

data class EditorUiState(
    val videoUri: String = "",
    val videoName: String = "",
    val durationSec: Float = 0f,
    val videoWidth: Int = 1080,
    val videoHeight: Int = 1920,
    val footageUri: String = "",
    val footageName: String = "",
    val footageDurationSec: Float = 0f,
    val seriesTopRatio: Float = 0.5f,
    val seriesLayoutMode: String = "SPLIT",
    val footageWidth: Int = 1080,
    val footageHeight: Int = 1920,
    val overlayWidthFraction: Float = 0.36f,
    val overlayCenterX: Float = 0.5f,
    val overlayCenterY: Float = 0.78f,
    val startSec: Float = 0f,
    val endSec: Float = 0f,
    val text: String = "",
    val font: EditorFont = EditorFont.ROBOTO,
    val textColor: EditorTextColor = EditorTextColor.WHITE,
    val textSizeFraction: Float = 0.07f,
    val textPositionX: Float = 0.5f,
    val textPositionY: Float = 0.5f,
    val isExporting: Boolean = false,
    val progress: Float = 0f,
    val status: String = ""
) {
    val hasVideo: Boolean get() = videoUri.isNotBlank() && durationSec > 0f
    val canExport: Boolean get() = hasVideo && endSec > startSec && !isExporting
}

class EditorViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ClipperApplication
    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()
    private var exportJob: Job? = null

    fun onVideoPicked(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val retriever = MediaMetadataRetriever()
                val metadata = try {
                    retriever.setDataSource(app, uri)
                    val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                    var width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull() ?: 1080
                    var height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        ?.toIntOrNull() ?: 1920
                    val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                        ?.toIntOrNull() ?: 0
                    if (rotation == 90 || rotation == 270) {
                        val oldWidth = width
                        width = height
                        height = oldWidth
                    }
                    Triple(duration, width.coerceAtLeast(2), height.coerceAtLeast(2))
                } finally {
                    runCatching { retriever.release() }
                }

                val durationSec = (metadata.first / 1000f).coerceAtLeast(1f)
                val displayName = resolveDisplayName(uri)
                _uiState.update {
                    it.copy(
                        videoUri = uri.toString(),
                        videoName = displayName,
                        durationSec = durationSec,
                        videoWidth = metadata.second,
                        videoHeight = metadata.third,
                        startSec = 0f,
                        endSec = minOf(durationSec, 30f),
                        status = "Видео готово к редактированию",
                        progress = 0f
                    )
                }
            } catch (t: Throwable) {
                AppLogger.e(LogTag.APP, "Не удалось открыть видео в мини-редакторе", t)
                _uiState.update { it.copy(status = "Не удалось прочитать видео: ${t.message ?: "ошибка файла"}") }
            }
        }
    }

    fun onFootagePicked(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val retriever = MediaMetadataRetriever()
                val metadata = try {
                    retriever.setDataSource(app, uri)
                    val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.div(1000f) ?: 0f
                    val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1080
                    val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1920
                    val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                    if (rotation == 90 || rotation == 270) Triple(duration, height, width) else Triple(duration, width, height)
                } finally {
                    runCatching { retriever.release() }
                }
                if (metadata.first <= 0f) throw IllegalStateException("Не удалось определить длительность футажа")
                val name = resolveDisplayName(uri)
                _uiState.update {
                    it.copy(
                        footageUri = uri.toString(),
                        footageName = name,
                        footageDurationSec = metadata.first,
                        footageWidth = metadata.second.coerceAtLeast(2),
                        footageHeight = metadata.third.coerceAtLeast(2),
                        overlayWidthFraction = minOf(0.36f, (metadata.second.toFloat() / metadata.third.toFloat()) * 0.9f).coerceIn(0.16f, 0.82f),
                        status = "Футаж добавлен: $name"
                    )
                }
            } catch (t: Throwable) {
                AppLogger.e(LogTag.APP, "Не удалось открыть футаж", t)
                _uiState.update { it.copy(status = "Не удалось открыть футаж: ${t.message ?: "ошибка файла"}") }
            }
        }
    }

    fun setSeriesLayoutMode(value: String) {
        _uiState.update { it.copy(seriesLayoutMode = if (value == "OVERLAY") "OVERLAY" else "SPLIT") }
    }

    fun transformFootageOverlay(scale: Float, deltaX: Float, deltaY: Float) {
        _uiState.update { current ->
            val aspect = (current.footageWidth.toFloat() / current.footageHeight.toFloat()).coerceIn(0.25f, 4f)
            val maxWidth = (aspect * 0.9f).coerceAtMost(0.82f)
            val width = (current.overlayWidthFraction * scale).coerceIn(0.16f.coerceAtMost(maxWidth), maxWidth)
            val height = (width / aspect).coerceAtMost(0.9f)
            current.copy(
                overlayWidthFraction = width,
                overlayCenterX = (current.overlayCenterX + deltaX).coerceIn(width / 2f, 1f - width / 2f),
                overlayCenterY = (current.overlayCenterY + deltaY).coerceIn(height / 2f, 1f - height / 2f)
            )
        }
    }

    fun setSeriesTopRatio(value: Float) {
        _uiState.update { it.copy(seriesTopRatio = value.coerceIn(0.05f, 0.95f)) }
    }

    fun adjustSeriesTopRatio(delta: Float) {
        _uiState.update { it.copy(seriesTopRatio = (it.seriesTopRatio + delta).coerceIn(0.05f, 0.95f)) }
    }

    fun clearFootage() {
        _uiState.update { it.copy(footageUri = "", footageName = "", footageDurationSec = 0f, footageWidth = 1080, footageHeight = 1920) }
    }

    fun setStartSec(value: Float) {
        _uiState.update { current ->
            val maxStart = (current.durationSec - 1f).coerceAtLeast(0f)
            val start = value.coerceIn(0f, maxStart)
            current.copy(startSec = start, endSec = current.endSec.coerceAtLeast(start + 1f).coerceAtMost(current.durationSec))
        }
    }

    fun setEndSec(value: Float) {
        _uiState.update { current ->
            val minEnd = (current.startSec + 1f).coerceAtMost(current.durationSec)
            current.copy(endSec = value.coerceIn(minEnd, current.durationSec))
        }
    }

    fun setText(value: String) {
        _uiState.update { it.copy(text = value.take(180)) }
    }

    fun setFont(font: EditorFont) {
        _uiState.update { it.copy(font = font) }
    }

    fun setTextColor(color: EditorTextColor) {
        _uiState.update { it.copy(textColor = color) }
    }

    fun setTextSize(value: Float) {
        _uiState.update { it.copy(textSizeFraction = value.coerceIn(0.04f, 0.12f)) }
    }

    fun moveTextBy(deltaX: Float, deltaY: Float) {
        _uiState.update { current ->
            current.copy(
                textPositionX = (current.textPositionX + deltaX).coerceIn(0.03f, 0.97f),
                textPositionY = (current.textPositionY + deltaY).coerceIn(0.04f, 0.96f)
            )
        }
    }

    fun setTextPosition(x: Float, y: Float) {
        _uiState.update {
            it.copy(
                textPositionX = x.coerceIn(0.03f, 0.97f),
                textPositionY = y.coerceIn(0.04f, 0.96f)
            )
        }
    }

    fun export() = startExport(forceSeriesMode = false)

    fun exportSeries() = startExport(forceSeriesMode = true)

    private fun startExport(forceSeriesMode: Boolean) {
        val state = _uiState.value
        if (!state.canExport) return
        if (ClipJobCoordinator.jobState.value is ClipJobState.Running) {
            _uiState.update { it.copy(status = "Сначала дождитесь завершения текущей нарезки") }
            return
        }

        exportJob?.cancel()
        exportJob = viewModelScope.launch(Dispatchers.IO) {
            val workDir = File(app.cacheDir, "editor_${System.currentTimeMillis()}").apply { mkdirs() }
            try {
                _uiState.update { it.copy(isExporting = true, progress = 0.02f, status = "Подготовка видео…") }
                app.engineManager.initialize()

                val inputFile = File(workDir, "source_video")
                app.contentResolver.openInputStream(Uri.parse(state.videoUri))?.use { input ->
                    inputFile.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
                } ?: throw IllegalStateException("Не удалось прочитать исходное видео")
                currentCoroutineContext().ensureActive()

                val isSeriesMode = forceSeriesMode && state.footageUri.isNotBlank()
                val overlayFile = if (state.text.isNotBlank()) {
                    _uiState.update { it.copy(progress = 0.08f, status = "Подготовка надписи…") }
                    if (isSeriesMode) {
                        createTextOverlay(state, File(workDir, "text_overlay.png"), 1080, 1920)
                    } else {
                        createTextOverlay(state, File(workDir, "text_overlay.png"))
                    }
                } else {
                    null
                }

                val footageFile = if (isSeriesMode) {
                    _uiState.update { it.copy(progress = 0.10f, status = "Подготовка дополнительного видео…") }
                    File(workDir, "footage_video").also { target ->
                        app.contentResolver.openInputStream(Uri.parse(state.footageUri))?.use { input ->
                            target.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
                        } ?: throw IllegalStateException("Не удалось прочитать футаж")
                    }
                } else null

                currentCoroutineContext().ensureActive()
                val outputFile = File(workDir, "edited_video.mp4")
                _uiState.update { it.copy(progress = 0.12f, status = if (isSeriesMode) "Сборка видео и футажа…" else "Рендер видео…") }
                val progressCallback: (Float, String) -> Unit = { fraction, message ->
                    _uiState.update {
                        it.copy(progress = 0.12f + fraction * 0.78f, status = message)
                    }
                }
                if (footageFile != null) {
                    app.engineManager.ffmpegEngine.renderSerialVideo(
                        inputFile = inputFile,
                        footageFile = footageFile,
                        outputFile = outputFile,
                        textOverlayFile = overlayFile,
                        startSec = state.startSec.toDouble(),
                        endSec = state.endSec.toDouble(),
                        topRatio = state.seriesTopRatio.toDouble(),
                        layoutMode = state.seriesLayoutMode,
                        overlayWidthFraction = state.overlayWidthFraction.toDouble(),
                        overlayCenterX = state.overlayCenterX.toDouble(),
                        overlayCenterY = state.overlayCenterY.toDouble(),
                        onProgress = progressCallback
                    )
                } else {
                    app.engineManager.ffmpegEngine.renderEditorVideo(
                        inputFile = inputFile,
                        outputFile = outputFile,
                        overlayFile = overlayFile,
                        startSec = state.startSec.toDouble(),
                        endSec = state.endSec.toDouble(),
                        onProgress = progressCallback
                    )
                }

                currentCoroutineContext().ensureActive()
                _uiState.update { it.copy(progress = 0.94f, status = "Сохранение в галерею…") }
                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val savedName = if (isSeriesMode) "Clipper_Series_$timestamp.mp4" else "Clipper_Edit_$timestamp.mp4"
                val savedUri = app.clipRepository.saveVideoToGallery(outputFile, savedName)
                ClipJobCoordinator.notifyClipsChanged()
                AppLogger.i(LogTag.APP, "Мини-редактор: видео сохранено $savedUri")
                _uiState.update {
                    it.copy(isExporting = false, progress = 1f, status = "Готово! Видео сохранено в Movies/MobileClipper")
                }
            } catch (cancelled: CancellationException) {
                _uiState.update { it.copy(isExporting = false, progress = 0f, status = "Обработка отменена") }
                throw cancelled
            } catch (t: Throwable) {
                if (exportJob?.isCancelled == true || t is CancellationException) {
                    _uiState.update { it.copy(isExporting = false, progress = 0f, status = "Обработка отменена") }
                    return@launch
                }
                AppLogger.e(LogTag.APP, "Ошибка экспорта из мини-редактора", t)
                _uiState.update {
                    it.copy(isExporting = false, progress = 0f, status = "Ошибка: ${t.message ?: "не удалось обработать видео"}")
                }
            } finally {
                runCatching { workDir.deleteRecursively() }
            }
        }
    }

    fun cancelExport() {
        if (!_uiState.value.isExporting) return
        exportJob?.cancel()
        app.engineManager.ffmpegEngine.cancel()
    }

    private fun resolveDisplayName(uri: Uri): String {
        return runCatching {
            app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Выбранное видео"
    }

    private fun createTextOverlay(state: EditorUiState, target: File, outputWidth: Int = state.videoWidth, outputHeight: Int = state.videoHeight): File {
        val width = outputWidth.coerceIn(2, 4096)
        val fontSize = (minOf(width, outputHeight) * state.textSizeFraction).coerceIn(24f, 220f)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = fontSize
            typeface = Typeface.create(state.font.systemFamily, Typeface.BOLD)
            color = state.textColor.argb
        }
        val text = state.text.trim()
        val maxAllowedTextWidth = (width * 0.90f).toInt().coerceAtLeast(1)
        val measuredTextWidth = text.lines().maxOfOrNull { textPaint.measureText(it) }?.toInt() ?: 1
        val maxTextWidth = measuredTextWidth.coerceIn(1, maxAllowedTextWidth)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, textPaint, maxTextWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(false)
            .setMaxLines(4)
            .build()

        val outlinePaint = TextPaint(textPaint).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeWidth = (fontSize * 0.10f).coerceAtLeast(3f)
            color = if (state.textColor == EditorTextColor.BLACK) {
                android.graphics.Color.WHITE
            } else {
                android.graphics.Color.BLACK
            }
        }
        val outlineLayout = StaticLayout.Builder.obtain(text, 0, text.length, outlinePaint, maxTextWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(false)
            .setMaxLines(4)
            .build()

        val height = outputHeight.coerceIn(2, 4096)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.save()
        val textLeft = (width * state.textPositionX - maxTextWidth / 2f).coerceIn(0f, (width - maxTextWidth).toFloat())
        val textTop = (height * state.textPositionY - layout.height / 2f).coerceIn(0f, (height - layout.height).coerceAtLeast(0).toFloat())
        canvas.translate(textLeft, textTop)
        outlineLayout.draw(canvas)
        layout.draw(canvas)
        canvas.restore()

        target.outputStream().use { output ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        }
        bitmap.recycle()
        return target
    }
}
