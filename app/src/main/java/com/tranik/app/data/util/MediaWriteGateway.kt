package com.tranik.app.data.util

import android.app.PendingIntent
import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** نتیجه‌ی تلاش برای نوشتن روی فایل اصلی در حافظه‌ی مشترک. */
sealed interface MediaWriteResult {
    /** فایل با موفقیت بازنویسی شد. */
    data class Success(val bytes: Long) : MediaWriteResult

    /**
     * برنامه مالک فایل نیست؛ کاربر باید با دیالوگ سیستمی اجازه‌ی ویرایش بدهد.
     * [intentSender] را با StartIntentSenderForResult اجرا کن و بعد دوباره تلاش کن.
     */
    data class NeedsConsent(val intentSender: IntentSender) : MediaWriteResult

    /**
     * دسترسی «مدیریت همه فایل‌ها» لازم است (فقط برای فایل‌هایی که در MediaStore
     * ایندکس نشده‌اند یا وقتی کاربر دیالوگ اجازه‌ی ویرایش را رد می‌کند).
     */
    data class NeedsAllFilesAccess(val settingsIntent: Intent) : MediaWriteResult

    data class Failed(val message: String) : MediaWriteResult
}

/**
 * نوشتن امن روی فایل‌های MP3 موجود در حافظه‌ی مشترک.
 *
 * از Android 10 (scoped storage) به بعد یک برنامه نمی‌تواند با File API روی
 * مدیای ساخته‌شده‌ی برنامه‌ی دیگر بنویسد؛ راه درست، بازنویسی از طریق
 * ContentResolver و آی‌تم MediaStore است و اگر مالکیت نباشد، سیستم با
 * MediaStore.createWriteRequest از کاربر اجازه می‌گیرد.
 */
@Singleton
class MediaWriteGateway @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val audioUri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

    /** آی‌تم MediaStore مربوط به این مسیر مطلق (اگر ایندکس شده باشد). */
    fun uriForPath(path: String): Uri? = try {
        context.contentResolver.query(
            audioUri,
            arrayOf(MediaStore.Audio.Media._ID),
            "${MediaStore.Audio.Media.DATA} = ?",
            arrayOf(path),
            null
        )?.use { c ->
            if (c.moveToFirst()) ContentUris.withAppendedId(audioUri, c.getLong(0)) else null
        }
    } catch (_: Exception) {
        null
    }

    /**
     * محتوای [source] را جایگزین فایل [targetPath] می‌کند.
     * ترتیب تلاش: MediaStore (Q به بالا) ← File API (زیر ۱۰ یا با all-files access).
     */
    fun install(targetPath: String, source: File): MediaWriteResult {
        val target = File(targetPath)
        if (!target.exists()) return MediaWriteResult.Failed("فایل یافت نشد: $targetPath")
        if (!source.exists() || source.length() == 0L) {
            return MediaWriteResult.Failed("نسخه‌ی آماده‌ی نوشتن خالی است")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val uri = uriForPath(targetPath)
            if (uri != null) {
                return try {
                    writeViaResolver(uri, source)
                    MediaScannerConnection.scanFile(context, arrayOf(targetPath), null, null)
                    MediaWriteResult.Success(source.length())
                } catch (e: SecurityException) {
                    requestConsent(uri, e)
                } catch (e: IOException) {
                    MediaWriteResult.Failed(e.message ?: "باز کردن فایل برای نوشتن ناموفق بود")
                } catch (e: Exception) {
                    MediaWriteResult.Failed(e.message ?: "خطای ناشناخته در نوشتن روی فایل")
                }
            }
        }

        // مسیر قدیمی: File API (اندروید ۹ و پایین‌تر، یا دسترسی all-files)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            return MediaWriteResult.NeedsAllFilesAccess(allFilesAccessIntent())
        }
        return try {
            if (!target.canWrite()) {
                return MediaWriteResult.Failed("این فایل فقط‌خواندنی است یا اجازه‌ی نوشتن وجود ندارد")
            }
            source.inputStream().use { input -> target.outputStream().use { input.copyTo(it) } }
            MediaScannerConnection.scanFile(context, arrayOf(targetPath), null, null)
            MediaWriteResult.Success(target.length())
        } catch (e: Exception) {
            MediaWriteResult.Failed(e.message ?: "نوشتن روی فایل ناموفق بود")
        }
    }

    private fun writeViaResolver(uri: Uri, source: File) {
        context.contentResolver.openOutputStream(uri, "w").use { out ->
            if (out == null) throw IOException("باز کردن خروجی برای $uri ناموفق بود")
            source.inputStream().use { it.copyTo(out) }
        }
    }

    /**
     * اگر برنامه مالک فایل نباشد، دیالوگ اجازه‌ی ویرایش را می‌سازد.
     * API 30+: MediaStore.createWriteRequest · API 29: RecoverableSecurityException.
     */
    private fun requestConsent(uri: Uri, cause: SecurityException): MediaWriteResult {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val pending: PendingIntent = MediaStore.createWriteRequest(
                    context.contentResolver, listOf(uri)
                )
                MediaWriteResult.NeedsConsent(pending.intentSender)
            } catch (e: Exception) {
                MediaWriteResult.Failed(
                    e.message ?: "سیستم اجازه‌ی ویرایش این فایل را نمی‌دهد (مالک فایل برنامه‌ی دیگری است)"
                )
            }
        } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
            val recoverable = cause as? RecoverableSecurityException
            val sender = recoverable?.userAction?.actionIntent?.intentSender
            if (sender != null) MediaWriteResult.NeedsConsent(sender)
            else MediaWriteResult.Failed(cause.message ?: "برنامه اجازه‌ی نوشتن روی این فایل را ندارد")
        } else {
            MediaWriteResult.Failed(cause.message ?: "برنامه اجازه‌ی نوشتن روی این فایل را ندارد")
        }
    }

    /** نیت صفحه‌ی تنظیمات «دسترسی به همه فایل‌ها» (برای حالت all-files). */
    private fun allFilesAccessIntent(): Intent {
        val packageUri = Uri.parse("package:${context.packageName}")
        val primary = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, packageUri)
        val fallback = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
        return listOf(primary, fallback).firstOrNull { intent ->
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.packageManager.resolveActivity(intent, 0) != null
        } ?: primary.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    }

    /** اطلاع‌رسانی به MediaStore بعد از تغییر بیرونی فایل. */
    fun rescan(path: String) {
        try {
            MediaScannerConnection.scanFile(context, arrayOf(path), null, null)
        } catch (_: Exception) {
        }
    }

    // ─────────────────────────── فایل‌های متنی (LRC / TXT) ───────────────────────────

    /**
     * خواندن متن یک فایل در حافظه‌ی مشترک.
     *
     * فایل‌های .lrc/.txt در MediaStore ایندکس نمی‌شوند، بنابراین اگر برنامه‌ی دیگری
     * ساخته باشد و دسترسی «همه فایل‌ها» نباشد، File API به آن‌ها دسترسی ندارد؛
     * در این حالت null برمی‌گردد.
     */
    fun readTextFile(path: String): String? {
        val f = File(path)
        runCatching { if (f.exists() && f.canRead()) return f.readText() }
        val uri = uriForPath(path) ?: return null
        return runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.getOrNull()
    }

    /** آیا فایل وجود دارد (از دید دسترسی‌های فعلی برنامه)؟ */
    fun exists(path: String): Boolean {
        if (File(path).exists()) return true
        return uriForPath(path) != null
    }

    /**
     * نوشتن فایل متنی کنار فایل صوتی ( ساخت یا بازنویسی ).
     *
     * ترتیب:
     *  ۱) File API (اگر فایل مالک برنامه است یا دسترسی همه‌فایل‌ها هست)
     *  ۲) بازنویسی آی‌تم MediaStore (فایل از قبل ایندکس شده) + دیالوگ اجازه
     *  ۳) ایجاد آی‌تم جدید در MediaStore.Files (اندروید ۱۰+) → فایل متعلق به همین برنامه
     *  ۴) درخواست دسترسی «مدیریت همه فایل‌ها»
     */
    fun writeTextFile(path: String, content: String): MediaWriteResult {
        val target = File(path)

        // ۱) مسیر مستقیم
        if (canUseFileApi(target)) {
            val written = runCatching {
                target.parentFile?.mkdirs()
                target.writeText(content)
                MediaScannerConnection.scanFile(context, arrayOf(path), null, null)
            }.isSuccess
            if (written) return MediaWriteResult.Success(content.toByteArray(Charsets.UTF_8).size.toLong())
        }

        // ۲) ایندکس شده در MediaStore
        val existing = uriForPath(path)
        if (existing != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return try {
                writeTextViaResolver(existing, content)
                MediaScannerConnection.scanFile(context, arrayOf(path), null, null)
                MediaWriteResult.Success(content.toByteArray(Charsets.UTF_8).size.toLong())
            } catch (e: SecurityException) {
                requestConsent(existing, e)
            } catch (e: Exception) {
                MediaWriteResult.Failed(e.message ?: "نوشتن فایل ناموفق بود")
            }
        }

        // ۳) ایجاد فایل جدید از راه MediaStore (اندروید ۱۰ به بعد)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val created = insertTextItem(path, content)
            if (created != null) return MediaWriteResult.Success(created)
        }

        // ۴) آخر: دسترسی ویژه
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            MediaWriteResult.NeedsAllFilesAccess(allFilesAccessIntent())
        } else if (target.parentFile?.canWrite() == false) {
            MediaWriteResult.Failed("پوشه‌ی مقصد اجازه‌ی ساخت فایل نمی‌دهد: ${target.parent}")
        } else {
            MediaWriteResult.Failed("ساخت/نوشتن فایل ${target.name} ناموفق بود")
        }
    }

    /** ساخت آی‌تم متنی در MediaStore و نوشتن محتوا؛ در صورت موفقیت تعداد بایت را برمی‌گرداند. */
    private fun insertTextItem(path: String, content: String): Long? {
        val file = File(path)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePathOf(file.parent))
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        return try {
            val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = context.contentResolver.insert(collection, values) ?: return null
            context.contentResolver.openOutputStream(uri, "w").use { out ->
                requireNotNull(out) { "باز کردن خروجی ناموفق بود" }
                out.write(content.toByteArray(Charsets.UTF_8))
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
            MediaScannerConnection.scanFile(context, arrayOf(path), null, null)
            content.toByteArray(Charsets.UTF_8).size.toLong()
        } catch (_: Exception) {
            null
        }
    }

    /** تبدیل مسیر مطلق پوشه به مقادیر RELATIVE_PATH (مثل Music/Persian). */
    private fun relativePathOf(dirPath: String?): String {
        val root = Environment.getExternalStorageDirectory().absolutePath
        val rel = if (dirPath != null && dirPath.startsWith(root)) {
            dirPath.removePrefix(root).trim('/')
        } else {
            dirPath?.substringAfterLast('/')?.let { Environment.DIRECTORY_MUSIC + "/" + it } ?: Environment.DIRECTORY_MUSIC
        }
        return rel.ifBlank { Environment.DIRECTORY_MUSIC }
    }

    private fun writeTextViaResolver(uri: Uri, content: String) {
        context.contentResolver.openOutputStream(uri, "w").use { out ->
            requireNotNull(out) { "باز کردن خروجی برای $uri ناموفق بود" }
            out.write(content.toByteArray(Charsets.UTF_8))
        }
    }

    /** آیا می‌توان مستقیم با File API نوشت؟ */
    private fun canUseFileApi(target: File): Boolean {
        val allFiles = Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()
        if (!allFiles && target.exists()) return target.canWrite()
        return target.parentFile?.let { it.exists() && it.canWrite() } ?: false
    }

}
