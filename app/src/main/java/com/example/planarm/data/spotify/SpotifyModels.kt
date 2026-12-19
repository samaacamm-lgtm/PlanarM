package com.example.planarm.data.spotify

/** Satu lagu dari playlist Spotify. [durationMs] 0 berarti tidak diketahui. */
data class SpotifyTrack(
    val title: String,
    val artist: String,
    val durationMs: Long
) {
    /** Teks untuk daftar, mis. "Judul - Artis". */
    val label: String
        get() = if (artist.isBlank()) title else "$title - $artist"
}

data class SpotifyPlaylist(
    val id: String,
    val name: String,
    val coverUrl: String?,
    val tracks: List<SpotifyTrack>
)

/** Semua kegagalan impor yang pesannya aman ditampilkan langsung ke pengguna. */
sealed class SpotifyImportException(message: String, cause: Throwable? = null) :
    Exception(message, cause) {

    class InvalidUrl(message: String) : SpotifyImportException(message)

    /** Playlist tidak ada, privat, atau tidak bisa dibuka tanpa login. */
    class PlaylistUnavailable(message: String) : SpotifyImportException(message)

    /** Halaman Spotify berhasil diambil, tetapi isinya tidak bisa dibaca. */
    class ParseFailed(message: String, cause: Throwable? = null) :
        SpotifyImportException(message, cause)

    class Network(message: String, cause: Throwable? = null) :
        SpotifyImportException(message, cause)

    class EmptyPlaylist(message: String) : SpotifyImportException(message)
}
