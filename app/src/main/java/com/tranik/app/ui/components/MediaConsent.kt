package com.tranik.app.ui.components

import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import android.os.Build
import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext

/**
 * اجرای دیالوگ‌های اجازه‌ی نوشتن روی حافظه‌ی مشترک (که صفحه‌ی لایریک/همگام‌سازی
 * و ویرایش تگ به آن نیاز دارند) و اطلاع نتیجه به ViewModel.
 *
 * @param pendingSender IntentSender دیاگ سیستمی «اجازه ویرایش» (Android 10+)
 * @param pendingSettings نیت صفحه‌ی تنظیمات «دسترسی به همه فایل‌ها»
 * @param onGranted کاربر اجازه داد → ذخیره را دوباره امتحان کن
 * @param onDenied کاربر رد کرد یا دیالوگ در دسترس نبود
 */
@Composable
fun MediaConsentEffect(
    pendingSender: IntentSender?,
    pendingSettings: Intent?,
    onGranted: () -> Unit,
    onDenied: () -> Unit,
    consume: () -> Unit
) {
    val context = LocalContext.current

    val consentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) onGranted() else onDenied()
    }
    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()
        if (granted) onGranted() else onDenied()
    }

    LaunchedEffect(pendingSender) {
        val sender = pendingSender ?: return@LaunchedEffect
        consume()
        runCatching { consentLauncher.launch(IntentSenderRequest.Builder(sender).build()) }
            .onFailure { onDenied() }
    }

    LaunchedEffect(pendingSettings) {
        val intent = pendingSettings ?: return@LaunchedEffect
        consume()
        runCatching { settingsLauncher.launch(intent) }.onFailure { onDenied() }
    }
}
