package com.tranik.app.data

import com.tranik.app.data.repository.CoverSearchRepository
import com.tranik.app.data.repository.LyricsRepository
import com.tranik.app.data.model.LyricLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * پوشش تستی ذخیره‌ی ترجمه و مسیر کاور — منطقی که روی دستگاه قابل بررسی نبود
 * و قبلاً هیچ تستی نداشت.
 */
class TranslationStorageTest {

    private val repo = LyricsRepository()
    private val covers = CoverSearchRepository()

    // ──────────── مسیر فایل کمکی ────────────

    @Test
    fun `translation path uses tr-lrc sidecar next to the track`() {
        assertEquals(
            "/music/song.tr.lrc",
            repo.translationPath("/music/song.mp3")
        )
    }

    @Test
    fun `translation path keeps dots inside the folder name`() {
        assertEquals(
            "/music/vol.2/track.tr.lrc",
            repo.translationPath("/music/vol.2/track.mp3")
        )
    }

    // ──────────── ساخت متن فایل ترجمه ────────────

    @Test
    fun `buildTranslationContent keeps only translated lines and their timestamps`() {
        val lines = listOf(
            LyricLine(timeMs = 1_500, text = "hello", synced = true, translation = "سلام"),
            LyricLine(timeMs = 4_000, text = "world", synced = true, translation = null),
            LyricLine(timeMs = 65_430, text = "bye", synced = true, translation = "خداحافظ")
        )

        val content = repo.buildTranslationContent(lines)

        assertEquals("[00:01.50]سلام\n[01:05.43]خداحافظ", content)
    }

    @Test
    fun `buildTranslationContent is empty when nothing was translated`() {
        val lines = listOf(LyricLine(timeMs = 1_000, text = "only original", synced = true))
        assertTrue(repo.buildTranslationContent(lines).isEmpty())
    }

    // ──────────── چسباندن ترجمه به خطوط ────────────

    @Test
    fun `mergeTranslations matches by exact timestamp`() {
        val lines = listOf(
            LyricLine(timeMs = 0, text = "one", synced = true),
            LyricLine(timeMs = 10_000, text = "two", synced = true)
        )
        val sidecar = "[00:00.00]یک\n[00:10.00]دو\n"

        val merged = repo.mergeTranslations(lines, sidecar)

        assertEquals("یک", merged[0].translation)
        assertEquals("دو", merged[1].translation)
    }

    @Test
    fun `mergeTranslations falls back to nearest timestamp within half a second`() {
        val lines = listOf(LyricLine(timeMs = 10_000, text = "two", synced = true))
        val sidecar = "[00:10.30]دو\n"

        val merged = repo.mergeTranslations(lines, sidecar)

        assertEquals("دو", merged.single().translation)
    }

    @Test
    fun `mergeTranslations ignores far timestamps when line counts differ`() {
        val lines = listOf(
            LyricLine(timeMs = 0, text = "one", synced = true),
            LyricLine(timeMs = 10_000, text = "two", synced = true)
        )
        // یک خط ترجمه در ۴۰ ثانیه: با هیچ‌کدام نزدیک نیست و تعداد هم برابر نیست
        val merged = repo.mergeTranslations(lines, "[00:40.00]دور\n")

        assertNull(merged[0].translation)
        assertNull(merged[1].translation)
    }

    @Test
    fun `mergeTranslations uses line order when counts match exactly`() {
        val lines = listOf(
            LyricLine(timeMs = 10_000, text = "one", synced = true),
            LyricLine(timeMs = 20_000, text = "two", synced = true)
        )
        // زمان‌ها خیلی دورند، ولی تعداد خطوط برابر است → تطبیق ترتیبی
        val merged = repo.mergeTranslations(lines, "[01:00.00]یک\n[02:00.00]دو\n")

        assertEquals("یک", merged[0].translation)
        assertEquals("دو", merged[1].translation)
    }

    @Test
    fun `mergeTranslations keeps an existing translation untouched`() {
        val lines = listOf(LyricLine(timeMs = 0, text = "one", synced = true, translation = "از قبل"))
        val sidecar = "[00:00.00]جایگزین\n"

        val merged = repo.mergeTranslations(lines, sidecar)

        assertEquals("از قبل", merged.single().translation)
    }

    @Test
    fun `mergeTranslations returns original lines when sidecar is blank`() {
        val lines = listOf(LyricLine(timeMs = 0, text = "one", synced = true))

        assertNull(repo.mergeTranslations(lines, null).single().translation)
        assertNull(repo.mergeTranslations(lines, "   ").single().translation)
        // برچسب زمانی نامعتبر: چیزی پارس نمی‌شود و خطوط دست‌نخورده می‌مانند
        assertTrue(repo.mergeTranslations(lines, "[xx:yy]x").single().translation == null)
    }

    // ──────────── ارتقای آدرس کاور ────────────

    @Test
    fun `highResolutionUrl upgrades itunes artwork size`() {
        val url = "https://is1-ssl.mzstatic.com/image/thumb/XYZ/100x100bb.jpg"
        assertEquals(
            "https://is1-ssl.mzstatic.com/image/thumb/XYZ/600x600bb.jpg",
            covers.highResolutionUrl(url)
        )
    }

    @Test
    fun `highResolutionUrl leaves unrelated urls unchanged`() {
        val url = "https://example.com/cover.jpg"
        assertEquals(url, covers.highResolutionUrl(url))
    }

    @Test
    fun `search rejects blank term without hitting the network`() {
        // در JVM شبکه صدا زده نمی‌شود چون ورودی خالی است
        val failure = kotlinx.coroutines.runBlocking { covers.search("   ") }.exceptionOrNull()
        assertTrue(failure != null)
    }
}
