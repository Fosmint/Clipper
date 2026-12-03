package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.ClipperApplication
import com.example.MainActivity
import com.example.R
import com.example.data.ClipJobStage
import com.example.data.ClipJobState
import com.example.data.ClipRequest
import com.example.data.SourceType
import com.example.logging.AppLogger
import com.example.logging.LogTag
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class ClipperForegroundService : Service() {

    companion object {
        const val ACTION_START = "com.example.clipper.ACTION_START"
        const val ACTION_CANCEL = "com.example.clipper.ACTION_CANCEL"

        private const val CHANNEL_ID = "clipper_processing_channel"
        private const val NOTIFICATION_ID = 4201

        fun startClipJob(context: Context, request: ClipRequest) {
            ClipJobCoordinator.submitRequest(request)
            val intent = Intent(context, ClipperForegroundService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun cancelClipJob(context: Context) {
            ClipJobCoordinator.requestCancel()
            val intent = Intent(context, ClipperForegroundService::class.java).apply {
                action = ACTION_CANCEL
            }
            runCatching { context.startService(intent) }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null
    private var currentYtDlpProcessId: String? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var lastNotifUpdateMs: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> {
                handleCancel()
                return START_NOT_STICKY
            }

            ACTION_START -> {
                val request = ClipJobCoordinator.consumeRequest()
                if (request == null) {
                    AppLogger.w(LogTag.SERVICE, "Запрос задачи пуст — остановка сервиса")
                    stopSelf()
                    return START_NOT_STICKY
                }

                startForegroundInternal("Подготовка задачи...", 0)
                activeJob?.cancel()
                activeJob = serviceScope.launch {
                    executeClipPipeline(request)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun handleCancel() {
        AppLogger.w(LogTag.SERVICE, "Получена команда отмены обработки")
        ClipJobCoordinator.requestCancel()
        val app = application as ClipperApplication
        currentYtDlpProcessId?.let { app.engineManager.ytDlpEngine.cancel(it) }
        app.engineManager.ffmpegEngine.cancel()
        activeJob?.cancel()
        ClipJobCoordinator.updateState(ClipJobState.Cancelled)
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private suspend fun executeClipPipeline(request: ClipRequest) {
        val app = application as ClipperApplication
        val workDir = File(cacheDir, "clip_work_${System.currentTimeMillis()}").apply { mkdirs() }
        acquireWakeLock()

        try {
            ClipJobCoordinator.resetCancel()
            updateProgress(
                stage = ClipJobStage.PREPARING,
                progress = 0.03f,
                statusText = "Проверка yt-dlp и FFmpeg...",
                sourceLabel = request.displaySourceLabel,
                forceNotification = true
            )

            app.engineManager.initialize()
            checkCancelled()

            // Step 1: Acquire input video file
            val inputFile: File
            val shouldTrimInFfmpeg: Boolean

            when (request.sourceType) {
                SourceType.URL -> {
                    val processId = "ytdlp_${UUID.randomUUID().toString().take(8)}"
                    currentYtDlpProcessId = processId
                    updateProgress(
                        stage = ClipJobStage.DOWNLOADING,
                        progress = 0.08f,
                        statusText = "Скачивание выбранного отрезка...",
                        sourceLabel = request.displaySourceLabel,
                        forceNotification = true
                    )
                    inputFile = app.engineManager.ytDlpEngine.downloadSection(
                        url = request.url,
                        startSec = request.startSec,
                        endSec = request.endSec,
                        workDir = workDir,
                        processId = processId
                    ) { dlFraction, msg ->
                        if (!ClipJobCoordinator.isCancelled()) {
                            val totalProgress = if (dlFraction >= 0f) {
                                0.08f + dlFraction * 0.37f
                            } else {
                                0.20f
                            }
                            updateProgress(
                                stage = ClipJobStage.DOWNLOADING,
                                progress = totalProgress,
                                statusText = msg,
                                sourceLabel = request.displaySourceLabel
                            )
                        }
                    }
                    currentYtDlpProcessId = null
                    shouldTrimInFfmpeg = false
                }

                SourceType.LOCAL_FILE -> {
                    updateProgress(
                        stage = ClipJobStage.EXTRACTING,
                        progress = 0.12f,
                        statusText = "Копирование выбранного видео во временный буфер...",
                        sourceLabel = request.displaySourceLabel,
                        forceNotification = true
                    )
                    inputFile = copyContentUriToCache(Uri.parse(request.localUri), workDir)
                    shouldTrimInFfmpeg = true
                }
            }

            checkCancelled()

            // Step 2: Render 9:16 vertical clip with FFmpeg
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val outputName = "Clipper_$timestamp.mp4"
            val renderedFile = File(workDir, outputName)

            updateProgress(
                stage = ClipJobStage.RENDERING,
                progress = 0.46f,
                statusText = "Запуск FFmpeg (${request.frameMode.shortTitle})...",
                sourceLabel = request.displaySourceLabel,
                forceNotification = true
            )

            app.engineManager.ffmpegEngine.renderClip(
                inputFile = inputFile,
                outputFile = renderedFile,
                request = request,
                trimInput = shouldTrimInFfmpeg
            ) { renderFraction, msg ->
                if (!ClipJobCoordinator.isCancelled()) {
                    val totalProgress = 0.46f + renderFraction * 0.46f
                    updateProgress(
                        stage = ClipJobStage.RENDERING,
                        progress = totalProgress,
                        statusText = msg,
                        sourceLabel = request.displaySourceLabel
                    )
                }
            }

            checkCancelled()

            // Step 3: Save to MediaStore Movies/MobileClipper
            updateProgress(
                stage = ClipJobStage.SAVING,
                progress = 0.94f,
                statusText = "Сохранение в галерею (Movies/MobileClipper)...",
                sourceLabel = request.displaySourceLabel,
                forceNotification = true
            )

            val savedUri = app.clipRepository.saveVideoToGallery(renderedFile, outputName)
            ClipJobCoordinator.notifyClipsChanged()
            ClipJobCoordinator.updateState(ClipJobState.Completed(savedUri, outputName))
            AppLogger.i(LogTag.SERVICE, "Готово! Клип сохранён: $outputName")
        } catch (ce: CancellationException) {
            AppLogger.w(LogTag.SERVICE, "Задача отменена")
            ClipJobCoordinator.updateState(ClipJobState.Cancelled)
        } catch (t: Throwable) {
            if (ClipJobCoordinator.isCancelled()) {
                ClipJobCoordinator.updateState(ClipJobState.Cancelled)
            } else {
                val msg = t.message?.take(220) ?: "Неизвестная ошибка обработки"
                AppLogger.e(LogTag.SERVICE, "Сбой конвейера обработки", t)
                ClipJobCoordinator.updateState(ClipJobState.Failed(msg))
            }
        } finally {
            currentYtDlpProcessId = null
            runCatching { workDir.deleteRecursively() }
            releaseWakeLock()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun copyContentUriToCache(uri: Uri, workDir: File): File {
        val target = File(workDir, "local_input.mp4")
        contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var read = input.read(buffer)
                while (read != -1) {
                    checkCancelled()
                    output.write(buffer, 0, read)
                    read = input.read(buffer)
                }
            }
        } ?: throw IllegalStateException("Не удалось открыть выбранный файл из галереи")

        AppLogger.i(LogTag.SERVICE, "Локальный файл подготовлен (${target.length() / (1024 * 1024)} МБ)")
        return target
    }

    private fun checkCancelled() {
        if (ClipJobCoordinator.isCancelled()) {
            throw CancellationException("Отменено пользователем")
        }
    }

    private fun updateProgress(
        stage: ClipJobStage,
        progress: Float,
        statusText: String,
        sourceLabel: String,
        forceNotification: Boolean = false
    ) {
        val clamped = progress.coerceIn(0f, 1f)
        ClipJobCoordinator.updateState(
            ClipJobState.Running(
                stage = stage,
                progress = clamped,
                statusText = statusText,
                sourceLabel = sourceLabel
            )
        )
        val now = System.currentTimeMillis()
        if (forceNotification || now - lastNotifUpdateMs >= 450L) {
            lastNotifUpdateMs = now
            val nm = getSystemService(NotificationManager::class.java)
            nm?.notify(NOTIFICATION_ID, buildNotification(statusText, (clamped * 100).toInt()))
        }
    }

    private fun startForegroundInternal(statusText: String, progressPercent: Int) {
        val notification = buildNotification(statusText, progressPercent)
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)
    }

    private fun buildNotification(statusText: String, progressPercent: Int): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = Intent(this, ClipperForegroundService::class.java).apply {
            action = ACTION_CANCEL
        }
        val cancelPendingIntent = PendingIntent.getService(
            this,
            1,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.notif_title_running))
            .setContentText(statusText)
            .setProgress(100, progressPercent.coerceIn(0, 100), progressPercent <= 2)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(contentPendingIntent)
            .addAction(0, getString(R.string.action_cancel_job), cancelPendingIntent)
            .build()
    }

    private fun ensureNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notif_channel_desc)
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private fun acquireWakeLock() {
        runCatching {
            val pm = getSystemService(PowerManager::class.java)
            wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Clipper::RenderWakeLock")
                ?.apply { acquire(20 * 60 * 1000L) }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
            wakeLock = null
        }
    }

    override fun onDestroy() {
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }
}
