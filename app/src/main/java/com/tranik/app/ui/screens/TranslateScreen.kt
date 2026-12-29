package com.tranik.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.tranik.app.R
import com.tranik.app.data.model.Track
import com.tranik.app.ui.theme.*
import com.tranik.app.ui.viewmodel.TranslateViewModel

@Composable
fun TranslateScreen(
    vm: TranslateViewModel,
    currentTrack: Track?,
    initialText: String = "",
    onBack: () -> Unit
) {
    val state by vm.state.collectAsState()
    val clipboardManager = LocalClipboardManager.current

    // اگر از صفحه لیریک آمده باشد، متن لیریک را به‌عنوان ورودی بگذار
    LaunchedEffect(initialText) {
        if (initialText.isNotBlank() && vm.state.value.inputText.isBlank()) {
            vm.setInputText(initialText)
        }
    }

    Column(Modifier.fillMaxSize().background(Bg).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.back), tint = TextSecondary) }
            Text(stringResource(R.string.translate_title), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Spacer(Modifier.weight(1f))
            Icon(Icons.Default.AutoAwesome, contentDescription = stringResource(R.string.ai_icon), tint = Accent, modifier = Modifier.size(20.dp))
        }

        Spacer(Modifier.height(16.dp))

        currentTrack?.let { track ->
            Text(stringResource(R.string.song_label, track.displayName), fontSize = 12.sp, color = TextHint)
            Spacer(Modifier.height(8.dp))
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = state.sourceLang == "en", onClick = { vm.setSourceLang("en") }, label = { Text("EN") })
            FilterChip(selected = state.sourceLang == "fa", onClick = { vm.setSourceLang("fa") }, label = { Text("FA") })
            IconButton(onClick = { vm.swapLanguages() }) { Icon(Icons.Default.SwapHoriz, contentDescription = stringResource(R.string.swap_lang), tint = Accent) }
            FilterChip(selected = state.targetLang == "fa", onClick = { vm.setTargetLang("fa") }, label = { Text("FA") })
            FilterChip(selected = state.targetLang == "en", onClick = { vm.setTargetLang("en") }, label = { Text("EN") })
        }

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(value = state.inputText, onValueChange = { vm.setInputText(it) }, label = { Text(stringResource(R.string.translate_input_label)) }, modifier = Modifier.fillMaxWidth().height(120.dp), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, focusedBorderColor = Accent, unfocusedBorderColor = SurfaceVariant, cursorColor = Accent), shape = RoundedCornerShape(12.dp))

        Spacer(Modifier.height(12.dp))

        if (state.isLoading) {
            Spacer(Modifier.height(8.dp))
            LinearProgressItem(progress = state.progress)
        }

        Button(onClick = { vm.translate() }, modifier = Modifier.fillMaxWidth().height(50.dp), colors = ButtonDefaults.buttonColors(containerColor = Accent), shape = RoundedCornerShape(12.dp), enabled = !state.isLoading && state.inputText.isNotBlank()) {
            if (state.isLoading) { CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp) }
            else { Icon(Icons.Default.Translate, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.translate_action), fontWeight = FontWeight.Bold) }
        }

        Spacer(Modifier.height(16.dp))

        state.error?.let { msg ->
            Card(colors = CardDefaults.cardColors(containerColor = Error.copy(0.1f)), shape = RoundedCornerShape(12.dp)) { Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Error, contentDescription = stringResource(R.string.content_error), tint = Error, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(msg, color = Error, fontSize = 13.sp) } }
        }

        state.result?.let { translated ->
            Card(colors = CardDefaults.cardColors(containerColor = Surface), shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.translation_label), fontSize = 11.sp, color = TextHint)
                    Spacer(Modifier.height(6.dp))
                    Text(translated, color = TextPrimary, fontSize = 15.sp, lineHeight = 22.sp)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { clipboardManager.setText(AnnotatedString(translated)) }, shape = RoundedCornerShape(8.dp)) { Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.export_copy), modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text(stringResource(R.string.export_copy), fontSize = 12.sp) }
                    }
                }
            }
        }

        if (state.history.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.translate_history), fontSize = 13.sp, color = TextSecondary, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            state.history.take(5).forEach { entry ->
                Card(colors = CardDefaults.cardColors(containerColor = SurfaceVariant), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Column(Modifier.padding(8.dp)) { Text(entry.sourceText.take(40), fontSize = 11.sp, color = TextTertiary, maxLines = 1); Text(entry.translatedText.take(40), fontSize = 11.sp, color = AccentAlt, maxLines = 1) }
                }
            }
        }
    }
}

@Composable
private fun LinearProgressItem(progress: Int) {
    Column {
        LinearProgressIndicator(
            progress = { (progress.coerceIn(0, 100)) / 100f },
            modifier = Modifier.fillMaxWidth(),
            color = Accent,
            trackColor = SurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.translate_progress, progress), fontSize = 11.sp, color = TextHint)
    }
}
