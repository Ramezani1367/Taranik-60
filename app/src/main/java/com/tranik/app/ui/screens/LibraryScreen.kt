package com.tranik.app.ui.screens

import android.content.Context
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tranik.app.R
import com.tranik.app.data.model.Track
import com.tranik.app.ui.theme.*
import com.tranik.app.ui.viewmodel.LibraryFilter
import com.tranik.app.ui.viewmodel.LibraryViewModel
import com.tranik.app.ui.viewmodel.PlayerViewModel

/**
 * کتابخانه — طبق دیزاین: هدر چسبان با عنوان و دکمهٔ افزودن، جست‌وجوی pill،
 * چیپ‌های فیلتر، سه کارت آمار و ردیف‌های آهنگ با highlight روی آهنگ در حال پخش.
 */
@Composable
fun LibraryScreen(
    vm: LibraryViewModel,
    playerVm: PlayerViewModel,
    onPlay: (Track, Context) -> Unit,
    onEdit: (Track) -> Unit
) {
    val state by vm.state.collectAsState()
    val playingId = playerVm.state.collectAsState().value.currentTrack?.id
    val context = LocalContext.current

    Column(Modifier.fillMaxSize().background(Bg)) {
        // ═══ هدر ═══
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.library_title), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Spacer(Modifier.weight(1f))
            // دکمهٔ دایره‌ای «+» → بازخوانی کتابخانه (اسکن مجدد MediaStore)
            Box(
                Modifier.size(38.dp).shadow(8.dp, RoundedCornerShape(19.dp), ambientColor = Accent, spotColor = Accent.copy(0.35f))
                    .clip(RoundedCornerShape(19.dp)).background(Accent)
                    .clickable { vm.refresh() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.content_refresh), tint = Color.White, modifier = Modifier.size(17.dp))
            }
        }

        // ═══ جست‌وجو (pill بدون حاشیهٔ بیرونی) ═══
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(RoundedCornerShape(10.dp))
                .background(SurfaceVariant).border(1.dp, Border, RoundedCornerShape(10.dp))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, contentDescription = stringResource(R.string.content_search), tint = TextHint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(10.dp))
            BasicTextFieldSingleLine(
                value = state.searchQuery,
                onValueChange = { vm.search(it) },
                placeholder = stringResource(R.string.search_hint),
                modifier = Modifier.weight(1f)
            )
            if (state.searchQuery.isNotBlank()) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = stringResource(R.string.content_clear),
                    tint = TextHint,
                    modifier = Modifier.size(16.dp).clickable { vm.search("") }
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        // ═══ چیپ‌های فیلتر + ژانرها ═══
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(LibraryFilter.entries) { filter ->
                val label = when (filter) {
                    LibraryFilter.ALL -> stringResource(R.string.all_label)
                    LibraryFilter.HAS_LYRICS -> stringResource(R.string.filter_has_lyrics)
                    LibraryFilter.TRANSLATED -> stringResource(R.string.filter_translated)
                    LibraryFilter.NO_LYRICS -> stringResource(R.string.filter_no_lyrics)
                    LibraryFilter.DIRTY -> stringResource(R.string.filter_dirty)
                    LibraryFilter.FAVORITES -> stringResource(R.string.filter_favorites)
                }
                FilterPill(text = label, active = state.activeFilter == filter, onClick = { vm.setFilter(filter) })
            }
            if (state.genres.isNotEmpty()) {
                items(state.genres) { genre ->
                    FilterPill(text = genre, active = state.activeGenre == genre, onClick = { vm.setGenre(if (state.activeGenre == genre) null else genre) })
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        // ═══ کارت‌های آمار ═══
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard(number = state.trackCount, label = stringResource(R.string.stat_tracks), modifier = Modifier.weight(1f))
            StatCard(number = state.lyricsCount, label = stringResource(R.string.stat_lyrics), modifier = Modifier.weight(1f))
            StatCard(number = state.translatedCount, label = stringResource(R.string.stat_translated), modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))

        // ═══ پوشه‌ها ═══
        if (state.folders.size > 1) {
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.folders) { folder ->
                    val active = folder.path == state.activeFolderPath
                    Surface(
                        onClick = { vm.selectFolder(folder.path) },
                        shape = RoundedCornerShape(20.dp),
                        color = if (active) Accent.copy(0.16f) else SurfaceVariant,
                        border = BorderStroke(1.dp, if (active) Accent.copy(0.6f) else Border)
                    ) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Folder, contentDescription = stringResource(R.string.content_folder), tint = if (active) AccentAlt else TextHint, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(folder.name, fontSize = 11.5.sp, color = if (active) AccentAlt else TextTertiary, maxLines = 1)
                            Spacer(Modifier.width(4.dp))
                            Text("${folder.trackCount}", fontSize = 10.sp, color = TextHint)
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        // ═══ عنوان بخش ═══
        val sectionTitle = if (playingId != null) stringResource(R.string.section_playing_now) else stringResource(R.string.section_all_tracks)
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                sectionTitle,
                fontSize = 11.sp,
                color = TextHint,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.8.sp
            )
            Spacer(Modifier.weight(1f))
            Text(
                stringResource(R.string.track_count, state.filteredTracks.size),
                fontSize = 11.sp,
                color = TextHint
            )
        }
        Spacer(Modifier.height(6.dp))

        when {
            state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) }
            state.error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Error, contentDescription = stringResource(R.string.content_error), tint = Error, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(state.error ?: stringResource(R.string.error), color = Error, fontSize = 14.sp)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { vm.refresh() }) { Text(stringResource(R.string.retry)) }
                }
            }
            state.filteredTracks.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.LibraryMusic, contentDescription = stringResource(R.string.empty_library), modifier = Modifier.size(64.dp), tint = TextHint)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (state.searchQuery.isNotBlank() || state.activeFilter != LibraryFilter.ALL || state.activeGenre != null)
                            stringResource(R.string.no_results) else stringResource(R.string.empty_library_body),
                        color = TextHint, fontSize = 14.sp, textAlign = TextAlign.Center
                    )
                }
            }
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                items(state.filteredTracks, key = { it.id }) { track ->
                    TrackRow(
                        track = track,
                        isPlaying = track.id == playingId,
                        isFavorite = track.id.toString() in state.favoriteIds,
                        hasTranslation = vm.hasTranslation(track),
                        albumArtUri = if (track.albumId >= 0) playerVm.getAlbumArtUri(track.albumId) else null,
                        onPlay = { onPlay(track, context) },
                        onEdit = { onEdit(track) }
                    )
                }
            }
        }
    }
}

/** چیپ فیلتر: پس‌زمینه bg3 و حاشیهٔ نازک؛ حالت فعال = پر از رنگ اصلی. */
@Composable
private fun FilterPill(text: String, active: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (active) Accent else SurfaceVariant,
        border = BorderStroke(1.dp, if (active) Accent else Border)
    ) {
        Text(
            text,
            fontSize = 12.sp,
            color = if (active) Color.White else TextTertiary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        )
    }
}

/** کارت آمار: عدد بزرگ رنگی + برچسب ریز. */
@Composable
private fun StatCard(number: Int, label: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(10.dp), color = Surface, border = BorderStroke(1.dp, Border)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$number", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Accent)
            Spacer(Modifier.height(2.dp))
            Text(label, fontSize = 10.sp, color = TextHint)
        }
    }
}

/** ردیف آهنگ: بندانگشتی، نام، خواننده • مدت، و بج‌ها. */
@Composable
private fun TrackRow(
    track: Track,
    isPlaying: Boolean,
    isFavorite: Boolean,
    hasTranslation: Boolean,
    albumArtUri: android.net.Uri?,
    onPlay: () -> Unit,
    onEdit: () -> Unit
) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth()
            .background(if (isPlaying) Accent.copy(0.12f) else Color.Transparent)
            .clickable { onPlay() }
            .padding(horizontal = 20.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(SurfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (albumArtUri != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(albumArtUri).crossfade(true).build(),
                    contentDescription = stringResource(R.string.cover),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(Icons.Default.MusicNote, contentDescription = stringResource(R.string.content_song), tint = Accent.copy(0.4f), modifier = Modifier.size(22.dp))
            }
            // موج کوچک «در حال پخش» روی بندانگشتی
            if (isPlaying) PlayingWave(modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.displayName,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = if (isPlaying) Accent else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(track.displayArtist, fontSize = 12.sp, color = TextTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(2.dp).clip(RoundedCornerShape(1.dp)).background(TextHint))
                Spacer(Modifier.width(6.dp))
                Text(track.duration, fontSize = 12.sp, color = TextTertiary)
            }
            Spacer(Modifier.height(5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (track.hasLyric) MiniBadge(stringResource(R.string.has_lyrics), Accent)
                if (hasTranslation) MiniBadge(stringResource(R.string.badge_translated), AccentAlt)
                if (!track.tagClean) MiniBadge(stringResource(R.string.tag_dirty), Error)
            }
        }
        if (isFavorite) {
            Icon(Icons.Default.Favorite, contentDescription = stringResource(R.string.filter_favorites), tint = Pink, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
        }
        IconButton(onClick = onEdit) {
            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.content_more_options), tint = TextHint, modifier = Modifier.size(18.dp))
        }
    }
}

/** بج ریز ردیف آهنگ. */
@Composable
private fun MiniBadge(text: String, color: Color) {
    Box(Modifier.clip(RoundedCornerShape(6.dp)).background(color.copy(0.14f)).padding(horizontal = 6.dp, vertical = 2.dp)) {
        Text(text, fontSize = 9.sp, color = color)
    }
}

/** سه میلهٔ متحرک که نشان می‌دهد آهنگ در حال پخش است. */
@Composable
private fun PlayingWave(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "wave")
    Row(modifier, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        listOf(140, 260, 200).forEachIndexed { index, duration ->
            val scaleY by transition.animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(duration), RepeatMode.Reverse),
                label = "wave$index"
            )
            Box(
                Modifier.width(2.dp).height(10.dp).scale(scaleY).clip(RoundedCornerShape(1.dp)).background(Accent)
            )
        }
    }
}

/** فیلد جست‌وجوی ساده و تک‌خطی با placeholder (بدون جعبهٔ Material). */
@Composable
private fun BasicTextFieldSingleLine(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    Box(modifier.heightIn(min = 42.dp), contentAlignment = Alignment.CenterStart) {
        if (value.isEmpty()) Text(placeholder, fontSize = 14.sp, color = TextHint)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = LocalTextStyle.current.copy(fontSize = 14.sp, color = TextPrimary),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(Accent),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
