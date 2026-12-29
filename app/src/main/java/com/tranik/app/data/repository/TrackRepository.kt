package com.tranik.app.data.repository

import android.net.Uri
import com.tranik.app.data.model.Folder
import com.tranik.app.data.model.Track
import com.tranik.app.data.source.MediaStoreDataSource
import com.tranik.app.data.util.TextQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TrackRepository @Inject constructor(
    private val mediaStoreDataSource: MediaStoreDataSource,
    private val lyricsRepository: LyricsRepository
) {

    private var cachedTracks: List<Track>? = null
    private var cachedFolders: List<Folder>? = null

    /**
     * خواندن آهنگ‌ها و تکمیل اطلاعات تکمیلی هر ترک:
     * - `hasLyric` : وجود فایل LRC/TXT کنار فایل صوتی
     * - `tagClean` : بررسی وضعیت تگ‌ها بر اساس متن عنوان/هنرمند/آلبوم
     */
    suspend fun getAllTracks(forceRefresh: Boolean = false): List<Track> {
        val cached = cachedTracks
        if (!forceRefresh && cached != null) return cached

        return withContext(Dispatchers.IO) {
            val raw = mediaStoreDataSource.getAllTracks(forceRefresh)
            val enriched = raw.map { it.withDerivedFlags() }
            cachedTracks = enriched
            enriched
        }
    }

    suspend fun getTracksByFolder(folderPath: String): List<Track> {
        val tracks = getAllTracks()
        return tracks.filter { it.folderPath == folderPath }
    }

    suspend fun getAllFolders(): List<Folder> {
        cachedFolders?.let { return it }
        return withContext(Dispatchers.IO) {
            // بر پایه‌ی همان نتیجه‌ی کش‌شده ساخته می‌شود تا MediaStore دوباره اسکن نشود
            val folders = getAllTracks()
                .groupBy { it.folderPath }
                .map { (path, tracksInFolder) ->
                    Folder(
                        path = path,
                        name = path.substringAfterLast("/"),
                        trackCount = tracksInFolder.size,
                        lastModified = tracksInFolder.maxOfOrNull { it.dateModified } ?: 0
                    )
                }
                .sortedByDescending { it.trackCount }
            cachedFolders = folders
            folders
        }
    }

    suspend fun searchTracks(query: String): List<Track> {
        val tracks = getAllTracks()
        if (query.isBlank()) return tracks
        val q = query.lowercase()
        return tracks.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q)
        }
    }

    suspend fun getTrackById(id: Long): Track? = getAllTracks().find { it.id == id }

    fun getAlbumArtUri(albumId: Long): Uri = mediaStoreDataSource.getAlbumArtUri(albumId)

    fun invalidateCache() {
        cachedTracks = null
        cachedFolders = null
        mediaStoreDataSource.invalidateCache()
    }

    /**
     * محاسبه‌ی پرچم‌های مشتق‌شده. فقط بررسی وجود فایل روی دیسک انجام می‌شود
     * (بدون باز کردن فایل‌ها) تا اسکن کتابخانه سریع بماند.
     */
    private fun Track.withDerivedFlags(): Track {
        val hasLyricFile = lyricsRepository.hasLyricsFile(filePath)
        val isTagClean = !TextQuality.isDirty(title, artist, album)
        if (hasLyric == hasLyricFile && tagClean == isTagClean) return this
        return copy(hasLyric = hasLyricFile, tagClean = isTagClean)
    }
}
