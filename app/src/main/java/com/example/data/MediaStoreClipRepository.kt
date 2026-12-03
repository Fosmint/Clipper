package com.example.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.logging.AppLogger
import com.example.logging.LogTag
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MediaStoreClipRepository(private val context: Context) {

    companion object {
        const val ALBUM_FOLDER = "MobileClipper"
        val RELATIVE_DIR = "${Environment.DIRECTORY_MOVIES}/$ALBUM_FOLDER"
    }

    suspend fun saveVideoToGallery(sourceFile: File, displayName: String): Uri =
        withContext(Dispatchers.IO) {
            val safeName = if (displayName.endsWith(".mp4", ignoreCase = true)) {
                displayName
            } else {
                "$displayName.mp4"
            }

            val durationMs = extractDurationMs(sourceFile)
            val resolver = context.contentResolver

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, safeName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, RELATIVE_DIR)
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                    if (durationMs > 0L) {
                        put(MediaStore.Video.Media.DURATION, durationMs)
                    }
                }

                val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val targetUri = resolver.insert(collection, values)
                    ?: throw IllegalStateException("Не удалось создать запись в MediaStore")

                try {
                    resolver.openOutputStream(targetUri)?.use { output ->
                        sourceFile.inputStream().use { input ->
                            input.copyTo(output, bufferSize = 64 * 1024)
                        }
                    } ?: throw IllegalStateException("Не удалось открыть поток записи MediaStore")

                    val completeValues = ContentValues().apply {
                        put(MediaStore.Video.Media.IS_PENDING, 0)
                    }
                    resolver.update(targetUri, completeValues, null, null)
                    AppLogger.i(LogTag.APP, "Клип сохранён в $RELATIVE_DIR/$safeName ($targetUri)")
                    targetUri
                } catch (t: Throwable) {
                    runCatching { resolver.delete(targetUri, null, null) }
                    throw t
                }
            } else {
                @Suppress("DEPRECATION")
                val moviesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
                val targetDir = File(moviesDir, ALBUM_FOLDER).apply { mkdirs() }
                val destFile = File(targetDir, safeName)
                sourceFile.copyTo(destFile, overwrite = true)

                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, safeName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    @Suppress("DEPRECATION")
                    put(MediaStore.Video.Media.DATA, destFile.absolutePath)
                    if (durationMs > 0L) {
                        put(MediaStore.Video.Media.DURATION, durationMs)
                    }
                }
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: Uri.fromFile(destFile)
                MediaScannerConnection.scanFile(context, arrayOf(destFile.absolutePath), arrayOf("video/mp4"), null)
                AppLogger.i(LogTag.APP, "Клип сохранён (legacy MediaStore): ${destFile.absolutePath}")
                uri
            }
        }

    suspend fun loadSavedClips(): List<SavedClip> = withContext(Dispatchers.IO) {
        val clips = mutableListOf<SavedClip>()
        val resolver = context.contentResolver
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT
        )

        val selection: String
        val selectionArgs: Array<String>
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection = "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ? AND ${MediaStore.Video.Media.IS_PENDING} = 0"
            selectionArgs = arrayOf("%$ALBUM_FOLDER%")
        } else {
            @Suppress("DEPRECATION")
            selection = "${MediaStore.Video.Media.DATA} LIKE ?"
            selectionArgs = arrayOf("%$ALBUM_FOLDER%")
        }

        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        runCatching {
            resolver.query(collection, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(collection, id)
                    clips += SavedClip(
                        id = id,
                        contentUri = uri,
                        displayName = cursor.getString(nameCol) ?: "clip_$id.mp4",
                        durationMs = cursor.getLong(durationCol),
                        sizeBytes = cursor.getLong(sizeCol),
                        dateAddedSec = cursor.getLong(dateCol),
                        width = cursor.getInt(widthCol),
                        height = cursor.getInt(heightCol)
                    )
                }
            }
        }.onFailure { err ->
            AppLogger.e(LogTag.APP, "Не удалось прочитать список клипов из MediaStore", err)
        }

        clips
    }

    suspend fun deleteClip(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val deleted = context.contentResolver.delete(uri, null, null)
            AppLogger.i(LogTag.APP, "Удаление клипа $uri: удалено строк = $deleted")
            deleted > 0
        }.getOrElse { err ->
            AppLogger.e(LogTag.APP, "Ошибка удаления клипа $uri", err)
            false
        }
    }

    private fun extractDurationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Throwable) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }
}
