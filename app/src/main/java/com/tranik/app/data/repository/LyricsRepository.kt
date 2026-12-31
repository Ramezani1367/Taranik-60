package com.tranik.app.data.repository

import com.tranik.app.data.model.LyricLine
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LyricsRepository @Inject constructor() {

    /**
     * خواندن لیریک از فایل LRC
     */
    fun readLrcFile(lrcPath: String): List<LyricLine> {
        val file = File(lrcPath)
        if (!file.exists()) return emptyList()

        val lines = file.readLines()
        val lrcRegex = Regex("""\[(\d{2}):(\d{2})\.(\d{2,3})\](.*)""")
        val result = mutableListOf<LyricLine>()

        for (line in lines) {
            val match = lrcRegex.find(line)
            if (match != null) {
                val minutes = match.groupValues[1].toLong()
                val seconds = match.groupValues[2].toLong()
                val ms = match.groupValues[3].let {
                    if (it.length == 2) it + "0" else it
                }.toLong()
                val timeMs = minutes * 60000 + seconds * 1000 + ms
                val text = match.groupValues[4].trim()

                if (text.isNotBlank()) {
                    result.add(LyricLine(timeMs = timeMs, text = text, synced = true))
                }
            }
        }

        return result.sortedBy { it.timeMs }
    }

    /**
     * خواندن لیریک ساده (بدون زمان‌بندی) از فایل txt
     */
    fun readPlainTextFile(path: String): String {
        val file = File(path)
        return if (file.exists()) file.readText() else ""
    }

    /**
     * ذخیره لیریک ساده
     */
    fun savePlainText(path: String, text: String): Result<String> {
        return try {
            File(path).writeText(text)
            Result.success("لیریک ذخیره شد ✓")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * ذخیره لیریک همگام‌سازی شده به فرمت LRC
     */
    fun saveLrcFile(path: String, lines: List<LyricLine>): Result<String> {
        return try {
            val content = buildLrcContent(lines)
            if (content.isBlank()) {
                return Result.failure(Exception("هیچ خط همگام‌سازی‌شده‌ای برای ذخیره وجود ندارد"))
            }
            File(path).writeText(content.trimEnd())
            Result.success("فایل LRC ذخیره شد ✓ (${lines.count { it.synced && it.timeMs >= 0 }} خط)")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** ساخت متن LRC از خطوط (فقط خطوط دارای زمان)، مرتب‌شده بر اساس زمان. */
    fun buildLrcContent(lines: List<LyricLine>): String {
        val synced = lines.filter { it.synced && it.timeMs >= 0 }.sortedBy { it.timeMs }
        return buildString {
            synced.forEach { line -> append("[").append(line.lrcTimeTag).append("]").append(line.text).append("\n") }
        }.trimEnd()
    }

    /**
     * پیدا کردن فایل LRC متناظر با فایل صوتی
     */
    fun findLrcForTrack(trackPath: String): String? {
        val baseName = trackPath.substringBeforeLast(".")
        val lrcPath = "$baseName.lrc"
        return if (File(lrcPath).exists()) lrcPath else null
    }

    /**
     * فایل کمکی ترجمه: `آهنگ.tr.lrc`. ترجمه‌ها در خود LRC اصلی جا نمی‌شوند
     * (فرمت استاندارد آن جای دو زبان ندارد)، پس در این فایل جدا نگه داشته
     * می‌شوند تا با فرمت‌های دیگر سازگار بماند.
     */
    fun translationPath(trackPath: String): String =
        "${trackPath.substringBeforeLast(".")}.tr.lrc"

    /** متن فایل ترجمه از خطوط (فقط خطوطی که ترجمه دارند). */
    fun buildTranslationContent(lines: List<LyricLine>): String =
        buildLrcContent(lines.filter { !it.translation.isNullOrBlank() }
            .map { it.copy(text = it.translation.orEmpty()) })

    /**
     * چسباندن ترجمه‌ها به خطوط اصلی. تطبیق اول با زمان دقیق، بعد نزدیک‌ترین
     * زمان (تا ۵۰۰ میلی‌ثانیه) و اگر تعداد برابر بود با ترتیب خط.
     */
    fun mergeTranslations(lines: List<LyricLine>, translationText: String?): List<LyricLine> {
        if (translationText.isNullOrBlank() || lines.isEmpty()) return lines
        val tr = parseLrcText(translationText).filter { it.text.isNotBlank() }
        if (tr.isEmpty()) return lines
        val byTime = tr.associateBy { it.timeMs }
        val indexed = if (tr.size == lines.size) tr else emptyList()

        return lines.mapIndexed { i, line ->
            if (!line.translation.isNullOrBlank()) return@mapIndexed line
            val exact = byTime[line.timeMs]
            val near = exact ?: tr.minByOrNull { kotlin.math.abs(it.timeMs - line.timeMs) }
                ?.takeIf { kotlin.math.abs(it.timeMs - line.timeMs) <= 500L }
            val fallback = indexed.getOrNull(i)
            val value = exact?.text ?: near?.text ?: fallback?.text
            if (value.isNullOrBlank()) line else line.copy(translation = value)
        }
    }

    /** آیا فایل ترجمه برای این آهنگ وجود دارد؟ */
    fun hasTranslationFile(trackPath: String, exists: (String) -> Boolean): Boolean =
        exists(translationPath(trackPath))

    /** آیا فایل متن ترانه (LRC یا TXT) کنار فایل صوتی وجود دارد؟ */
    fun hasLyricsFile(trackPath: String): Boolean {
        val base = trackPath.substringBeforeLast(".")
        return File("$base.lrc").exists() || File("$base.txt").exists()
    }

    /**
     * ساخت فایل LRC جدید برای یه ترک
     */
    fun createLrcForTrack(trackPath: String): String {
        val baseName = trackPath.substringBeforeLast(".")
        return "$baseName.lrc"
    }

    /**
     * پارس متن LRC به خطوط همگام‌سازی‌شده.
     * برچسب‌های متعدد زمانی در یک خط ([00:01.00][00:12.00]...) پشتیبانی می‌شوند و
     * متادیتای [ar:..] / [ti:..] / [length:..] نادیده گرفته می‌شوند.
     */
    fun parseLrcText(text: String): List<LyricLine> {
        if (text.isBlank()) return emptyList()
        val timeTag = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?](.*)""")
        val metaOnly = Regex("""^\[[a-zA-Z#+]{1,8}:.*]$""")
        val result = mutableListOf<LyricLine>()

        for (rawLine in text.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (metaOnly.matches(line)) continue

            val match = timeTag.find(line) ?: continue
            val minutes = match.groupValues[1].toLongOrNull() ?: continue
            val seconds = match.groupValues[2].toLongOrNull() ?: continue
            val fraction = match.groupValues[3]
            val ms = when (fraction.length) {
                0 -> 0L
                1 -> fraction.toLong() * 100L
                2 -> fraction.toLong() * 10L
                else -> fraction.take(3).toLong()
            }
            val timeMs = minutes * 60_000 + seconds * 1_000 + ms
            val body = match.groupValues[4].trim()
            if (body.isNotBlank()) {
                result.add(LyricLine(timeMs = timeMs, text = body, synced = true))
            }
        }
        return result.sortedBy { it.timeMs }
    }

    /** تشخیص اینکه متن فعلی فرمت LRC (حداقل یک برچسب زمانی معتبر) دارد. */
    fun looksLikeLrc(text: String): Boolean = parseLrcText(text).isNotEmpty()

    /**
     * پارس کردن متن ساده به خطوط لیریک
     */
    fun parsePlainText(text: String): List<LyricLine> {
        return text.lines()
            .filter { it.isNotBlank() }
            .map { LyricLine(text = it.trim()) }
    }
}
