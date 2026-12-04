package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ClipperApplication
import com.example.data.AppSettings
import com.example.data.ClipJobState
import com.example.data.ClipRequest
import com.example.data.CropRegion
import com.example.data.EnginesStatus
import com.example.data.FrameLayoutMode
import com.example.data.SourceType
import com.example.data.TimecodeParser
import com.example.data.WebcamCorner
import com.example.logging.AppLogger
import com.example.logging.LogTag
import com.example.service.ClipJobCoordinator
import com.example.service.ClipperForegroundService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CutFormUiState(
    val sourceType: SourceType = SourceType.URL,
    val url: String = "",
    val localUri: String = "",
    val localFileName: String = "",
    val startInput: String = "00:00",
    val endInput: String = "00:30",
    val frameMode: FrameLayoutMode = FrameLayoutMode.CENTER_9_16,
    val webcamCorner: WebcamCorner = WebcamCorner.BOTTOM_RIGHT,
    val cropRegion: CropRegion = CropRegion(),
    val frameSectionExpanded: Boolean = true
) {
    val startSec: Double? get() = TimecodeParser.parseToSeconds(startInput)
    val endSec: Double? get() = TimecodeParser.parseToSeconds(endInput)

    val durationSec: Double?
        get() {
            val s = startSec ?: return null
            val e = endSec ?: return null
            return if (e > s) e - s else null
        }

    val isTimecodeValid: Boolean get() = durationSec != null && (durationSec ?: 0.0) >= 1.0

    val isSourceValid: Boolean
        get() = when (sourceType) {
            SourceType.URL -> {
                val trimmed = url.trim()
                trimmed.startsWith("http://", ignoreCase = true) ||
                    trimmed.startsWith("https://", ignoreCase = true)
            }
            SourceType.LOCAL_FILE -> localUri.isNotBlank()
        }

    val canSubmit: Boolean get() = isSourceValid && isTimecodeValid
}

class ClipperViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ClipperApplication

    private val _formState = MutableStateFlow(CutFormUiState())
    private var cropSaveJob: Job? = null
    val formState: StateFlow<CutFormUiState> = _formState.asStateFlow()

    val settings: StateFlow<AppSettings> = app.settingsRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings()
    )

    val enginesStatus: StateFlow<EnginesStatus> = app.engineManager.status
    val jobState: StateFlow<ClipJobState> = ClipJobCoordinator.jobState

    init {
        viewModelScope.launch {
            val initial = app.settingsRepository.settingsFlow.first()
            _formState.update {
                it.copy(
                    frameMode = initial.defaultFrameMode,
                    webcamCorner = initial.defaultWebcamCorner,
                    cropRegion = initial.defaultCropRegion
                )
            }
        }
    }

    fun setSourceType(type: SourceType) {
        _formState.update { it.copy(sourceType = type) }
    }

    fun setUrl(value: String) {
        _formState.update { it.copy(url = value) }
    }

    fun onLocalVideoPicked(uri: Uri) {
        val displayName = resolveDisplayName(app, uri)
        AppLogger.i(LogTag.APP, "Выбран локальный файл: $displayName ($uri)")
        _formState.update {
            it.copy(
                sourceType = SourceType.LOCAL_FILE,
                localUri = uri.toString(),
                localFileName = displayName
            )
        }
    }

    fun setStartInput(value: String) {
        _formState.update { it.copy(startInput = value) }
    }

    fun setEndInput(value: String) {
        _formState.update { it.copy(endInput = value) }
    }

    fun applyQuickDuration(deltaSeconds: Int) {
        val start = _formState.value.startSec ?: 0.0
        val newEnd = start + deltaSeconds
        _formState.update {
            it.copy(
                startInput = if (it.startSec == null) "00:00" else it.startInput,
                endInput = TimecodeParser.formatSeconds(newEnd)
            )
        }
    }

    fun setFrameSectionExpanded(expanded: Boolean) {
        _formState.update { it.copy(frameSectionExpanded = expanded) }
    }

    fun setFrameMode(mode: FrameLayoutMode) {
        _formState.update { it.copy(frameMode = mode) }
        viewModelScope.launch {
            app.settingsRepository.saveDefaultFrameSettings(mode, _formState.value.webcamCorner)
        }
    }

    fun setCropRegion(region: CropRegion) {
        val normalized = region.normalized()
        _formState.update { it.copy(cropRegion = normalized) }
        cropSaveJob?.cancel()
        cropSaveJob = viewModelScope.launch {
            delay(350)
            app.settingsRepository.saveCropRegion(normalized)
        }
    }

    fun setWebcamCorner(corner: WebcamCorner) {
        val region = when (corner) {
            WebcamCorner.TOP_LEFT -> CropRegion(x = 0.02f, y = 0.02f)
            WebcamCorner.TOP_RIGHT -> CropRegion(x = 0.68f, y = 0.02f)
            WebcamCorner.BOTTOM_LEFT -> CropRegion(x = 0.02f, y = 0.65f)
            WebcamCorner.BOTTOM_RIGHT -> CropRegion(x = 0.68f, y = 0.65f)
        }
        _formState.update { it.copy(webcamCorner = corner, cropRegion = region) }
        viewModelScope.launch {
            app.settingsRepository.saveDefaultFrameSettings(_formState.value.frameMode, corner)
            app.settingsRepository.saveCropRegion(region)
        }
    }

    fun startClipCreation() {
        val form = _formState.value
        val start = form.startSec ?: return
        val end = form.endSec ?: return
        if (!form.canSubmit) return
        if (jobState.value is ClipJobState.Running) return

        val request = ClipRequest(
            sourceType = form.sourceType,
            url = form.url.trim(),
            localUri = form.localUri,
            localFileName = form.localFileName,
            startSec = start,
            endSec = end,
            frameMode = form.frameMode,
            webcamCorner = form.webcamCorner,
            renderProfile = settings.value.renderProfile,
            cropRegion = form.cropRegion
        )

        AppLogger.i(
            LogTag.APP,
            "Запуск нарезки: ${request.sourceType} | ${TimecodeParser.formatSeconds(start)}..${TimecodeParser.formatSeconds(end)} | ${request.frameMode.name} | ${request.renderProfile.name}"
        )
        ClipperForegroundService.startClipJob(app, request)
    }

    fun cancelActiveJob() {
        ClipperForegroundService.cancelClipJob(app)
    }

    fun dismissJobBanner() {
        ClipJobCoordinator.dismissTerminalState()
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "video_${System.currentTimeMillis()}.mp4"
    }
}
