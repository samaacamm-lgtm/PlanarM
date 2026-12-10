package com.example.planarm.data.repository

import com.example.planarm.data.local.dao.LibraryDao
import com.example.planarm.data.local.entity.DownloadedSongEntity
import com.example.planarm.data.local.entity.PlaylistEntity
import com.example.planarm.data.local.entity.PlaylistSongEntity
import com.example.planarm.data.local.entity.SavedPlaylistEntity
import com.example.planarm.ui.data.DummySong
import kotlinx.coroutines.flow.Flow

enum class AddSongResult { ADDED, ALREADY_EXISTS }

/** Data perpustakaan pengguna: daftar putar buatan sendiri, album tersimpan, dan unduhan. */
class LibraryRepository(private val dao: LibraryDao) {

    // ---- Daftar putar buatan pengguna ----

    fun getPlaylists(): Flow<List<PlaylistEntity>> = dao.getPlaylists()

    fun getPlaylist(id: Long): Flow<PlaylistEntity?> = dao.getPlaylist(id)

    fun getAllPlaylistSongs(): Flow<List<PlaylistSongEntity>> = dao.getAllPlaylistSongs()

    fun getPlaylistSongs(id: Long): Flow<List<PlaylistSongEntity>> = dao.getPlaylistSongs(id)

    /** Membuat daftar putar baru dan mengembalikan ID-nya. */
    suspend fun createPlaylist(name: String): Long {
        return dao.insertPlaylist(PlaylistEntity(name = name.trim()))
    }

    suspend fun renamePlaylist(id: Long, name: String) {
        dao.renamePlaylist(id, name.trim(), System.currentTimeMillis())
    }

    suspend fun deletePlaylist(id: Long) {
        dao.deletePlaylistSongs(id)
        dao.deletePlaylistRow(id)
    }

    suspend fun addSongToPlaylist(playlistId: Long, song: DummySong): AddSongResult {
        if (dao.countSongInPlaylist(playlistId, song.id) > 0) return AddSongResult.ALREADY_EXISTS
        dao.insertPlaylistSong(
            PlaylistSongEntity(
                playlistId = playlistId,
                songId = song.id,
                title = song.title,
                artist = song.artist,
                duration = song.duration,
                thumbUrl = song.thumbUrl.orEmpty(),
                uploaderUrl = song.uploaderUrl,
                serviceId = song.serviceId
            )
        )
        dao.touchPlaylist(playlistId, System.currentTimeMillis())
        return AddSongResult.ADDED
    }

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: String) {
        dao.deletePlaylistSong(playlistId, songId)
        dao.touchPlaylist(playlistId, System.currentTimeMillis())
    }

    // ---- Album / daftar putar YouTube yang disimpan ----

    fun getSavedPlaylists(): Flow<List<SavedPlaylistEntity>> = dao.getSavedPlaylists()

    fun isPlaylistSaved(playlistUrl: String): Flow<Boolean> = dao.isPlaylistSaved(playlistUrl)

    suspend fun savePlaylist(playlist: SavedPlaylistEntity) = dao.insertSavedPlaylist(playlist)

    suspend fun removeSavedPlaylist(playlistUrl: String) = dao.deleteSavedPlaylist(playlistUrl)

    // ---- Unduhan ----

    fun getDownloadedSongs(): Flow<List<DownloadedSongEntity>> = dao.getDownloadedSongs()
}
