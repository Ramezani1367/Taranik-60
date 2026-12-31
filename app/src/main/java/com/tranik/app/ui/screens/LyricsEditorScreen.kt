package com.tranik.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.tranik.app.R
import com.tranik.app.data.model.Track
import com.tranik.app.ui.theme.*
import com.tranik.app.ui.components.MediaConsentEffect
import com.tranik.app.ui.viewmodel.LyricsViewModel

@Composable
fun LyricsEditorScreen(
    vm: LyricsViewModel,
    onNavigateToSync: () -> Unit,
    onNavigateToTranslate: () -> Unit,
    onBack: () -> Unit
) {
    val state by vm.state.collectAsState()
    val clipboard = LocalClipboardManager.current
    var sourceTab by remember { mutableStateOf(LyricsSourceTab.TYPE) }

    // انتخاب فایل tr.lrc/txt از مدیر فایل
    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { vm.loadFromFile(it) } }

    // دیالوگ اجازه‌ی نوشتن روی حافظه‌ی مشترک + تلاش دوباره
    MediaConsentEffect(
        pendingSender = state.pendingConsent,
        pendingSettings = state.pendingSettings,
        onGranted = { vm.onConsentGranted() },
        onDenied = { vm.onConsentDenied() },
        consume = { vm.consumePrompts() }
    )

    Column(Modifier.fillMaxSize().background(Bg).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.back), tint = TextSecondary) }
            Text(stringResource(R.string.lyrics_title), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Spacer(Modifier.weight(1f))
            state.track?.let { Text(it.displayName, fontSize = 11.sp, color = TextHint, maxLines = 1) }
        }
        Spacer(Modifier.height(8.dp))
        if (state.track == null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Surface),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    stringResource(R.string.lyrics_no_track_hint),
                    fontSize = 12.sp,
                    color = TextHint,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        // ── منبع ورودی: تایپ / چسباندن / فایل ──
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LyricsSourceTab.entries.forEach { tab ->
                val label = when (tab) {
                    LyricsSourceTab.TYPE -> stringResource(R.string.src_tab_type)
                    LyricsSourceTab.PASTE -> stringResource(R.string.src_tab_paste)
                    LyricsSourceTab.FILE -> stringResource(R.string.src_tab_file)
                }
                Surface(
                    onClick = { sourceTab = tab },
                    shape = RoundedCornerShape(20.dp),
                    color = if (sourceTab == tab) Accent else SurfaceVariant,
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (sourceTab == tab) Accent else Border)
                ) {
                    Text(
                        label,
                        fontSize = 12.sp,
                        color = if (sourceTab == tab) Color.White else TextTertiary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        when (sourceTab) {
            LyricsSourceTab.TYPE -> Unit
            LyricsSourceTab.PASTE -> {
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { vm.pasteFromClipboard(clipboard.getText()?.text.orEmpty()) },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White)
                ) {
                    Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.paste_from_clipboard), fontSize = 13.sp)
                }
            }
            LyricsSourceTab.FILE -> {
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { fileLauncher.launch(arrayOf("text/plain", "application/octet-stream", "*/*")) },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White)
                ) {
                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.pick_lyrics_file), fontSize = 13.sp)
                }
            }
        }

        state.sourceNote?.let { note ->
            Spacer(Modifier.height(8.dp))
            Text(note, fontSize = 11.5.sp, color = TextTertiary)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !state.isLrcFormat, onClick = { vm.setLrcFormat(false) }, label = { Text(stringResource(R.string.plain_text)) })
            FilterChip(selected = state.isLrcFormat, onClick = { vm.setLrcFormat(true) }, label = { Text(stringResource(R.string.lrc_format)) })
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(onClick = { vm.clearLyrics() }) { Icon(Icons.Default.DeleteSweep, contentDescription = stringResource(R.string.content_clear), tint = TextHint) }
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.line_count, state.lyricsText.lines().size), fontSize = 11.sp, color = TextHint, modifier = Modifier.align(Alignment.CenterVertically))
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = state.lyricsText, onValueChange = { vm.updateLyricsText(it) }, modifier = Modifier.fillMaxWidth().weight(1f), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextSecondary, focusedBorderColor = Accent, unfocusedBorderColor = SurfaceVariant, cursorColor = Accent), placeholder = { Text(stringResource(if (state.isLrcFormat) R.string.lrc_sample else R.string.lyrics_placeholder_fa), color = TextHint) }, shape = RoundedCornerShape(12.dp))
        Spacer(Modifier.height(20.dp))
        Button(onClick = { vm.saveLyrics() }, modifier = Modifier.fillMaxWidth().height(50.dp), colors = ButtonDefaults.buttonColors(containerColor = Accent), shape = RoundedCornerShape(12.dp), enabled = !state.isSaving && state.lyricsText.isNotBlank() && state.track != null) {
            if (state.isSaving) { CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp) }
            else { Icon(Icons.Default.Save, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.lyrics_save), fontWeight = FontWeight.Bold) }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onNavigateToTranslate,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                enabled = state.lyricsText.isNotBlank()
            ) {
                Icon(Icons.Default.Translate, contentDescription = stringResource(R.string.content_translate), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.content_translate), fontSize = 13.sp)
            }
            OutlinedButton(
                onClick = onNavigateToSync,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                enabled = state.lyricsText.isNotBlank()
            ) {
                Icon(Icons.Default.Sync, contentDescription = stringResource(R.string.sync), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.sync), fontSize = 13.sp)
            }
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
}

/** تب‌های منبع ورودی متن ترانه. */
enum class LyricsSourceTab { TYPE, PASTE, FILE }
