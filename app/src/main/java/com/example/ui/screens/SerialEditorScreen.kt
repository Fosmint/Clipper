package com.example.ui.screens

import android.net.Uri
import android.view.LayoutInflater
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.ui.components.ClipperCard
import com.example.ui.theme.ClipperColors
import com.example.ui.viewmodel.EditorViewModel
import kotlin.math.roundToInt

@Composable
fun SerialEditorScreen(viewModel: EditorViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val mainPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(viewModel::onVideoPicked)
    }
    val footagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(viewModel::onFootagePicked)
    }
    val mainPlayer = remember(state.videoUri) {
        state.videoUri.takeIf { it.isNotBlank() }?.let { uri ->
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.parse(uri)))
                videoScalingMode = androidx.media3.common.C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
                prepare()
                playWhenReady = false
            }
        }
    }
    val footagePlayer = remember(state.footageUri) {
        state.footageUri.takeIf { it.isNotBlank() }?.let { uri ->
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.parse(uri)))
                repeatMode = Player.REPEAT_MODE_ONE
                volume = 0f
                videoScalingMode = androidx.media3.common.C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
                prepare()
                playWhenReady = false
            }
        }
    }
    var previewPosition by remember(mainPlayer) { mutableStateOf(0f) }
    var isPlaying by remember(mainPlayer) { mutableStateOf(false) }
    var mainReady by remember(mainPlayer) { mutableStateOf(mainPlayer?.playbackState == Player.STATE_READY) }
    var footageReady by remember(footagePlayer) { mutableStateOf(footagePlayer?.playbackState == Player.STATE_READY) }
    var mainPlayerError by remember(mainPlayer) { mutableStateOf<String?>(null) }
    var footagePlayerError by remember(footagePlayer) { mutableStateOf<String?>(null) }

    DisposableEffect(mainPlayer, footagePlayer, state.startSec) {
        val mainListener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                mainReady = playbackState == Player.STATE_READY
            }
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                val footage = footagePlayer ?: return
                if (playing) {
                    val duration = footage.duration
                    if (duration > 0L) {
                        val trimStartMs = (state.startSec * 1000f).toLong()
                        val relativePosition = ((mainPlayer?.currentPosition ?: trimStartMs) - trimStartMs).coerceAtLeast(0L)
                        val expected = relativePosition % duration
                        if (kotlin.math.abs(footage.currentPosition - expected) > 700L) footage.seekTo(expected)
                    }
                    footage.play()
                } else {
                    footage.pause()
                }
            }
            override fun onPlayerError(error: PlaybackException) {
                mainPlayerError = error.message ?: "Не удалось воспроизвести сериал"
                isPlaying = false
                footagePlayer?.pause()
            }
        }
        val footageListener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                footageReady = playbackState == Player.STATE_READY
            }
            override fun onPlayerError(error: PlaybackException) {
                footagePlayerError = error.message ?: "Не удалось воспроизвести футаж"
                mainPlayer?.pause()
            }
        }
        mainPlayer?.addListener(mainListener)
        footagePlayer?.addListener(footageListener)
        onDispose {
            mainPlayer?.removeListener(mainListener)
            footagePlayer?.removeListener(footageListener)
            mainPlayer?.release()
            footagePlayer?.release()
        }
    }

    LaunchedEffect(mainPlayer, footagePlayer, state.startSec, state.endSec) {
        val player = mainPlayer ?: return@LaunchedEffect
        val trimStartMs = (state.startSec * 1000f).toLong()
        val trimEndMs = (state.endSec * 1000f).toLong()
        player.seekTo(trimStartMs)
        footagePlayer?.seekTo(0L)
        previewPosition = state.startSec
        while (true) {
            val positionMs = player.currentPosition
            previewPosition = (positionMs / 1000f).coerceIn(state.startSec, state.endSec)
            if (player.isPlaying && positionMs >= trimEndMs) {
                player.pause()
                footagePlayer?.pause()
                player.seekTo(trimStartMs)
                footagePlayer?.seekTo(0L)
                previewPosition = state.startSec
            }
            kotlinx.coroutines.delay(100)
        }
    }

    LaunchedEffect(state.isExporting) {
        if (state.isExporting) {
            mainPlayer?.pause()
            footagePlayer?.pause()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(ClipperColors.Background)
            .statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = null, tint = ClipperColors.Coral)
                Text("Назад", color = ClipperColors.Coral)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Режим «Сериалы»", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Сериал сверху · футаж снизу", color = ClipperColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
        ClipperCard {
            if (!state.hasVideo) {
                OutlinedButton(
                    onClick = { mainPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.VideoLibrary, contentDescription = null)
                    Text("Выбрать момент из сериала")
                }
                Text("Это будет верхняя часть итогового вертикального видео.", color = ClipperColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(state.videoName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        Text("Основное видео · ${state.videoWidth}×${state.videoHeight}", color = ClipperColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(onClick = { mainPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }, enabled = !state.isExporting) {
                        Text("Заменить", color = ClipperColors.Coral)
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (state.footageUri.isBlank()) {
                    OutlinedButton(
                        onClick = { footagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.isExporting
                    ) {
                        Icon(Icons.Rounded.VideoLibrary, contentDescription = null)
                        Text("Добавить футаж из файлов")
                    }
                    Text("Например, геймплей. Он заполнит нижнюю половину и будет зациклен, если короче основного видео.", color = ClipperColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(state.footageName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                            Text("Футаж · повторяется при необходимости", color = ClipperColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(onClick = viewModel::clearFootage, enabled = !state.isExporting) {
                            Text("Убрать", color = ClipperColors.Coral)
                        }
                    }
                    TextButton(onClick = { footagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }, enabled = !state.isExporting) {
                        Text("Заменить футаж", color = ClipperColors.Coral)
                    }
                }
            }
        }

        if (state.hasVideo && state.footageUri.isNotBlank()) {
            ClipperCard {
                Text("Предпросмотр итогового кадра", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { viewModel.setSeriesLayoutMode("SPLIT") }, modifier = Modifier.weight(1f), enabled = !state.isExporting,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (state.seriesLayoutMode == "SPLIT") ClipperColors.Coral else ClipperColors.TextSecondary)
                    ) { Text("Разделение") }
                    OutlinedButton(onClick = { viewModel.setSeriesLayoutMode("OVERLAY") }, modifier = Modifier.weight(1f), enabled = !state.isExporting,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (state.seriesLayoutMode == "OVERLAY") ClipperColors.Coral else ClipperColors.TextSecondary)
                    ) { Text("Наложение") }
                }
                BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth().aspectRatio(9f / 16f)
                        .clip(RoundedCornerShape(12.dp)).background(Color.Black)
                ) {
                    val previewHeight = maxHeight
                    if (state.seriesLayoutMode == "OVERLAY") {
                        AndroidView(factory = { LayoutInflater.from(it).inflate(R.layout.series_player_view, null, false) as PlayerView },
                            update = { it.player = mainPlayer; it.setKeepContentOnPlayerReset(true); it.setShutterBackgroundColor(android.graphics.Color.BLACK) },
                            modifier = Modifier.fillMaxSize())
                        val aspect = (state.footageWidth.toFloat() / state.footageHeight.toFloat()).coerceIn(0.25f, 4f)
                        val overlayWidth = maxWidth * state.overlayWidthFraction
                        val overlayHeight = (overlayWidth.value / aspect).dp
                        AndroidView(factory = { LayoutInflater.from(it).inflate(R.layout.series_player_view, null, false) as PlayerView },
                            update = { it.player = footagePlayer; it.setKeepContentOnPlayerReset(true); it.setShutterBackgroundColor(android.graphics.Color.BLACK) },
                            modifier = Modifier.offset(x = maxWidth * state.overlayCenterX - overlayWidth / 2, y = maxHeight * state.overlayCenterY - overlayHeight / 2)
                                .size(width = overlayWidth, height = overlayHeight).clip(RoundedCornerShape(10.dp))
                                .border(2.dp, Color.White, RoundedCornerShape(10.dp))
                                .pointerInput(state.videoUri, overlayWidth, overlayHeight) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        viewModel.transformFootageOverlay(zoom, pan.x / size.width.coerceAtLeast(1), pan.y / size.height.coerceAtLeast(1))
                                    }
                                })
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            AndroidView(factory = { LayoutInflater.from(it).inflate(R.layout.series_player_view, null, false) as PlayerView },
                                update = { it.player = mainPlayer; it.setKeepContentOnPlayerReset(true); it.setShutterBackgroundColor(android.graphics.Color.BLACK) },
                                modifier = Modifier.fillMaxWidth().height(previewHeight * state.seriesTopRatio))
                            AndroidView(factory = { LayoutInflater.from(it).inflate(R.layout.series_player_view, null, false) as PlayerView },
                                update = { it.player = footagePlayer; it.setKeepContentOnPlayerReset(true); it.setShutterBackgroundColor(android.graphics.Color.BLACK) },
                                modifier = Modifier.fillMaxWidth().height(previewHeight * (1f - state.seriesTopRatio)))
                        }
                    }
                    if (state.text.isNotBlank()) {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            Text(
                                text = state.text,
                                color = Color(state.textColor.argb),
                                fontSize = (minOf(maxWidth, maxHeight).value * state.textSizeFraction).sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 4,
                                modifier = Modifier.pointerInput(state.videoUri, maxWidth, maxHeight) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        viewModel.moveTextBy(
                                            dragAmount.x / maxWidth.toPx().coerceAtLeast(1f),
                                            dragAmount.y / maxHeight.toPx().coerceAtLeast(1f)
                                        )
                                    }
                                }.layout { measurable, constraints ->
                                    val w = maxWidth.roundToPx()
                                    val h = maxHeight.roundToPx()
                                    val p = measurable.measure(constraints.copy(minWidth = 0, maxWidth = (w * 0.9f).toInt(), minHeight = 0, maxHeight = h))
                                    val x = (w * state.textPositionX - p.width / 2f).roundToInt().coerceIn(0, (w - p.width).coerceAtLeast(0))
                                    val y = (h * state.textPositionY - p.height / 2f).roundToInt().coerceIn(0, (h - p.height).coerceAtLeast(0))
                                    layout(w, h) { p.place(x, y) }
                                }
                            )
                        }
                    }
                    if (state.seriesLayoutMode == "SPLIT") Box(
                        modifier = Modifier.align(Alignment.TopCenter)
                            .offset(y = previewHeight * state.seriesTopRatio - 28.dp)
                            .fillMaxWidth().height(56.dp)
                            .pointerInput(previewHeight) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    viewModel.adjustSeriesTopRatio(dragAmount.y / previewHeight.toPx().coerceAtLeast(1f))
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier.size(width = 88.dp, height = 16.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xCC202027))
                                .border(1.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(50)),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                Modifier.size(width = 48.dp, height = 4.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White)
                            )
                        }
                    }
                }
                if (mainPlayerError != null) Text("Ошибка сериала: $mainPlayerError", color = ClipperColors.Coral, style = MaterialTheme.typography.bodySmall)
                else if (!mainReady) Text("Загружаем сериал…", color = ClipperColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                if (footagePlayerError != null) Text("Ошибка футажа: $footagePlayerError", color = ClipperColors.Coral, style = MaterialTheme.typography.bodySmall)
                else if (!footageReady) Text("Загружаем футаж…", color = ClipperColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    TextButton(
                        onClick = {
                            if (mainPlayer?.isPlaying == true) {
                                mainPlayer.pause()
                                footagePlayer?.pause()
                            } else {
                                val player = mainPlayer
                                val startMs = (state.startSec * 1000f).toLong()
                                val endMs = (state.endSec * 1000f).toLong()
                                if (player != null && (player.currentPosition < startMs || player.currentPosition >= endMs)) {
                                    player.seekTo(startMs)
                                    footagePlayer?.seekTo(0L)
                                } else {
                                    val footageDuration = footagePlayer?.duration ?: 0L
                                    if (footageDuration > 0L) {
                                        val relativePosition = ((player?.currentPosition ?: startMs) - startMs).coerceAtLeast(0L)
                                        footagePlayer?.seekTo(relativePosition % footageDuration)
                                    }
                                }
                                footagePlayer?.play()
                                mainPlayer?.play()
                            }
                        },
                        enabled = !state.isExporting && mainReady && footageReady
                    ) {
                        Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null, tint = ClipperColors.Coral)
                        Text(if (isPlaying) "Пауза" else "Воспроизвести", color = ClipperColors.Coral)
                    }
                    Spacer(Modifier.weight(1f))
                    Text("${formatEditorTime((previewPosition - state.startSec).coerceAtLeast(0f))} / ${formatEditorTime((state.endSec - state.startSec).coerceAtLeast(0f))}", color = ClipperColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
                }
                Slider(
                    value = previewPosition.coerceIn(state.startSec, state.endSec.coerceAtLeast(state.startSec + 0.01f)),
                    onValueChange = { value ->
                        previewPosition = value
                        mainPlayer?.seekTo((value * 1000f).toLong())
                        val footageDurationMs = footagePlayer?.duration ?: 0L
                        if (footageDurationMs > 0L) {
                            val relativePosition = ((value - state.startSec) * 1000f).toLong().coerceAtLeast(0L)
                            footagePlayer?.seekTo(relativePosition % footageDurationMs)
                        }
                    },
                    valueRange = state.startSec..state.endSec.coerceAtLeast(state.startSec + 0.01f),
                    enabled = !state.isExporting
                )
                if (state.seriesLayoutMode == "SPLIT") {
                    Text("Размер верхнего видео: ${(state.seriesTopRatio * 100).toInt()}% · нижнего: ${((1f - state.seriesTopRatio) * 100).toInt()}%", color = ClipperColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
                    Slider(value = state.seriesTopRatio, onValueChange = viewModel::setSeriesTopRatio, valueRange = 0.05f..0.95f, enabled = !state.isExporting)
                    Text("Перетаскивай белую ручку между видео или используй ползунок.", color = ClipperColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
                } else {
                    Text("Футаж можно перемещать одним пальцем и менять размер двумя пальцами прямо в кадре.", color = ClipperColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
                    Text("Размер футажа: ${(state.overlayWidthFraction * 100).toInt()}% ширины кадра", color = ClipperColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
                }
                Text("Начало: ${formatEditorTime(state.startSec)}", color = ClipperColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
                Slider(value = state.startSec, onValueChange = viewModel::setStartSec, valueRange = 0f..(state.durationSec - 1f).coerceAtLeast(0.01f), enabled = !state.isExporting)
                Text("Конец: ${formatEditorTime(state.endSec)}", color = ClipperColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
                Slider(value = state.endSec, onValueChange = viewModel::setEndSec, valueRange = state.startSec.coerceAtMost(state.durationSec - 1f)..state.durationSec.coerceAtLeast(1f), enabled = !state.isExporting)
                OutlinedTextField(
                    value = state.text,
                    onValueChange = viewModel::setText,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Надпись поверх видео (необязательно)") },
                    maxLines = 2
                )
                Text("Надпись можно перетаскивать по предпросмотру.", color = ClipperColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
                if (state.isExporting) {
                    androidx.compose.material3.LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                    Text(state.status, color = ClipperColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = viewModel::cancelExport, modifier = Modifier.fillMaxWidth()) { Text("Отменить экспорт") }
                } else {
                    Button(
                        onClick = viewModel::exportSeries,
                        enabled = state.canExport && state.footageUri.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = ClipperColors.Coral)
                    ) { Text("Собрать видео с футажом") }
                    if (state.status.isNotBlank()) Text(state.status, color = ClipperColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

private fun formatEditorTime(seconds: Float): String {
    val total = seconds.coerceAtLeast(0f).toInt()
    return "%02d:%02d".format(total / 60, total % 60)
}
