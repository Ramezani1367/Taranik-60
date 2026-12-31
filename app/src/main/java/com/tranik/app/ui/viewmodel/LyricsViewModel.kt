package com.tranik.app.ui.viewmodel

import com.tranik.app.ui.viewmodel.BaseViewModel
import androidx.lifecycle.viewModelScope
import com.tranik.app.data.model.LyricLine
import com.tranik.app.data.model.Track
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import com.tranik.app.data.repository.LyricsRepository
import com.tranik.app.data.util.MediaWriteGateway
import com.tranik.app.data.util.MediaWriteResult
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LyricsState(
    val track: Track? = null,
    val lyricsText: String = "",
    val isLrcFormat: Boolean = false,
    val isSaving: Boolean = false,
    val saveResult: String? = null,
    val error: String? = null,
    val pendingConsent: IntentSender? = null,
    val pendingSettings: Intent? = null,
    /** پیام منبع ورودی (کلیپ‌بورد/فایل). */
    val sourceNote: String? = null
)

@HiltViewModel
class LyricsViewModel @Inject constructor(
    private val lyricsRepository: LyricsRepository,
    private val gateway: MediaWriteGateway,
    @ApplicationContext private val context: Context
) : BaseViewModel() {

    private val _state = MutableStateFlow(LyricsState())
    val state = _state.asStateFlow()

    fun loadTrack(track: Track) {
        _state.update { it.copy(track = track, saveResult = null, error = null) }

        viewModelScope.launch(Dispatchers.IO) {
            // پیدا کردن فایل لیریک متناظر
            val lrcPath = track.filePath.substringBeforeLast(".") + ".lrc"
            // فایل‌های .lrc/.txt در MediaStore ایندکس نمی‌شوند؛ gateway هم File API و هم
            // ContentResolver را امتحان می‌کند (خواندن از آی‌تم ایندکس‌شده).
            val lrcText = gateway.readTextFile(lrcPath)
            if (!lrcText.isNullOrBlank()) {
                _state.update { it.copy(lyricsText = lrcText.trimEnd(), isLrcFormat = true) }
            } else {
                val txtPath = track.filePath.substringBeforeLast(".") + ".txt"
                val text = gateway.readTextFile(txtPath).orEmpty()
                _state.update { it.copy(lyricsText = text, isLrcFormat = text.isNotBlank()) }
            }
        }
    }

    /**
     * چسباندن متن از کلیپ‌بورد. اگر برچسب زمانی داشت، خودکار حالت LRC روشن می‌شود.
     */
    fun pasteFromClipboard(text: String) {
        if (text.isBlank()) {
            _state.update { it.copy(sourceNote = "کلیپ‌بورد خالی بود.") }
            return
        }
        val looksLikeLrc = lyricsRepository.looksLikeLrc(text)
        _state.update {
            it.copy(
                lyricsText = text.trimEnd(),
                isLrcFormat = looksLikeLrc,
                saveResult = null,
                error = null,
                sourceNote = if (looksLikeLrc) "متن LRC چسبانده شد ✓ (برچسب زمانی پیدا شد)" else "متن ساده چسبانده شد ✓"
            )
        }
    }

    /** خواندن فایل .lrc یا .txt انتخاب‌شده از مدیر فایل. */
    fun loadFromFile(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val text = try {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            } catch (e: Exception) {
                null
            }
            if (text.isNullOrBlank()) {
                _state.update { it.copy(sourceNote = "فایل خوانده نشد — شاید فرمت یا دسترسی مشکل دارد.") }
                return@launch
            }
            pasteFromClipboard(text)
        }
    }

    fun clearSourceNote() {
        _state.update { it.copy(sourceNote = null) }
    }

    fun updateLyricsText(text: String) {
        _state.update { it.copy(lyricsText = text) }
    }

    fun setLrcFormat(isLrc: Boolean) {
        _state.update { it.copy(isLrcFormat = isLrc) }
    }

    fun clearLyrics() {
        _state.update { it.copy(lyricsText = "") }
    }

    fun saveLyrics() = saveInternal(retryAfterConsent = false)

    /** بعد از تایید دیالوگ اجازه‌ی ویرایش / دسترسی همه فایل‌ها */
    fun onConsentGranted() = saveInternal(retryAfterConsent = true)

    fun onConsentDenied() {
        _state.update {
            it.copy(
                isSaving = false,
                pendingConsent = null,
                pendingSettings = null,
                error = "بدون اجازه‌ی نوشتن، فایل ترانه ذخیره نشد. برای ویرایش فایل‌های ساخته‌شده‌ی برنامه‌های دیگر، دسترسی «مدیریت همه فایل‌ها» را از تنظیمات فعال کن."
            )
        }
    }

    fun consumePrompts() {
        _state.update { it.copy(pendingConsent = null, pendingSettings = null) }
    }

    private fun saveInternal(retryAfterConsent: Boolean) {
        val track = _state.value.track ?: return
        val text = _state.value.lyricsText
        val isLrc = _state.value.isLrcFormat

        _state.update { it.copy(isSaving = true, saveResult = null, error = null, pendingConsent = null, pendingSettings = null) }

        viewModelScope.launch(Dispatchers.IO) {
            val basePath = track.filePath.substringBeforeLast(".")
            val (path, content) = if (isLrc) {
                val parsed = lyricsRepository.parseLrcText(text)
                if (parsed.isEmpty()) {
                    _state.update {
                        it.copy(
                            isSaving = false,
                            error = "هیچ خط زمان‌دار پیدا نشد — برای فرمت LRC خطوط باید با برچسب [mm:ss.xx] شروع شوند، یا حالت «متن ساده» را انتخاب کن."
                        )
                    }
                    return@launch
                }
                "$basePath.lrc" to lyricsRepository.buildLrcContent(parsed)
            } else {
                "$basePath.txt" to text
            }

            when (val result = gateway.writeTextFile(path, content)) {
                is MediaWriteResult.Success -> _state.update {
                    it.copy(
                        isSaving = false,
                        saveResult = if (isLrc)
                            "فایل LRC ذخیره شد ✓ (${content.lines().count { l -> l.startsWith("[") }} خط)"
                        else "متن ترانه ذخیره شد ✓"
                    )
                }
                is MediaWriteResult.NeedsConsent -> _state.update {
                    it.copy(isSaving = false, pendingConsent = result.intentSender)
                }
                is MediaWriteResult.NeedsAllFilesAccess -> _state.update {
                    it.copy(isSaving = false, pendingSettings = result.settingsIntent)
                }
                is MediaWriteResult.Failed -> _state.update {
                    it.copy(
                        isSaving = false,
                        error = if (retryAfterConsent) "با وجود اجازه، فایل نوشته نشد: ${result.message}" else result.message
                    )
                }
            }
        }
    }

    /** خطوط فعلی برای صفحه‌ی همگام‌سازی (تایم‌استمپ‌های موجود حفظ می‌شوند). */
    fun getLinesForSync(): List<LyricLine> {
        val text = _state.value.lyricsText
        return if (_state.value.isLrcFormat) {
            lyricsRepository.parseLrcText(text).ifEmpty { lyricsRepository.parsePlainText(text) }
        } else {
            lyricsRepository.parsePlainText(text)
        }
    }

    fun clearSaveResult() {
        _state.update { it.copy(saveResult = null, error = null) }
    }
}
