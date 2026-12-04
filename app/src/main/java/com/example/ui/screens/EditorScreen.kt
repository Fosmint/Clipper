package com.example.ui.screens

import android.net.Uri
import android.view.LayoutInflater
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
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
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.ui.components.ClipperCard
import com.example.ui.theme.ClipperColors
import com.example.ui.viewmodel.EditorFont
import com.example.ui.viewmodel.EditorTextColor
import com.example.ui.viewmodel.EditorViewModel
import kotlinx.coroutines.delay

@Composable
fun EditorScreen(viewModel: EditorViewModel, onOpenSerialMode: () -> Unit = {}) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let(viewModel::onVideoPicked)
    }

    val player = remember(state.videoUri) {
        state.videoUri.takeIf { it.isNotBlank() }?.let { videoUri ->
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.parse(videoUri)))
                prepare()
                playWhenReady = false
            }
        }
    }
    var previewPosition by remember(player) { mutableStateOf(0f) }
    var isPlaying by remember(player) { mutableStateOf(false) }

    DisposableEffect(player) {
        onDispose {
            player?.release()
        }
    }

    LaunchedEffect(player, state.isExporting, state.durationSec) {
        if (state.isExporting) player?.pause()
        while (player != null) {
            previewPosition = (player.currentPosition / 1000f).coerceIn(0f, state.durationSec)
            isPlaying = player.isPlaying
            delay(150)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ClipperColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ClipperColors.CoralSoft),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = ClipperColors.Coral
                )
            }
            Column(modifier = Modifier.padding(start = 12.dp).weight(1f)) {
                Text("Мини-редактор", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Обрезка и надписи на видео",
                    style = MaterialTheme.typography.bodySmall,
                    color = ClipperColors.TextSecondary
                )
            }
            TextButton(onClick = onOpenSerialMode) {
                Text("Сериалы", color = ClipperColors.Coral)
            }
        }

        ClipperCard {
            if (!state.hasVideo) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ClipperColors.BackgroundElevated)
                        .border(1.dp, ClipperColors.Border, RoundedCornerShape(12.dp))
                        .clickable {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        }
                        .padding(vertical = 30.dp, horizontal = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = ClipperColors.Coral,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Выбрать видео", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Выбери ролик из галереи для монтажа",
                            color = ClipperColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            state.videoName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${formatEditorTime(state.durationSec)} • ${state.videoWidth}×${state.videoHeight}",
                            color = ClipperColors.TextSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    TextButton(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                        enabled = !state.isExporting
                    ) {
                        Text("Заменить", color = ClipperColors.Coral)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .aspectRatio((state.videoWidth.toFloat() / state.videoHeight.toFloat()).coerceIn(0.56f, 1.78f))
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(
                        factory = { viewContext ->
                            (LayoutInflater.from(viewContext)
                                .inflate(R.layout.editor_player_view, null, false) as PlayerView).apply {
                                this.player = player
                            }
                        },
                        update = { it.player = player },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (state.text.isNotBlank()) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(state.videoUri) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        if (size.width > 0 && size.height > 0) {
                                            viewModel.moveTextBy(
                                                dragAmount.x / size.width.toFloat(),
                                                dragAmount.y / size.height.toFloat()
                                            )
                                        }
                                    }
                                }
                        ) {
                            Text(
                                text = state.text,
                                color = Color(state.textColor.argb),
                                fontSize = (minOf(maxWidth, maxHeight).value * state.textSizeFraction).sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = editorFontFamily(state.font),
                                textAlign = TextAlign.Center,
                                maxLines = 4,
                                lineHeight = (minOf(maxWidth, maxHeight).value * state.textSizeFraction * 1.14f).sp,
                                modifier = Modifier.layout { measurable, constraints ->
                                    val parentWidth = maxWidth.roundToPx()
                                    val parentHeight = maxHeight.roundToPx()
                                    val textConstraints = constraints.copy(
                                        minWidth = 0,
                                        maxWidth = (parentWidth * 0.9f).toInt(),
                                        minHeight = 0,
                                        maxHeight = parentHeight
                                    )
                                    val placeable = measurable.measure(textConstraints)
                                    val x = (parentWidth * state.textPositionX - placeable.width / 2f)
                                        .roundToInt().coerceIn(0, (parentWidth - placeable.width).coerceAtLeast(0))
                                    val y = (parentHeight * state.textPositionY - placeable.height / 2f)
                                        .roundToInt().coerceIn(0, (parentHeight - placeable.height).coerceAtLeast(0))
                                    layout(parentWidth, parentHeight) {
                                        placeable.place(x, y)
                                    }
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = {
                            if (player != null) {
                                if (player.isPlaying) {
                                    player.pause()
                                } else {
                                    if (player.currentPosition >= player.duration && player.duration > 0) {
                                        player.seekTo(0)
                                    }
                                    player.play()
                                }
                            }
                        },
                        enabled = player != null && !state.isExporting
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = ClipperColors.Coral
                        )
                        Text(if (isPlaying) "Пауза" else "Воспроизвести", color = ClipperColors.Coral)
                    }
                    Text(
                        "${formatEditorTime(previewPosition)} / ${formatEditorTime(state.durationSec)}",
                        color = ClipperColors.TextSecondary,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Slider(
                    value = previewPosition.coerceIn(0f, state.durationSec.coerceAtLeast(0.01f)),
                    onValueChange = { value ->
                        previewPosition = value
                        player?.seekTo((value * 1000f).toLong())
                    },
                    valueRange = 0f..state.durationSec.coerceAtLeast(0.01f),
                    enabled = !state.isExporting && player != null
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = { viewModel.setStartSec(previewPosition) },
                        enabled = !state.isExporting && previewPosition < state.endSec - 1f,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Начало здесь", color = ClipperColors.Coral)
                    }
                    TextButton(
                        onClick = { viewModel.setEndSec(previewPosition) },
                        enabled = !state.isExporting && previewPosition > state.startSec + 1f,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Конец здесь", color = ClipperColors.Coral)
                    }
                }
                if (state.text.isNotBlank()) {
                    Text(
                        "Перетаскивай надпись прямо по кадру, чтобы выбрать её положение",
                        color = ClipperColors.TextSecondary,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        if (state.hasVideo) {
            ClipperCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = ClipperColors.Coral
                    )
                    Text(
                        "Обрезка",
                        modifier = Modifier.padding(start = 8.dp),
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Начало: ${formatEditorTime(state.startSec)}",
                    color = ClipperColors.TextSecondary,
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = state.startSec,
                    onValueChange = viewModel::setStartSec,
                    valueRange = 0f..state.durationSec.coerceAtLeast(1f),
                    enabled = !state.isExporting
                )
                Text(
                    "Конец: ${formatEditorTime(state.endSec)}",
                    color = ClipperColors.TextSecondary,
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = state.endSec,
                    onValueChange = viewModel::setEndSec,
                    valueRange = 0f..state.durationSec.coerceAtLeast(1f),
                    enabled = !state.isExporting
                )
                Text(
                    "Длительность фрагмента: ${formatEditorTime((state.endSec - state.startSec).coerceAtLeast(0f))}",
                    color = ClipperColors.Coral,
                    style = MaterialTheme.typography.labelSmall
                )
            }

            ClipperCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Rounded.TextFields,
                        contentDescription = null,
                        tint = ClipperColors.Coral
                    )
                    Text(
                        "Надпись",
                        modifier = Modifier.padding(start = 8.dp),
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = state.text,
                    onValueChange = viewModel::setText,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Текст на видео") },
                    placeholder = { Text("Напиши что-нибудь…") },
                    minLines = 1,
                    maxLines = 4,
                    enabled = !state.isExporting,
                    supportingText = { Text("${state.text.length}/180") }
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text("Шрифт", fontWeight = FontWeight.Medium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EditorFont.entries.forEach { font ->
                        OutlinedButton(
                            onClick = { viewModel.setFont(font) },
                            enabled = !state.isExporting,
                            modifier = Modifier.weight(1f),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (state.font == font) ClipperColors.Coral else ClipperColors.TextSecondary
                            )
                        ) {
                            Text(
                                font.label,
                                maxLines = 1,
                                fontSize = 10.sp,
                                fontWeight = if (state.font == font) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Цвет текста", fontWeight = FontWeight.Medium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EditorTextColor.entries.forEach { color ->
                        val selected = state.textColor == color
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color(color.argb))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) ClipperColors.Coral else ClipperColors.Border,
                                    shape = RoundedCornerShape(9.dp)
                                )
                                .clickable(enabled = !state.isExporting) { viewModel.setTextColor(color) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                androidx.compose.material3.Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Выбран",
                                    tint = if (color == EditorTextColor.BLACK) Color.White else Color.Black
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Размер текста", fontWeight = FontWeight.Medium)
                Slider(
                    value = state.textSizeFraction,
                    onValueChange = viewModel::setTextSize,
                    valueRange = 0.04f..0.12f,
                    enabled = !state.isExporting
                )
            }

            ClipperCard {
                if (state.isExporting) {
                    Text("Экспорт видео", fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { state.progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = ClipperColors.Coral,
                        trackColor = ClipperColors.BackgroundElevated
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(state.status, color = ClipperColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    TextButton(
                        onClick = viewModel::cancelExport,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        androidx.compose.material3.Icon(Icons.Rounded.Close, contentDescription = null)
                        Text(" Отменить", color = ClipperColors.Coral)
                    }
                } else {
                    Button(
                        onClick = viewModel::export,
                        enabled = state.canExport,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ClipperColors.Coral,
                            contentColor = Color.White,
                            disabledContainerColor = ClipperColors.SurfaceElevated,
                            disabledContentColor = ClipperColors.TextMuted
                        )
                    ) {
                        Text("Экспортировать видео", fontWeight = FontWeight.SemiBold)
                    }
                    if (state.status.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            state.status,
                            color = if (state.status.startsWith("Ошибка")) ClipperColors.Error else ClipperColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        } else if (state.status.isNotBlank()) {
            Text(state.status, color = ClipperColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun formatEditorTime(seconds: Float): String {
    val total = seconds.toInt().coerceAtLeast(0)
    return String.format("%02d:%02d", total / 60, total % 60)
}

private fun editorFontFamily(font: EditorFont): FontFamily = when (font) {
    EditorFont.ROBOTO -> FontFamily.SansSerif
    EditorFont.SERIF -> FontFamily.Serif
    EditorFont.CONDENSED -> FontFamily.SansSerif
    EditorFont.MONO -> FontFamily.Monospace
}
