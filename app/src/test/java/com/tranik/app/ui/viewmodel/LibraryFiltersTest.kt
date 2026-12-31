package com.tranik.app.ui.viewmodel

import com.tranik.app.data.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * تست منطق فیلترهای کتابخانه (چیپ‌ها + جست‌وجو + ژانر).
 * این توابع مستقیماً روی داده کار می‌کنند و به Android نیاز ندارند.
 */
class LibraryFiltersTest {

    private fun track(
        id: Long,
        title: String = "t$id",
        artist: String = "a$id",
        album: String = "",
        genre: String = "",
        hasLyric: Boolean = false,
        tagClean: Boolean = true
    ) = Track(id = id, title = title, artist = artist, album = album, genre = genre, hasLyric = hasLyric, tagClean = tagClean)

    private val tracks = listOf(
        track(1, "شب", "علی", genre = "Pop", hasLyric = true),
        track(2, "باران", "رضا", genre = "سنتی", hasLyric = false, tagClean = false),
        track(3, "دل", "علی", genre = "pop", hasLyric = true, tagClean = true),
        track(4, "کوه", "سارا", genre = "", hasLyric = false)
    )

    private fun apply(
        query: String = "",
        filter: LibraryFilter = LibraryFilter.ALL,
        genre: String? = null,
        favorites: Set<String> = emptySet(),
        translated: Set<Long> = emptySet()
    ) = LibraryFilters.apply(query, filter, genre, tracks, favorites, translated).map { it.id }

    @Test
    fun `all filter returns every track`() {
        assertEquals(listOf(1L, 2L, 3L, 4L), apply())
    }

    @Test
    fun `has lyrics and no lyrics are complements`() {
        val withLyrics = apply(filter = LibraryFilter.HAS_LYRICS)
        val without = apply(filter = LibraryFilter.NO_LYRICS)
        assertEquals(listOf(1L, 3L), withLyrics)
        assertEquals(listOf(2L, 4L), without)
        assertTrue(withLyrics.intersect(without.toSet()).isEmpty())
    }

    @Test
    fun `dirty filter keeps only unclean tags`() {
        assertEquals(listOf(2L), apply(filter = LibraryFilter.DIRTY))
    }

    @Test
    fun `favorites filter compares track id as string`() {
        assertEquals(listOf(1L, 4L), apply(filter = LibraryFilter.FAVORITES, favorites = setOf("1", "4")))
    }

    @Test
    fun `translated filter uses the sidecar id set`() {
        assertEquals(listOf(3L), apply(filter = LibraryFilter.TRANSLATED, translated = setOf(3L)))
    }

    @Test
    fun `genre filter ignores case and surrounding spaces`() {
        assertEquals(listOf(1L, 3L), apply(genre = "POP"))
        assertEquals(listOf(1L, 3L), apply(genre = " pop "))
        assertEquals(listOf(2L), apply(genre = "سنتی"))
    }

    @Test
    fun `search matches title artist and album`() {
        assertEquals(listOf(1L, 3L), apply(query = "علی"))
        assertEquals(listOf(2L), apply(query = "باران"))
    }

    @Test
    fun `filters stack with genre and search`() {
        assertEquals(listOf(3L), apply(query = "دل", filter = LibraryFilter.HAS_LYRICS, genre = "Pop"))
        assertTrue(apply(query = "ناموجود", filter = LibraryFilter.ALL).isEmpty())
    }

    @Test
    fun `library state exposes real counts`() {
        val state = LibraryState(tracks = tracks, translatedIds = setOf(2L), favoriteIds = setOf("1"))
        assertEquals(4, state.trackCount)
        assertEquals(2, state.lyricsCount)
        assertEquals(1, state.translatedCount)
        assertEquals(1, state.dirtyCount)
        assertEquals(1, state.favoriteCount)
        assertEquals(listOf("Pop", "سنتی", "pop"), state.genres)
    }
}
