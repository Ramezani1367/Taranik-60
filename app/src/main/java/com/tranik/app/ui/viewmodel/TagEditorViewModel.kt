package com.tranik.app.ui.viewmodel

import com.tranik.app.ui.viewmodel.BaseViewModel
import androidx.lifecycle.viewModelScope
import com.tranik.app.data.model.DirtyTag
import com.tranik.app.data.model.Track
import android.content.Intent
import android.content.IntentSender
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.tranik.app.data.repository.CoverSearchRepository
import com.tranik.app.data.repository.Id3TagRepository
import com.tranik.app.data.repository.Mp3TagWriter
import com.tranik.app.data.repository.TagWriteOutcome
import com.tranik.app.data.repository.TrackRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TagEditorState(
    val track: Track? = null,
    val tagFields: Map<String, String> = emptyMap(),
    val dirtyTags: List<DirtyTag> = emptyList(),
    val isSaving: Boolean = false,
    val saveResult: String? = null,
    val error: String? = null,
    /** دیالوگ اجازه‌ی ویرایش سیستمی باید اجرا شود. */
    val pendingConsent: IntentSender? = null,
    /** صفحه‌ی تنظیمات «دسترسی به همه فایل‌ها» باید باز شود. */
    val pendingSettings: Intent? = null,
    // ── کاور آلبوم ──
    /** کاور فعلی/انتخاب‌شده (بایت). null یعنی کاور در فایل نیست. */
    val coverBytes: ByteArray? = null,
    val coverMimeType: String = "image/jpeg",
    /** کاربر کاور را حذف کرده — هنگام ذخیره فریم APIC پاک می‌شود. */
    val coverRemoved: Boolean = false,
    /** کاور عوض شده ولی هنوز روی فایل ننشسته. */
    val coverDirty: Boolean = false,
    val coverBusy: Boolean = false,
    val coverMessage: String? = null,
    /** نتایج جست‌وجوی آنلاین برای انتخاب. */
    val coverSuggestions: List<CoverSearchRepository.CoverHit> = emptyList()
)

@HiltViewModel
class TagEditorViewModel @Inject constructor(
    private val id3TagRepository: Id3TagRepository,
    private val trackRepository: TrackRepository,
    private val tagWriter: Mp3TagWriter,
    private val coverSearch: CoverSearchRepository,
    @ApplicationContext private val context: Context
) : BaseViewModel() {

    companion object {
        /** سقف ضلع کاور ذخیره‌شده در فریم APIC. */
        private const val MAX_COVER_SIDE = 800
    }

    private val _state = MutableStateFlow(TagEditorState())
    val state = _state.asStateFlow()

    fun loadTrack(track: Track) {
        _state.update { it.copy(track = track, isSaving = false, saveResult = null, error = null) }

        viewModelScope.launch(Dispatchers.IO) {
            // خواندن تگ‌های واقعی از فایل (روی نخ IO تا UI مسدود نشود)
            val tags = id3TagRepository.readTags(track.filePath)
            val dirtyTags = id3TagRepository.detectDirtyTags(tags)

            val cover = id3TagRepository.readCover(track.filePath)

            _state.update {
                it.copy(
                    tagFields = tags,
                    dirtyTags = dirtyTags,
                    coverBytes = cover?.first,
                    coverMimeType = cover?.second ?: "image/jpeg",
                    coverRemoved = false,
                    coverDirty = false,
                    coverMessage = null,
                    coverSuggestions = emptyList()
                )
            }
        }
    }

    fun updateField(key: String, value: String) {
        _state.update {
            it.copy(tagFields = it.tagFields.toMutableMap().apply { this[key] = value })
        }
    }

    fun cleanTag(key: String) {
        val dirty = _state.value.dirtyTags.find { it.key == key }
        if (dirty != null) {
            updateField(key, dirty.newValue)
            _state.update {
                it.copy(dirtyTags = it.dirtyTags.filter { d -> d.key != key })
            }
        }
    }

    fun ignoreTag(key: String) {
        _state.update {
            it.copy(dirtyTags = it.dirtyTags.filter { d -> d.key != key })
        }
    }

    // ═══════════════ کاور آلبوم ═══════════════

    /** انتخاب تصویر از گالری (URI از Photo Picker / GetContent). */
    fun setCoverFromUri(uri: Uri) {
        _state.update { it.copy(coverBusy = true, coverMessage = null) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (raw == null || raw.isEmpty()) {
                    _state.update { it.copy(coverBusy = false, coverMessage = "تصویر انتخاب‌شده خوانده نشد") }
                    return@launch
                }
                val scaled = scaleDown(raw, MAX_COVER_SIDE)
                _state.update {
                    it.copy(
                        coverBytes = scaled,
                        coverMimeType = "image/jpeg",
                        coverRemoved = false,
                        coverDirty = true,
                        coverBusy = false,
                        coverMessage = "کاور انتخاب شد ✓ — برای نشستن روی فایل، ذخیره را بزن"
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(coverBusy = false, coverMessage = e.message ?: "خواندن تصویر ناموفق بود") }
            }
        }
    }

    fun removeCover() {
        _state.update {
            it.copy(
                coverBytes = null,
                coverRemoved = true,
                coverDirty = true,
                coverMessage = "کاور حذف می‌شود — ذخیره را بزن"
            )
        }
    }

    /** جست‌وجوی کاور از iTunes (نام آهنگ + خواننده به‌عنوان پیش‌فرض). */
    fun searchCover(customTerm: String = "") {
        val track = _state.value.track ?: return
        val term = customTerm.ifBlank {
            listOf(track.displayArtist.takeIf { it != "نامشخص" }.orEmpty(), track.displayName)
                .filter { it.isNotBlank() }
                .joinToString(" ")
        }
        if (term.isBlank()) {
            _state.update { it.copy(coverMessage = "نام آهنگ یا خواننده را وارد کن تا کاور جست‌وجو شود") }
            return
        }
        _state.update { it.copy(coverBusy = true, coverMessage = null, coverSuggestions = emptyList()) }
        viewModelScope.launch(Dispatchers.IO) {
            coverSearch.search(term)
                .onSuccess { hits ->
                    _state.update { it.copy(coverBusy = false, coverSuggestions = hits, coverMessage = "${hits.size} کاور پیدا شد — یکی را انتخاب کن") }
                }
                .onFailure { error ->
                    _state.update { it.copy(coverBusy = false, coverMessage = error.message ?: "جست‌وجوی کاور ناموفق بود") }
                }
        }
    }

    /** استفاده از یکی از نتایج جست‌وجو. */
    fun useCoverSuggestion(artworkUrl: String) {
        _state.update { it.copy(coverBusy = true, coverMessage = null) }
        viewModelScope.launch(Dispatchers.IO) {
            coverSearch.fetchImage(coverSearch.highResolutionUrl(artworkUrl))
                .onSuccess { bytes ->
                    val scaled = scaleDown(bytes, MAX_COVER_SIDE)
                    _state.update {
                        it.copy(
                            coverBytes = scaled,
                            coverMimeType = "image/jpeg",
                            coverRemoved = false,
                            coverDirty = true,
                            coverBusy = false,
                            coverMessage = "کاور دانلود شد ✓ — ذخیره را بزن"
                        )
                    }
                }
                .onFailure { error ->
                    _state.update { it.copy(coverBusy = false, coverMessage = error.message ?: "دانلود کاور ناموفق بود") }
                }
        }
    }

    /**
     * کوچک‌کردن تصویر قبل از نوشتن در APIC: فایل MP3 با کاور ۴ مگابایتی
     * بی‌دلیل سنگین می‌شود. خروجی JPEG با حداکثر ضلع ۸۰۰ پیکسل.
     */
    private fun scaleDown(bytes: ByteArray, maxSide: Int): ByteArray {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return bytes

            var sample = 1
            while (bounds.outWidth / (sample * 2) >= maxSide) sample *= 2

            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return bytes
            val ratio = minOf(maxSide.toFloat() / decoded.width, maxSide.toFloat() / decoded.height).coerceAtMost(1f)
            val scaled = if (ratio < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    maxOf(1, (decoded.width * ratio).toInt()),
                    maxOf(1, (decoded.height * ratio).toInt()),
                    true
                )
            } else decoded

            val out = java.io.ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
            if (scaled !== decoded) decoded.recycle()
            scaled.recycle()
            val result = out.toByteArray()
            if (result.isEmpty()) bytes else result
        } catch (e: Exception) {
            bytes
        }
    }

    /**
     * بازگردانی: خواندن دوبارهٔ تگ‌ها و کاور از فایل و دور ریختن
     * همهٔ ویرایش‌های ذخیره‌نشده.
     */
    fun resetFields() {
        val track = _state.value.track ?: return
        loadTrack(track)
        _state.update { it.copy(saveResult = "تگ‌ها از فایل دوباره خوانده شد", error = null) }
    }

    fun saveID3() = saveInternal(retryAfterConsent = false)

    /** بعد از اینکه کاربر در دیالوگ سیستمی «اجازه‌ی ویرایش» را تایید کرد. */
    fun onConsentGranted() = saveInternal(retryAfterConsent = true)

    fun onConsentDenied() {
        _state.update {
            it.copy(
                pendingConsent = null,
                pendingSettings = null,
                isSaving = false,
                error = "بدون اجازه‌ی ویرایش، تغییرات روی فایل اصلی ذخیره نمی‌شود."
            )
        }
    }

    fun consumePrompts() {
        _state.update { it.copy(pendingConsent = null, pendingSettings = null) }
    }

    private fun saveInternal(retryAfterConsent: Boolean) {
        val track = _state.value.track ?: return
        val tags = _state.value.tagFields

        _state.update { it.copy(isSaving = true, saveResult = null, error = null, pendingConsent = null, pendingSettings = null) }

        viewModelScope.launch(Dispatchers.IO) {
            val cover = _state.value
            val outcome = tagWriter.write(
                filePath = track.filePath,
                tags = tags,
                coverBytes = if (cover.coverDirty && !cover.coverRemoved) cover.coverBytes else null,
                coverMimeType = cover.coverMimeType,
                clearCover = cover.coverDirty && cover.coverRemoved
            )
            when (outcome) {
                is TagWriteOutcome.Saved -> {
                    _state.update {
                        it.copy(
                            isSaving = false,
                            saveResult = outcome.message,
                            coverDirty = false,
                            coverRemoved = false,
                            coverMessage = null,
                            coverSuggestions = emptyList()
                        )
                    }
                    // کش + ایندکس MediaStore تا لیست کتابخانه هم با تگ جدید بخوانده شود
                    trackRepository.invalidateCache()
                }
                is TagWriteOutcome.NeedEditConsent -> _state.update {
                    it.copy(isSaving = false, pendingConsent = outcome.intentSender)
                }
                is TagWriteOutcome.NeedAllFilesAccess -> _state.update {
                    it.copy(isSaving = false, pendingSettings = outcome.settingsIntent)
                }
                is TagWriteOutcome.Error -> _state.update {
                    it.copy(
                        isSaving = false,
                        error = if (retryAfterConsent)
                            "با وجود اجازه‌ی ویرایش، فایل بازنویسی نشد: ${outcome.message}"
                        else outcome.message
                    )
                }
            }
        }
    }

    fun clearSaveResult() {
        _state.update { it.copy(saveResult = null, error = null) }
    }
}
