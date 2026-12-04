package com.example.engine

import android.content.Context
import com.example.data.ClipRequest
import com.example.data.FrameLayoutMode
import com.example.logging.AppLogger
import com.example.logging.LogTag
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference

class FfmpegEngine(private val appContext: Context) {

    private val activeProcess = AtomicReference<Process?>(null)
    private val timeRegex = Regex("""time=(\d{2}):(\d{2}):(\d{2}(?:\.\d+)?)""")

    private fun locateFfmpegBinary(): File {
        val nativeLibDir = File(appContext.applicationInfo.nativeLibraryDir)
        val candidates = listOf(
            File(nativeLibDir, "libffmpeg.so"),
            File(appContext.noBackupFilesDir, "youtubedl-android/packages/ffmpeg/usr/bin/ffmpeg"),
            File(appContext.filesDir, "youtubedl-android/packages/ffmpeg/usr/bin/ffmpeg")
        )
        return candidates.firstOrNull { it.exists() && it.canExecute() }
            ?: candidates.firstOrNull { it.exists() }
            ?: throw IllegalStateException(
                "Бинарник FFmpeg не найден. Проверьте nativeLibraryDir (${nativeLibDir.absolutePath}) и инициализацию."
            )
    }

    private fun buildLibraryPath(): String {
        val dirs = listOf(
            appContext.applicationInfo.nativeLibraryDir,
            File(appContext.noBackupFilesDir, "youtubedl-android/packages/ffmpeg/usr/lib").absolutePath,
            File(appContext.noBackupFilesDir, "youtubedl-android/packages/python/usr/lib").absolutePath,
            File(appContext.filesDir, "youtubedl-android/packages/ffmpeg/usr/lib").absolutePath,
            System.getenv("LD_LIBRARY_PATH").orEmpty()
        ).filter { it.isNotBlank() && (it == System.getenv("LD_LIBRARY_PATH") || File(it).exists()) }
        return dirs.distinct().joinToString(":")
    }

    fun probeVersion(): String? {
        return runCatching {
            val binary = locateFfmpegBinary()
            val pb = ProcessBuilder(binary.absolutePath, "-version").apply {
                redirectErrorStream(true)
                environment()["LD_LIBRARY_PATH"] = buildLibraryPath()
            }
            val process = pb.start()
            val firstLine = BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                reader.readLine()
            }
            process.waitFor()
            firstLine
                ?.removePrefix("ffmpeg version ")
                ?.substringBefore(" Copyright")
                ?.trim()
                ?.take(32)
        }.onFailure { err ->
            AppLogger.w(LogTag.FFMPEG, "Не удалось получить версию FFmpeg: ${err.message}")
        }.getOrNull()
    }

    @Synchronized
    fun renderClip(
        inputFile: File,
        outputFile: File,
        request: ClipRequest,
        trimInput: Boolean,
        onProgress: (Float, String) -> Unit
    ) {
        val binary = locateFfmpegBinary()
        val profile = request.renderProfile
        val filterGraph = buildFilterComplex(request)
        val expectedDuration = request.durationSec.coerceAtLeast(1.0)

        val args = mutableListOf<String>().apply {
            add(binary.absolutePath)
            add("-y")
            add("-hide_banner")
            if (trimInput) {
                add("-ss")
                add(String.format(Locale.US, "%.2f", request.startSec))
            }
            add("-i")
            add(inputFile.absolutePath)
            if (trimInput) {
                add("-t")
                add(String.format(Locale.US, "%.2f", expectedDuration))
            }
            add("-filter_complex")
            add(filterGraph)
            add("-map")
            add("[vout]")
            add("-map")
            add("0:a?")
            add("-c:v")
            add("libx264")
            add("-preset")
            add(profile.preset)
            add("-crf")
            add(profile.crf.toString())
            add("-pix_fmt")
            add("yuv420p")
            add("-r")
            add(profile.fps.toString())
            add("-c:a")
            add("aac")
            add("-b:a")
            add("128k")
            add("-movflags")
            add("+faststart")
            add(outputFile.absolutePath)
        }

        AppLogger.i(LogTag.FFMPEG, "Запуск рендера: ${args.joinToString(" ")}")

        val pb = ProcessBuilder(args).apply {
            redirectErrorStream(true)
            environment()["LD_LIBRARY_PATH"] = buildLibraryPath()
        }

        val process = pb.start()
        activeProcess.set(process)

        val lastLines = ArrayDeque<String>(12)
        try {
            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    val trimmed = line.trim()
                    if (trimmed.isNotEmpty()) {
                        if (lastLines.size >= 12) lastLines.removeFirst()
                        lastLines.addLast(trimmed)
                        AppLogger.d(LogTag.FFMPEG, trimmed)

                        val match = timeRegex.find(trimmed)
                        if (match != null) {
                            val h = match.groupValues[1].toDoubleOrNull() ?: 0.0
                            val m = match.groupValues[2].toDoubleOrNull() ?: 0.0
                            val s = match.groupValues[3].toDoubleOrNull() ?: 0.0
                            val currentSec = h * 3600.0 + m * 60.0 + s
                            val pct = (currentSec / expectedDuration).toFloat().coerceIn(0f, 0.99f)
                            onProgress(pct, "Рендер ${(pct * 100).toInt()}% (${profile.width}×${profile.height})")
                        }
                    }
                    line = reader.readLine()
                }
            }

            val exitCode = process.waitFor()
            AppLogger.i(LogTag.FFMPEG, "FFmpeg завершился с кодом $exitCode")
            if (exitCode != 0) {
                val tail = lastLines.takeLast(4).joinToString(" | ")
                throw IllegalStateException("FFmpeg завершился с ошибкой (код $exitCode): $tail")
            }
            if (!outputFile.exists() || outputFile.length() == 0L) {
                throw IllegalStateException("FFmpeg не создал выходной MP4 файл")
            }
        } finally {
            activeProcess.compareAndSet(process, null)
        }
    }

    @Synchronized
    fun renderEditorVideo(
        inputFile: File,
        outputFile: File,
        overlayFile: File?,
        startSec: Double,
        endSec: Double,
        onProgress: (Float, String) -> Unit
    ) {
        require(startSec >= 0.0 && endSec > startSec) { "Некорректный диапазон обрезки" }
        val binary = locateFfmpegBinary()
        val duration = endSec - startSec
        val args = mutableListOf<String>().apply {
            add(binary.absolutePath)
            add("-y")
            add("-hide_banner")
            add("-ss")
            add(String.format(Locale.US, "%.3f", startSec))
            add("-i")
            add(inputFile.absolutePath)

            if (overlayFile != null) {
                add("-loop")
                add("1")
                add("-i")
                add(overlayFile.absolutePath)
                add("-filter_complex")
                add("[0:v][1:v]overlay=0:0:shortest=1,format=yuv420p[vout]")
                add("-map")
                add("[vout]")
            } else {
                add("-map")
                add("0:v:0")
            }

            add("-map")
            add("0:a?")
            add("-t")
            add(String.format(Locale.US, "%.3f", duration))
            add("-c:v")
            add("libx264")
            add("-preset")
            add("veryfast")
            add("-crf")
            add("20")
            add("-pix_fmt")
            add("yuv420p")
            add("-c:a")
            add("aac")
            add("-b:a")
            add("128k")
            add("-movflags")
            add("+faststart")
            add(outputFile.absolutePath)
        }

        AppLogger.i(LogTag.FFMPEG, "Запуск мини-редактора: обрезка ${startSec}s..${endSec}s, текст=${overlayFile != null}")
        val process = ProcessBuilder(args).apply {
            redirectErrorStream(true)
            environment()["LD_LIBRARY_PATH"] = buildLibraryPath()
        }.start()
        activeProcess.set(process)

        val lastLines = ArrayDeque<String>(12)
        try {
            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    val trimmed = line.trim()
                    if (trimmed.isNotEmpty()) {
                        if (lastLines.size >= 12) lastLines.removeFirst()
                        lastLines.addLast(trimmed)
                        AppLogger.d(LogTag.FFMPEG, trimmed)

                        val match = timeRegex.find(trimmed)
                        if (match != null) {
                            val h = match.groupValues[1].toDoubleOrNull() ?: 0.0
                            val m = match.groupValues[2].toDoubleOrNull() ?: 0.0
                            val s = match.groupValues[3].toDoubleOrNull() ?: 0.0
                            val currentSec = h * 3600.0 + m * 60.0 + s
                            val fraction = (currentSec / duration).toFloat().coerceIn(0f, 0.99f)
                            onProgress(fraction, "Экспорт ${(fraction * 100).toInt()}%")
                        }
                    }
                    line = reader.readLine()
                }
            }

            val exitCode = process.waitFor()
            if (exitCode != 0) {
                val tail = lastLines.takeLast(4).joinToString(" | ")
                throw IllegalStateException("FFmpeg завершился с ошибкой (код $exitCode): $tail")
            }
            if (!outputFile.exists() || outputFile.length() == 0L) {
                throw IllegalStateException("FFmpeg не создал выходной MP4 файл")
            }
            onProgress(1f, "Экспорт завершён")
        } finally {
            activeProcess.compareAndSet(process, null)
        }
    }

    @Synchronized
    fun renderSerialVideo(
        inputFile: File,
        footageFile: File,
        outputFile: File,
        textOverlayFile: File?,
        startSec: Double,
        endSec: Double,
        topRatio: Double = 0.5,
        layoutMode: String = "SPLIT",
        overlayWidthFraction: Double = 0.36,
        overlayCenterX: Double = 0.5,
        overlayCenterY: Double = 0.78,
        onProgress: (Float, String) -> Unit
    ) {
        require(startSec >= 0.0 && endSec > startSec) { "Некорректный диапазон обрезки" }
        val binary = locateFfmpegBinary()
        val duration = endSec - startSec
        val filter = buildString {
            if (layoutMode == "OVERLAY") {
                val overlayWidth = (1080 * overlayWidthFraction.coerceIn(0.16, 0.82)).toInt().coerceIn(172, 885)
                val x = "((W-w)*" + overlayCenterX.coerceIn(0.08, 0.92) + ")"
                val y = "((H-h)*" + overlayCenterY.coerceIn(0.08, 0.92) + ")"
                append("[0:v]scale=1080:1920:force_original_aspect_ratio=increase,crop=1080:1920,setsar=1[base];")
                append("[1:v]scale=" + overlayWidth + ":-2:force_original_aspect_ratio=decrease,setsar=1[footage];")
                append("[base][footage]overlay=x=" + x + ":y=" + y + "[composed];")
            } else {
                val topHeight = ((1920 * topRatio.coerceIn(0.05, 0.95)).toInt() / 2) * 2
                val bottomHeight = 1920 - topHeight
                append("[0:v]scale=1080:" + topHeight + ":force_original_aspect_ratio=increase,crop=1080:" + topHeight + ",setsar=1[top];")
                append("[1:v]scale=1080:" + bottomHeight + ":force_original_aspect_ratio=increase,crop=1080:" + bottomHeight + ",setsar=1[bottom];")
                append("[top][bottom]vstack=inputs=2[composed];")
            }
            if (textOverlayFile != null) append("[composed][2:v]overlay=0:0:shortest=1,format=yuv420p[vout]")
            else append("[composed]format=yuv420p[vout]")
        }
        val args = mutableListOf<String>().apply {
            add(binary.absolutePath)
            add("-y")
            add("-hide_banner")
            add("-ss")
            add(String.format(Locale.US, "%.3f", startSec))
            add("-i")
            add(inputFile.absolutePath)
            add("-stream_loop")
            add("-1")
            add("-i")
            add(footageFile.absolutePath)
            if (textOverlayFile != null) {
                add("-loop")
                add("1")
                add("-i")
                add(textOverlayFile.absolutePath)
            }
            add("-filter_complex")
            add(filter)
            add("-map")
            add("[vout]")
            add("-map")
            add("0:a?")
            add("-t")
            add(String.format(Locale.US, "%.3f", duration))
            add("-c:v")
            add("libx264")
            add("-preset")
            add("veryfast")
            add("-crf")
            add("20")
            add("-pix_fmt")
            add("yuv420p")
            add("-r")
            add("30")
            add("-c:a")
            add("aac")
            add("-b:a")
            add("128k")
            add("-movflags")
            add("+faststart")
            add(outputFile.absolutePath)
        }
        AppLogger.i(LogTag.FFMPEG, "Рендер режима «Сериалы»: основной ролик + футаж, ${startSec}s..${endSec}s")
        val process = ProcessBuilder(args).apply {
            redirectErrorStream(true)
            environment()["LD_LIBRARY_PATH"] = buildLibraryPath()
        }.start()
        activeProcess.set(process)
        val lastLines = ArrayDeque<String>(12)
        try {
            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    val trimmed = line.trim()
                    if (trimmed.isNotEmpty()) {
                        if (lastLines.size >= 12) lastLines.removeFirst()
                        lastLines.addLast(trimmed)
                        AppLogger.d(LogTag.FFMPEG, trimmed)
                        val match = timeRegex.find(trimmed)
                        if (match != null) {
                            val h = match.groupValues[1].toDoubleOrNull() ?: 0.0
                            val m = match.groupValues[2].toDoubleOrNull() ?: 0.0
                            val s = match.groupValues[3].toDoubleOrNull() ?: 0.0
                            val currentSec = h * 3600.0 + m * 60.0 + s
                            val fraction = (currentSec / duration).toFloat().coerceIn(0f, 0.99f)
                            onProgress(fraction, "Сборка сериала ${(fraction * 100).toInt()}%")
                        }
                    }
                    line = reader.readLine()
                }
            }
            val exitCode = process.waitFor()
            if (exitCode != 0) {
                val tail = lastLines.takeLast(4).joinToString(" | ")
                throw IllegalStateException("FFmpeg завершился с ошибкой (код $exitCode): $tail")
            }
            if (!outputFile.exists() || outputFile.length() == 0L) {
                throw IllegalStateException("FFmpeg не создал выходной MP4 файл")
            }
            onProgress(1f, "Сборка завершена")
        } finally {
            activeProcess.compareAndSet(process, null)
        }
    }

    fun cancel() {
        activeProcess.getAndSet(null)?.let { proc ->
            runCatching {
                proc.destroyForcibly()
                AppLogger.w(LogTag.FFMPEG, "Процесс FFmpeg принудительно остановлен пользователем")
            }
        }
    }

    private fun buildFilterComplex(request: ClipRequest): String {
        val w = request.renderProfile.width
        val h = request.renderProfile.height
        val fps = request.renderProfile.fps

        return when (request.frameMode) {
            FrameLayoutMode.CENTER_9_16 -> {
                "[0:v]scale=$w:$h:force_original_aspect_ratio=increase,crop=$w:$h,fps=$fps,setsar=1[vout]"
            }

            FrameLayoutMode.WEBCAM_TOP_GAMEPLAY_BOTTOM -> {
                val camH = request.renderProfile.webcamHeight
                val gameH = request.renderProfile.gameplayHeight
                val region = request.cropRegion.normalized()
                val camCrop = "crop=trunc(iw*${region.width}/2)*2:trunc(ih*${region.height}/2)*2:trunc(iw*${region.x}/2)*2:trunc(ih*${region.y}/2)*2"
                "[0:v]split=2[v_cam][v_game];" +
                    "[v_cam]$camCrop,split=2[cam_fg_src][cam_bg_src];" +
                    "[cam_bg_src]scale=$w:$camH:force_original_aspect_ratio=increase,crop=$w:$camH,boxblur=20:10[cam_bg];" +
                    "[cam_fg_src]scale=$w:$camH:force_original_aspect_ratio=decrease[cam_fg];" +
                    "[cam_bg][cam_fg]overlay=(W-w)/2:(H-h)/2,setsar=1[top];" +
                    "[v_game]scale=$w:$gameH:force_original_aspect_ratio=increase,crop=$w:$gameH,setsar=1[bottom];" +
                    "[top][bottom]vstack=inputs=2,fps=$fps,setsar=1[vout]"
            }
        }
    }
}
