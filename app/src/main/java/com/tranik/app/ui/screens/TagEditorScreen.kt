package com.tranik.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.app.Activity
import android.os.Build
import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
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
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var showMoreFields by remember { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    val appContext = androidx.compose.ui.platform.LocalContext.current

    // ── انتخاب کاور از گالری ──
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> uri?.let { vm.setCoverFromUri(it) } }

    // ── اجازه‌ی ویرایش فایل (scoped storage در Android 10+) ──
    val consentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) vm.onConsentGranted() else vm.onConsentDenied()
    }
    val allFilesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { _ ->
        val granted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()
        if (granted) vm.onConsentGranted() else vm.onConsentDenied()
    }

    LaunchedEffect(state.pendingConsent) {
        val sender = state.pendingConsent ?: return@LaunchedEffect
        vm.consumePrompts()
        runCatching { consentLauncher.launch(IntentSenderRequest.Builder(sender).build()) }
            .onFailure { vm.onConsentDenied() }
    }
    LaunchedEffect(state.pendingSettings) {
        val intent = state.pendingSettings ?: return@LaunchedEffect
        vm.consumePrompts()
        runCatching { allFilesLauncher.launch(intent) }.onFailure { vm.onConsentDenied() }
    }

    Column(Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.back), tint = TextSecondary) }
            Text(stringResource(R.string.tag_editor_id3_title), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Spacer(Modifier.weight(1f))
            // «بازگردانی» = خواندن دوبارهٔ تگ‌ها از فایل و دور ریختن ویرایش‌های ذخیره‌نشده
            TextButton(onClick = { vm.resetFields() }) {
                Icon(Icons.Default.Restore, contentDescription = null, tint = AccentAlt, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.tag_restore), color = AccentAlt, fontSize = 12.sp)
            }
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

        // ── کاور آلبوم: گالری / جست‌وجوی آنلاین / حذف ──
        Text(stringResource(R.string.cover_section_title), fontSize = 11.sp, color = TextHint, letterSpacing = 0.6.sp)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(92.dp).clip(RoundedCornerShape(14.dp)).background(SurfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                val coverBytes = state.coverBytes
                if (coverBytes != null) {
                    coil.compose.AsyncImage(
                        model = coverBytes,
                        contentDescription = stringResource(R.string.cover),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        Icons.Default.MusicNote,
                        contentDescription = stringResource(R.string.album_short),
                        tint = Accent.copy(0.35f),
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                CoverAction(Icons.Default.Image, stringResource(R.string.cover_from_gallery), enabled = !state.coverBusy) {
                    galleryLauncher.launch("image/*")
                }
                CoverAction(Icons.Default.Search, stringResource(R.string.cover_search_online), enabled = !state.coverBusy) {
                    vm.searchCover()
                }
                CoverAction(
                    Icons.Default.Delete,
                    stringResource(R.string.cover_remove),
                    enabled = !state.coverBusy && state.coverBytes != null
                ) { vm.removeCover() }
            }
        }
        if (state.coverBusy) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), color = Accent, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.cover_busy), fontSize = 11.5.sp, color = TextTertiary)
            }
        }
        state.coverMessage?.let { message ->
            Spacer(Modifier.height(8.dp))
            Text(message, fontSize = 11.5.sp, color = TextTertiary)
        }
        if (state.coverSuggestions.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.cover_pick_hint), fontSize = 11.sp, color = TextHint)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.coverSuggestions.take(4).forEach { hit ->
                    Box(
                        Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurfaceVariant)
                            .clickable { vm.useCoverSuggestion(hit.artworkUrl) },
                        contentAlignment = Alignment.Center
                    ) {
                        coil.compose.AsyncImage(
                            model = hit.artworkUrl,
                            contentDescription = hit.collectionName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))

        // ── فیلدها با زنجیره‌ی فوکوس: «بعدی/Done» روی کیبورد به فیلد بعدی می‌رود ──
        val specs = listOf(
            TagFieldSpec("title", stringResource(R.string.tag_title), KeyboardType.Text),
            TagFieldSpec("artist", stringResource(R.string.tag_artist), KeyboardType.Text),
            TagFieldSpec("album", stringResource(R.string.tag_album), KeyboardType.Text),
            TagFieldSpec("albumArtist", stringResource(R.string.tag_album_artist), KeyboardType.Text),
            TagFieldSpec("year", stringResource(R.string.tag_year), KeyboardType.Number),
            TagFieldSpec("trackNumber", stringResource(R.string.track_number_short), KeyboardType.Number),
            TagFieldSpec("genre", stringResource(R.string.tag_genre), KeyboardType.Text),
            TagFieldSpec("composer", stringResource(R.string.tag_composer), KeyboardType.Text),
            TagFieldSpec("comment", stringResource(R.string.tag_comment), KeyboardType.Text)
        )
        val visibleSpecs = if (showMoreFields) specs else specs.take(3)
        val focusers = remember { specs.indices.map { FocusRequester() } }

        visibleSpecs.forEachIndexed { index, spec ->
            val globalIndex = specs.indexOfFirst { it.key == spec.key }
            val isLast = index == visibleSpecs.lastIndex
            TagField(
                label = spec.label,
                value = tags[spec.key] ?: "",
                keyboardType = spec.keyboardType,
                isLast = isLast,
                focusRequester = focusers[globalIndex],
                onNext = {
                    runCatching { focusers[globalIndex + 1].requestFocus() }
                },
                onDone = {
                    focusManager.clearFocus(force = true)
                    keyboard?.hide()
                },
                onValueChange = { vm.updateField(spec.key, it) }
            )
            Spacer(Modifier.height(8.dp))
        }

        TextButton(onClick = { showMoreFields = !showMoreFields }) { Icon(if (showMoreFields) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text(stringResource(if (showMoreFields) R.string.show_less else R.string.more_fields), color = AccentAlt, fontSize = 13.sp) }

        // ── چیپ‌های ژانر (طبق دیزاین) ──
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.genre_suggestions), fontSize = 11.sp, color = TextHint, letterSpacing = 0.6.sp)
        Spacer(Modifier.height(8.dp))
        FlowRowSuggestionChips(
            values = listOf("Pop", "پاپ", "سنتی", "Rock", "Rap", "هیپ‌هاپ", "Electronic", "جاز", "K-Pop", "جشن"),
            current = tags["genre"].orEmpty(),
            onPick = { vm.updateField("genre", it) }
        )
        Spacer(Modifier.height(18.dp))

        Spacer(Modifier.height(24.dp))

        Button(onClick = { showConfirmDialog = true }, modifier = Modifier.fillMaxWidth().height(52.dp), colors = ButtonDefaults.buttonColors(containerColor = Accent), shape = RoundedCornerShape(12.dp), enabled = !state.isSaving) {
            if (state.isSaving) { CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp) }
            else { Icon(Icons.Default.Save, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.save_on_file), fontWeight = FontWeight.Bold) }
        }

        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) R.string.save_direct_sub_q
                else R.string.save_direct_sub
            ),
            fontSize = 11.sp,
            color = TextHint
        )
        if (state.pendingConsent != null) {
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.waiting_edit_consent), fontSize = 12.sp, color = AccentAlt)
        }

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

/** یک فیلد تگ: نوع کیبورد + اقدام Ime (بعدی/Done) + اتصال FocusRequester. */
private data class TagFieldSpec(
    val key: String,
    val label: String,
    val keyboardType: KeyboardType
)

@Composable
private fun TagField(
    label: String,
    value: String,
    keyboardType: KeyboardType,
    isLast: Boolean,
    focusRequester: FocusRequester,
    onNext: () -> Unit,
    onDone: () -> Unit,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = { newValue ->
            // فیلدهای عددی فقط رقم قبول می‌کنند (سال ۱۳۹۹ / شماره ۴)
            if (keyboardType == KeyboardType.Number) {
                if (newValue.all { it.isDigit() } && newValue.length <= 4) onValueChange(newValue)
            } else {
                onValueChange(newValue)
            }
        },
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextSecondary,
            focusedBorderColor = Accent,
            unfocusedBorderColor = SurfaceVariant,
            cursorColor = Accent
        ),
        shape = RoundedCornerShape(12.dp),
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = if (isLast) ImeAction.Done else ImeAction.Next
        ),
        keyboardActions = KeyboardActions(
            onNext = { onNext() },
            onDone = { onDone() }
        )
    )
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

/** دکمهٔ سطری بخش کاور. */
@Composable
private fun CoverAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val alphaValue = if (enabled) 1f else 0.45f
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceVariant.copy(alpha = alphaValue))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 12.5.sp, color = TextSecondary)
    }
}

/** ردیف‌های چیپ ژانر (دو ردیف ثابت؛ بدون وابستگی به API تازهٔ FlowRow). */
@Composable
private fun FlowRowSuggestionChips(values: List<String>, current: String, onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        values.chunked(5).forEach { rowValues ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                rowValues.forEach { value ->
                    val active = value.equals(current, ignoreCase = true)
                    Surface(
                        onClick = { onPick(value) },
                        shape = RoundedCornerShape(20.dp),
                        color = if (active) Accent else SurfaceVariant,
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (active) Accent else Border)
                    ) {
                        Text(
                            value,
                            fontSize = 11.5.sp,
                            color = if (active) Color.White else TextTertiary,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}
