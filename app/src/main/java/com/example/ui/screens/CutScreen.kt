package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ClipJobState
import com.example.data.EngineInitState
import com.example.data.EnginesStatus
import com.example.data.FrameLayoutMode
import com.example.data.SourceType
import com.example.data.TimecodeParser
import com.example.data.WebcamCorner
import com.example.ui.components.ClipperAccordionCard
import com.example.ui.components.ClipperBadge
import com.example.ui.components.ClipperCard
import com.example.ui.components.ClipperPrimaryButton
import com.example.ui.components.ClipperSecondaryButton
import com.example.ui.components.ClipperSegmentedControl
import com.example.ui.components.ClipperSourceTabs
import com.example.ui.components.ClipperTextField\nimport com.example.ui.components.WebcamCropSelector
import com.example.ui.theme.ClipperColors
import com.example.ui.theme.ClipperMono
import com.example.ui.viewmodel.ClipperViewModel

@Composable
fun CutScreen(
    viewModel: ClipperViewModel,
    onOpenClip: (Uri) -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToLogs: () -> Unit
) {
    val form by viewModel.formState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val engines by viewModel.enginesStatus.collectAsStateWithLifecycle()
    val jobState by viewModel.jobState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scrollState = rememberScrollState()

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.onLocalVideoPicked(it) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.startClipCreation()
    }

    val onStartClick: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.startClipCreation()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ClipperColors.Background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .statusBarsPadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Clipper Brand Header
            CutHeader(
                engines = engines,
                onStatusClick = onNavigateToSettings
            )

            // Source Capsule Tabs (URL vs Local File)
            ClipperSourceTabs(
                items = listOf(SourceType.URL, SourceType.LOCAL_FILE),
                selectedItem = form.sourceType,
                onSelect = viewModel::setSourceType,
                labelOf = {
                    when (it) {
                        SourceType.URL -> context.getString(R.string.source_tab_url)
                        SourceType.LOCAL_FILE -> context.getString(R.string.source_tab_local)
                    }
                },
                iconOf = {
                    when (it) {
                        SourceType.URL -> Icons.Rounded.Link
                        SourceType.LOCAL_FILE -> Icons.Rounded.VideoLibrary
                    }
                }
            )

            // Source Input Card
            ClipperCard {
                when (form.sourceType) {
                    SourceType.URL -> {
                        ClipperTextField(
                            value = form.url,
                            onValueChange = viewModel::setUrl,
                            label = stringResource(R.string.source_url_label),
                            placeholder = stringResource(R.string.source_url_placeholder),
                            leadingIcon = Icons.Rounded.Link,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            testTag = "source_url_input",
                            trailingContent = {
                                if (form.url.isNotEmpty()) {
                                    IconButton(
                                        onClick = { viewModel.setUrl("") },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.action_clear),
                                            tint = ClipperColors.TextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = ClipperColors.CoralSoft,
                                        border = BorderStroke(1.dp, ClipperColors.CoralBorder),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                clipboard.getText()?.text?.trim()?.let { pasted ->
                                                    if (pasted.isNotEmpty()) viewModel.setUrl(pasted)
                                                }
                                            }
                                            .testTag("paste_url_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentPaste,
                                                contentDescription = null,
                                                tint = ClipperColors.Coral,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = stringResource(R.string.action_paste),
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    color = ClipperColors.Coral,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 11.sp
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("Twitch VOD", "YouTube", "VK Видео", "Kick").forEach { platform ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(ClipperColors.BackgroundElevated)
                                        .border(1.dp, ClipperColors.BorderSubtle, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = platform,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = ClipperColors.TextSecondary,
                                            fontSize = 10.sp
                                        )
                                    )
                                }
                            }
                        }
                    }

                    SourceType.LOCAL_FILE -> {
                        if (form.localUri.isBlank()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ClipperColors.BackgroundElevated)
                                    .border(1.dp, ClipperColors.Border, RoundedCornerShape(12.dp))
                                    .clickable {
                                        videoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    }
                                    .padding(vertical = 22.dp, horizontal = 16.dp)
                                    .testTag("pick_local_video_box"),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(ClipperColors.CoralSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.UploadFile,
                                        contentDescription = null,
                                        tint = ClipperColors.Coral,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = stringResource(R.string.local_file_pick),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.local_file_empty_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ClipperColors.BackgroundElevated)
                                    .border(1.dp, ClipperColors.CoralBorder, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ClipperColors.CoralSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VideoFile,
                                        contentDescription = null,
                                        tint = ClipperColors.Coral,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = form.localFileName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Файл готов к нарезке",
                                        style = MaterialTheme.typography.bodySmall.copy(color = ClipperColors.Success)
                                    )
                                }
                                ClipperSecondaryButton(
                                    text = stringResource(R.string.local_file_change),
                                    onClick = {
                                        videoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    },
                                    testTag = "change_local_video_button"
                                )
                            }
                        }
                    }
                }
            }

            // Timecode Section Card
            ClipperCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = ClipperColors.Coral,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.section_timecode),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    form.durationSec?.let { dur ->
                        ClipperBadge(
                            text = TimecodeParser.formatSeconds(dur),
                            color = if (dur > 600) ClipperColors.Warning else ClipperColors.Coral,
                            backgroundColor = if (dur > 600) ClipperColors.WarningSoft else ClipperColors.CoralSoft
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ClipperTextField(
                        value = form.startInput,
                        onValueChange = viewModel::setStartInput,
                        label = stringResource(R.string.timecode_start),
                        placeholder = "00:00",
                        monospace = true,
                        isError = form.startSec == null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        modifier = Modifier.weight(1f),
                        testTag = "timecode_start_input"
                    )
                    ClipperTextField(
                        value = form.endInput,
                        onValueChange = viewModel::setEndInput,
                        label = stringResource(R.string.timecode_end),
                        placeholder = "00:30",
                        monospace = true,
                        isError = !form.isTimecodeValid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        modifier = Modifier.weight(1f),
                        testTag = "timecode_end_input"
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Quick duration chips (+15s / +30s / +60s)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Длина:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    listOf(15, 30, 60).forEach { sec ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(ClipperColors.SurfaceElevated)
                                .border(1.dp, ClipperColors.Border, RoundedCornerShape(8.dp))
                                .clickable { viewModel.applyQuickDuration(sec) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("quick_dur_$sec")
                        ) {
                            Text(
                                text = "+${sec}с",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = ClipperColors.TextPrimary
                                )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = stringResource(R.string.timecode_hint),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp)
                    )
                }

                if (!form.isTimecodeValid) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.timecode_error_invalid),
                        style = MaterialTheme.typography.bodySmall.copy(color = ClipperColors.Error)
                    )
                } else if ((form.durationSec ?: 0.0) > 600.0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.timecode_error_too_long),
                        style = MaterialTheme.typography.bodySmall.copy(color = ClipperColors.Warning)
                    )
                }
            }

            // Frame 9:16 Accordion Card
            ClipperAccordionCard(
                title = stringResource(R.string.section_frame),
                subtitle = form.frameMode.title,
                icon = Icons.Rounded.Crop,
                badgeText = "9:16",
                expanded = form.frameSectionExpanded,
                onExpandedChange = viewModel::setFrameSectionExpanded,
                testTag = "frame_accordion"
            ) {
                ClipperSegmentedControl(
                    items = FrameLayoutMode.entries,
                    selectedItem = form.frameMode,
                    onSelect = viewModel::setFrameMode,
                    labelOf = { it.shortTitle },
                    testTagPrefix = "frame_mode"
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Visual miniature layout schema (9:16 result + optional webcam corner picker)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FrameLayoutSchematicPreview(
                        frameMode = form.frameMode,
                        webcamCorner = form.webcamCorner
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (form.frameMode == FrameLayoutMode.CENTER_9_16) {
                            Text(
                                text = "По центру 9:16",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = stringResource(R.string.frame_preview_center_desc),
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.webcam_corner_label),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Верх 35% — вырезка веб-камеры из выбранного угла стрима, низ 65% — геймплей без искажений.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        // Compact render profile chip
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(ClipperColors.BackgroundElevated)
                                .border(1.dp, ClipperColors.BorderSubtle, RoundedCornerShape(8.dp))
                                .clickable { onNavigateToSettings() }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = ClipperColors.Coral,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${settings.renderProfile.width}×${settings.renderProfile.height} · ${settings.renderProfile.fps}fps",
                                style = MaterialTheme.typography.labelSmall.copy(color = ClipperColors.TextPrimary)
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = form.frameMode == FrameLayoutMode.WEBCAM_TOP_GAMEPLAY_BOTTOM,
                    enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                    exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
                ) {
                    Column(modifier = Modifier.padding(top = 14.dp)) {
                        WebcamCornerSelector(
                            selected = form.webcamCorner,
                            onSelect = viewModel::setWebcamCorner
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Точная область веб-камеры",
                            style = MaterialTheme.typography.titleSmall
                        )
                        if (form.sourceType == SourceType.LOCAL_FILE && form.localUri.isNotBlank()) {
                            Text(
                                text = "Перетащи рамку на веб-камеру. Потяни за угол рамки, чтобы изменить её размер.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            WebcamCropSelector(
                                videoUri = form.localUri,
                                region = form.cropRegion,
                                onRegionChange = viewModel::setCropRegion
                            )
                        } else {
                            Text(
                                text = "Для выбора области по изображению сначала выбери локальный видеофайл. Предпросмотр потоковых ссылок пока не поддерживается.",
                                style = MaterialTheme.typography.bodySmall.copy(color = ClipperColors.TextSecondary)
                            )
                        }
                    }
                }
            }

            // Active Job Progress / Completed / Failed Card
            AnimatedVisibility(visible = jobState !is ClipJobState.Idle) {
                JobStatusBanner(
                    jobState = jobState,
                    onCancel = viewModel::cancelActiveJob,
                    onDismiss = viewModel::dismissJobBanner,
                    onOpenClip = onOpenClip,
                    onOpenLogs = onNavigateToLogs
                )
            }

            // Primary CTA Button
            val isRunning = jobState is ClipJobState.Running
            ClipperPrimaryButton(
                text = if (isRunning) "Идёт обработка..." else stringResource(R.string.action_create_clip),
                icon = Icons.Rounded.ContentCut,
                enabled = form.canSubmit && !isRunning,
                loading = isRunning,
                onClick = onStartClick,
                testTag = "create_clip_button"
            )

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun CutHeader(
    engines: EnginesStatus,
    onStatusClick: () -> Unit
) {
    val allReady = engines.ytDlp is EngineInitState.Ready && engines.ffmpeg is EngineInitState.Ready
    val hasError = engines.ytDlp is EngineInitState.Error || engines.ffmpeg is EngineInitState.Error
    val statusColor = when {
        allReady -> ClipperColors.Success
        hasError -> ClipperColors.Error
        else -> ClipperColors.Warning
    }
    val statusText = when {
        allReady -> "Движки готовы"
        hasError -> "Ошибка движка"
        else -> "Инициализация..."
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ClipperColors.Coral),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCut,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium
            )
            Spacer(modifier = Modifier.width(8.dp))
            ClipperBadge(text = stringResource(R.string.badge_mvp))
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ClipperColors.Surface,
            border = BorderStroke(1.dp, ClipperColors.Border),
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .clickable { onStatusClick() }
                .testTag("engine_status_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = ClipperColors.TextPrimary,
                        fontSize = 11.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun FrameLayoutSchematicPreview(
    frameMode: FrameLayoutMode,
    webcamCorner: WebcamCorner
) {
    Box(
        modifier = Modifier
            .width(68.dp)
            .aspectRatio(9f / 16f)
            .clip(RoundedCornerShape(10.dp))
            .background(ClipperColors.BackgroundElevated)
            .border(1.5.dp, ClipperColors.CoralBorder, RoundedCornerShape(10.dp))
            .padding(3.dp)
    ) {
        if (frameMode == FrameLayoutMode.CENTER_9_16) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(7.dp))
                    .background(ClipperColors.SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "9:16",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = ClipperColors.Coral,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "100%",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp)
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.35f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(ClipperColors.CoralSoft)
                        .border(1.dp, ClipperColors.Coral, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (webcamCorner) {
                            WebcamCorner.TOP_LEFT -> "↖ 35%"
                            WebcamCorner.TOP_RIGHT -> "↗ 35%"
                            WebcamCorner.BOTTOM_LEFT -> "↙ 35%"
                            WebcamCorner.BOTTOM_RIGHT -> "↘ 35%"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = ClipperColors.Coral,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.65f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(ClipperColors.SurfaceElevated)
                        .border(1.dp, ClipperColors.Border, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "ИГРА\n65%",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = ClipperColors.TextSecondary,
                            fontSize = 9.sp
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun WebcamCornerSelector(
    selected: WebcamCorner,
    onSelect: (WebcamCorner) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CornerChip(
                corner = WebcamCorner.TOP_LEFT,
                selected = selected == WebcamCorner.TOP_LEFT,
                onClick = { onSelect(WebcamCorner.TOP_LEFT) },
                modifier = Modifier.weight(1f)
            )
            CornerChip(
                corner = WebcamCorner.TOP_RIGHT,
                selected = selected == WebcamCorner.TOP_RIGHT,
                onClick = { onSelect(WebcamCorner.TOP_RIGHT) },
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CornerChip(
                corner = WebcamCorner.BOTTOM_LEFT,
                selected = selected == WebcamCorner.BOTTOM_LEFT,
                onClick = { onSelect(WebcamCorner.BOTTOM_LEFT) },
                modifier = Modifier.weight(1f)
            )
            CornerChip(
                corner = WebcamCorner.BOTTOM_RIGHT,
                selected = selected == WebcamCorner.BOTTOM_RIGHT,
                onClick = { onSelect(WebcamCorner.BOTTOM_RIGHT) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CornerChip(
    corner: WebcamCorner,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) ClipperColors.Coral else ClipperColors.BackgroundElevated,
        label = "corner_bg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) ClipperColors.Coral else ClipperColors.Border,
        label = "corner_border"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) Color.White else ClipperColors.TextSecondary,
        label = "corner_text"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag("webcam_corner_${corner.name}"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = corner.shortLabel,
            style = MaterialTheme.typography.labelMedium.copy(
                color = textColor,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
        )
    }
}

@Composable
private fun JobStatusBanner(
    jobState: ClipJobState,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onOpenClip: (Uri) -> Unit,
    onOpenLogs: () -> Unit
) {
    when (jobState) {
        is ClipJobState.Running -> {
            val animatedProgress by animateFloatAsState(
                targetValue = jobState.progress.coerceIn(0f, 1f),
                label = "job_progress"
            )
            ClipperCard(
                highlighted = true,
                containerColor = ClipperColors.Surface
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ClipperBadge(text = jobState.stage.title)
                    Text(
                        text = "${(animatedProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = ClipperMono,
                            color = ClipperColors.Coral
                        )
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = ClipperColors.Coral,
                    trackColor = ClipperColors.SurfaceElevated,
                    strokeCap = StrokeCap.Round
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = jobState.statusText,
                    style = MaterialTheme.typography.bodyMedium.copy(color = ClipperColors.TextPrimary),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(12.dp))
                ClipperSecondaryButton(
                    text = stringResource(R.string.action_cancel_job),
                    icon = Icons.Rounded.Close,
                    accentColor = ClipperColors.Error,
                    onClick = onCancel,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "cancel_job_button"
                )
            }
        }

        is ClipJobState.Completed -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = ClipperColors.SuccessSoft,
                border = BorderStroke(1.dp, ClipperColors.Success.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = ClipperColors.Success,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.job_completed_title),
                            style = MaterialTheme.typography.titleSmall.copy(color = ClipperColors.Success),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_close),
                                tint = ClipperColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = jobState.displayName,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = ClipperMono,
                            color = ClipperColors.TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ClipperSecondaryButton(
                        text = stringResource(R.string.action_open_clip),
                        icon = Icons.Rounded.PlayArrow,
                        accentColor = ClipperColors.Success,
                        onClick = { onOpenClip(jobState.clipUri) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "open_completed_clip_button"
                    )
                }
            }
        }

        is ClipJobState.Failed -> {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = ClipperColors.ErrorSoft,
                border = BorderStroke(1.dp, ClipperColors.Error.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = ClipperColors.Error,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.job_failed_title),
                            style = MaterialTheme.typography.titleSmall.copy(color = ClipperColors.Error),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_close),
                                tint = ClipperColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = jobState.message,
                        style = MaterialTheme.typography.bodySmall.copy(color = ClipperColors.TextPrimary),
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ClipperSecondaryButton(
                        text = "Открыть логи",
                        icon = Icons.Rounded.BugReport,
                        accentColor = ClipperColors.Error,
                        onClick = onOpenLogs,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "open_logs_on_error_button"
                    )
                }
            }
        }

        ClipJobState.Cancelled -> {
            ClipperCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Обработка отменена",
                        style = MaterialTheme.typography.titleSmall.copy(color = ClipperColors.Warning)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = ClipperColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        ClipJobState.Idle -> Unit
    }
}
