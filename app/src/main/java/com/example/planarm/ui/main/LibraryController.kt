package com.example.planarm.ui.main

import com.example.planarm.data.download.DownloadManager
import com.example.planarm.data.download.DownloadState
import com.example.planarm.data.local.entity.DownloadedSongEntity
import com.example.planarm.data.local.entity.LikedSongEntity
import com.example.planarm.data.local.entity.PlaylistSongEntity
import com.example.planarm.data.local.entity.SavedPlaylistEntity
import com.example.planarm.data.model.PlaylistDetail
import com.example.planarm.data.repository.AddSongResult
import com.example.planarm.data.repository.LibraryRepository
import com.example.planarm.ui.data.DummySong
import com.example.planarm.ui.theme.CoverBlue
import com.example.planarm.ui.theme.CoverGreen
import com.example.planarm.ui.theme.CoverPurple
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Ringkasan satu daftar putar buatan pengguna untuk ditampilkan di daftar. */
data class PlaylistSummary(
    val id: Long,
    val name: String,
    val songCount: Int,
    val coverUrl: String?
)

/**
 * Semua yang ada di tab Koleksi: daftar putar buatan pengguna, album tersimpan, lagu yang
 * diunduh (beserta progresnya), dan lagu yang baru ditambahkan.
 */
class LibraryController(
    private val repository: LibraryRepository,
    likedSongEntities: Flow<List<LikedSongEntity>>,
    private val downloadManager: DownloadManager,
    private val scope: CoroutineScope
) {
    private val sharing = SharingStarted.WhileSubscribed(5000)
    private val savedFlows = mutableMapOf<String, StateFlow<Boolean>>()

    val playlists: StateFlow<List<PlaylistSummary>> = combine(
        repository.getPlaylists(),
        repository.getAllPlaylistSongs()
    ) { playlists, songs ->
        val byPlaylist = songs.groupBy { it.playlistId }
        playlists.map { playlist ->
            val items = byPlaylist[playlist.id].orEmpty()
            PlaylistSummary(
                id = playlist.id,
                name = playlist.name,
                songCount = items.size,
                coverUrl = items.firstOrNull { it.thumbUrl.isNotBlank() }?.thumbUrl
            )
        }
    }.stateIn(scope, sharing, emptyList())

    private val savedPlaylists: StateFlow<List<SavedPlaylistEntity>> =
        repository.getSavedPlaylists().stateIn(scope, sharing, emptyList())

    val savedAlbums: StateFlow<List<SavedPlaylistEntity>> =
        savedPlaylists.map { list -> list.filter { it.isAlbum } }.stateIn(scope, sharing, emptyList())

    val savedOtherPlaylists: StateFlow<List<SavedPlaylistEntity>> =
        savedPlaylists.map { list -> list.filter { !it.isAlbum } }.stateIn(scope, sharing, emptyList())

    val downloads: StateFlow<List<DownloadedSongEntity>> =
        repository.getDownloadedSongs().stateIn(scope, sharing, emptyList())

    val downloadedSongs: StateFlow<List<DummySong>> =
        downloads.map { list -> list.map { it.toSong() } }.stateIn(scope, sharing, emptyList())

    val downloadedIds: StateFlow<Set<String>> =
        downloads.map { list -> list.map { it.id }.toSet() }.stateIn(scope, sharing, emptySet())

    /** Unduhan yang sedang berjalan / antre / gagal (yang selesai ada di [downloads]). */
    val downloadStates: StateFlow<Map<String, DownloadState>> = downloadManager.states

    /** Metadata lagu yang unduhannya sedang antre / berjalan / gagal. */
    val pendingDownloads: StateFlow<Map<String, DummySong>> = downloadManager.pending

    /** Gabungan lagu yang baru disukai, diunduh, atau dimasukkan ke daftar putar. */
    val recentlyAdded: StateFlow<List<DummySong>> = combine(
        likedSongEntities,
        repository.getDownloadedSongs(),
        repository.getAllPlaylistSongs()
    ) { liked, downloaded, inPlaylists ->
        mergeRecentlyAdded(liked, downloaded, inPlaylists)
    }.stateIn(scope, sharing, emptyList())

    // ---- Daftar putar buatan pengguna ----

    /** Membuat daftar putar baru, opsional langsung berisi [firstSong]. */
    fun createPlaylist(name: String, firstSong: DummySong? = null, onDone: (Long) -> Unit = {}) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return
        scope.launch {
            val id = repository.createPlaylist(cleaned)
            if (firstSong != null) repository.addSongToPlaylist(id, firstSong)
            onDone(id)
        }
    }

    fun renamePlaylist(id: Long, name: String) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return
        scope.launch { repository.renamePlaylist(id, cleaned) }
    }

    fun deletePlaylist(id: Long) {
        scope.launch { repository.deletePlaylist(id) }
    }

    fun addSongToPlaylist(playlistId: Long, song: DummySong, onResult: (AddSongResult) -> Unit = {}) {
        scope.launch { onResult(repository.addSongToPlaylist(playlistId, song)) }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: String) {
        scope.launch { repository.removeSongFromPlaylist(playlistId, songId) }
    }

    /** Detail daftar putar buatan pengguna dalam bentuk yang sama dengan album/playlist YouTube. */
    fun localPlaylistDetail(id: Long): Flow<PlaylistDetail?> = combine(
        repository.getPlaylist(id),
        repository.getPlaylistSongs(id)
    ) { playlist, songs ->
        playlist?.let {
            PlaylistDetail(
                url = localPlaylistUrl(id),
                title = it.name,
                thumbnailUrl = songs.firstOrNull { song -> song.thumbUrl.isNotBlank() }?.thumbUrl,
                totalSongs = songs.size.toLong(),
                songs = songs.map { song -> song.toSong() },
                localPlaylistId = id
            )
        }
    }

    // ---- Album / daftar putar YouTube yang disimpan ----

    fun isPlaylistSaved(playlistUrl: String): StateFlow<Boolean> {
        return savedFlows.getOrPut(playlistUrl) {
            repository.isPlaylistSaved(playlistUrl).stateIn(scope, sharing, false)
        }
    }

    fun toggleSavePlaylist(detail: PlaylistDetail) {
        if (detail.isLocal || detail.url.isBlank()) return
        scope.launch {
            if (repository.isPlaylistSaved(detail.url).first()) {
                repository.removeSavedPlaylist(detail.url)
            } else {
                repository.savePlaylist(
                    SavedPlaylistEntity(
                        playlistUrl = detail.url,
                        serviceId = detail.serviceId,
                        title = detail.title,
                        uploaderName = detail.uploaderName,
                        thumbnailUrl = detail.thumbnailUrl,
                        isAlbum = detail.isAlbum
                    )
                )
            }
        }
    }

    fun removeSavedPlaylist(playlistUrl: String) {
        scope.launch { repository.removeSavedPlaylist(playlistUrl) }
    }

    // ---- Unduhan ----

    fun download(song: DummySong) = downloadManager.enqueue(song)

    fun downloadAll(songs: List<DummySong>) = songs.forEach { downloadManager.enqueue(it) }

    fun cancelDownload(songId: String) = downloadManager.cancel(songId)

    fun deleteDownload(songId: String) = downloadManager.delete(songId)

    fun deleteAllDownloads() = downloadManager.deleteAll()

    companion object {
        fun localPlaylistUrl(id: Long): String = "planarm://playlist/$id"

        /** Gabungkan tiga sumber lagu, urutkan dari yang terbaru, buang duplikat. */
        internal fun mergeRecentlyAdded(
            liked: List<LikedSongEntity>,
            downloaded: List<DownloadedSongEntity>,
            inPlaylists: List<PlaylistSongEntity>,
            limit: Int = 12
        ): List<DummySong> {
            val items = buildList {
                liked.forEach { add(it.likedAt to it.toSong()) }
                downloaded.forEach { add(it.downloadedAt to it.toSong()) }
                inPlaylists.forEach { add(it.addedAt to it.toSong()) }
            }
            return items
                .sortedByDescending { it.first }
                .map { it.second }
                .distinctBy { it.id }
                .take(limit)
        }
    }
}

private fun LikedSongEntity.toSong() = DummySong(
    id = id,
    title = title,
    artist = artist,
    duration = duration,
    coverColor = CoverGreen,
    thumbUrl = thumbUrl.ifBlank { null },
    uploaderUrl = uploaderUrl,
    serviceId = serviceId
)

private fun DownloadedSongEntity.toSong() = DummySong(
    id = id,
    title = title,
    artist = artist,
    duration = duration,
    coverColor = CoverBlue,
    thumbUrl = thumbUrl.ifBlank { null },
    uploaderUrl = uploaderUrl,
    serviceId = serviceId
)

private fun PlaylistSongEntity.toSong() = DummySong(
    id = songId,
    title = title,
    artist = artist,
    duration = duration,
    coverColor = CoverPurple,
    thumbUrl = thumbUrl.ifBlank { null },
    uploaderUrl = uploaderUrl,
    serviceId = serviceId
)
