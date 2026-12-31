package com.tranik.app.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.tranik.app.data.source.LanguageStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class AppSettings(
    val theme: String = "dark",
    val language: String = "fa",
    val autoSync: Boolean = true,
    val downloadCovers: Boolean = true,
    val playbackSpeed: Float = 1.0f,
    val volume: Float = 1.0f,
    val favorites: Set<String> = emptySet(),
    /** کلید اختیاری سرویس ترجمه (MyMemory)؛ با آن سهمیه‌ی بیشتر می‌شود. */
    val translateApiKey: String = "",
    /** سرویس ترجمه: "mymemory" یا "google". */
    val translateProvider: String = "mymemory",
    val scanFolders: Set<String> = emptySet()
)

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "taranik_settings")

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val AUTO_SYNC = booleanPreferencesKey("auto_sync")
        val DOWNLOAD_COVERS = booleanPreferencesKey("download_covers")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val SCAN_FOLDERS = stringSetPreferencesKey("scan_folders")
        val VOLUME = floatPreferencesKey("volume")
        val FAVORITES = stringSetPreferencesKey("favorites")
        val TRANSLATE_API_KEY = stringPreferencesKey("translate_api_key")
        val TRANSLATE_PROVIDER = stringPreferencesKey("translate_provider")
    }

    val settings: Flow<AppSettings> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences())
            else throw exception
        }
        .map { prefs ->
            AppSettings(
                theme = prefs[Keys.THEME] ?: "dark",
                language = LanguageStore.read(context),
                autoSync = prefs[Keys.AUTO_SYNC] ?: true,
                downloadCovers = prefs[Keys.DOWNLOAD_COVERS] ?: true,
                playbackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
                volume = prefs[Keys.VOLUME] ?: 1.0f,
                favorites = prefs[Keys.FAVORITES] ?: emptySet(),
                translateApiKey = prefs[Keys.TRANSLATE_API_KEY] ?: "",
                translateProvider = prefs[Keys.TRANSLATE_PROVIDER] ?: "mymemory",
                scanFolders = prefs[Keys.SCAN_FOLDERS] ?: emptySet()
            )
        }

    suspend fun saveTheme(theme: String) {
        context.dataStore.edit { it[Keys.THEME] = theme }
    }

    /** زبان در LanguageStore نگه داشته می‌شود (باید همگام در attachBaseContext خوانده شود). */
    suspend fun saveLanguage(lang: String) {
        LanguageStore.write(context, lang)
    }

    suspend fun saveAutoSync(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SYNC] = enabled }
    }

    suspend fun saveDownloadCovers(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DOWNLOAD_COVERS] = enabled }
    }

    suspend fun savePlaybackSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.PLAYBACK_SPEED] = speed }
    }

    suspend fun saveScanFolders(folders: Set<String>) {
        context.dataStore.edit { it[Keys.SCAN_FOLDERS] = folders }
    }

    suspend fun saveTranslateProvider(provider: String) {
        context.dataStore.edit { it[Keys.TRANSLATE_PROVIDER] = provider }
    }

    suspend fun saveTranslateApiKey(key: String) {
        context.dataStore.edit { prefs ->
            if (key.isBlank()) prefs.remove(Keys.TRANSLATE_API_KEY) else prefs[Keys.TRANSLATE_API_KEY] = key.trim()
        }
    }

    suspend fun saveVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        context.dataStore.edit { it[Keys.VOLUME] = clamped }
    }

    /**
     * افزودن/حذف یک آهنگ از علاقه‌مندی‌ها. شناسه به‌صورت رشته ذخیره می‌شود
     * چون DataStore فقط مجموعه‌ی رشته دارد و شناسه‌ها پایدارند (MediaStore id).
     */
    suspend fun setFavorite(trackId: Long, favorite: Boolean): Set<String> {
        var updated: Set<String> = emptySet()
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.FAVORITES] ?: emptySet()).toMutableSet()
            if (favorite) current.add(trackId.toString()) else current.remove(trackId.toString())
            prefs[Keys.FAVORITES] = current
            updated = current.toSet()
        }
        return updated
    }
}
