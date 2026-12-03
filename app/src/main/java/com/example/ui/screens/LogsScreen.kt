package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.logging.AppLogger
import com.example.logging.CrashHandler
import com.example.logging.LogEntry
import com.example.logging.LogLevel
import com.example.logging.LogTag
import com.example.ui.components.ClipperBadge
import com.example.ui.components.ClipperSecondaryButton
import com.example.ui.theme.ClipperColors
import com.example.ui.theme.ClipperMono

@Composable
fun LogsScreen() {
    val logs by AppLogger.entries.collectAsStateWithLifecycle()
    val lastCrash by CrashHandler.lastCrash.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var selectedTag by remember { mutableStateOf<LogTag?>(null) }
    var crashExpanded by remember { mutableStateOf(true) }

    val filteredLogs = remember(logs, selectedTag) {
        if (selectedTag == null) logs else logs.filter { it.tag == selectedTag }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(filteredLogs.size) {
        if (filteredLogs.isNotEmpty()) {
            listState.animateScrollToItem(filteredLogs.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ClipperColors.Background)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.logs_title),
                    style = MaterialTheme.typography.headlineMedium
                )
                Spacer(modifier = Modifier.width(8.dp))
                ClipperBadge(text = "${filteredLogs.size}")
            }
        }

        // Action Buttons (Copy All & Clear)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ClipperSecondaryButton(
                text = stringResource(R.string.action_copy_all),
                icon = Icons.Rounded.ContentCopy,
                accentColor = ClipperColors.Coral,
                onClick = {
                    val dump = AppLogger.buildDiagnosticDump(context, lastCrash)
                    clipboard.setText(AnnotatedString(dump))
                    Toast.makeText(context, context.getString(R.string.logs_copied_toast), Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f),
                testTag = "copy_logs_button"
            )
            ClipperSecondaryButton(
                text = stringResource(R.string.action_clear_logs),
                icon = Icons.Rounded.DeleteSweep,
                accentColor = ClipperColors.TextSecondary,
                onClick = { AppLogger.clear() },
                testTag = "clear_logs_button"
            )
        }

        // Category Filter Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LogFilterChip(
                label = "Все",
                selected = selectedTag == null,
                onClick = { selectedTag = null }
            )
            LogTag.entries.forEach { tag ->
                LogFilterChip(
                    label = tag.label,
                    selected = selectedTag == tag,
                    onClick = { selectedTag = tag }
                )
            }
        }

        // Last Crash Stacktrace Card (if present)
        if (!lastCrash.isNullOrBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = ClipperColors.ErrorSoft,
                border = BorderStroke(1.dp, ClipperColors.Error.copy(alpha = 0.7f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { crashExpanded = !crashExpanded },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = ClipperColors.Error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.logs_crash_banner_title),
                                style = MaterialTheme.typography.titleSmall.copy(color = ClipperColors.Error)
                            )
                        }
                        Text(
                            text = stringResource(R.string.logs_crash_clear),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = ClipperColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { CrashHandler.clearLastCrash(context) }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("clear_crash_button")
                        )
                    }

                    if (crashExpanded) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 170.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF0A0A0D))
                                .verticalScroll(rememberScrollState())
                                .padding(8.dp)
                        ) {
                            Text(
                                text = lastCrash.orEmpty(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = ClipperMono,
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp,
                                    color = Color(0xFFFFB4B4)
                                )
                            )
                        }
                    }
                }
            }
        }

        // Live Monospace Console Panel
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF0A0A0D),
            border = BorderStroke(1.dp, ClipperColors.Border)
        ) {
            if (filteredLogs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.logs_empty),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = ClipperMono)
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("logs_list"),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    items(filteredLogs, key = { it.id }) { entry ->
                        LogEntryLine(entry)
                    }
                }
            }
        }
    }
}

@Composable
private fun LogFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) ClipperColors.Coral else ClipperColors.Surface)
            .border(
                width = 1.dp,
                color = if (selected) ClipperColors.Coral else ClipperColors.Border,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag("log_filter_$label")
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                color = if (selected) Color.White else ClipperColors.TextSecondary,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
        )
    }
}

@Composable
private fun LogEntryLine(entry: LogEntry) {
    val levelColor = when (entry.level) {
        LogLevel.ERROR -> ClipperColors.Error
        LogLevel.WARN -> ClipperColors.Warning
        LogLevel.INFO -> ClipperColors.Info
        LogLevel.DEBUG -> ClipperColors.TextMuted
    }
    val msgColor = when (entry.level) {
        LogLevel.ERROR -> Color(0xFFFFB4B4)
        LogLevel.WARN -> Color(0xFFFDE68A)
        LogLevel.INFO -> ClipperColors.TextPrimary
        LogLevel.DEBUG -> ClipperColors.TextSecondary
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = entry.timestamp,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = ClipperMono,
                    fontSize = 10.sp,
                    color = ClipperColors.TextMuted
                )
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "[${entry.tag.label}]",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = ClipperMono,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = levelColor
                )
            )
        }
        Text(
            text = entry.message,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = ClipperMono,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = msgColor
            )
        )
    }
}
