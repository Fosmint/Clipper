package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.data.EngineInitState
import com.example.data.RenderProfile
import com.example.ui.components.ClipperBadge
import com.example.ui.components.ClipperCard
import com.example.ui.components.ClipperPrimaryButton
import com.example.ui.components.ClipperSecondaryButton
import com.example.ui.components.ClipperTextField
import com.example.ui.theme.ClipperColors
import com.example.ui.theme.ClipperMono
import com.example.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.delay

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val engines by viewModel.enginesStatus.collectAsStateWithLifecycle()
    val groqDraft by viewModel.groqKeyDraft.collectAsStateWithLifecycle()
    val toastMsg by viewModel.toastMessage.collectAsStateWithLifecycle()

    var showApiKey by remember { mutableStateOf(false) }

    LaunchedEffect(toastMsg) {
        if (toastMsg != null) {
            delay(3500)
            viewModel.clearToastMessage()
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium
            )

            // Status toast banner
            toastMsg?.let { msg ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = ClipperColors.CoralSoft,
                    border = BorderStroke(1.dp, ClipperColors.CoralBorder)
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium.copy(color = ClipperColors.TextPrimary),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Engines Card (yt-dlp & FFmpeg)
            ClipperCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = null,
                        tint = ClipperColors.Coral,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.settings_engines_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                EngineStatusRow(
                    title = stringResource(R.string.settings_ytdlp_label),
                    state = engines.ytDlp
                )
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = ClipperColors.BorderSubtle)
                Spacer(modifier = Modifier.height(10.dp))
                EngineStatusRow(
                    title = stringResource(R.string.settings_ffmpeg_label),
                    state = engines.ffmpeg
                )

                engines.lastUpdateMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall.copy(color = ClipperColors.TextSecondary)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                ClipperPrimaryButton(
                    text = if (engines.isUpdatingYtDlp) {
                        stringResource(R.string.action_updating_ytdlp)
                    } else {
                        stringResource(R.string.action_update_ytdlp)
                    },
                    icon = Icons.Rounded.SystemUpdateAlt,
                    loading = engines.isUpdatingYtDlp,
                    enabled = !engines.isUpdatingYtDlp,
                    onClick = viewModel::updateYtDlp,
                    testTag = "update_ytdlp_button"
                )

                Spacer(modifier = Modifier.height(8.dp))

                ClipperSecondaryButton(
                    text = stringResource(R.string.action_reinit_engines),
                    icon = Icons.Rounded.Refresh,
                    onClick = viewModel::reinitializeEngines,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "reinit_engines_button"
                )
            }

            // Render Profile Card
            ClipperCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = ClipperColors.Coral,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.settings_render_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.settings_render_subtitle),
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RenderProfile.entries.forEach { profile ->
                        RenderProfileOption(
                            profile = profile,
                            selected = settings.renderProfile == profile,
                            onSelect = { viewModel.selectRenderProfile(profile) }
                        )
                    }
                }
            }

            // Groq API Key Card
            ClipperCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = ClipperColors.Coral,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.settings_groq_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    if (settings.groqApiKey.isNotBlank()) {
                        ClipperBadge(
                            text = "СОХРАНЁН",
                            color = ClipperColors.Success,
                            backgroundColor = ClipperColors.SuccessSoft
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.settings_groq_subtitle),
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(12.dp))

                ClipperTextField(
                    value = groqDraft,
                    onValueChange = viewModel::onGroqKeyChange,
                    label = stringResource(R.string.settings_groq_key_label),
                    placeholder = stringResource(R.string.settings_groq_key_placeholder),
                    leadingIcon = Icons.Rounded.Key,
                    monospace = true,
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    testTag = "groq_api_key_input",
                    trailingContent = {
                        IconButton(
                            onClick = { showApiKey = !showApiKey },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showApiKey) "Скрыть ключ" else "Показать ключ",
                                tint = ClipperColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                ClipperSecondaryButton(
                    text = stringResource(R.string.action_save_key),
                    icon = Icons.Rounded.Save,
                    accentColor = ClipperColors.Coral,
                    onClick = viewModel::saveGroqApiKey,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "save_groq_key_button"
                )
            }

            // Build & Storage Info Footer
            ClipperCard(containerColor = ClipperColors.BackgroundElevated) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "Версия", style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = BuildConfig.VERSION_NAME,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = ClipperMono,
                            color = ClipperColors.TextPrimary
                        )
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "Папка галереи", style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = "Movies/MobileClipper",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = ClipperMono,
                            color = ClipperColors.TextPrimary
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun EngineStatusRow(
    title: String,
    state: EngineInitState
) {
    val (badgeText, badgeColor, badgeBg) = when (state) {
        EngineInitState.NotStarted -> Triple("ОЖИДАНИЕ", ClipperColors.TextSecondary, ClipperColors.SurfaceElevated)
        EngineInitState.Initializing -> Triple("ЗАГРУЗКА...", ClipperColors.Warning, ClipperColors.WarningSoft)
        is EngineInitState.Ready -> Triple(state.detail, ClipperColors.Success, ClipperColors.SuccessSoft)
        is EngineInitState.Error -> Triple("ОШИБКА", ClipperColors.Error, ClipperColors.ErrorSoft)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            ClipperBadge(
                text = badgeText,
                color = badgeColor,
                backgroundColor = badgeBg
            )
        }
        if (state is EngineInitState.Error) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = state.message,
                style = MaterialTheme.typography.bodySmall.copy(color = ClipperColors.Error),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RenderProfileOption(
    profile: RenderProfile,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) ClipperColors.Coral else ClipperColors.Border,
        label = "profile_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) ClipperColors.CoralSoft else ClipperColors.BackgroundElevated,
        label = "profile_bg"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable { onSelect() }
            .padding(12.dp)
            .testTag("render_profile_${profile.name}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (selected) ClipperColors.Coral else Color.Transparent)
                .border(1.5.dp, if (selected) ClipperColors.Coral else ClipperColors.Border, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = profile.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = ClipperMono,
                    fontWeight = FontWeight.SemiBold
                )
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = profile.subtitle,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
