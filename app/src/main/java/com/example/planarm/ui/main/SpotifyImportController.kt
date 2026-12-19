package com.example.planarm.ui.main

import com.example.planarm.data.spotify.SpotifyImportException
import com.example.planarm.data.spotify.SpotifyImportProgress
import com.example.planarm.data.spotify.SpotifyImportSummary
import com.example.planarm.data.spotify.SpotifyImporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface SpotifyImportState {
    data object Idle : SpotifyImportState
    data class Running(val progress: SpotifyImportProgress) : SpotifyImportState
    data class Finished(val summary: SpotifyImportSummary) : SpotifyImportState
    data class Failed(val message: String) : SpotifyImportState
}

/** Menjalankan impor playlist Spotify di latar dan menyimpan statusnya untuk dialog. */
class SpotifyImportController(
    private val importer: SpotifyImporter,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow<SpotifyImportState>(SpotifyImportState.Idle)
    val state: StateFlow<SpotifyImportState> = _state.asStateFlow()

    private var job: Job? = null

    fun start(input: String) {
        if (job?.isActive == true) return
        _state.value = SpotifyImportState.Running(
            SpotifyImportProgress(SpotifyImportProgress.Stage.FETCHING)
        )
        job = scope.launch {
            try {
                val summary = importer.importPlaylist(input) { progress ->
                    _state.value = SpotifyImportState.Running(progress)
                }
                _state.value = SpotifyImportState.Finished(summary)
            } catch (e: CancellationException) {
                _state.value = SpotifyImportState.Idle
                throw e
            } catch (e: SpotifyImportException) {
                _state.value = SpotifyImportState.Failed(e.message ?: "Gagal mengimpor playlist.")
            } catch (e: Exception) {
                _state.value = SpotifyImportState.Failed(
                    "Terjadi kesalahan: ${e.message ?: e.javaClass.simpleName}"
                )
            }
        }
    }

    /** Membatalkan impor yang sedang berjalan; lagu yang sudah masuk tetap ada di daftar putar. */
    fun cancel() {
        job?.cancel()
        job = null
        _state.value = SpotifyImportState.Idle
    }

    /** Kembali ke layar input setelah selesai atau gagal. */
    fun reset() {
        if (job?.isActive != true) _state.value = SpotifyImportState.Idle
    }
}
