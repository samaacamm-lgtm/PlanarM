package com.example.planarm.ui.main

import com.example.planarm.data.lyrics.LyricsRepository
import com.example.planarm.data.lyrics.LyricsResult
import com.example.planarm.data.lyrics.SubtitleTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface LyricsUiState {
    data object Idle : LyricsUiState
    data object Loading : LyricsUiState
    data class Ready(val result: LyricsResult) : LyricsUiState
}

/**
 * Memuat lirik lagu yang sedang diputar saat lembar Lirik dibuka (bukan tiap lagu berganti), supaya
 * tidak menambah permintaan ke YouTube. Hasil yang berhasil diingat per lagu.
 */
class LyricsController(
    private val repository: LyricsRepository,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow<LyricsUiState>(LyricsUiState.Idle)
    val state: StateFlow<LyricsUiState> = _state.asStateFlow()

    private var loadedSongId: String? = null
    private var job: Job? = null

    private val cache = object : LinkedHashMap<String, LyricsResult>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, LyricsResult>?): Boolean =
            size > MAX_CACHED
    }

    fun load(songId: String) {
        val current = _state.value
        val alreadyHandled = current is LyricsUiState.Loading ||
            (current is LyricsUiState.Ready && current.result !is LyricsResult.Failed)
        if (songId == loadedSongId && alreadyHandled) return

        loadedSongId = songId
        val cached = cache[songId]
        if (cached != null) {
            job?.cancel()
            _state.value = LyricsUiState.Ready(cached)
            return
        }
        start(songId, preferredKey = null)
    }

    fun retry() {
        loadedSongId?.let { start(it, preferredKey = null) }
    }

    fun selectTrack(track: SubtitleTrack) {
        loadedSongId?.let { start(it, preferredKey = track.key) }
    }

    private fun start(songId: String, preferredKey: String?) {
        job?.cancel()
        _state.value = LyricsUiState.Loading
        job = scope.launch {
            val result = repository.load(songId, preferredKey)
            if (result !is LyricsResult.Failed) cache[songId] = result
            _state.value = LyricsUiState.Ready(result)
        }
    }

    private companion object {
        const val MAX_CACHED = 30
    }
}
