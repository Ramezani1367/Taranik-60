package com.tranik.app.ui.viewmodel

import android.content.Context
import com.tranik.app.BuildConfig
import com.tranik.app.data.backup.BackupManager
import com.tranik.app.data.repository.TrackRepository
import com.tranik.app.ui.viewmodel.BaseViewModel
import androidx.lifecycle.viewModelScope
import com.tranik.app.data.repository.AppSettings
import com.tranik.app.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsState(
    val theme: String = "dark",
    val language: String = "fa",
    val autoSync: Boolean = true,
    val downloadCovers: Boolean = true,
    val cacheSize: String = "محاسبه...",
    val versionName: String = BuildConfig.VERSION_NAME,
    val isLoaded: Boolean = false,
    val scanFolders: Set<String> = emptySet(),
    val availableFolders: List<Pair<String, Int>> = emptyList(),
    val isLoadingFolders: Boolean = false,
    val backupFiles: List<String> = emptyList(),
    val isBusy: Boolean = false,
    val message: String? = null,
    val error: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val backupManager: BackupManager,
    private val trackRepository: TrackRepository,
    @ApplicationContext private val context: Context
) : BaseViewModel() {

    private val _state = MutableStateFlow(SettingsState())
    val state = _state.asStateFlow()

    init {
        // محاسبه‌ی اندازه‌ی کش هنگام ورود به صفحه (قبلاً هرگز صدا زده نمی‌شد)
        calculateCacheSize(context)
        refreshBackups()

        // لود تنظیمات ذخیره‌شده
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _state.update {
                    it.copy(
                        theme = settings.theme,
                        language = settings.language,
                        autoSync = settings.autoSync,
                        downloadCovers = settings.downloadCovers,
                        scanFolders = settings.scanFolders,
                        isLoaded = true
                    )
                }
            }
        }
    }

    fun setTheme(theme: String) {
        _state.update { it.copy(theme = theme) }
        viewModelScope.launch { settingsRepository.saveTheme(theme) }
    }

    fun setLanguage(lang: String) {
        _state.update { it.copy(language = lang) }
        viewModelScope.launch { settingsRepository.saveLanguage(lang) }
    }

    fun setAutoSync(enabled: Boolean) {
        _state.update { it.copy(autoSync = enabled) }
        viewModelScope.launch { settingsRepository.saveAutoSync(enabled) }
    }

    fun setDownloadCovers(enabled: Boolean) {
        _state.update { it.copy(downloadCovers = enabled) }
        viewModelScope.launch { settingsRepository.saveDownloadCovers(enabled) }
    }

    fun clearCache(context: Context) {
        viewModelScope.launch {
            try {
                val cacheDir = context.cacheDir
                cacheDir.walkTopDown().filter { it.isFile }.forEach { it.delete() }
                _state.update { it.copy(cacheSize = "0 KB") }
            } catch (e: Exception) {
                _state.update { it.copy(cacheSize = "خطا") }
            }
        }
    }

    fun calculateCacheSize(context: Context) {
        viewModelScope.launch {
            try {
                val size = context.cacheDir.walkTopDown()
                    .filter { it.isFile }.sumOf { it.length() }
                _state.update { it.copy(cacheSize = formatCacheSize(size)) }
            } catch (e: Exception) {
                _state.update { it.copy(cacheSize = "نامشخص") }
            }
        }
    }

    private fun formatCacheSize(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        else -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
    }

    // ==================== بکاپ و بازیابی ====================

    /** لیست فایل‌های بکاپ موجود (روی نخ IO، چون نیاز به خواندن پوشه دارد). */
    fun refreshBackups() {
        viewModelScope.launch(Dispatchers.IO) {
            val files = backupManager.getBackupFiles().map { it.absolutePath }
            _state.update { it.copy(backupFiles = files) }
        }
    }

    fun createBackup() {
        if (_state.value.isBusy) return
        _state.update { it.copy(isBusy = true, error = null, message = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val result = backupManager.createBackup()
            _state.update {
                it.copy(
                    isBusy = false,
                    message = result.getOrNull()?.let { path -> "بکاپ ساخته شد:\n$path" },
                    error = result.exceptionOrNull()?.message
                )
            }
            refreshBackups()
        }
    }

    fun restoreBackup(path: String) {
        if (_state.value.isBusy) return
        _state.update { it.copy(isBusy = true, error = null, message = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val result = backupManager.restoreBackup(path)
            _state.update {
                it.copy(
                    isBusy = false,
                    message = result.getOrNull(),
                    error = result.exceptionOrNull()?.message
                )
            }
            // تنظیمات بازیابی‌شده خودکار در init (که Flow تنظیمات را collect می‌کند)
            // روی state منعکس می‌شوند؛ نیازی به collect دوم نیست.
        }
    }

    fun deleteBackup(path: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = backupManager.deleteBackup(java.io.File(path))
            _state.update {
                it.copy(
                    message = if (ok) "بکاپ حذف شد" else null,
                    error = if (ok) null else "حذف بکاپ ناموفق بود"
                )
            }
            refreshBackups()
        }
    }

    // ==================== پوشه‌های اسکن ====================

    /** لیست پوشه‌هایی که در MediaStore آهنگ دارند (برای انتخاب کاربر). */
    fun loadScanFolderOptions() {
        if (_state.value.isLoadingFolders) return
        _state.update { it.copy(isLoadingFolders = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val folders = try {
                trackRepository.getAllFolders()
                    .map { it.path to it.trackCount }
            } catch (e: Exception) {
                _state.update { it.copy(isLoadingFolders = false, error = e.message ?: "خطا در خواندن پوشه‌ها") }
                return@launch
            }
            _state.update { it.copy(availableFolders = folders, isLoadingFolders = false) }
        }
    }

    fun toggleScanFolder(path: String, enabled: Boolean) {
        val current = _state.value.scanFolders.toMutableSet()
        if (enabled) current.add(path) else current.remove(path)
        _state.update { it.copy(scanFolders = current) }
        viewModelScope.launch { settingsRepository.saveScanFolders(current) }
    }

    /** بازنشانی به «همه‌ی پوشه‌ها» و اسکن دوباره‌ی کتابخانه. */
    fun clearScanFolders() {
        _state.update { it.copy(scanFolders = emptySet()) }
        viewModelScope.launch {
            settingsRepository.saveScanFolders(emptySet())
            // کتابخانه باید دوباره از MediaStore خوانده شود
            trackRepository.invalidateCache()
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null, error = null) }
}
