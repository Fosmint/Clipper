package com.example.ui.screens

import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.example.R
import com.example.data.SavedClip
import com.example.data.TimecodeParser
import com.example.ui.components.ClipperBadge
import com.example.ui.components.ClipperPrimaryButton
import com.example.ui.components.ClipperSecondaryButton
import com.example.ui.theme.ClipperColors
import com.example.ui.theme.ClipperMono
import com.example.ui.viewmodel.ClipsViewModel

@Composable
fun ClipsScreen(
    viewModel: ClipsViewModel,
    onNavigateToCut: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var clipPendingDelete by remember { mutableStateOf<SavedClip?>(null) }

    LaunchedEffect(Unit) {
        viewModel.refreshClips()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ClipperColors.Background)
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.clips_title),
                        style = MaterialTheme.typography.headlineMedium
                    )
                    if (state.clips.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        ClipperBadge(text = "${state.clips.size}")
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = ClipperColors.TextSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.clips_folder_hint),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            IconButton(
                onClick = { viewModel.refreshClips() },
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ClipperColors.Surface)
                    .border(1.dp, ClipperColors.Border, RoundedCornerShape(12.dp))
                    .testTag("refresh_clips_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.action_refresh),
                    tint = ClipperColors.TextPrimary
                )
            }
        }

        when {
            state.isLoading && state.clips.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ClipperColors.Coral)
                }
            }

            state.clips.isEmpty() -> {
                EmptyClipsView(onNavigateToCut = onNavigateToCut)
            }

            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 154.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.clips, key = { it.id }) { clip ->
                        ClipGridCard(
                            clip = clip,
                            onPlay = { viewModel.openClip(clip) },
                            onShare = { shareVideoClip(context, clip) },
                            onDelete = { clipPendingDelete = clip }
                        )
                    }
                }
            }
        }
    }

    // Built-in Media3 ExoPlayer Modal
    state.activePlayerClip?.let { clip ->
        ClipPlayerDialog(
            clip = clip,
            onDismiss = viewModel::closePlayer,
            onShare = { shareVideoClip(context, clip) },
            onDelete = { clipPendingDelete = clip }
        )
    }

    // Delete Confirmation Dialog
    clipPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { clipPendingDelete = null },
            containerColor = ClipperColors.Surface,
            titleContentColor = ClipperColors.TextPrimary,
            textContentColor = ClipperColors.TextSecondary,
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(stringResource(R.string.delete_confirm_message, target.displayName)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteClip(target)
                        clipPendingDelete = null
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = ClipperColors.Coral,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { clipPendingDelete = null }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = ClipperColors.TextSecondary
                    )
                }
            }
        )
    }
}

@Composable
private fun EmptyClipsView(onNavigateToCut: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ClipperColors.Surface)
                    .border(1.5.dp, ClipperColors.Border, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = ClipperColors.Coral,
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.clips_empty_title),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.clips_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(22.dp))
            ClipperPrimaryButton(
                text = stringResource(R.string.clips_empty_action),
                icon = Icons.Rounded.ContentCut,
                onClick = onNavigateToCut,
                modifier = Modifier.fillMaxWidth(0.75f),
                testTag = "empty_go_cut_button"
            )
        }
    }
}

@Composable
private fun ClipGridCard(
    clip: SavedClip,
    onPlay: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val thumbRequest = remember(clip.contentUri) {
        ImageRequest.Builder(context)
            .data(clip.contentUri)
            .videoFrameMillis(500L)
            .crossfade(true)
            .build()
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(9f / 16f)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onPlay() }
            .testTag("clip_card_${clip.id}"),
        shape = RoundedCornerShape(14.dp),
        color = ClipperColors.Surface,
        border = BorderStroke(1.dp, ClipperColors.Border)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = thumbRequest,
                contentDescription = clip.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Bottom gradient scrim for readable metadata
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0x45000000),
                                0.45f to Color.Transparent,
                                0.72f to Color(0xBB0E0E11),
                                1.0f to Color(0xF00E0E11)
                            )
                        )
                    )
            )

            // Top duration pill
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xCC0E0E11))
                    .border(1.dp, ClipperColors.Border, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Text(
                    text = TimecodeParser.formatDurationMs(clip.durationMs),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = ClipperColors.TextPrimary,
                        fontSize = 10.sp
                    )
                )
            }

            // Center Play button indicator
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0x990E0E11))
                    .border(1.5.dp, ClipperColors.Coral, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Воспроизвести",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }

            // Bottom filename + actions
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(10.dp)
            ) {
                Text(
                    text = clip.displayName.removeSuffix(".mp4"),
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = TimecodeParser.formatFileSize(clip.sizeBytes),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(ClipperColors.Coral)
                            .clickable { onShare() }
                            .padding(vertical = 7.dp)
                            .testTag("share_clip_${clip.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.action_share),
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Поделиться",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(ClipperColors.SurfaceElevated)
                            .border(1.dp, ClipperColors.Border, RoundedCornerShape(8.dp))
                            .clickable { onDelete() }
                            .padding(horizontal = 8.dp, vertical = 7.dp)
                            .testTag("delete_clip_${clip.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = ClipperColors.TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ClipPlayerDialog(
    clip: SavedClip,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val exoPlayer = remember(clip.contentUri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(clip.contentUri))
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.release()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ClipperColors.Background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = clip.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${TimecodeParser.formatDurationMs(clip.durationMs)} • ${TimecodeParser.formatFileSize(clip.sizeBytes)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = ClipperMono)
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ClipperColors.Surface)
                        .border(1.dp, ClipperColors.Border, RoundedCornerShape(12.dp))
                        .testTag("close_player_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = ClipperColors.TextPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 9:16 Framed ExoPlayer
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .aspectRatio(9f / 16f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black)
                        .border(1.5.dp, ClipperColors.CoralBorder, RoundedCornerShape(16.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = exoPlayer
                                useController = true
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                        },
                        update = { view -> view.player = exoPlayer },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Actions row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ClipperPrimaryButton(
                    text = stringResource(R.string.action_share),
                    icon = Icons.Rounded.Share,
                    onClick = onShare,
                    modifier = Modifier.weight(1f),
                    testTag = "player_share_button"
                )
                ClipperSecondaryButton(
                    text = stringResource(R.string.action_delete),
                    icon = Icons.Rounded.DeleteOutline,
                    accentColor = ClipperColors.Error,
                    onClick = onDelete,
                    testTag = "player_delete_button"
                )
            }
        }
    }
}

private fun shareVideoClip(context: Context, clip: SavedClip) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, clip.contentUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(shareIntent, clip.displayName))
}
