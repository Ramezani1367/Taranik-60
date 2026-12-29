package com.tranik.app.data.repository

import org.junit.Assert.*
import org.junit.Test

class Id3TagRepositoryTest {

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
    fun `writeTags returns failure for non-existent file`() {
        val repo = Id3TagRepository()
        val result = repo.writeTags("/non/existent/file.mp3", mapOf("title" to "Test"))
        assertTrue(result.isFailure)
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
