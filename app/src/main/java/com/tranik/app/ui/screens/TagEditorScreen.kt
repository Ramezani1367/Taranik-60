package com.tranik.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.tranik.app.data.model.DirtyTag
import com.tranik.app.ui.theme.*
import com.tranik.app.ui.viewmodel.TagEditorViewModel

@Composable
fun TagEditorScreen(vm: TagEditorViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsState()
    val track = state.track
    val tags = state.tagFields
    var showMoreFields by remember { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.back), tint = TextSecondary) }
            Text(stringResource(R.string.tag_editor_id3_title), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        }

        if (track == null) {
            Box(Modifier.fillMaxSize().padding(top = 40.dp), contentAlignment = Alignment.TopCenter) {
                Text(stringResource(R.string.select_track_first), color = TextHint, fontSize = 14.sp)
            }
            return
        }

        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            val context = androidx.compose.ui.platform.LocalContext.current
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                if (track.albumId >= 0) {
                    val albumArtUri = android.content.ContentUris.withAppendedId(android.net.Uri.parse("content://media/external/audio/albumart"), track.albumId)
                    coil.compose.AsyncImage(model = coil.request.ImageRequest.Builder(context).data(albumArtUri).crossfade(true).build(), contentDescription = stringResource(R.string.cover), modifier = Modifier.fillMaxSize())
                } else {
                    Box(Modifier.fillMaxSize().background(SurfaceVariant), contentAlignment = Alignment.Center) { Icon(Icons.Default.Album, contentDescription = stringResource(R.string.album_short), tint = TextHint, modifier = Modifier.size(32.dp)) }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column { Text(track.displayName, fontSize = 15.sp, color = TextPrimary, fontWeight = FontWeight.SemiBold); Text(track.displayArtist, fontSize = 13.sp, color = TextTertiary); Text(track.displayAlbum, fontSize = 12.sp, color = TextHint) }
        }

        Spacer(Modifier.height(20.dp))

        if (state.dirtyTags.isNotEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = Error.copy(0.1f)), shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Warning, contentDescription = stringResource(R.string.warning), tint = Error, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.dirty_tag_count, state.dirtyTags.size), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Error) }
                    Spacer(Modifier.height(8.dp))
                    state.dirtyTags.forEach { tag ->
                        DirtyTagItem(tag = tag, onClean = { vm.cleanTag(tag.key) }, onIgnore = { vm.ignoreTag(tag.key) })
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        TagField(stringResource(R.string.tag_title), tags["title"] ?: "") { vm.updateField("title", it) }
        Spacer(Modifier.height(8.dp))
        TagField(stringResource(R.string.tag_artist), tags["artist"] ?: "") { vm.updateField("artist", it) }
        Spacer(Modifier.height(8.dp))
        TagField(stringResource(R.string.tag_album), tags["album"] ?: "") { vm.updateField("album", it) }

        if (showMoreFields) {
            Spacer(Modifier.height(8.dp))
            TagField(stringResource(R.string.tag_album_artist), tags["albumArtist"] ?: "") { vm.updateField("albumArtist", it) }
            Spacer(Modifier.height(8.dp))
            TagField(stringResource(R.string.tag_year), tags["year"] ?: "") { vm.updateField("year", it) }
            Spacer(Modifier.height(8.dp))
            TagField(stringResource(R.string.track_number_short), tags["trackNumber"] ?: "") { vm.updateField("trackNumber", it) }
            Spacer(Modifier.height(8.dp))
            TagField(stringResource(R.string.tag_genre), tags["genre"] ?: "") { vm.updateField("genre", it) }
            Spacer(Modifier.height(8.dp))
            TagField(stringResource(R.string.tag_composer), tags["composer"] ?: "") { vm.updateField("composer", it) }
            Spacer(Modifier.height(8.dp))
            TagField(stringResource(R.string.tag_comment), tags["comment"] ?: "") { vm.updateField("comment", it) }
        }

        TextButton(onClick = { showMoreFields = !showMoreFields }) { Icon(if (showMoreFields) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text(stringResource(if (showMoreFields) R.string.show_less else R.string.more_fields), color = AccentAlt, fontSize = 13.sp) }

        Spacer(Modifier.height(24.dp))

        Button(onClick = { showConfirmDialog = true }, modifier = Modifier.fillMaxWidth().height(52.dp), colors = ButtonDefaults.buttonColors(containerColor = Accent), shape = RoundedCornerShape(12.dp), enabled = !state.isSaving) {
            if (state.isSaving) { CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp) }
            else { Icon(Icons.Default.Save, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.save_on_file), fontWeight = FontWeight.Bold) }
        }

        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.save_direct_sub), fontSize = 11.sp, color = TextHint)

        state.saveResult?.let { msg ->
            Spacer(Modifier.height(8.dp))
            Card(colors = CardDefaults.cardColors(containerColor = Success.copy(0.15f)), shape = RoundedCornerShape(12.dp)) { Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.CheckCircle, contentDescription = stringResource(R.string.content_check), tint = Success, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(msg, color = Success, fontSize = 13.sp) } }
        }

        state.error?.let { err ->
            Spacer(Modifier.height(8.dp))
            Card(colors = CardDefaults.cardColors(containerColor = Error.copy(0.15f)), shape = RoundedCornerShape(12.dp)) { Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Error, contentDescription = stringResource(R.string.content_error), tint = Error, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(err, color = Error, fontSize = 13.sp) } }
        }
    }

    if (showConfirmDialog) {
        AlertDialog(onDismissRequest = { showConfirmDialog = false }, title = { Text(stringResource(R.string.confirm_save_title)) }, text = { Text(stringResource(R.string.confirm_save_body)) }, confirmButton = { Button(onClick = { vm.saveID3(); showConfirmDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = Accent)) { Text(stringResource(R.string.tag_save)) } }, dismissButton = { OutlinedButton(onClick = { showConfirmDialog = false }) { Text(stringResource(R.string.cancel)) } })
    }
}

@Composable
private fun TagField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = onValueChange, label = { Text(label) }, modifier = Modifier.fillMaxWidth(), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextSecondary, focusedBorderColor = Accent, unfocusedBorderColor = SurfaceVariant, cursorColor = Accent), shape = RoundedCornerShape(12.dp), singleLine = true)
}

@Composable
private fun DirtyTagItem(tag: DirtyTag, onClean: () -> Unit, onIgnore: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Surface), shape = RoundedCornerShape(8.dp)) {
        Column(Modifier.padding(10.dp)) {
            Text(tag.field, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Warning, contentDescription = stringResource(R.string.dirty_tag), tint = Error, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp)); Text(tag.oldValue, fontSize = 11.sp, color = Error) }
            Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Check, contentDescription = stringResource(R.string.clean_short), tint = Success, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp)); Text(tag.newValue, fontSize = 11.sp, color = Success) }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = onClean, colors = ButtonDefaults.buttonColors(containerColor = Success), modifier = Modifier.height(30.dp), contentPadding = PaddingValues(horizontal = 12.dp)) { Text(stringResource(R.string.clean_all), fontSize = 11.sp) }
                OutlinedButton(onClick = onIgnore, modifier = Modifier.height(30.dp), contentPadding = PaddingValues(horizontal = 12.dp)) { Text(stringResource(R.string.ignore_short), fontSize = 11.sp) }
            }
        }
    }
}
