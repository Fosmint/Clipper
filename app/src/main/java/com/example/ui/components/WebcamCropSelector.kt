package com.example.ui.components

import android.graphics.Bitmap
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.CropRegion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun WebcamCropSelector(
    videoUri: String,
    region: CropRegion,
    onRegionChange: (CropRegion) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var bitmap by remember(videoUri) { mutableStateOf<Bitmap?>(null) }
    val currentRegion by rememberUpdatedState(region)
    val currentOnRegionChange by rememberUpdatedState(onRegionChange)

    LaunchedEffect(videoUri) {
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, Uri.parse(videoUri))
                    retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } finally {
                    retriever.release()
                }
            }.getOrNull()
        }
    }

    val frame = bitmap
    if (frame == null) {
        Text(
            text = "Загружаю кадр видео… Если предпросмотр не появится, попробуй другой локальный файл.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier
        )
        return
    }

    val aspect = frame.width.toFloat() / frame.height.toFloat()
    Box(modifier = modifier.fillMaxWidth().aspectRatio(aspect)) {
        Image(
            bitmap = frame.asImageBitmap(),
            contentDescription = "Кадр видео для выбора области веб-камеры",
            modifier = Modifier.fillMaxSize()
        )
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    var dragMode = "move"
                    var anchor = currentRegion.normalized()

                    detectDragGestures(
                        onDragStart = { position ->
                            anchor = currentRegion.normalized()
                            val px = position.x / size.width
                            val py = position.y / size.height
                            val nearLeft = kotlin.math.abs(px - anchor.x) < 0.07f
                            val nearRight = kotlin.math.abs(px - (anchor.x + anchor.width)) < 0.07f
                            val nearTop = kotlin.math.abs(py - anchor.y) < 0.07f
                            val nearBottom = kotlin.math.abs(py - (anchor.y + anchor.height)) < 0.07f
                            dragMode = when {
                                nearLeft && nearTop -> "tl"
                                nearRight && nearTop -> "tr"
                                nearLeft && nearBottom -> "bl"
                                nearRight && nearBottom -> "br"
                                else -> "move"
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val dx = dragAmount.x / size.width
                            val dy = dragAmount.y / size.height
                            val current = currentRegion.normalized()
                            val next = when (dragMode) {
                                "tl" -> current.copy(
                                    x = current.x + dx,
                                    y = current.y + dy,
                                    width = current.width - dx,
                                    height = current.height - dy
                                )
                                "tr" -> current.copy(
                                    y = current.y + dy,
                                    width = current.width + dx,
                                    height = current.height - dy
                                )
                                "bl" -> current.copy(
                                    x = current.x + dx,
                                    width = current.width - dx,
                                    height = current.height + dy
                                )
                                "br" -> current.copy(
                                    width = current.width + dx,
                                    height = current.height + dy
                                )
                                else -> current.copy(x = current.x + dx, y = current.y + dy)
                            }
                            currentOnRegionChange(next.normalized())
                        }
                    )
                }
        ) {
            val r = currentRegion.normalized()
            val left = r.x * size.width
            val top = r.y * size.height
            val right = (r.x + r.width) * size.width
            val bottom = (r.y + r.height) * size.height
            val shade = Color.Black.copy(alpha = 0.48f)

            drawRect(shade, topLeft = Offset.Zero, size = Size(size.width, top))
            drawRect(shade, topLeft = Offset(0f, bottom), size = Size(size.width, size.height - bottom))
            drawRect(shade, topLeft = Offset(0f, top), size = Size(left, bottom - top))
            drawRect(shade, topLeft = Offset(right, top), size = Size(size.width - right, bottom - top))
            drawRect(
                color = Color(0xFFFF765E),
                topLeft = Offset(left, top),
                size = Size(right - left, bottom - top),
                style = Stroke(width = 3.dp.toPx())
            )
            val radius = 7.dp.toPx()
            listOf(
                Offset(left, top), Offset(right, top),
                Offset(left, bottom), Offset(right, bottom)
            ).forEach { point ->
                drawCircle(Color.White, radius = radius, center = point)
                drawCircle(
                    Color(0xFFFF765E),
                    radius = radius,
                    center = point,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }
    }
}
