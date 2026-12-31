package com.tranik.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.tranik.app.R
import com.tranik.app.data.model.Track
import com.tranik.app.ui.theme.*
import com.tranik.app.ui.viewmodel.TranslationProvider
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
    var showApiKey by remember { mutableStateOf(false) }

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

        // ── سرویس ترجمه ──
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TranslationProvider.entries.forEach { provider ->
                val active = state.provider == provider
                Surface(
                    onClick = { vm.setProvider(provider) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    color = Surface,
                    border = androidx.compose.foundation.BorderStroke(
                        if (active) 2.dp else 1.dp,
                        if (active) Accent else SurfaceVariant
                    )
                ) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            if (provider == TranslationProvider.GOOGLE) Icons.Default.Public else Icons.Default.Science,
                            contentDescription = null,
                            tint = if (active) Accent else TextTertiary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(
                            if (provider == TranslationProvider.GOOGLE) "Google" else "MyMemory",
                            fontSize = 11.5.sp,
                            color = if (active) TextPrimary else TextTertiary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            stringResource(if (provider == TranslationProvider.GOOGLE) R.string.provider_free else R.string.provider_quota),
                            fontSize = 9.5.sp,
                            color = TextHint
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        // ── کلید API سرویس ترجمه (اختیاری) ──
        Card(colors = CardDefaults.cardColors(containerColor = Surface), shape = RoundedCornerShape(12.dp)) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Key, contentDescription = null, tint = Accent, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.api_key_title), fontSize = 12.sp, color = TextSecondary, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.apiKey,
                    onValueChange = { vm.setApiKey(it) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.api_key_placeholder), color = TextHint, fontSize = 12.sp) },
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    trailingIcon = {
                        IconButton(onClick = { showApiKey = !showApiKey }) {
                            Icon(
                                if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = stringResource(R.string.api_key_toggle),
                                tint = TextHint,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Accent,
                        unfocusedBorderColor = SurfaceVariant,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextSecondary,
                        cursorColor = Accent
                    ),
                    shape = RoundedCornerShape(10.dp)
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.api_key_hint), fontSize = 11.sp, color = TextHint, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = { vm.saveApiKey() }) { Text(stringResource(R.string.api_key_save), fontSize = 12.sp, color = Accent) }
                }
                state.apiKeyMessage?.let { message ->
                    Spacer(Modifier.height(4.dp))
                    Text(message, fontSize = 11.sp, color = Success)
                }
            }
        }
        Spacer(Modifier.height(14.dp))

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
                        // ترجمهٔ خط‌به‌خط لیریک روی آهنگ ذخیره می‌شود (فایل .tr.lrc)
                        if (state.translatedLines.isNotEmpty() && currentTrack != null) {
                            Button(
                                onClick = { vm.saveTranslations(currentTrack.filePath) },
                                enabled = !state.isSavingTranslation,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White)
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.save_translation), fontSize = 12.sp)
                            }
                        }
                    }
                    state.translationSaveMessage?.let { message ->
                        Spacer(Modifier.height(8.dp))
                        Text(message, fontSize = 11.5.sp, color = if (state.translationSaveOk) Success else Error)
                    }
                }
            }
        }

        // ── پیش‌نمایش خط‌به‌خط (اصلی | ترجمه) ──
        if (state.translatedLines.isNotEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = Surface), shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ViewColumn, contentDescription = null, tint = Accent, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.dual_preview_title), fontSize = 11.sp, color = TextHint, letterSpacing = 0.6.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.heightIn(max = 260.dp)) {
                        Column(
                            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            state.translatedLines.forEach { line ->
                                Text(line.text, fontSize = 12.sp, color = TextTertiary)
                            }
                        }
                        Box(Modifier.width(1.dp).background(Border))
                        Spacer(Modifier.width(8.dp))
                        Column(
                            Modifier.weight(1f).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            state.translatedLines.forEach { line ->
                                Text(
                                    line.translation ?: "—",
                                    fontSize = 12.sp,
                                    color = if (line.translation.isNullOrBlank()) TextHint else AccentAlt
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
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
