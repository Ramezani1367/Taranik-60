package com.tranik.app.data.repository

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import com.tranik.app.data.util.MediaWriteResult
import com.tranik.app.data.util.MediaWriteGateway
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** خروجی ذخیره‌ی تگ روی فایل اصلی. */
sealed interface TagWriteOutcome {
    data class Saved(val message: String) : TagWriteOutcome

    /** باید دیالوگ اجازه‌ی ویرایش سیستمی اجرا شود، بعد دوباره تلاش کن. */
    data class NeedEditConsent(val intentSender: IntentSender) : TagWriteOutcome

    /** باید دسترسی «مدیریت همه فایل‌ها» از تنظیمات داده شود. */
    data class NeedAllFilesAccess(val settingsIntent: Intent) : TagWriteOutcome

    data class Error(val message: String) : TagWriteOutcome
}

/**
 * مسیر درست ذخیره‌ی تگ: ساخت فایل آماده در حافظه‌ی خصوصی برنامه و سپس
 * بازنویسی فایل اصلی از راه MediaStore/ContentResolver.
 *
 * دلیل این ساختار: از Android 10 به بعد نوشتن مستقیم با File API روی فایل‌های
 * Music که برنامه‌ی دیگری ساخته مجاز نیست؛ روش قبلی (ساخت `file.mp3.tmp` در همان
 * پوشه و delete/rename) بی‌صدا شکست می‌خورد و تغییرات روی فایل اصلی نمی‌نشست.
 */
@Singleton
class Mp3TagWriter @Inject constructor(
    private val id3TagRepository: Id3TagRepository,
    private val gateway: MediaWriteGateway,
    @ApplicationContext private val context: Context
) {

    /**
     * @param coverBytes کاور جدید (اگر کاربر کاور را عوض کرده). خالی = بدون تغییر.
     * @param clearCover حذف فریم کاور از فایل.
     */
    suspend fun write(
        filePath: String,
        tags: Map<String, String>,
        coverBytes: ByteArray? = null,
        coverMimeType: String = "image/jpeg",
        clearCover: Boolean = false
    ): TagWriteOutcome =
        withContext(Dispatchers.IO) {
            val temp = File(context.cacheDir, "tarnik-tag-${System.nanoTime()}.mp3")
            try {
                val built = id3TagRepository.buildTaggedFile(filePath, tags, temp, coverBytes, coverMimeType, clearCover)
                val prepared = built.getOrElse {
                    return@withContext TagWriteOutcome.Error(
                        it.message ?: "ساخت فایل آماده‌ی ذخیره ناموفق بود"
                    )
                }
                when (val result = gateway.install(filePath, prepared)) {
                    is MediaWriteResult.Success ->
                        TagWriteOutcome.Saved("تگ‌ها روی فایل اصلی ذخیره شد ✓")

                    is MediaWriteResult.NeedsConsent ->
                        TagWriteOutcome.NeedEditConsent(result.intentSender)

                    is MediaWriteResult.NeedsAllFilesAccess ->
                        TagWriteOutcome.NeedAllFilesAccess(result.settingsIntent)

                    is MediaWriteResult.Failed ->
                        TagWriteOutcome.Error(result.message)
                }
            } catch (e: Exception) {
                TagWriteOutcome.Error(e.message ?: "خطای غیرمنتظره در ذخیره‌ی تگ")
            } finally {
                if (temp.exists()) temp.delete()
            }
        }
}
