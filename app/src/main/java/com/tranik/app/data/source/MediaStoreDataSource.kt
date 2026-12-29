package com.tranik.app.data.source

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.tranik.app.data.model.Folder
import com.tranik.app.data.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaStoreDataSource @Inject constructor(
    @ApplicationContext private val context: Context
) {

    companion object {
        /** حداقل مدت آهنگ برای رد کردن رینگتون و صداهای کوتاه (۱۰ ثانیه). */
        private const val MIN_DURATION_MS = 10_000L

        /** مدت اعتبار کش نتیجه‌ی کوئری MediaStore. */
        private const val CACHE_TTL_MS = 30_000L
    }

    // کش موقت تا از چند بار اسکن پیاپی در یک نشست جلوگیری شود
    private var cachedTracks: List<Track>? = null
    private var cacheTime: Long = 0L

    /**
     * خواندن تمام فایل‌های صوتی از MediaStore.
     *
     * ستون `GENRE` تنها از API 30 در جدول audio در دسترس است؛ چون minSdk این پروژه ۲۶ است،
     * این ستون مشروط به projection اضافه می‌شود و مقدارخوانی همه‌ی ستون‌ها ایمن انجام می‌شود.
     */
    fun getAllTracks(forceRefresh: Boolean = false): List<Track> {
        val now = System.currentTimeMillis()
        val cached = cachedTracks
        if (!forceRefresh && cached != null && now - cacheTime < CACHE_TTL_MS) {
            return cached
        }

        val tracks = mutableListOf<Track>()
        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATE_MODIFIED
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projection += "genre"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection += "album_artist"
            projection += "track"
            projection += "year"
        }

        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        try {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection.toTypedArray(),
                "${MediaStore.Audio.Media.IS_MUSIC} != 0",
                null,
                sortOrder
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val duration = cursor.longOr0(MediaStore.Audio.Media.DURATION)
                    val filePath = cursor.stringOrNull(MediaStore.Audio.Media.DATA) ?: continue

                    // فقط فایل‌هایی که حداقل ۱۰ ثانیه هستن (فیلتر رینگتون و صداهای کوتاه)
                    if (duration < MIN_DURATION_MS) continue

                    val id = cursor.longOr0(MediaStore.Audio.Media._ID)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id
                    ).toString()

                    val folderPath = filePath.substringBeforeLast("/")

                    tracks.add(
                        Track(
                            id = id,
                            title = cursor.stringOrNull(MediaStore.Audio.Media.TITLE)
                                ?: filePath.substringAfterLast("/"),
                            artist = cursor.stringOrNull(MediaStore.Audio.Media.ARTIST) ?: "نامشخص",
                            album = cursor.stringOrNull(MediaStore.Audio.Media.ALBUM) ?: "نامشخص",
                            albumArtist = cursor.stringOrNull("album_artist") ?: "",
                            year = cursor.stringOrNull("year") ?: "",
                            trackNumber = cursor.intOr0("track"),
                            genre = cursor.stringOrNull("genre") ?: "",
                            durationMs = duration,
                            contentUri = contentUri,
                            filePath = filePath,
                            folderPath = folderPath,
                            size = cursor.longOr0(MediaStore.Audio.Media.SIZE),
                            albumId = cursor.longOr0(MediaStore.Audio.Media.ALBUM_ID),
                            dateAdded = cursor.longOr0(MediaStore.Audio.Media.DATE_ADDED),
                            dateModified = cursor.longOr0(MediaStore.Audio.Media.DATE_MODIFIED)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // کوئری ناموفق → لیست خالی برمی‌گردد و کش قبلی باطل می‌شود
            cachedTracks = null
            return emptyList()
        }

        cachedTracks = tracks
        cacheTime = now
        return tracks
    }

    /** باطل کردن کش (بعد از اسکن دستی یا تغییر فایل‌ها). */
    fun invalidateCache() {
        cachedTracks = null
        cacheTime = 0L
    }

    /**
     * گرفتن فایل‌های یک فولدر خاص (بدون اسکن مجدد)
     */
    fun getTracksByFolder(folderPath: String): List<Track> {
        return getAllTracks().filter { it.folderPath == folderPath }
    }

    /**
     * اسکن تمام فولدرهایی که فایل صوتی دارن (بدون اسکن مجدد)
     */
    fun getAllFolders(): List<Folder> {
        val tracks = getAllTracks()
        return tracks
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
    }

    /**
     * جستجو در آهنگ‌ها (روی نتیجه‌ی کش‌شده)
     */
    fun searchTracks(query: String): List<Track> {
        if (query.isBlank()) return emptyList()
        val q = query.lowercase()
        return getAllTracks().filter { track ->
            track.title.lowercase().contains(q) ||
                track.artist.lowercase().contains(q) ||
                track.album.lowercase().contains(q)
        }
    }

    /**
     * آدرس کاور آلبوم
     */
    fun getAlbumArtUri(albumId: Long): Uri {
        return ContentUris.withAppendedId(
            Uri.parse("content://media/external/audio/albumart"),
            albumId
        )
    }
}

// ══════════════════════════════════════════════════════════════
//  Helpers برای خواندن ایمن ستون‌ها (ستونِ نبودن = مقدار پیش‌فرض)
// ══════════════════════════════════════════════════════════════

private fun Cursor.columnIndexOf(name: String): Int = getColumnIndex(name)

private fun Cursor.stringOrNull(name: String): String? {
    val i = columnIndexOf(name)
    return if (i < 0 || isNull(i)) null else getString(i)
}

private fun Cursor.longOr0(name: String): Long {
    val i = columnIndexOf(name)
    return if (i < 0 || isNull(i)) 0L else getLong(i)
}

private fun Cursor.intOr0(name: String): Int {
    val i = columnIndexOf(name)
    return if (i < 0 || isNull(i)) 0 else getInt(i)
}
