package com.tranik.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tranik.app.R
import com.tranik.app.data.model.LyricLine
import com.tranik.app.data.model.formatDuration
import com.tranik.app.ui.theme.*
import com.tranik.app.ui.viewmodel.PlayerViewModel
import kotlin.math.abs

/** حالت نمایش متن ترانه در تمام‌صفحه. */
enum class LyricsViewMode { KARAOKE, SCROLL, PAGE }

/**
 * نمایش تمام‌صفحهٔ ترانه — همان چیزی که در اپ نبود و در دیزاین بود:
 * سه حالت کارائوکه / اسکرول / صفحه‌ای، با مینی‌پلیر چسبان پایین.
 * لمس هر خط = پخش از همان خط.
 */
@Composable
fun FullLyricsScreen(
    playerVm: PlayerViewModel,
    onTranslate: () -> Unit,
    onEditLyrics: () -> Unit,
    onClose: () -> Unit
) {
    val state by playerVm.state.collectAsState()
    val progress by playerVm.progress.collectAsState()
    val karaoke by playerVm.karaoke.collectAsState()
    val track = state.currentTrack
    var mode by remember { mutableStateOf(LyricsViewMode.KARAOKE) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1A1228), Bg, Bg)))
    ) {
        // ═══ هدر ═══
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlCircleButton(Icons.Default.ExpandMore, stringResource(R.string.content_back), onClose)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    track?.displayName ?: stringResource(R.string.lyrics_preview_title),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                track?.let {
                    Text(it.displayArtist, fontSize = 12.sp, color = TextTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            FlCircleButton(Icons.Default.Translate, stringResource(R.string.content_translate), onTranslate)
            Spacer(Modifier.width(8.dp))
            FlCircleButton(Icons.Default.Edit, stringResource(R.string.edit_lyrics), onEditLyrics)
        }

        // ═══ تب‌های حالت نمایش ═══
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LyricModeTab(stringResource(R.string.mode_karaoke), mode == LyricsViewMode.KARAOKE) { mode = LyricsViewMode.KARAOKE }
            LyricModeTab(stringResource(R.string.mode_scroll), mode == LyricsViewMode.SCROLL) { mode = LyricsViewMode.SCROLL }
            LyricModeTab(stringResource(R.string.mode_page), mode == LyricsViewMode.PAGE) { mode = LyricsViewMode.PAGE }
        }
        Spacer(Modifier.height(14.dp))

        val lines = karaoke.lines
        if (lines.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().weight(1f).padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.Subtitles, contentDescription = null, tint = TextHint, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.fl_no_lyrics), fontSize = 14.sp, color = TextTertiary, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.fl_no_lyrics_hint), fontSize = 12.sp, color = TextHint, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Button(onClick = onEditLyrics, colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White)) {
                    Text(stringResource(R.string.fl_add_lyrics))
                }
            }
        } else {
            when (mode) {
                LyricsViewMode.KARAOKE -> KaraokeList(lines, karaoke.activeIndex, onSeek = { playerVm.seekToMs(it) })
                LyricsViewMode.SCROLL -> ScrollList(lines, karaoke.activeIndex, onSeek = { playerVm.seekToMs(it) })
                LyricsViewMode.PAGE -> PagedList(lines, karaoke.activeIndex, onSeek = { playerVm.seekToMs(it) })
            }
        }

        // ═══ مینی‌پلیر پایین ═══
        Column(
            Modifier.fillMaxWidth().background(Bg.copy(alpha = 0.95f))
                .border(1.dp, Border)
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp)
        ) {
            MiniProgressBar(
                fraction = progress.percent / 100f,
                onSeek = { playerVm.seekTo(it * 100f) }
            )
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDuration(progress.positionMs), fontSize = 11.sp, color = TextHint)
                Text(formatDuration(progress.durationMs), fontSize = 11.sp, color = TextHint)
            }
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { playerVm.skipPrevious() }) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = stringResource(R.string.previous_short), tint = TextTertiary, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(14.dp))
                Box(
                    Modifier.size(50.dp).shadow(12.dp, RoundedCornerShape(25.dp), ambientColor = Accent.copy(0.35f), spotColor = Accent.copy(0.35f))
                        .clip(RoundedCornerShape(25.dp)).background(Accent)
                        .clickable { playerVm.togglePlay() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = stringResource(if (state.isPlaying) R.string.content_pause else R.string.content_play),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(Modifier.width(14.dp))
                IconButton(onClick = { playerVm.skipNext() }) {
                    Icon(Icons.Default.SkipNext, contentDescription = stringResource(R.string.next_short), tint = TextTertiary, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

@Composable
private fun FlCircleButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(0.10f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = TextSecondary, modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun LyricModeTab(label: String, active: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (active) Accent else SurfaceVariant,
        border = BorderStroke(1.dp, if (active) Accent else Border)
    ) {
        Text(
            label,
            fontSize = 12.sp,
            color = if (active) Color.White else TextTertiary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        )
    }
}

/** نوار پیشرفت ۳px با لمس برای پرش. */
@Composable
private fun MiniProgressBar(fraction: Float, onSeek: (Float) -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(14.dp).pointerInput(Unit) {
            detectTapGestures { position -> onSeek((position.x / size.width.toFloat()).coerceIn(0f, 1f)) }
        }
    ) {
        Box(
            Modifier.fillMaxWidth().height(3.dp).align(Alignment.Center).clip(RoundedCornerShape(2.dp)).background(SurfaceElevated)
        ) {
            Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(Brush.horizontalGradient(listOf(Accent, AccentAlt))))
        }
    }
}

/** کارائوکه: خط فعال بزرگ و روشن، خطوط دور تیره و کوچک؛ خودش را روی خط فعال نگه می‌دارد. */
@Composable
private fun KaraokeList(lines: List<LyricLine>, activeIndex: Int, onSeek: (Long) -> Unit) {
    val listState = rememberLazyListState()
    val centerOffsetPx = with(LocalDensity.current) { 170.dp.roundToPx() }

    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0) {
            listState.animateScrollToItem(activeIndex, -centerOffsetPx / 2)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        contentPadding = PaddingValues(vertical = 150.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        itemsIndexed(lines) { index, line ->
            KaraokeLine(index = index, line = line, activeIndex = activeIndex, onClick = { if (line.timeMs >= 0) onSeek(line.timeMs) })
        }
    }
}

@Composable
private fun KaraokeLine(index: Int, line: LyricLine, activeIndex: Int, onClick: () -> Unit) {
    val distance = if (activeIndex >= 0) abs(index - activeIndex) else 99
    val isActive = distance == 0
    val fontSize by animateFloatAsState(
        targetValue = when {
            isActive -> 20f
            distance <= 1 -> 16f
            else -> 15f
        },
        animationSpec = tween(320),
        label = "karaokeSize"
    )
    val scale by animateFloatAsState(
        targetValue = when {
            isActive -> 1.04f
            distance <= 1 -> 0.97f
            else -> 0.95f
        },
        animationSpec = tween(320),
        label = "karaokeScale"
    )

    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (isActive) {
                    Modifier.shadow(18.dp, RoundedCornerShape(10.dp), ambientColor = Accent.copy(0.25f), spotColor = Accent.copy(0.3f))
                        .background(Accent.copy(0.12f))
                } else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            line.text,
            fontSize = fontSize.sp,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
            color = when {
                isActive -> TextPrimary
                distance <= 1 -> TextTertiary
                else -> TextHint
            },
            textAlign = TextAlign.Center
        )
        line.translation?.takeIf { it.isNotBlank() }?.let { translation ->
            Text(
                translation,
                fontSize = (fontSize * 0.65f).sp,
                color = if (isActive) AccentAlt else TextHint,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

/** اسکرول: همهٔ خطوط با یک اندازه، خط فعال فقط روشن می‌شود. */
@Composable
private fun ScrollList(lines: List<LyricLine>, activeIndex: Int, onSeek: (Long) -> Unit) {
    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0) listState.animateScrollToItem(activeIndex)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        contentPadding = PaddingValues(bottom = 40.dp)
    ) {
        itemsIndexed(lines) { index, line ->
            val isActive = index == activeIndex
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(if (isActive) Accent.copy(0.12f) else Color.Transparent)
                    .clickable { if (line.timeMs >= 0) onSeek(line.timeMs) }
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                Text(
                    line.text,
                    fontSize = 16.sp,
                    color = if (isActive) TextPrimary else TextTertiary,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                )
                line.translation?.takeIf { it.isNotBlank() }?.let { translation ->
                    Text(
                        translation,
                        fontSize = 12.sp,
                        color = if (isActive) AccentAlt else TextHint,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
            }
        }
    }
}

/** صفحه‌ای: یک خط در هر صفحه؛ با کشیدن افقی عوض می‌شود. */
@Composable
private fun PagedList(lines: List<LyricLine>, activeIndex: Int, onSeek: (Long) -> Unit) {
    // با ورود به این حالت، صفحه روی خط فعال باز می‌شود
    var page by remember { mutableIntStateOf(if (activeIndex >= 0) activeIndex else 0) }
    LaunchedEffect(Unit) { if (activeIndex >= 0) page = activeIndex }
    val safePage = page.coerceIn(0, lines.lastIndex)
    val line = lines[safePage]

    Column(
        Modifier
            .fillMaxSize()
            .pointerInput(lines.size) {
                detectHorizontalDragGestures { change, dragAmount ->
                    change.consume()
                    when {
                        dragAmount < -30f -> page = (page + 1).coerceAtMost(lines.lastIndex)
                        dragAmount > 30f -> page = (page - 1).coerceAtLeast(0)
                    }
                }
            }
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            stringResource(R.string.page_of, safePage + 1, lines.size),
            fontSize = 11.sp,
            color = TextHint
        )
        Spacer(Modifier.height(22.dp))
        Text(
            line.text,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        line.translation?.takeIf { it.isNotBlank() }?.let { translation ->
            Spacer(Modifier.height(12.dp))
            Text(translation, fontSize = 15.sp, color = AccentAlt, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(28.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FlCircleButton(Icons.Default.ChevronLeft, stringResource(R.string.previous_short)) { page = (page - 1).coerceAtLeast(0) }
            if (line.timeMs >= 0) {
                Button(
                    onClick = { onSeek(line.timeMs) },
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.play_from_line), fontSize = 12.sp)
                }
            }
            FlCircleButton(Icons.Default.ChevronRight, stringResource(R.string.next_short)) { page = (page + 1).coerceAtMost(lines.lastIndex) }
        }
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.swipe_hint), fontSize = 11.sp, color = TextHint)
    }
}
