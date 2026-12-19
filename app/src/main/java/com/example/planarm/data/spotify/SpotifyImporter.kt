package com.example.planarm.data.spotify

import com.example.planarm.data.repository.AddSongResult
import com.example.planarm.ui.data.DummySong
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

/** Kemajuan impor untuk ditampilkan, mis. "Menyinkronkan 10/30 lagu...". */
data class SpotifyImportProgress(
    val stage: Stage,
    val playlistName: String? = null,
    val coverUrl: String? = null,
    val done: Int = 0,
    val total: Int = 0
) {
    enum class Stage { FETCHING, SEARCHING }
}

/** Hasil akhir impor. [failedTracks] adalah lagu yang tidak ditemukan lewat pencarian. */
data class SpotifyImportSummary(
    val playlistName: String,
    val coverUrl: String?,
    /** ID daftar putar di aplikasi; null kalau tidak ada satu lagu pun yang berhasil masuk. */
    val localPlaylistId: Long?,
    val total: Int,
    val added: Int,
    /** Lagu Spotify berbeda yang ternyata menghasilkan lagu yang sama, jadi tidak dimasukkan dua kali. */
    val duplicates: Int,
    val failedTracks: List<SpotifyTrack>,
    /** Halaman embed Spotify hanya memuat sekitar 100 lagu pertama; playlist aslinya bisa lebih panjang. */
    val mayBeTruncated: Boolean
)

/**
 * Mengimpor playlist publik Spotify ke daftar putar baru di aplikasi.
 *
 * Pencarian dan penyimpanan memakai fungsi bawaan aplikasi yang diteruskan lewat konstruktor
 * ([searchSongs] = `MusicRepository.searchMusic`, [createPlaylist] dan [addSong] =
 * `LibraryRepository`). Logika pencarian tidak dibuat ulang di sini: hasil teratas dari pencarian
 * bawaan-lah yang dipilih.
 *
 * Pencarian berjalan per kelompok (maksimal [batchSize] sekaligus) dengan jeda [batchDelayMs]
 * antar kelompok agar tidak terkena rate limit. Lagu dimasukkan sesuai urutan di Spotify.
 */
class SpotifyImporter(
    private val source: SpotifyPlaylistSource,
    private val searchSongs: suspend (String) -> Result<List<DummySong>>,
    private val createPlaylist: suspend (String) -> Long,
    private val addSong: suspend (Long, DummySong) -> AddSongResult,
    private val batchSize: Int = DEFAULT_BATCH_SIZE,
    private val batchDelayMs: Long = DEFAULT_BATCH_DELAY_MS
) {

    suspend fun importPlaylist(
        input: String,
        onProgress: (SpotifyImportProgress) -> Unit = {}
    ): SpotifyImportSummary {
        val playlistId = when (val parsed = SpotifyPlaylistUrl.parse(input)) {
            is SpotifyUrlResult.Valid -> parsed.playlistId
            is SpotifyUrlResult.Invalid -> throw SpotifyImportException.InvalidUrl(parsed.message)
        }

        onProgress(SpotifyImportProgress(SpotifyImportProgress.Stage.FETCHING))
        val playlist = source.fetch(playlistId)
        if (playlist.tracks.isEmpty()) {
            throw SpotifyImportException.EmptyPlaylist("Playlist ini tidak punya lagu yang bisa diimpor.")
        }

        val total = playlist.tracks.size
        fun progress(done: Int) = SpotifyImportProgress(
            stage = SpotifyImportProgress.Stage.SEARCHING,
            playlistName = playlist.name,
            coverUrl = playlist.coverUrl,
            done = done,
            total = total
        )
        onProgress(progress(0))

        // Daftar putar baru dibuat saat ada lagu pertama yang ditemukan, supaya tidak tertinggal
        // daftar putar kosong kalau semua pencarian gagal (mis. sedang offline).
        var localPlaylistId: Long? = null
        var added = 0
        var duplicates = 0
        var done = 0
        val failed = mutableListOf<SpotifyTrack>()

        playlist.tracks.chunked(batchSize.coerceAtLeast(1)).forEachIndexed { index, batch ->
            if (index > 0) delay(batchDelayMs)
            val found = coroutineScope {
                batch.map { track -> async { findSong(track) } }.awaitAll()
            }
            batch.zip(found).forEach { (track, song) ->
                if (song == null) {
                    failed += track
                } else {
                    val id = localPlaylistId
                        ?: createPlaylist(playlist.name.take(MAX_PLAYLIST_NAME_LENGTH)).also { localPlaylistId = it }
                    when (addSong(id, song)) {
                        AddSongResult.ADDED -> added++
                        AddSongResult.ALREADY_EXISTS -> duplicates++
                    }
                }
                done++
            }
            onProgress(progress(done))
        }

        return SpotifyImportSummary(
            playlistName = playlist.name,
            coverUrl = playlist.coverUrl,
            localPlaylistId = localPlaylistId,
            total = total,
            added = added,
            duplicates = duplicates,
            failedTracks = failed,
            mayBeTruncated = total >= EMBED_TRACK_LIMIT
        )
    }

    /** Hasil teratas pencarian bawaan untuk "judul artis". Error pencarian dicoba ulang sekali. */
    private suspend fun findSong(track: SpotifyTrack): DummySong? {
        val query = listOf(track.title, track.artist).filter { it.isNotBlank() }.joinToString(" ")
        var retriesLeft = SEARCH_RETRIES
        while (true) {
            val result = searchSongs(query)
            if (result.isSuccess) return result.getOrNull()?.firstOrNull()
            if (retriesLeft-- <= 0) return null
            delay(batchDelayMs)
        }
    }

    companion object {
        const val DEFAULT_BATCH_SIZE = 3
        const val DEFAULT_BATCH_DELAY_MS = 400L
        const val EMBED_TRACK_LIMIT = 100
        private const val SEARCH_RETRIES = 1
        private const val MAX_PLAYLIST_NAME_LENGTH = 60
    }
}
