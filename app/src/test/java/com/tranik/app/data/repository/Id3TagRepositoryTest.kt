package com.tranik.app.data.repository

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class Id3TagRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `readTags returns empty map for non-existent file`() {
        val repo = Id3TagRepository()
        val result = repo.readTags("/non/existent/file.mp3")
        assertTrue(result.isEmpty())
    }

    @Test
    fun `detectDirtyTags returns empty for non-existent file`() {
        val repo = Id3TagRepository()
        val result = repo.detectDirtyTags("/non/existent/file.mp3")
        assertTrue(result.isEmpty())
    }

    @Test
    fun `buildTaggedFile fails for a missing source file`() {
        val repo = Id3TagRepository()
        val result = repo.buildTaggedFile(
            "/non/existent/file.mp3",
            mapOf("title" to "Test"),
            java.io.File("/tmp/should-not-be-created.mp3")
        )
        assertTrue(result.isFailure)
    }

    @Test
    fun `readCover returns null for a missing file`() {
        val repo = Id3TagRepository()
        assertNull(repo.readCover("/non/existent/file.mp3"))
    }

    @Test
    fun `detectDirtyTags reports Persian field labels for known keys`() {
        val repo = Id3TagRepository()
        val dirty = repo.detectDirtyTags(
            mapOf(
                "title" to "آهنگ [HQ]",
                "artist" to "خواننده www.music.com"
            )
        )

        assertEquals(2, dirty.size)
        assertEquals("عنوان", dirty.first { it.key == "title" }.field)
        assertEquals("هنرمند", dirty.first { it.key == "artist" }.field)
    }

    @Test
    fun `detectDirtyTags ignores clean tags`() {
        val repo = Id3TagRepository()
        val dirty = repo.detectDirtyTags(
            mapOf("title" to "شب بارانی", "artist" to "استاد")
        )
        assertTrue(dirty.isEmpty())
    }

    @Test
    fun `detectDirtyTags never suggests an empty replacement`() {
        val repo = Id3TagRepository()
        val dirty = repo.detectDirtyTags(mapOf("title" to "[320kbps]"))
        assertTrue(dirty.isEmpty())
    }

    @Test
    fun `detectDirtyTags does not touch lyrics field`() {
        val repo = Id3TagRepository()
        val dirty = repo.detectDirtyTags(mapOf("lyrics" to "[00:01.00]خط با برچسب"))
        assertTrue(dirty.isEmpty())
    }

    @Test
    fun `supported keys cover the editor fields`() {
        assertTrue(Id3TagRepository.SUPPORTED_KEYS.containsAll(listOf("title", "artist", "album", "lyrics")))
    }
    // ──────────── کاور (APIC) روی فایل واقعی MP3 ────────────

    /**
     * یک فایل MP3 موقت با فریم‌های MPEG-1 Layer III سالم می‌سازد
     * (128kbps / 44.1kHz) تا مسیر نوشتن تگ و کاور واقعاً اجرا شود.
     */
    private fun writeMinimalMp3(file: java.io.File, frames: Int = 12) {
        val frameSize = 417
        val out = java.io.ByteArrayOutputStream()
        repeat(frames) {
            out.write(byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x00.toByte()))
            out.write(ByteArray(frameSize - 4))
        }
        file.writeBytes(out.toByteArray())
    }

    private val pngBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4)

    @Test
    fun `cover is embedded into the rewritten file and can be read back`() {
        val repo = Id3TagRepository()
        val source = tempFolder.newFile("song.mp3")
        val target = java.io.File(source.parentFile, "out.mp3")
        writeMinimalMp3(source)

        val result = repo.buildTaggedFile(
            filePath = source.absolutePath,
            tags = mapOf("title" to "شب بارانی", "artist" to "استاد"),
            outFile = target,
            coverBytes = pngBytes,
            coverMimeType = "image/png"
        )

        assertTrue("buildTaggedFile failed: ${result.exceptionOrNull()?.message}", result.isSuccess)
        val saved = result.getOrThrow()
        val tags = repo.readTags(saved.absolutePath)
        assertEquals("شب بارانی", tags["title"])
        assertEquals("استاد", tags["artist"])

        val cover = repo.readCover(saved.absolutePath)
        assertTrue("کاور روی فایل ننشت", cover != null)
        assertEquals("image/png", cover!!.second)
        assertArrayEquals(pngBytes, cover.first)
    }

    @Test
    fun `clearCover removes the embedded image`() {
        val repo = Id3TagRepository()
        val source = tempFolder.newFile("song2.mp3")
        val withCover = java.io.File(source.parentFile, "with-cover.mp3")
        val cleared = java.io.File(source.parentFile, "cleared.mp3")
        writeMinimalMp3(source)

        repo.buildTaggedFile(source.absolutePath, mapOf("title" to "x"), withCover, pngBytes, "image/png")
        assertTrue(repo.readCover(withCover.absolutePath) != null)

        val result = repo.buildTaggedFile(
            filePath = source.absolutePath,
            tags = mapOf("title" to "x"),
            outFile = cleared,
            clearCover = true
        )
        assertTrue(result.isSuccess)
        assertNull(repo.readCover(result.getOrThrow().absolutePath))
    }

    @Test
    fun `rewriting tags without touching cover keeps the existing image`() {
        val repo = Id3TagRepository()
        val source = tempFolder.newFile("song3.mp3")
        val withCover = java.io.File(source.parentFile, "keep-cover.mp3")
        val retagged = java.io.File(source.parentFile, "retagged.mp3")
        writeMinimalMp3(source)

        repo.buildTaggedFile(source.absolutePath, mapOf("title" to "a"), withCover, pngBytes, "image/png")

        val result = repo.buildTaggedFile(withCover.absolutePath, mapOf("title" to "b"), retagged)
        assertTrue(result.isSuccess)
        val cover = repo.readCover(result.getOrThrow().absolutePath)
        assertTrue("کاور قبلی باید حفظ می‌شد", cover != null)
        assertArrayEquals(pngBytes, cover!!.first)
    }
}

class DirtyTagTest {

    @Test
    fun `DirtyTag data class holds values`() {
        val tag = com.tranik.app.data.model.DirtyTag(
            field = "هنرمند",
            key = "artist",
            oldValue = "Ed Sheeran [www.fake.com]",
            newValue = "Ed Sheeran"
        )
        assertEquals("هنرمند", tag.field)
        assertEquals("artist", tag.key)
        assertEquals("Ed Sheeran [www.fake.com]", tag.oldValue)
        assertEquals("Ed Sheeran", tag.newValue)
    }

    @Test
    fun `DirtyTag copy works`() {
        val tag = com.tranik.app.data.model.DirtyTag(
            field = "Test", key = "test", oldValue = "old", newValue = "new"
        )
        val copied = tag.copy(newValue = "updated")
        assertEquals("updated", copied.newValue)
        assertEquals("old", copied.oldValue)
    }

}