package com.example.engine

import android.content.Context
import com.example.data.EngineInitState
import com.example.data.EnginesStatus
import com.example.logging.AppLogger
import com.example.logging.LogTag
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class EngineManager(private val appContext: Context) {

    private val initMutex = Mutex()
    private val updateMutex = Mutex()

    private val _status = MutableStateFlow(EnginesStatus())
    val status: StateFlow<EnginesStatus> = _status.asStateFlow()

    val ffmpegEngine = FfmpegEngine(appContext)
    val ytDlpEngine = YtDlpEngine()

    suspend fun initialize(forceReinit: Boolean = false) = withContext(Dispatchers.IO) {
        initMutex.withLock {
            if (!forceReinit &&
                _status.value.ytDlp is EngineInitState.Ready &&
                _status.value.ffmpeg is EngineInitState.Ready
            ) {
                return@withLock
            }

            _status.update {
                it.copy(
                    ytDlp = EngineInitState.Initializing,
                    ffmpeg = EngineInitState.Initializing
                )
            }

            AppLogger.i(LogTag.APP, "Инициализация движков yt-dlp и FFmpeg...")

            // 1. Initialize yt-dlp
            try {
                YoutubeDL.getInstance().init(appContext)
                val version = runCatching { YoutubeDL.getInstance().version(appContext) }
                    .getOrNull()
                    ?.trim()
                    ?.ifBlank { null }
                    ?: "готов"
                _status.update { it.copy(ytDlp = EngineInitState.Ready("v$version".replace("vv", "v"))) }
                AppLogger.i(LogTag.YTDLP, "yt-dlp инициализирован: $version")
            } catch (t: Throwable) {
                AppLogger.e(LogTag.YTDLP, "Ошибка инициализации yt-dlp", t)
                _status.update {
                    it.copy(ytDlp = EngineInitState.Error(t.message ?: "Не удалось запустить yt-dlp"))
                }
            }

            // 2. Initialize FFmpeg
            try {
                FFmpeg.getInstance().init(appContext)
                val probe = ffmpegEngine.probeVersion()
                val detail = probe ?: "бинарник готов"
                _status.update { it.copy(ffmpeg = EngineInitState.Ready(detail)) }
                AppLogger.i(LogTag.FFMPEG, "FFmpeg инициализирован: $detail")
            } catch (t: Throwable) {
                AppLogger.e(LogTag.FFMPEG, "Ошибка инициализации FFmpeg", t)
                _status.update {
                    it.copy(ffmpeg = EngineInitState.Error(t.message ?: "Не удалось запустить FFmpeg"))
                }
            }
        }
    }

    suspend fun updateYtDlp(): String = withContext(Dispatchers.IO) {
        updateMutex.withLock {
            _status.update { it.copy(isUpdatingYtDlp = true, lastUpdateMessage = null) }
            AppLogger.i(LogTag.YTDLP, "Запуск обновления yt-dlp (канал STABLE)...")
            try {
                if (_status.value.ytDlp !is EngineInitState.Ready) {
                    YoutubeDL.getInstance().init(appContext)
                }
                val result = YoutubeDL.getInstance()
                    .updateYoutubeDL(appContext, YoutubeDL.UpdateChannel.STABLE)
                val version = runCatching { YoutubeDL.getInstance().version(appContext) }
                    .getOrNull()
                    ?.trim()
                    ?.ifBlank { null }
                    ?: "актуальна"

                val message = when (result) {
                    YoutubeDL.UpdateStatus.DONE -> "yt-dlp обновлён до версии $version"
                    YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> "Уже установлена последняя версия ($version)"
                    null -> "Обновление завершено ($version)"
                }

                AppLogger.i(LogTag.YTDLP, message)
                _status.update {
                    it.copy(
                        ytDlp = EngineInitState.Ready(version),
                        isUpdatingYtDlp = false,
                        lastUpdateMessage = message
                    )
                }
                message
            } catch (t: Throwable) {
                val errMsg = "Ошибка обновления yt-dlp: ${t.message ?: t::class.java.simpleName}"
                AppLogger.e(LogTag.YTDLP, errMsg, t)
                _status.update {
                    it.copy(
                        isUpdatingYtDlp = false,
                        lastUpdateMessage = errMsg
                    )
                }
                errMsg
            }
        }
    }
}
