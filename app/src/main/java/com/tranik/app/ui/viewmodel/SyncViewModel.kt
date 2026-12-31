package com.tranik.app.ui.viewmodel

import com.tranik.app.ui.viewmodel.BaseViewModel
import androidx.lifecycle.viewModelScope
import com.tranik.app.data.model.LyricLine
import android.content.Intent
import android.content.IntentSender
import com.tranik.app.data.repository.LyricsRepository
import com.tranik.app.data.util.MediaWriteGateway
import com.tranik.app.data.util.MediaWriteResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SyncState(
    val lines: List<LyricLine> = emptyList(),
    val currentIndex: Int = 0,
    val progressText: String = "",
    val canUndo: Boolean = false,
    val isComplete: Boolean = false,
    val saveResult: String? = null,
    val error: String? = null,
    val pendingConsent: IntentSender? = null,
    val pendingSettings: Intent? = null
) {
    val syncedCount: Int get() = lines.count { it.synced }
    val totalCount: Int get() = lines.size
}

@HiltViewModel
class SyncViewModel @Inject constructor(
    private val lyricsRepository: LyricsRepository,
    private val gateway: MediaWriteGateway
) : BaseViewModel() {

    private val _state = MutableStateFlow(SyncState())
    val state = _state.asStateFlow()

    private val undoStack = mutableListOf<List<LyricLine>>()

    /**
     * بارگذاری خطوط برای همگام‌سازی.
     * اگر خطوط از قبل زمان‌بندی دارند (حالت LRC) زمان‌ها حفظ می‌شوند؛
     * در غیر این صورت از متن خالص خطوط بدون زمان ساخته می‌شوند.
     */
    fun loadLyrics(lines: List<LyricLine>) {
        if (lines.isEmpty()) return
        startSync(lines)
    }

    fun loadLyrics(rawText: String) {
        loadLyrics(lyricsRepository.parseLrcText(rawText).ifEmpty { lyricsRepository.parsePlainText(rawText) })
    }

    private fun startSync(lines: List<LyricLine>) {
        undoStack.clear()
        _state.update {
            it.copy(
                lines = lines,
                currentIndex = 0,
                progressText = "0 / ${lines.size} ثبت شد",
                canUndo = false,
                isComplete = false
            )
        }
    }

    fun stampLine(currentPositionMs: Long) {
        val s = _state.value
        if (s.currentIndex >= s.lines.size) return

        // ذخیره وضعیت قبلی برای undo
        undoStack.add(s.lines)
        if (undoStack.size > 50) undoStack.removeFirst()

        val newLines = s.lines.toMutableList()
        newLines[s.currentIndex] = newLines[s.currentIndex].withTime(currentPositionMs)

        val nextIndex = s.currentIndex + 1
        val isComplete = nextIndex >= newLines.size

        _state.update {
            it.copy(
                lines = newLines,
                currentIndex = nextIndex,
                progressText = "${newLines.count { l -> l.synced }} / ${newLines.size} ثبت شد",
                canUndo = undoStack.isNotEmpty(),
                isComplete = isComplete
            )
        }
    }

    fun undoLastStamp() {
        if (undoStack.isEmpty()) return
        val previous = undoStack.removeLast()
        val currentIndex = _state.value.currentIndex - 1

        _state.update {
            it.copy(
                lines = previous,
                currentIndex = maxOf(0, currentIndex),
                progressText = "${previous.count { l -> l.synced }} / ${previous.size} ثبت شد",
                canUndo = undoStack.isNotEmpty(),
                isComplete = false
            )
        }
    }

    fun resetAllStamps() {
        val resetLines = _state.value.lines.map { line ->
            line.copy(timeMs = -1, synced = false)
        }
        undoStack.clear()

        _state.update {
            it.copy(
                lines = resetLines,
                currentIndex = 0,
                progressText = "0 / ${resetLines.size} ثبت شد",
                canUndo = false,
                isComplete = false
            )
        }
    }

    /** انتخاب دستی یک خط (حالت «انتخاب خط» در پنل تنظیم دقیق). */
    fun selectLine(index: Int) {
        val lines = _state.value.lines
        if (index < 0 || index >= lines.size) return
        _state.update { it.copy(currentIndex = index, isComplete = false) }
    }

    /** جابه‌جایی زمان خط فعلی (خط انتخاب‌شده) چند میلی‌ثانیه. */
    fun nudgeCurrent(deltaMs: Long) {
        adjustTime(_state.value.currentIndex, deltaMs)
    }

    /** جابه‌جایی همهٔ خطوط زمان‌دار — وقتی کل ترانه با یک فاصله جلو/عقب رفته. */
    fun shiftAllLines(deltaMs: Long) {
        val lines = _state.value.lines
        if (lines.none { it.synced }) return
        val shifted = lines.map { line ->
            if (line.synced) line.copy(timeMs = maxOf(0L, line.timeMs + deltaMs)) else line
        }
        _state.update { it.copy(lines = shifted) }
    }

    fun adjustTime(index: Int, deltaMs: Long) {
        val lines = _state.value.lines.toMutableList()
        if (index < 0 || index >= lines.size) return
        val line = lines[index]
        if (!line.synced) return

        lines[index] = line.copy(timeMs = maxOf(0, line.timeMs + deltaMs))
        _state.update { it.copy(lines = lines) }
    }

    private var pendingTrackPath: String? = null

    fun exportLrc(trackPath: String) {
        pendingTrackPath = trackPath
        exportInternal(retryAfterConsent = false)
    }

    /** بعد از تایید اجازه‌ی ویرایش/دسترسی، دوباره ذخیره می‌کند. */
    fun onConsentGranted() = exportInternal(retryAfterConsent = true)

    fun onConsentDenied() {
        _state.update {
            it.copy(
                pendingConsent = null,
                pendingSettings = null,
                error = "بدون اجازه‌ی نوشتن، فایل LRC ذخیره نشد. فایل‌های ترانه‌ای که برنامه‌ی دیگری ساخته فقط با دسترسی «مدیریت همه فایل‌ها» قابل ویرایش‌اند."
            )
        }
    }

    fun consumePrompts() {
        _state.update { it.copy(pendingConsent = null, pendingSettings = null) }
    }

    private fun exportInternal(retryAfterConsent: Boolean) {
        val trackPath = pendingTrackPath ?: return
        val lines = _state.value.lines
        if (lines.none { it.synced && it.timeMs >= 0 }) {
            _state.update { it.copy(error = "هنوز هیچ خطی زمان‌گذاری نشده — با دکمه‌ی «ثبت» زمان هر خط را بگیر.") }
            return
        }

        _state.update { it.copy(saveResult = null, error = null, pendingConsent = null, pendingSettings = null) }

        viewModelScope.launch(Dispatchers.IO) {
            val lrcPath = lyricsRepository.createLrcForTrack(trackPath)
            val content = lyricsRepository.buildLrcContent(lines)
            when (val result = gateway.writeTextFile(lrcPath, content)) {
                is MediaWriteResult.Success -> _state.update {
                    it.copy(saveResult = "فایل LRC ذخیره شد ✓ (${content.lines().size} خط)")
                }
                is MediaWriteResult.NeedsConsent -> _state.update {
                    it.copy(pendingConsent = result.intentSender)
                }
                is MediaWriteResult.NeedsAllFilesAccess -> _state.update {
                    it.copy(pendingSettings = result.settingsIntent)
                }
                is MediaWriteResult.Failed -> _state.update {
                    it.copy(
                        error = if (retryAfterConsent) "با وجود اجازه، فایل نوشته نشد: ${result.message}" else result.message
                    )
                }
            }
        }
    }

    fun clearSaveResult() {
        _state.update { it.copy(saveResult = null, error = null) }
    }
}
