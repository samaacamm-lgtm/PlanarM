package com.example.planarm.data.model

import com.example.planarm.ui.data.DummySong
import org.schabi.newpipe.extractor.Page

/**
 * Detail sebuah album / daftar putar YouTube yang diambil lewat NewPipeExtractor.
 *
 * Seperti di YouTube, isi daftar dimuat per halaman (continuation). [nextPage] bernilai
 * null kalau semua lagu sudah termuat.
 */
data class PlaylistDetail(
    val url: String = "",
    val serviceId: Int = 0,
    val title: String = "",
    val uploaderName: String? = null,
    val uploaderUrl: String? = null,
    val thumbnailUrl: String? = null,
    val description: String? = null,
    /** Jumlah lagu menurut YouTube; negatif kalau tidak diketahui. */
    val totalSongs: Long = -1L,
    val isAlbum: Boolean = false,
    val songs: List<DummySong> = emptyList(),
    val nextPage: Page? = null,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isPreparingPlayback: Boolean = false,
    val loadMoreError: String? = null,
    val error: String? = null,
    /** Terisi kalau ini daftar putar buatan pengguna (disimpan di database lokal). */
    val localPlaylistId: Long? = null
) {
    val isLocal: Boolean
        get() = localPlaylistId != null

    val hasMore: Boolean
        get() = nextPage != null

    val kindLabel: String
        get() = if (isAlbum) "Album" else "Daftar Putar"
}

/** Satu halaman lagu tambahan dari sebuah daftar putar. */
data class PlaylistSongsPage(
    val songs: List<DummySong>,
    val nextPage: Page?
)

/**
 * Playlist yang dibuat otomatis YouTube Music untuk sebuah album memakai ID berawalan
 * "OLAK5uy_". Dipakai untuk membedakan label "Album" dari "Daftar Putar".
 */
fun isAlbumPlaylistUrl(url: String): Boolean =
    Regex("[?&]list=OLAK5uy_").containsMatchIn(url)
