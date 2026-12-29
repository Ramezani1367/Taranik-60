package com.tranik.app.ui.viewmodel

import android.content.Context
import android.media.MediaPlayer
import androidx.lifecycle.viewModelScope
import android.net.Uri
import com.tranik.app.data.model.LyricLine
import com.tranik.app.data.model.Track
import com.tranik.app.data.repository.LyricsRepository
import com.tranik.app.data.repository.SettingsRepository
import com.tranik.app.data.repository.TrackRepository
import com.tranik.app.service.PlayerService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlayerState(
    val currentTrack: Track? = null,
    val isPlaying: Boolean = false,
    val progress: Float = 0f,
    val currentPositionMs: Long = 0,
    val totalDurationMs: Long = 0,
    val karaokeLines: List<LyricLine> = emptyList(),
    val activeKaraokeIndex: Int = -1,
    val miniPlayerVisible: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val autoSync: Boolean = true,
    val downloadCovers: Boolean = true,
    val queue: List<Track> = emptyList(),
    val queueIndex: Int = -1
)

enum class RepeatMode { OFF, ALL, ONE }

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val lyricsRepository: LyricsRepository,
    private val trackRepository: TrackRepository,
    private val settingsRepository: SettingsRepository
) : BaseViewModel(), PlayerService.Callback {

    private val _state = MutableStateFlow(PlayerState())
    val state = _state.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var serviceContext: Context? = null
    private var lastNotifiedLyricIndex: Int = -1

    init {
        // اتصال کنترل‌های نوتیفیکیشن به منطق پخش
        PlayerService.callback = this

        // بارگذاری تنظیمات ذخیره‌شده
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            _state.update {
                it.copy(
                    playbackSpeed = settings.playbackSpeed,
                    autoSync = settings.autoSync,
                    downloadCovers = settings.downloadCovers
                )
            }
        }
    }

    fun playTrack(track: Track, context: Context, allTracks: List<Track> = emptyList()) {
        stopPlayback()
        serviceContext = context.applicationContext

        val queueIndex = allTracks.indexOf(track).let { if (it >= 0) it else 0 }
        val loadKaraoke = _state.value.autoSync

        _state.update {
            it.copy(
                currentTrack = track,
                isPlaying = false,
                progress = 0f,
                currentPositionMs = 0,
                totalDurationMs = track.durationMs,
                karaokeLines = emptyList(),
                activeKaraokeIndex = -1,
                queue = allTracks,
                queueIndex = queueIndex
            )
        }

        // لیریک همگام فقط در صورت «همگام‌سازی خودکار» و روی نخ IO بارگذاری می‌شود
        if (loadKaraoke) {
            viewModelScope.launch(Dispatchers.IO) {
                val lrcPath = lyricsRepository.findLrcForTrack(track.filePath)
                val lines = if (lrcPath != null) lyricsRepository.readLrcFile(lrcPath) else emptyList()
                if (lines.isNotEmpty() && _state.value.currentTrack?.id == track.id) {
                    _state.update { it.copy(karaokeLines = lines) }
                    updateKaraokeIndex(_state.value.currentPositionMs)
                }
            }
        }

        try {
            val mp = MediaPlayer()
            mp.setDataSource(context, Uri.parse(track.contentUri))

            mp.setOnPreparedListener { prepared ->
                try {
                    if (_state.value.playbackSpeed != 1.0f) {
                        prepared.playbackParams = prepared.playbackParams.setSpeed(_state.value.playbackSpeed)
                    }
                    prepared.start()
                    _state.update {
                        it.copy(isPlaying = true, totalDurationMs = prepared.duration.toLong())
                    }
                    startProgressTracking()
                } catch (_: Exception) {
                    _state.update { it.copy(isPlaying = false) }
                }
            }

            mp.setOnCompletionListener { onTrackCompleted() }
            mp.setOnErrorListener { _, _, _ ->
                _state.update { it.copy(isPlaying = false) }
                true
            }

            mp.prepareAsync()
            mediaPlayer = mp

            serviceContext?.let { ctx ->
                PlayerService.startWithTrack(
                    ctx, track.displayName, track.displayArtist, track.displayAlbum, track.albumId, true
                )
            }
            lastNotifiedLyricIndex = -1
        } catch (e: Exception) {
            _state.update { it.copy(isPlaying = false) }
        }
    }

    private fun onTrackCompleted() {
        val s = _state.value
        when (s.repeatMode) {
            RepeatMode.ONE -> {
                mediaPlayer?.let { mp ->
                    try {
                        mp.seekTo(0)
                        mp.start()
                        _state.update { it.copy(progress = 0f, currentPositionMs = 0) }
                        startProgressTracking()
                    } catch (_: Exception) {}
                }
            }
            RepeatMode.ALL -> skipNext()
            RepeatMode.OFF -> {
                if (s.queueIndex < s.queue.size - 1) skipNext() else {
                    _state.update { it.copy(isPlaying = false, progress = 100f, miniPlayerVisible = false) }
                    progressJob?.cancel()
                    serviceContext?.let { PlayerService.stop(it) }
                }
            }
        }
    }

    fun togglePlay() {
        val mp = mediaPlayer ?: return
        try {
            if (mp.isPlaying) {
                mp.pause()
                _state.update { it.copy(isPlaying = false) }
                progressJob?.cancel()
            } else {
                mp.start()
                _state.update { it.copy(isPlaying = true) }
                startProgressTracking()
            }
            serviceContext?.let { ctx -> PlayerService.updatePlayState(ctx, _state.value.isPlaying) }
        } catch (_: Exception) {
            _state.update { it.copy(isPlaying = false) }
        }
    }

    fun seekTo(percent: Float) {
        val mp = mediaPlayer ?: return
        try {
            val pos = (mp.duration * percent / 100f).toInt()
            mp.seekTo(pos)
            _state.update { it.copy(progress = percent, currentPositionMs = pos.toLong()) }
            updateKaraokeIndex(pos.toLong())
        } catch (_: Exception) {}
    }

    fun skipNext() {
        val s = _state.value
        if (s.queue.isEmpty()) return
        val nextIndex = if (s.shuffleEnabled) (0 until s.queue.size).random() else (s.queueIndex + 1) % s.queue.size
        val nextTrack = s.queue.getOrNull(nextIndex) ?: return
        val ctx = serviceContext ?: return
        playTrack(nextTrack, ctx, s.queue)
    }

    fun skipPrevious() {
        val s = _state.value
        if (s.queue.isEmpty()) return
        if (s.currentPositionMs > 3000) {
            try { mediaPlayer?.seekTo(0) } catch (_: Exception) {}
            _state.update { it.copy(progress = 0f, currentPositionMs = 0) }
        } else {
            val prevIndex = if (s.queueIndex > 0) s.queueIndex - 1 else s.queue.size - 1
            val prevTrack = s.queue.getOrNull(prevIndex) ?: return
            val ctx = serviceContext ?: return
            playTrack(prevTrack, ctx, s.queue)
        }
    }

    fun toggleShuffle() = _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }

    fun cycleRepeatMode() {
        _state.update {
            it.copy(
                repeatMode = when (it.repeatMode) {
                    RepeatMode.OFF -> RepeatMode.ALL
                    RepeatMode.ALL -> RepeatMode.ONE
                    RepeatMode.ONE -> RepeatMode.OFF
                }
            )
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        _state.update { it.copy(playbackSpeed = speed) }
        mediaPlayer?.let { mp ->
            try { mp.playbackParams = mp.playbackParams.setSpeed(speed) } catch (_: Exception) {}
        }
        viewModelScope.launch { settingsRepository.savePlaybackSpeed(speed) }
    }

    fun showMiniPlayer() {
        if (_state.value.currentTrack != null) _state.update { it.copy(miniPlayerVisible = true) }
    }

    fun hideMiniPlayer() = _state.update { it.copy(miniPlayerVisible = false) }

    fun getQueuedTrack(): Track? {
        val s = _state.value
        if (s.queue.isEmpty() || s.queueIndex < 0 || s.queueIndex >= s.queue.size) return null
        return s.queue[s.queueIndex]
    }

    fun getAlbumArtUri(albumId: Long): Uri = trackRepository.getAlbumArtUri(albumId)

    // ── PlayerService.Callback ──

    override fun onTogglePlayPause() = togglePlay()

    override fun onNext() = skipNext()

    override fun onPrevious() = skipPrevious()

    private fun startProgressTracking() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch(Dispatchers.Main) {
            while (isActive) {
                mediaPlayer?.let { mp ->
                    try {
                        val current = mp.currentPosition.toLong()
                        val total = mp.duration.toLong()
                        val pct = if (total > 0) (current.toFloat() / total) * 100f else 0f
                        _state.update { it.copy(progress = pct, currentPositionMs = current) }
                        updateKaraokeIndex(current)
                    } catch (_: Exception) {}
                }
                delay(200)
            }
        }
    }

    private fun updateKaraokeIndex(currentMs: Long) {
        val lines = _state.value.karaokeLines
        if (lines.isEmpty()) return
        val index = lines.indexOfLast { it.timeMs in 0..currentMs }
        if (index != _state.value.activeKaraokeIndex) {
            _state.update { it.copy(activeKaraokeIndex = index) }
            if (index >= 0 && index != lastNotifiedLyricIndex) {
                lastNotifiedLyricIndex = index
                val line = lines[index]
                serviceContext?.let { ctx -> PlayerService.updateLyric(ctx, line.text, line.translation ?: "") }
            }
        }
    }

    private fun stopPlayback() {
        progressJob?.cancel()
        progressJob = null
        try { mediaPlayer?.stop() } catch (_: Exception) {}
        try { mediaPlayer?.release() } catch (_: Exception) {}
        mediaPlayer = null
    }

    override fun onCleared() {
        PlayerService.callback = null
        stopPlayback()
        serviceContext?.let { PlayerService.stop(it) }
        super.onCleared()
    }
}
