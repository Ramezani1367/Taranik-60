package com.tranik.app.data.repository

import com.mpatric.mp3agic.ID3v2
import com.mpatric.mp3agic.ID3v24Tag
import com.mpatric.mp3agic.Mp3File
import com.tranik.app.data.model.DirtyTag
import com.tranik.app.data.util.TextQuality
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * خواندن و نوشتن تگ‌های ID3 روی فایل MP3.
 *
 * نوشتن همیشه به صورت ID3v2.4 انجام می‌شود؛ اگر فایل فقط تگ ID3v1 داشته باشد،
 * مقادیر آن (به‌همراه تغییرات جدید) به یک تگ ID3v2.4 منتقل می‌شود تا واقعاً ذخیره شود.
 */
@Singleton
class Id3TagRepository @Inject constructor() {

    companion object {
        /** کلیدهای تگی که این ریپازیتوری پشتیبانی می‌کند. */
        val SUPPORTED_KEYS = listOf(
            "title", "artist", "album", "albumArtist", "year",
            "trackNumber", "genre", "comment", "composer", "lyrics"
        )
    }

    fun readTags(filePath: String): Map<String, String> {
        return try {
            val mp3 = Mp3File(filePath)
            val tags = mutableMapOf<String, String>()

            if (mp3.hasId3v2Tag()) {
                val tag = mp3.id3v2Tag
                tags["title"] = tag.title.orEmpty()
                tags["artist"] = tag.artist.orEmpty()
                tags["album"] = tag.album.orEmpty()
                tags["albumArtist"] = tag.albumArtist.orEmpty()
                tags["year"] = tag.year.orEmpty()
                tags["trackNumber"] = tag.track.orEmpty()
                tags["genre"] = tag.genreDescription.orEmpty()
                tags["comment"] = tag.comment.orEmpty()
                tags["composer"] = tag.composer.orEmpty()
                tags["lyrics"] = tag.lyrics.orEmpty()
            } else if (mp3.hasId3v1Tag()) {
                val tag = mp3.id3v1Tag
                tags["title"] = tag.title.orEmpty()
                tags["artist"] = tag.artist.orEmpty()
                tags["album"] = tag.album.orEmpty()
                tags["albumArtist"] = ""
                tags["year"] = tag.year.orEmpty()
                tags["trackNumber"] = tag.track.orEmpty()
                tags["genre"] = tag.genreDescription.orEmpty()
                tags["comment"] = tag.comment.orEmpty()
                tags["composer"] = ""
                tags["lyrics"] = ""
            }

            // پاک‌سازی مقدار پیش‌فرض MediaStore
            listOf("title", "artist", "album").forEach { key ->
                if (tags[key] == "<unknown>") tags[key] = ""
            }
            tags
        } catch (e: Exception) {
            emptyMap()
        }
    }

    /**
     * تگ‌ها را روی یک نسخه‌ی ID3v2.4 می‌نشیند و در [outFile] ذخیره می‌کند.
     *
     * این متد هیچ دسترسی به حافظه‌ی خارجی لازم ندارد و فقط فایل ورودی را می‌خواند و
     * در مسیر خروجی (که باید نوشتنی باشد، مثلاً cacheDir) می‌نویسد. برای اینکه
     * روی فایل اصلی در Android 11+ هم واقعاً بنشیند، خروجی را به
     * [com.tranik.app.data.util.MediaWriteGateway] بسپار.
     */
    fun buildTaggedFile(filePath: String, tags: Map<String, String>, outFile: File): Result<File> {
        return try {
            val source = File(filePath)
            if (!source.exists()) return Result.failure(FileNotFoundException("فایل یافت نشد: $filePath"))

            val mp3 = Mp3File(filePath)

            // تگ مقصد: اگر ID3v2 وجود دارد همان درجا ویرایش می‌شود تا فریم‌های دیگر
            // (کاور، LPC، فریم‌های سفارشی) حفظ شوند؛ در غیر این صورت از ID3v1 ساخته می‌شود.
            val target: ID3v2 = if (mp3.hasId3v2Tag()) {
                mp3.id3v2Tag
            } else {
                val created = if (mp3.hasId3v1Tag()) v1ToV24(mp3) else ID3v24Tag()
                mp3.setId3v2Tag(created)
                created
            }

            applyTags(target, tags)
            mp3.setId3v2Tag(target)

            // نسخه‌ی v1 حذف می‌شود تا داده‌ی دوگانه و ناهمخوان باقی نماند
            if (mp3.hasId3v1Tag()) {
                mp3.removeId3v1Tag()
            }

            if (outFile.exists()) outFile.delete()
            mp3.save(outFile.absolutePath)
            if (!outFile.exists() || outFile.length() == 0L) {
                return Result.failure(IOException("نوشتن فایل موقت ناموفق بود"))
            }
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * نوشتن تگ‌ها مستقیماً روی مسیر فایل (روش قدیمی با File API).
     *
     * روی Android 10+ به بالا این روش فقط وقتی کار می‌کند که برنامه مالک فایل باشد
     * یا دسترسی «مدیریت همه فایل‌ها» را داشته باشد؛ برای حالت عادی از
     * [com.tranik.app.data.repository.Mp3TagWriter] استفاده شود.
     */
    fun writeTags(filePath: String, tags: Map<String, String>): Result<String> {
        return try {
            val source = File(filePath)
            if (!source.exists()) return Result.failure(Exception("فایل یافت نشد"))

            val temp = File("$filePath.tmp")
            buildTaggedFile(filePath, tags, temp).fold(
                onSuccess = { },
                onFailure = { t -> temp.delete(); return Result.failure(t) }
            )

            if (!source.canWrite()) {
                temp.delete()
                return Result.failure(Exception("اجازه نوشتن روی فایل وجود ندارد (حافظه خارجی نیاز به دسترسی دارد)"))
            }
            if (!source.delete()) {
                return Result.failure(Exception("حذف فایل اصلی ممکن نشد — نسخه‌ی ذخیره‌شده در $filePath.tmp باقی مانده است"))
            }
            if (!temp.renameTo(source)) {
                temp.copyTo(source, overwrite = true)
                temp.delete()
                return Result.failure(Exception("جایگزینی فایل اصلی ناموفق بود"))
            }
            Result.success("تگ‌ها ذخیره شد ✓")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** قرار دادن مقادیر روی یک تگ ID3v2 (بدون لمس فایل). */
    private fun applyTags(target: ID3v2, tags: Map<String, String>) {
        tags["title"]?.let { target.title = it }
        tags["artist"]?.let { target.artist = it }
        tags["album"]?.let { target.album = it }
        tags["albumArtist"]?.let { target.albumArtist = it }
        tags["year"]?.let { target.year = it }
        tags["trackNumber"]?.let { target.track = it }
        tags["comment"]?.let { target.comment = it }
        tags["composer"]?.let { target.composer = it }
        tags["lyrics"]?.let { target.lyrics = it }
        tags["genre"]?.let { value ->
            val g = value.trim()
            if (g.isEmpty()) {
                target.genreDescription = ""
            } else {
                // در ID3v2.4 ژانر به‌صورت متن آزاد ذخیره می‌شود؛ اگر کاربر عدد TCON
                // (ایندکس جدول ژانرهای ID3v1) داده باشد همان ایندکس ست می‌شود.
                val index = g.toIntOrNull()
                if (index != null && index in 0..255) {
                    target.setGenre(index)
                } else {
                    try {
                        target.setGenreDescription(g)
                    } catch (_: IllegalArgumentException) {
                        target.setGenreDescription("Other")
                    }
                }
            }
        }
    }

    /** ساخت تگ ID3v2.4 از روی تگ ID3v1 موجود در فایل. */
    private fun v1ToV24(mp3: Mp3File): ID3v24Tag {
        val v1 = mp3.id3v1Tag
        return ID3v24Tag().apply {
            title = v1.title.orEmpty()
            artist = v1.artist.orEmpty()
            album = v1.album.orEmpty()
            year = v1.year.orEmpty()
            comment = v1.comment.orEmpty()
            v1.track?.let { track = it }
            v1.genreDescription?.let { genreDescription = it }
        }
    }

    /**
     * تشخیص تگ‌های نامرتب (تبلیغاتی، لینک، برچسب‌های added by ripper و…)
     */
    fun detectDirtyTags(filePath: String): List<DirtyTag> {
        val tags = readTags(filePath)
        return detectDirtyTags(tags)
    }

    fun detectDirtyTags(tags: Map<String, String>): List<DirtyTag> {
        val dirtyTags = mutableListOf<DirtyTag>()

        tags.forEach { (key, value) ->
            if (key == "lyrics") return@forEach // متن لیریک پاک‌سازی نمی‌شود
            val cleaned = TextQuality.cleanedIfDirty(value) ?: return@forEach
            dirtyTags.add(
                DirtyTag(
                    field = fieldLabel(key),
                    key = key,
                    oldValue = value,
                    newValue = cleaned
                )
            )
        }
        return dirtyTags
    }

    private fun fieldLabel(key: String): String = when (key) {
        "title" -> "عنوان"
        "artist" -> "هنرمند"
        "album" -> "آلبوم"
        "albumArtist" -> "هنرمند آلبوم"
        "year" -> "سال"
        "genre" -> "ژانر"
        "composer" -> "آهنگساز"
        "comment" -> "نظر"
        "trackNumber" -> "شماره آهنگ"
        else -> key
    }
}
