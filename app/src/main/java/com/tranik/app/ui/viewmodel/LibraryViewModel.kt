package com.tranik.app.ui.viewmodel

import com.tranik.app.ui.viewmodel.BaseViewModel
import androidx.lifecycle.viewModelScope
import com.tranik.app.data.model.Folder
import com.tranik.app.data.model.Track
import com.tranik.app.data.repository.LyricsRepository
import com.tranik.app.data.repository.SettingsRepository
import com.tranik.app.data.repository.TrackRepository
import com.tranik.app.data.util.MediaWriteGateway
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** فیلترهای نوار کتابخانه (چیپ‌های بالای لیست). */
enum class LibraryFilter { ALL, HAS_LYRICS, NO_LYRICS, TRANSLATED, DIRTY, FAVORITES }

data class LibraryState(
    val folders: List<Folder> = emptyList(),
    val tracks: List<Track> = emptyList(),
    val filteredTracks: List<Track> = emptyList(),
    val activeFolderPath: String = "",
    val searchQuery: String = "",
    val activeFilter: LibraryFilter = LibraryFilter.ALL,
    /** ژانر انتخاب‌شده از چیپ‌های ژانر؛ null یعنی همه. */
    val activeGenre: String? = null,
    val favoriteIds: Set<String> = emptySet(),
    /** شناسه‌ی آهنگ‌هایی که فایل ترجمه (.tr.lrc) دارند. */
    val translatedIds: Set<Long> = emptySet(),
    val isLoading: Boolean = true,
    val error: String? = null
) {
    val trackCount: Int get() = tracks.size
    val lyricsCount: Int get() = tracks.count { it.hasLyric }
    val translatedCount: Int get() = translatedIds.size
    val dirtyCount: Int get() = tracks.count { !it.tagClean }
    val favoriteCount: Int get() = tracks.count { it.id.toString() in favoriteIds }

    /** ژانرهای موجود (بدون تکرار و خالی)، برای چیپ‌های ژانر. */
    val genres: List<String>
        get() = tracks.map { it.genre.trim() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(8)
            .map { it.key }
}

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val trackRepository: TrackRepository,
    private val settingsRepository: SettingsRepository,
    private val lyricsRepository: LyricsRepository,
    private val gateway: MediaWriteGateway
) : BaseViewModel() {

    private val _state = MutableStateFlow(LibraryState())
    val state = _state.asStateFlow()

    // خطاها از طریق BaseViewModel.globalError منتشر می‌شوند
    init {
        loadFoldersAndTracks()
        observeFavorites()
    }

    /** علاقه‌مندی‌ها از DataStore می‌آیند و با هر تغییر تازه می‌شوند. */
    private fun observeFavorites() {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _state.update { it.copy(favoriteIds = settings.favorites) }
            }
        }
    }

    private fun loadFoldersAndTracks() {
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                // «پوشه‌های اسکن» اگر تنظیم شده باشند، نتیجه را محدود می‌کنند
                val allowed = settingsRepository.settings.first().scanFolders
                val allFolders = trackRepository.getAllFolders()
                val folders = if (allowed.isEmpty()) {
                    allFolders
                } else {
                    allFolders.filter { f -> allowed.any { f.path == it || f.path.startsWith("$it/") } }
                }
                val firstFolder = folders.firstOrNull()
                val tracks = if (firstFolder != null) {
                    trackRepository.getTracksByFolder(firstFolder.path)
                } else emptyList()

                _state.update {
                    it.copy(
                        folders = folders,
                        tracks = tracks,
                        filteredTracks = applyFilters(it.searchQuery, it.activeFilter, it.activeGenre, tracks, it.favoriteIds, it.translatedIds),
                        activeFolderPath = firstFolder?.path ?: "",
                        isLoading = false
                    )
                }
                countTranslations(tracks)
            } catch (e: Exception) {
                val message = e.message ?: "خطا در بارگذاری کتابخانه"
                _state.update { it.copy(isLoading = false, error = message) }
                reportError(message)
            }
        }
    }

    /**
     * شمارش آهنگ‌های دارای ترجمه. فایل کمکی `.tr.lrc` فقط بررسی وجود می‌شود
     * (نه خواندن محتوا) و حداکثر ۶۰۰ فایل، تا ورود کتابخانه سریع بماند.
     */
    private fun countTranslations(tracks: List<Track>) {
        viewModelScope.launch(Dispatchers.IO) {
            val withLyrics = tracks.filter { it.hasLyric }.take(600)
            val ids = withLyrics.mapNotNull { track ->
                val path = lyricsRepository.translationPath(track.filePath)
                if (gateway.exists(path)) track.id else null
            }.toSet()
            _state.update { state ->
                val updated = state.copy(translatedIds = ids)
                updated.copy(
                    filteredTracks = applyFilters(
                        state.searchQuery, state.activeFilter, state.activeGenre,
                        state.tracks, state.favoriteIds, ids
                    )
                )
            }
        }
    }

    fun selectFolder(folderPath: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            try {
                val tracks = trackRepository.getTracksByFolder(folderPath)
                _state.update { state ->
                    state.copy(
                        activeFolderPath = folderPath,
                        tracks = tracks,
                        filteredTracks = applyFilters(
                            state.searchQuery, state.activeFilter, state.activeGenre,
                            tracks, state.favoriteIds, state.translatedIds
                        ),
                        isLoading = false
                    )
                }
                countTranslations(tracks)
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, error = e.message) }
            }
        }
    }

    fun search(query: String) = updateQuery(query, _state.value.activeFilter, _state.value.activeGenre)

    fun setFilter(filter: LibraryFilter) =
        updateQuery(_state.value.searchQuery, filter, _state.value.activeGenre)

    fun setGenre(genre: String?) =
        updateQuery(_state.value.searchQuery, _state.value.activeFilter, genre)

    private fun updateQuery(query: String, filter: LibraryFilter, genre: String?) {
        _state.update { state ->
            state.copy(
                searchQuery = query,
                activeFilter = filter,
                activeGenre = genre,
                filteredTracks = applyFilters(query, filter, genre, state.tracks, state.favoriteIds, state.translatedIds)
            )
        }
    }

    companion object {
        /** منطق فیلتر کتابخانه — بیرون از کلاس تست می‌شود ([LibraryFilters]). */
        internal fun applyFilters(
            query: String,
            filter: LibraryFilter,
            genre: String?,
            tracks: List<Track>,
            favoriteIds: Set<String>,
            translatedIds: Set<Long>
        ): List<Track> = LibraryFilters.apply(query, filter, genre, tracks, favoriteIds, translatedIds)
    }

    /** آیا این آهنگ فایل ترجمه ذخیره‌شده دارد؟ (badge ردیف لیست) */
    fun hasTranslation(track: Track): Boolean = track.id in _state.value.translatedIds

    fun refresh() {
        trackRepository.invalidateCache()
        loadFoldersAndTracks()
    }
}

/**
 * فیلترهای خالص کتابخانه (جست‌وجو + چیپ وضعیت + چیپ ژانر).
 * عمداً بدون وابستگی به Android نوشته شده تا در تست JVM پوشش داده شود.
 */
internal object LibraryFilters {

    fun apply(
        query: String,
        filter: LibraryFilter,
        genre: String?,
        tracks: List<Track>,
        favoriteIds: Set<String>,
        translatedIds: Set<Long>
    ): List<Track> {
        var result = tracks

        // هر دو طرف نرمال می‌شوند: چیپ ممکن است با فاصله اضافه بیاید
        val wantedGenre = genre?.trim()?.takeIf { it.isNotEmpty() }
        if (wantedGenre != null) {
            result = result.filter { it.genre.trim().equals(wantedGenre, ignoreCase = true) }
        }

        result = when (filter) {
            LibraryFilter.ALL -> result
            LibraryFilter.HAS_LYRICS -> result.filter { it.hasLyric }
            LibraryFilter.NO_LYRICS -> result.filter { !it.hasLyric }
            LibraryFilter.TRANSLATED -> result.filter { it.id in translatedIds }
            LibraryFilter.DIRTY -> result.filter { !it.tagClean }
            LibraryFilter.FAVORITES -> result.filter { it.id.toString() in favoriteIds }
        }

        if (query.isBlank()) return result
        val q = query.lowercase()
        return result.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q)
        }
    }
}
