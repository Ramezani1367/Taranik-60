package com.tranik.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tranik.app.R
import com.tranik.app.data.model.LyricLine
import com.tranik.app.data.model.formatDuration
import com.tranik.app.ui.components.QueueBottomSheet
import com.tranik.app.ui.theme.*
import com.tranik.app.ui.viewmodel.PlayerViewModel
import com.tranik.app.ui.viewmodel.RepeatMode

/**
 * پلیر — چیدمان دقیق دیزاین: هدر «در حال پخش»، کاور بزرگ ۲۸۰dp با هالهٔ بنفش،
 * نام + علاقه‌مندی، نوار پیشرفت گرادیانی، کنترل‌ها، بلندی صدا و کارت پیش‌نمایش ترانه.
 */
@Composable
fun PlayerScreen(
    vm: PlayerViewModel,
    onTranslate: () -> Unit,
    onExport: () -> Unit,
    onLyrics: () -> Unit,
    onBack: () -> Unit
) {
    // پلیر همیشه چپ‌به‌راست می‌ماند: نوار پیشرفت از چپ پر شود و جای دکمه‌ها
    // مثل بقیه‌ی پلیرهای استاندارد باشد، حتی وقتی زبان برنامه فارسی/RTL است.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        PlayerScreenContent(vm = vm, onTranslate = onTranslate, onExport = onExport, onLyrics = onLyrics, onBack = onBack)
    }
}

@Composable
private fun PlayerScreenContent(
    vm: PlayerViewModel,
    onTranslate: () -> Unit,
    onExport: () -> Unit,
    onLyrics: () -> Unit,
    onBack: () -> Unit
) {
    val state by vm.state.collectAsState()
    // وضعیت پیشرفت جدا جمع می‌شود تا فقط همین صفحه recompose شود
    val progress by vm.progress.collectAsState()
    val karaoke by vm.karaoke.collectAsState()
    val track = state.currentTrack
    val context = LocalContext.current
    var showQueue by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Bg)) {
        // ═══ هدر ═══
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundIconButton(icon = Icons.Default.ExpandMore, label = stringResource(R.string.content_back), onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text(
                stringResource(R.string.now_playing_label),
                fontSize = 13.sp,
                color = TextTertiary,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.sp
            )
            if (state.isPlaying) {
                Spacer(Modifier.width(10.dp))
                PlayingBars(modifier = Modifier.height(12.dp))
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onTranslate) {
                Icon(Icons.Default.Translate, contentDescription = stringResource(R.string.content_translate), tint = TextSecondary, modifier = Modifier.size(20.dp))
            }
            Box {
                RoundIconButton(icon = Icons.Default.MoreHoriz, label = stringResource(R.string.content_more), onClick = { showMenu = true })
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.track_list), fontSize = 14.sp) },
                        leadingIcon = { Icon(Icons.Default.QueueMusic, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(18.dp)) },
                        onClick = { showMenu = false; showQueue = true }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.content_translate), fontSize = 14.sp) },
                        leadingIcon = { Icon(Icons.Default.Translate, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(18.dp)) },
                        onClick = { showMenu = false; onTranslate() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.content_export), fontSize = 14.sp) },
                        leadingIcon = { Icon(Icons.Default.FileDownload, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(18.dp)) },
                        onClick = { showMenu = false; onExport() }
                    )
                }
            }
        }

        if (track == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.QueueMusic, contentDescription = stringResource(R.string.track_list), modifier = Modifier.size(64.dp), tint = TextHint)
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.no_playing_track), color = TextTertiary, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.pick_from_library), color = TextHint, fontSize = 12.sp)
                }
            }
        } else {
            val isFavorite = track.id.toString() in state.favoriteIds

            // ═══ کاور ═══
            Box(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier.size(260.dp)
                        .shadow(20.dp, RoundedCornerShape(24.dp), ambientColor = Accent.copy(0.35f), spotColor = Accent.copy(0.35f))
                        .clip(RoundedCornerShape(24.dp))
                        .background(SurfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (track.albumId >= 0) {
                        AsyncImage(
                            model = ImageRequest.Builder(context).data(vm.getAlbumArtUri(track.albumId)).crossfade(true).build(),
                            contentDescription = stringResource(R.string.content_album_art),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.linearGradient(listOf(Color(0xFF2A2040), Color(0xFF1A1030)))
                            ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.MusicNote, contentDescription = stringResource(R.string.music_note_icon), tint = Accent.copy(0.4f), modifier = Modifier.size(72.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            // ═══ نام + علاقه‌مندی ═══
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        track.displayName,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(10.dp))
                    IconButton(onClick = { vm.toggleFavorite() }) {
                        Icon(
                            if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = stringResource(if (isFavorite) R.string.favorite_remove else R.string.favorite_add),
                            tint = if (isFavorite) Pink else TextHint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    track.displayArtist,
                    fontSize = 14.sp,
                    color = AccentAlt,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(20.dp))

            // ═══ نوار پیشرفت گرادیانی ═══
            GradientSeekBar(
                fraction = progress.percent / 100f,
                onSeek = { vm.seekTo(it * 100f) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDuration(progress.positionMs), fontSize = 12.sp, color = TextHint)
                Text(formatDuration(progress.durationMs.takeIf { it > 0 } ?: track.durationMs), fontSize = 12.sp, color = TextHint)
            }

            Spacer(Modifier.height(10.dp))

            // ═══ کنترل‌ها ═══
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 26.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { vm.toggleShuffle() }) {
                    Icon(
                        Icons.Default.Shuffle,
                        contentDescription = stringResource(if (state.shuffleEnabled) R.string.shuffle_on else R.string.shuffle_short),
                        tint = if (state.shuffleEnabled) Accent else TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(onClick = { vm.skipPrevious() }) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = stringResource(R.string.previous_short), tint = TextSecondary, modifier = Modifier.size(30.dp))
                }
                Box(
                    Modifier.size(64.dp).shadow(16.dp, RoundedCornerShape(32.dp), ambientColor = Accent.copy(0.35f), spotColor = Accent.copy(0.35f))
                        .clip(RoundedCornerShape(32.dp)).background(Accent)
                        .clickable { vm.togglePlay() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = stringResource(if (state.isPlaying) R.string.content_pause else R.string.content_play),
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
                IconButton(onClick = { vm.skipNext() }) {
                    Icon(Icons.Default.SkipNext, contentDescription = stringResource(R.string.next_short), tint = TextSecondary, modifier = Modifier.size(30.dp))
                }
                IconButton(onClick = { vm.cycleRepeatMode() }) {
                    Icon(
                        when (state.repeatMode) { RepeatMode.ONE -> Icons.Default.RepeatOne; else -> Icons.Default.Repeat },
                        contentDescription = when (state.repeatMode) {
                            RepeatMode.OFF -> stringResource(R.string.repeat_off)
                            RepeatMode.ALL -> stringResource(R.string.repeat_all)
                            RepeatMode.ONE -> stringResource(R.string.repeat_one)
                        },
                        tint = if (state.repeatMode == RepeatMode.OFF) TextSecondary else Accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // ═══ بلندی صدا ═══
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.VolumeDown, contentDescription = stringResource(R.string.volume_label), tint = TextHint, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(12.dp))
                GradientSeekBar(
                    fraction = state.volume,
                    onSeek = { vm.setVolume(it) },
                    height = 3.dp,
                    thumbSize = 12.dp,
                    fill = Brush.horizontalGradient(listOf(TextHint, TextSecondary)),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(12.dp))
                Icon(Icons.Default.VolumeUp, contentDescription = stringResource(R.string.volume_label), tint = TextHint, modifier = Modifier.size(16.dp))
            }

            Spacer(Modifier.height(12.dp))

            // ═══ سرعت پخش ═══
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f).forEach { speed ->
                    val selected = state.playbackSpeed == speed
                    Surface(
                        onClick = { vm.setPlaybackSpeed(speed) },
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) Accent else SurfaceVariant,
                        border = BorderStroke(1.dp, if (selected) Accent else Border)
                    ) {
                        Text(
                            "${speed}x",
                            fontSize = 11.sp,
                            color = if (selected) Color.White else TextTertiary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // ═══ کارت پیش‌نمایش ترانه ═══
            LyricsPreviewCard(
                lines = karaoke.lines,
                activeIndex = karaoke.activeIndex,
                onClick = onLyrics,
                modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }
    }

    if (showQueue && state.queue.isNotEmpty()) {
        QueueBottomSheet(queue = state.queue, currentIndex = state.queueIndex, isPlaying = state.isPlaying, shuffleEnabled = state.shuffleEnabled, repeatMode = state.repeatMode, onTrackClick = { index ->
            val queuedTrack = state.queue.getOrNull(index)
            if (queuedTrack != null) { vm.playTrack(queuedTrack, context, state.queue) }
        }, onDismiss = { showQueue = false })
    }
}

/** دکمهٔ دایره‌ای هدر: bg3 + حاشیهٔ نازک. */
@Composable
private fun RoundIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(RoundedCornerShape(18.dp)).background(SurfaceVariant).border(1.dp, Border, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = TextSecondary, modifier = Modifier.size(18.dp))
    }
}

/**
 * نوار کشیدنی (پیشرفت/صدا): باریک با پرشدگی گرادیانی و دستگیرهٔ سفید.
 * Slider Material ارتفاع و گوشه‌ها را دقیق مثل دیزاین (۴px) نمی‌دهد، پس
 * خودمان ساختیم: لمس = پرش به آن نقطه، کشیدن = جابه‌جایی پیوسته.
 */
@Composable
private fun GradientSeekBar(
    fraction: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    height: androidx.compose.ui.unit.Dp = 4.dp,
    thumbSize: androidx.compose.ui.unit.Dp = 14.dp,
    fill: Brush = Brush.horizontalGradient(listOf(Accent, AccentAlt))
) {
    val safe = fraction.coerceIn(0f, 1f)
    BoxWithConstraints(
        modifier
            .height(22.dp)
            .pointerInput(Unit) {
                detectTapGestures { position -> onSeek((position.x / size.width.toFloat()).coerceIn(0f, 1f)) }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    onSeek((change.position.x / size.width.toFloat()).coerceIn(0f, 1f))
                }
            }
    ) {
        val totalWidth = maxWidth
        Box(
            Modifier.fillMaxWidth().align(Alignment.CenterStart).height(height)
                .clip(RoundedCornerShape(height / 2)).background(SurfaceElevated)
        ) {
            Box(Modifier.fillMaxWidth(safe).fillMaxHeight().background(fill))
        }
        Box(
            Modifier.align(Alignment.CenterStart)
                .offset(x = totalWidth * safe - thumbSize / 2)
                .size(thumbSize)
                .shadow(4.dp, CircleShape, ambientColor = Color.Black.copy(0.35f), spotColor = Color.Black.copy(0.35f))
                .clip(CircleShape).background(Color.White)
        )
    }
}

/** سه میلهٔ متحرک کنار عنوان «در حال پخش». */
@Composable
private fun PlayingBars(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "bars")
    Row(modifier, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        listOf(180, 320, 240, 280).forEachIndexed { index, durationMillis ->
            val scale by transition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(durationMillis), AnimRepeatMode.Reverse),
                label = "bar$index"
            )
            Box(
                Modifier.width(2.dp).height(12.dp).scale(scale)
                    .clip(RoundedCornerShape(1.dp)).background(Accent)
            )
        }
    }
}

/**
 * کارت پیش‌نمایش ترانه: سه تا پنج خط اطراف خط فعال، با ترجمه زیر هر خط.
 * نبودِ ترانه هم پیام روشن می‌دهد (قبلاً صفحه بی‌دلیل خالی بود).
 */
@Composable
private fun LyricsPreviewCard(
    lines: List<LyricLine>,
    activeIndex: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Surface,
        border = BorderStroke(1.dp, Border)
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.MusicNote, contentDescription = null, tint = TextHint, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.lyrics_preview_title),
                    fontSize = 11.sp,
                    color = TextHint,
                    letterSpacing = 0.8.sp
                )
                Spacer(Modifier.weight(1f))
                Icon(Icons.Default.ChevronRight, contentDescription = stringResource(R.string.open_lyrics), tint = TextHint, modifier = Modifier.size(14.dp))
            }

            if (lines.isEmpty()) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp)) {
                    Text(stringResource(R.string.lyrics_none_here), fontSize = 13.sp, color = TextTertiary)
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.lyrics_none_hint), fontSize = 11.5.sp, color = TextHint)
                }
            } else {
                // متن ترانه ممکن است فارسی باشد: جهت خودش RTL می‌ماند
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val from = ((activeIndex - 1).coerceAtLeast(0))
                    val visible = lines.drop(from).take(5)
                    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp)) {
                        itemsIndexed(visible) { offset, line ->
                            val absoluteIndex = from + offset
                            val isActive = absoluteIndex == activeIndex
                            Column(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                    .background(if (isActive) Accent.copy(0.12f) else Color.Transparent)
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                val fontSize by animateFloatAsState(
                                    targetValue = if (isActive) 16f else 15f,
                                    animationSpec = spring(stiffness = Spring.StiffnessLow),
                                    label = "previewLine"
                                )
                                Text(
                                    line.text,
                                    fontSize = fontSize.sp,
                                    color = if (isActive) TextPrimary else TextTertiary,
                                    fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                line.translation?.takeIf { it.isNotBlank() }?.let { translation ->
                                    Text(
                                        translation,
                                        fontSize = 12.sp,
                                        color = if (isActive) AccentAlt else TextHint,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
