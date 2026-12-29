package com.tranik.app.data.repository

import com.tranik.app.data.model.LyricLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LyricsRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val repo = LyricsRepository()

    // ──────────────── parseLrcText ────────────────

    @Test
    fun `parseLrcText reads hundredths timestamps`() {
        val text = """
            [00:12.34]خط اول
            [01:02.50]خط دوم
        """.trimIndent()

        val lines = repo.parseLrcText(text)

        assertEquals(2, lines.size)
        assertEquals(12_340L, lines[0].timeMs)
        assertEquals("خط اول", lines[0].text)
        assertEquals(62_500L, lines[1].timeMs)
        assertTrue(lines.all { it.synced })
    }

    @Test
    fun `parseLrcText supports three digit milliseconds`() {
        val lines = repo.parseLrcText("[00:05.123]سلام")
        assertEquals(1, lines.size)
        assertEquals(5_123L, lines[0].timeMs)
    }

    @Test
    fun `parseLrcText supports hour-less long minutes`() {
        val lines = repo.parseLrcText("[75:00.00]پایان")
        assertEquals(1, lines.size)
        assertEquals(75L * 60_000, lines[0].timeMs)
    }

    @Test
    fun `parseLrcText skips metadata tags and empty lines`() {
        val text = """
            [ar:هنرمند]
            [ti:عنوان]
            [length:03:20]

            [00:01.00]متن واقعی
        """.trimIndent()

        val lines = repo.parseLrcText(text)

        assertEquals(1, lines.size)
        assertEquals("متن واقعی", lines[0].text)
    }

    @Test
    fun `parseLrcText returns results sorted by time`() {
        val text = """
            [00:30.00]بعدی
            [00:10.00]اولی
        """.trimIndent()

        val lines = repo.parseLrcText(text)

        assertEquals(listOf(10_000L, 30_000L), lines.map { it.timeMs })
    }

    @Test
    fun `parseLrcText returns empty for plain text`() {
        assertTrue(repo.parseLrcText("این یک متن ساده است\nبدون برچسب زمانی").isEmpty())
    }

    @Test
    fun `looksLikeLrc detects lrc content`() {
        assertTrue(repo.looksLikeLrc("[00:01.00]متن"))
        assertFalse(repo.looksLikeLrc("فقط متن"))
    }

    // ──────────────── readLrcFile ────────────────

    @Test
    fun `readLrcFile reads an existing lrc file`() {
        val file = tempFolder.newFile("song.lrc")
        file.writeText("[00:01.00]سطر یک\n[00:02.00]سطر دو")

        val lines = repo.readLrcFile(file.absolutePath)

        assertEquals(2, lines.size)
        assertEquals("سطر یک", lines.first().text)
    }

    @Test
    fun `readLrcFile returns empty list for missing file`() {
        assertTrue(repo.readLrcFile("/non/existent/song.lrc").isEmpty())
    }

    // ──────────────── saveLrcFile ────────────────

    @Test
    fun `saveLrcFile writes only synced lines and round-trips timestamps`() {
        val target = File(tempFolder.root, "out.lrc")
        val lines = listOf(
            LyricLine(timeMs = 1_500, text = "همگام", synced = true),
            LyricLine(timeMs = -1, text = "بدون زمان"),
            LyricLine(timeMs = 9_000, text = "همگام دو", synced = true)
        )

        val result = repo.saveLrcFile(target.absolutePath, lines)

        assertTrue(result.isSuccess)
        val written = repo.readLrcFile(target.absolutePath)
        assertEquals(listOf("همگام", "همگام دو"), written.map { it.text })
        assertEquals(listOf(1_500L, 9_000L), written.map { it.timeMs })
    }

    @Test
    fun `saveLrcFile fails when nothing is synced`() {
        val target = File(tempFolder.root, "empty.lrc")
        val result = repo.saveLrcFile(target.absolutePath, listOf(LyricLine(text = "بدون زمان")))
        assertTrue(result.isFailure)
    }

    // ──────────────── plain text ────────────────

    @Test
    fun `parsePlainText keeps order and drops blanks`() {
        val lines = repo.parsePlainText("یک\n\n   \nدو")
        assertEquals(listOf("یک", "دو"), lines.map { it.text })
        assertTrue(lines.none { it.synced })
    }

    @Test
    fun `savePlainText writes file contents`() {
        val target = File(tempFolder.root, "lyrics.txt")
        val result = repo.savePlainText(target.absolutePath, "سلام دنیا")
        assertTrue(result.isSuccess)
        assertEquals("سلام دنیا", target.readText())
    }

    // ──────────────── findLrcForTrack ────────────────

    @Test
    fun `findLrcForTrack locates sibling lrc file`() {
        val mp3 = tempFolder.newFile("track.mp3")
        File(mp3.parent, "track.lrc").writeText("[00:01.00]x")

        val found = repo.findLrcForTrack(mp3.absolutePath)

        assertEquals("track.lrc", found?.substringAfterLast(File.separator))
    }

    @Test
    fun `findLrcForTrack returns null when no lyric file exists`() {
        val mp3 = tempFolder.newFile("lonely.mp3")
        assertTrue(repo.findLrcForTrack(mp3.absolutePath) == null)
    }

    @Test
    fun `hasLyricsFile sees both lrc and txt`() {
        val mp3 = tempFolder.newFile("two.mp3")
        assertFalse(repo.hasLyricsFile(mp3.absolutePath))

        File(mp3.parent, "two.txt").writeText("متن")
        assertTrue(repo.hasLyricsFile(mp3.absolutePath))
    }
}
