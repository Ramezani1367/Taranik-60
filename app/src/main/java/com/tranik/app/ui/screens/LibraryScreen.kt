package com.tranik.app.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tranik.app.R
import com.tranik.app.data.model.Folder
import com.tranik.app.data.model.Track
import com.tranik.app.ui.theme.*
import com.tranik.app.ui.viewmodel.LibraryViewModel
import com.tranik.app.ui.viewmodel.PlayerViewModel

@Composable
fun LibraryScreen(vm: LibraryViewModel, playerVm: PlayerViewModel, onPlay: (Track, Context) -> Unit, onEdit: (Track) -> Unit) {
    val state by vm.state.collectAsState()

    Column(Modifier.fillMaxSize().background(Bg)) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.app_name), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.track_count, state.filteredTracks.size), fontSize = 11.sp, color = TextHint)
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = { vm.refresh() }) { Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.content_refresh), tint = TextHint) }
        }

        OutlinedTextField(value = state.searchQuery, onValueChange = { vm.search(it) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp), placeholder = { Text(stringResource(R.string.search_hint)) }, leadingIcon = { Icon(Icons.Default.Search, contentDescription = stringResource(R.string.content_search), tint = TextHint) }, trailingIcon = { if (state.searchQuery.isNotBlank()) IconButton(onClick = { vm.search("") }) { Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.content_clear), tint = TextHint) } }, colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = SurfaceVariant, unfocusedBorderColor = SurfaceVariant, focusedTextColor = TextPrimary, cursorColor = Accent), shape = RoundedCornerShape(12.dp), singleLine = true)
        Spacer(Modifier.height(8.dp))

        if (state.folders.isNotEmpty()) {
            LazyRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.folders) { folder ->
                    val active = folder.path == state.activeFolderPath
                    Surface(onClick = { vm.selectFolder(folder.path) }, shape = RoundedCornerShape(22.dp), color = if (active) Accent.copy(0.18f) else Surface, border = BorderStroke(1.dp, if (active) Accent else Border)) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Folder, contentDescription = stringResource(R.string.content_folder), tint = if (active) AccentAlt else TextTertiary, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(folder.name, fontSize = 12.5.sp, color = if (active) AccentAlt else TextTertiary)
                            Spacer(Modifier.width(4.dp))
                            Text("(${folder.trackCount})", fontSize = 10.sp, color = TextHint)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        val activeFolder = state.folders.find { it.path == state.activeFolderPath }
        Text(stringResource(R.string.folder_summary, activeFolder?.name ?: stringResource(R.string.all_label), state.filteredTracks.size), fontSize = 11.sp, color = TextHint, modifier = Modifier.padding(horizontal = 18.dp))
        Spacer(Modifier.height(8.dp))

        when {
            state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) }
            state.error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Icon(Icons.Default.Error, contentDescription = stringResource(R.string.content_error), tint = Error, modifier = Modifier.size(48.dp)); Spacer(Modifier.height(12.dp)); Text(state.error ?: stringResource(R.string.error), color = Error, fontSize = 14.sp); Spacer(Modifier.height(12.dp)); Button(onClick = { vm.refresh() }) { Text(stringResource(R.string.retry)) } } }
            state.filteredTracks.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Icon(Icons.Default.LibraryMusic, contentDescription = stringResource(R.string.empty_library), modifier = Modifier.size(64.dp), tint = TextHint); Spacer(Modifier.height(12.dp)); Text(if (state.searchQuery.isNotBlank()) stringResource(R.string.no_results) else stringResource(R.string.empty_library_body), color = TextHint, fontSize = 14.sp, textAlign = TextAlign.Center) } }
            else -> LazyColumn(Modifier.fillMaxSize()) { items(state.filteredTracks, key = { it.id }) { track -> TrackItem(track = track, albumArtUri = if (track.albumId >= 0) playerVm.getAlbumArtUri(track.albumId) else null, onPlay = { onPlay(track, it) }, onEdit = { onEdit(track) }) } }
        }
    }
}

@Composable
private fun TrackItem(track: Track, albumArtUri: android.net.Uri?, onPlay: (android.content.Context) -> Unit, onEdit: () -> Unit) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onPlay(context) }.padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(50.dp).clip(RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            if (albumArtUri != null) {
                AsyncImage(model = ImageRequest.Builder(context).data(albumArtUri).crossfade(true).build(), contentDescription = stringResource(R.string.cover), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Box(Modifier.fillMaxSize().background(SurfaceVariant), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.MusicNote, contentDescription = stringResource(R.string.content_song), tint = Accent.copy(alpha = 0.6f), modifier = Modifier.size(22.dp))
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(track.displayName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${track.displayArtist} • ${track.duration}", fontSize = 12.sp, color = TextTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(3.dp))
            Row { Badge(text = stringResource(if (track.hasLyric) R.string.has_lyrics else R.string.no_lyrics), active = track.hasLyric, activeColor = Pink); Spacer(Modifier.width(6.dp)); Badge(text = stringResource(if (track.tagClean) R.string.tag_clean else R.string.tag_dirty), active = track.tagClean, activeColor = Success) }
        }
        IconButton(onClick = onEdit) { Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.content_more_options), tint = TextHint) }
    }
}

@Composable
private fun Badge(text: String, active: Boolean, activeColor: Color) {
    Box(Modifier.background(if (active) activeColor.copy(alpha = 0.16f) else SurfaceVariant, RoundedCornerShape(20.dp)).padding(horizontal = 8.dp, vertical = 2.dp)) { Text(text, fontSize = 9.sp, color = if (active) activeColor else TextHint) }
}
