package com.tranik.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.tranik.app.R
import com.tranik.app.data.model.LyricLine
import com.tranik.app.data.model.Track
import com.tranik.app.data.model.formatDuration
import com.tranik.app.ui.theme.*
import com.tranik.app.ui.components.MediaConsentEffect
import com.tranik.app.ui.viewmodel.PlayerViewModel
import com.tranik.app.ui.viewmodel.SyncViewModel
import com.tranik.app.ui.viewmodel.LyricsViewModel

@Composable
fun SyncScreen(
    vm: SyncViewModel,
    playerVm: PlayerViewModel,
    lyricsVm: LyricsViewModel,
    onBack: () -> Unit
) {
    val syncState by vm.state.collectAsState()
    val playerState by playerVm.state.collectAsState()
    val playerProgress by playerVm.progress.collectAsState()
    val lyricsState by lyricsVm.state.collectAsState()
    val track = playerState.currentTrack
    var selectMode by remember { mutableStateOf(false) }

    // لود لیریک واقعی از ViewModel
    LaunchedEffect(track) {
        if (syncState.lines.isEmpty() && track != null) {
            lyricsVm.loadTrack(track)
        }
    }

    // وقتی لیریک لود شد، خطوط رو به SyncViewModel بفرست
    LaunchedEffect(lyricsState.lyricsText) {
        if (syncState.lines.isEmpty() && lyricsState.lyricsText.isNotBlank()) {
            // getLinesForSync در حالت LRC زمان‌های موجود را حفظ می‌کند
            vm.loadLyrics(lyricsVm.getLinesForSync())
        }
    }

    MediaConsentEffect(
        pendingSender = syncState.pendingConsent,
        pendingSettings = syncState.pendingSettings,
        onGranted = { vm.onConsentGranted() },
        onDenied = { vm.onConsentDenied() },
        consume = { vm.consumePrompts() }
    )

    Column(Modifier.fillMaxSize().background(Bg)) {

        // Header
        Row(
            Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.back), tint = TextSecondary)
            }
            Text(stringResource(R.string.sync_title), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Spacer(Modifier.weight(1f))
            Text(syncState.progressText, fontSize = 12.sp, color = TextHint)
        }

        // Mini Player Bar
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            colors = CardDefaults.cardColors(containerColor = Surface),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { playerVm.togglePlay() }) {
                    Icon(
                        if (playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        null, tint = TextPrimary
                    )
                }
                Text(
                    formatDuration(playerProgress.positionMs),
                    fontSize = 13.sp, color = Accent, fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.weight(1f))
                Text(
                    track?.displayName ?: "",
                    fontSize = 12.sp, color = TextTertiary,
                    maxLines = 1
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Lines
        if (syncState.lines.isEmpty()) {
            Box(Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.TextFields, contentDescription = stringResource(R.string.tag_lyrics), tint = TextHint, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.no_lyrics_to_sync), color = TextHint, fontSize = 14.sp)
                    Text(stringResource(R.string.enter_lyrics_first), color = TextHint, fontSize = 12.sp)
                }
            }
        } else {
            // ── پنل تنظیم دقیق: جابه‌جایی خط انتخابی یا همهٔ خطوط + سرعت پخش ──
            SyncFineTunePanel(
                selectMode = selectMode,
                onSelectMode = { selectMode = !selectMode },
                currentIndex = syncState.currentIndex,
                lineCount = syncState.totalCount,
                playbackSpeed = playerState.playbackSpeed,
                onNudgeCurrent = { delta -> vm.nudgeCurrent(delta) },
                onShiftAll = { delta -> vm.shiftAllLines(delta) },
                onSpeed = { speed -> playerVm.setPlaybackSpeed(speed) },
                onUndo = { vm.undoLastStamp() },
                canUndo = syncState.canUndo
            )

            LazyColumn(Modifier.weight(1f).padding(horizontal = 18.dp)) {
                itemsIndexed(syncState.lines) { i, line ->
                    SyncLineItem(
                        line = line,
                        isCurrent = i == syncState.currentIndex,
                        onStamp = { if (selectMode) vm.selectLine(i) else vm.stampLine(playerProgress.positionMs) },
                        onAdjust = { delta -> vm.adjustTime(i, delta) }
                    )
                }
            }
        }

        // Bottom Controls
        Column(Modifier.padding(18.dp)) {
            Button(
                onClick = { vm.stampLine(playerProgress.positionMs) },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Accent),
                shape = RoundedCornerShape(14.dp),
                enabled = !syncState.isComplete && syncState.lines.isNotEmpty()
            ) {
                Icon(Icons.Default.Timer, null)
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(if (syncState.isComplete) R.string.sync_complete else R.string.sync_stamp),
                    fontWeight = FontWeight.Bold, fontSize = 16.sp
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { vm.undoLastStamp() },
                    enabled = syncState.canUndo,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Undo, contentDescription = stringResource(R.string.sync_undo), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.sync_undo))
                }
                OutlinedButton(
                    onClick = { vm.resetAllStamps() },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.sync_reset), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.sync_reset))
                }
            }

            // Export LRC
            if (syncState.isComplete && track != null) {
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { vm.exportLrc(track.filePath) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Success),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.FileDownload, null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.sync_save_lrc), fontWeight = FontWeight.Bold)
                }
            }

            // Save result
            syncState.saveResult?.let { msg ->
                Spacer(Modifier.height(8.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = Success.copy(0.15f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CheckCircle, contentDescription = stringResource(R.string.content_check), tint = Success, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(msg, color = Success, fontSize = 13.sp)
                    }
                }
            }

            // خطای ذخیره (قبلاً اصلاً نمایش داده نمی‌شد)
            syncState.error?.let { err ->
                Spacer(Modifier.height(8.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = Error.copy(0.15f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Error, contentDescription = stringResource(R.string.content_error), tint = Error, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(err, color = Error, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncLineItem(
    line: LyricLine,
    isCurrent: Boolean,
    onStamp: () -> Unit,
    onAdjust: (Long) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isCurrent) Accent.copy(0.15f) else Color.Transparent)
            .clickable { onStamp() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Time
        Text(
            line.time,
            fontSize = 13.sp,
            color = if (line.synced) Success else if (isCurrent) Accent else TextHint,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(60.dp)
        )

        // Fine-tune buttons
        if (line.synced) {
            IconButton(onClick = { onAdjust(-100) }, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Default.FastRewind, contentDescription = stringResource(R.string.shift_back), tint = TextHint, modifier = Modifier.size(14.dp))
            }
            IconButton(onClick = { onAdjust(100) }, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Default.FastForward, contentDescription = stringResource(R.string.shift_forward), tint = TextHint, modifier = Modifier.size(14.dp))
            }
        } else {
            Spacer(Modifier.width(48.dp))
        }

        // Text
        Text(
            line.text,
            fontSize = 14.sp,
            color = if (isCurrent) TextPrimary else TextTertiary,
            modifier = Modifier.weight(1f)
        )

        // Status icon
        if (line.synced) {
            Icon(Icons.Default.CheckCircle, contentDescription = "موفق", tint = Success, modifier = Modifier.size(18.dp))
        } else if (isCurrent) {
            Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.current), tint = Accent, modifier = Modifier.size(18.dp))
        }
    }
}

/**
 * پنل تنظیم دقیق — طبق دیزاین: جابه‌جایی ریز خط انتخاب‌شده یا همهٔ خطوط
 * (چون گاهی کل ترانه با یک فاصلهٔ ثابت جلو یا عقب رفته) + سرعت پخش برای
 * گرفتن دقیق‌تر زمان خطوط.
 */
@Composable
private fun SyncFineTunePanel(
    selectMode: Boolean,
    onSelectMode: () -> Unit,
    currentIndex: Int,
    lineCount: Int,
    playbackSpeed: Float,
    onNudgeCurrent: (Long) -> Unit,
    onShiftAll: (Long) -> Unit,
    onSpeed: (Float) -> Unit,
    onUndo: () -> Unit,
    canUndo: Boolean
) {
    Surface(shape = RoundedCornerShape(10.dp), color = Surface, border = androidx.compose.foundation.BorderStroke(1.dp, Border)) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Tune, contentDescription = null, tint = Accent, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(R.string.fine_tune_title),
                    fontSize = 11.sp,
                    color = TextHint,
                    letterSpacing = 0.6.sp
                )
                Spacer(Modifier.weight(1f))
                Surface(
                    onClick = onSelectMode,
                    shape = RoundedCornerShape(20.dp),
                    color = if (selectMode) Accent else SurfaceVariant,
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (selectMode) Accent else Border)
                ) {
                    Text(
                        stringResource(R.string.fine_tune_select_line),
                        fontSize = 11.sp,
                        color = if (selectMode) Color.White else TextTertiary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.fine_tune_current_line, currentIndex + 1, lineCount), fontSize = 11.sp, color = TextTertiary, modifier = Modifier.width(86.dp))
                NudgeButton("-500") { onNudgeCurrent(-500) }
                NudgeButton("-50") { onNudgeCurrent(-50) }
                NudgeButton("-10") { onNudgeCurrent(-10) }
                NudgeButton("+10") { onNudgeCurrent(10) }
                NudgeButton("+50") { onNudgeCurrent(50) }
                NudgeButton("+500") { onNudgeCurrent(500) }
            }

            Spacer(Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.fine_tune_all_lines), fontSize = 11.sp, color = TextTertiary, modifier = Modifier.width(86.dp))
                NudgeButton("-1s") { onShiftAll(-1000) }
                NudgeButton("-0.2s") { onShiftAll(-200) }
                NudgeButton("-50") { onShiftAll(-50) }
                NudgeButton("+50") { onShiftAll(50) }
                NudgeButton("+0.2s") { onShiftAll(200) }
                NudgeButton("+1s") { onShiftAll(1000) }
            }

            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.speed_label), fontSize = 11.sp, color = TextHint)
                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f).forEach { speed ->
                    val active = playbackSpeed == speed
                    Surface(
                        onClick = { onSpeed(speed) },
                        shape = RoundedCornerShape(20.dp),
                        color = if (active) Accent.copy(0.14f) else SurfaceVariant,
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (active) Accent else Border)
                    ) {
                        Text(
                            "${speed}x",
                            fontSize = 10.5.sp,
                            color = if (active) AccentAlt else TextTertiary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onUndo, enabled = canUndo) {
                    Icon(Icons.Default.Undo, contentDescription = null, tint = if (canUndo) Accent else TextHint, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.sync_undo), fontSize = 11.sp, color = if (canUndo) Accent else TextHint)
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.fine_tune_hint), fontSize = 10.5.sp, color = TextHint)
        }
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun NudgeButton(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = SurfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, Border),
        modifier = Modifier.padding(end = 4.dp)
    ) {
        Text(label, fontSize = 10.5.sp, color = TextSecondary, modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp))
    }
}
