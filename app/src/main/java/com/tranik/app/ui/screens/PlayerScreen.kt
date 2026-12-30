package com.tranik.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.background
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tranik.app.R
import com.tranik.app.data.model.LyricLine
import com.tranik.app.data.model.formatDuration
import com.tranik.app.ui.theme.*
import com.tranik.app.ui.viewmodel.PlayerViewModel
import com.tranik.app.ui.viewmodel.RepeatMode
import com.tranik.app.ui.components.QueueBottomSheet

@Composable
fun PlayerScreen(
    vm: PlayerViewModel,
    onTranslate: () -> Unit,
    onExport: () -> Unit
) {
    // پلیر همیشه چپ‌به‌راست می‌ماند: نوار پیشرفت از چپ پر شود و جای دکمه‌ها
    // مثل بقیه‌ی پلیرهای استاندارد باشد، حتی وقتی زبان برنامه فارسی/RTL است.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        PlayerScreenContent(vm = vm, onTranslate = onTranslate, onExport = onExport)
    }
}

@Composable
private fun PlayerScreenContent(
    vm: PlayerViewModel,
    onTranslate: () -> Unit,
    onExport: () -> Unit
) {
    val state by vm.state.collectAsState()
    // وضعیت پیشرفت جدا جمع می‌شود تا فقط همین صفحه ۵ بار در ثانیه recompose شود
    val progress by vm.progress.collectAsState()
    val karaoke by vm.karaoke.collectAsState()
    val track = state.currentTrack
    val context = LocalContext.current
    var showQueue by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Surface)) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.player_title), fontSize = 12.sp, color = TextHint)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onTranslate) {
                Icon(Icons.Default.Translate, contentDescription = stringResource(R.string.content_translate), tint = TextSecondary)
            }
            IconButton(onClick = onExport) {
                Icon(Icons.Default.FileDownload, contentDescription = stringResource(R.string.content_export), tint = TextSecondary)
            }
            IconButton(onClick = { showQueue = true }) {
                Icon(Icons.Default.QueueMusic, contentDescription = stringResource(R.string.content_queue), tint = TextSecondary)
            }
        }
        Row(
            Modifier.padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f).forEach { speed ->
                val selected = state.playbackSpeed == speed
                FilterChip(
                    selected = selected,
                    onClick = { vm.setPlaybackSpeed(speed) },
                    label = { Text("${speed}x", fontSize = 10.sp) },
                    modifier = Modifier.height(26.dp).padding(horizontal = 2.dp),
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Accent.copy(0.2f), selectedLabelColor = Accent)
                )
                Spacer(Modifier.width(3.dp))
            }
        }
        Spacer(Modifier.height(8.dp))

        if (track != null) {
            Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(track.displayName, fontSize = 15.sp, color = TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${track.displayArtist} • ${track.displayAlbum}", fontSize = 12.sp, color = TextTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${formatDuration(progress.positionMs)} / ${track.duration}", fontSize = 11.sp, color = TextHint)
                }
                Box(Modifier.size(62.dp).clip(RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                    if (track.albumId >= 0) {
                        val albumArtUri = vm.getAlbumArtUri(track.albumId)
                        AsyncImage(model = ImageRequest.Builder(context).data(albumArtUri).crossfade(true).build(), contentDescription = stringResource(R.string.content_album_art), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Box(Modifier.fillMaxSize().background(SurfaceVariant), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.MusicNote, contentDescription = stringResource(R.string.music_note_icon), tint = Accent.copy(0.6f), modifier = Modifier.size(24.dp))
                        }
                    }
                }
            }

            Slider(value = progress.percent, onValueChange = { vm.seekTo(it) }, valueRange = 0f..100f, modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp), colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent, inactiveTrackColor = SurfaceVariant))
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDuration(progress.positionMs), fontSize = 12.sp, color = TextHint)
                Text(track.duration, fontSize = 12.sp, color = TextHint)
            }

            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.toggleShuffle() }) { Icon(Icons.Default.Shuffle, contentDescription = stringResource(if (state.shuffleEnabled) R.string.shuffle_on else R.string.shuffle_short), tint = if (state.shuffleEnabled) Accent else TextSecondary) }
                IconButton(onClick = { vm.skipPrevious() }) { Icon(Icons.Default.SkipPrevious, contentDescription = stringResource(R.string.previous_short), tint = TextSecondary, modifier = Modifier.size(28.dp)) }
                FloatingActionButton(onClick = { vm.togglePlay() }, containerColor = Accent, modifier = Modifier.size(60.dp)) { Icon(if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = stringResource(if (state.isPlaying) R.string.content_pause else R.string.content_play), tint = Color.White, modifier = Modifier.size(28.dp)) }
                IconButton(onClick = { vm.skipNext() }) { Icon(Icons.Default.SkipNext, contentDescription = stringResource(R.string.next_short), tint = TextSecondary, modifier = Modifier.size(28.dp)) }
                IconButton(onClick = { vm.cycleRepeatMode() }) { Icon(when (state.repeatMode) { RepeatMode.ONE -> Icons.Default.RepeatOne; else -> Icons.Default.Repeat }, contentDescription = when (state.repeatMode) { RepeatMode.OFF -> stringResource(R.string.repeat_off); RepeatMode.ALL -> stringResource(R.string.repeat_all); RepeatMode.ONE -> stringResource(R.string.repeat_one) }, tint = when (state.repeatMode) { RepeatMode.OFF -> TextSecondary; else -> Accent }) }
            }
            Spacer(Modifier.height(12.dp))

            if (karaoke.lines.isNotEmpty()) {
                KaraokeSection(lines = karaoke.lines, activeIndex = karaoke.activeIndex, modifier = Modifier.weight(1f))
            }
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.QueueMusic, contentDescription = stringResource(R.string.track_list), modifier = Modifier.size(64.dp), tint = TextHint)
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.no_playing_track), color = TextTertiary, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.pick_from_library), color = TextHint, fontSize = 12.sp)
                }
            }
        }
    }

    if (showQueue && state.queue.isNotEmpty()) {
        QueueBottomSheet(queue = state.queue, currentIndex = state.queueIndex, isPlaying = state.isPlaying, shuffleEnabled = state.shuffleEnabled, repeatMode = state.repeatMode, onTrackClick = { index ->
            val queuedTrack = state.queue.getOrNull(index)
            if (queuedTrack != null) { vm.playTrack(queuedTrack, context, state.queue) }
        }, onDismiss = { showQueue = false })
    }
}

@Composable
private fun KaraokeSection(lines: List<LyricLine>, activeIndex: Int, modifier: Modifier = Modifier) {
    val lazyListState = rememberLazyListState()
    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0) { lazyListState.animateScrollToItem(activeIndex) }
    }
    // متن ترانه فارسی است: داخل صفحه‌ی LTR، جهت خودِ بلوک ترانه را RTL نگاه می‌داریم
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
    LazyColumn(modifier.padding(horizontal = 18.dp), state = lazyListState, horizontalAlignment = Alignment.CenterHorizontally) {
        itemsIndexed(lines) { i, line ->
            val isActive = i == activeIndex
            val fontSize by animateFloatAsState(targetValue = if (isActive) 20f else 14f, animationSpec = spring(stiffness = Spring.StiffnessLow), label = "karaoke")
            Column(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(12.dp)).background(if (isActive) Accent.copy(0.18f) else Color.Transparent).padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(line.text, color = if (isActive) TextPrimary else TextTertiary, fontSize = fontSize.sp, fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Normal)
                if (isActive && line.translation != null) {
                    Text(line.translation, color = AccentAlt, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
    }
}
