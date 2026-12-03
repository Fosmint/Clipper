package com.example.ui.components

import android.media.MediaMetadataRetriever
import android.net.Uri\nimport com.example.data.CropRegion
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.graphics.Bitmap

ackage com.example.ui.components

import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.graphics.Bitmap

data class CropRegion(
    val x: Float = 0.68f,
    val y: Float = 0.02f,
    val width: Float = 0.30f,
    val height: Float = 0.34f
) {
    fun normalized(): CropRegion {
        val w = width.coerceIn(0.08f, 1f)
        val h = height.coerceIn(0.08f, 1f)
        val nx = x.coerceIn(0f, 1f - w)
        val ny = y.coerceIn(0f, 1f - h)
        return copy(x = nx, y = ny, width = w, height = h)
    }
}

@Composable
fun WebcamCropSelector(
    videoUri: String,
    region: CropRegion,
    onRegionChange: (CropRegion) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var bitmap by remember(videoUri) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(videoUri) {
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                MediaMetadataRetriever().use { retriever ->
                    retriever.setDataSource(context, Uri.parse(videoUri))
                    retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }
            }.getOrNull()
        }
    }

    val frame = bitmap
    if (frame == null) {
        Text(
            text = "Не удалось получить кадр. Попробуй выбрать другое локальное видео.",
            color = MaterialTheme.colorScheme.error,
            modifier = modifier
        )
        return
    }

    val aspect = frame.width.toFloat() / frame.height.toFloat()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspect)
    ) {
        Image(
            bitmap = frame.asImageBitmap(),
            contentDescription = "Кадр видео для выбора области веб-камеры",
            modifier = Modifier.fillMaxSize()
        )
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(region) {
                    detectDragGestures(
                        onDrag = { change, drag ->
                            change.consume()
                            val dx = drag.x / size.width
                            val dy = drag.y / size.height
                            val current = region.normalized()
                            val px = change.position.x / size.width
                            val py = change.position.y / size.height
                            val nearRight = kotlin.math.abs(px - (current.x + current.width)) < 0.08f
                            val nearBottom = kotlin.math.abs(py - (current.y + current.height)) < 0.08f
                            val nearLeft = kotlin.math.abs(px - current.x) < 0.08f
                            val nearTop = kotlin.math.abs(py - current.y) < 0.08f
                            val next = when {
                                nearRight && nearBottom -> current.copy(width = current.width + dx, height = current.height + dy)
                                nearLeft && nearTop -> current.copy(x = current.x + dx, y = current.y + dy, width = current.width - dx, height = current.height - dy)
                                nearRight && nearTop -> current.copy(width = current.width + dx, y = current.y + dy, height = current.height - dy)
                                nearLeft && nearBottom -> current.copy(x = current.x + dx, width = current.width - dx, height = current.height + dy)
                                else -> current.copy(x = current.x + dx, y = current.y + dy)
                            }
                            onRegionChange(next.normalized())
                        }
                    )
                }
        ) {
            val r = region.normalized()
            val left = r.x * size.width
            val top = r.y * size.height
            val right = (r.x + r.width) * size.width
            val bottom = (r.y + r.height) * size.height
            drawRect(Color.Black.copy(alpha = 0.48f))
            val clear = Path().apply {
                moveTo(left, top)
                lineTo(right, top)
                lineTo(right, bottom)
                lineTo(left, bottom)
                close()
            }
            drawPath(clear, Color.Transparent)
            // Four translucent masks leave the selected crop unobscured.
            drawRect(Color.Black.copy(alpha = 0.48f), topLeft = Offset.Zero, size = androidx.compose.ui.geometry.Size(size.width, top))
            drawRect(Color.Black.copy(alpha = 0.48f), topLeft = Offset(0f, bottom), size = androidx.compose.ui.geometry.Size(size.width, size.height - bottom))
            drawRect(Color.Black.copy(alpha = 0.48f), topLeft = Offset(0f, top), size = androidx.compose.ui.geometry.Size(left, bottom - top))
            drawRect(Color.Black.copy(alpha = 0.48f), topLeft = Offset(right, top), size = androidx.compose.ui.geometry.Size(size.width - right, bottom - top))
            drawRect(
                color = Color(0xFFFF765E),
                topLeft = Offset(left, top),
                size = androidx.compose.ui.geometry.Size(right - left, bottom - top),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx())
            )
            val handleRadius = 7.dp.toPx()
            listOf(Offset(left, top), Offset(right, top), Offset(left, bottom), Offset(right, bottom)).forEach {
                drawCircle(Color.White, radius = handleRadius, center = it)
                drawCircle(Color(0xFFFF765E), radius = handleRadius, center = it, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
            }
        }
    }
}
