package com.example.planarm.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.planarm.data.local.entity.DownloadedSongEntity
import com.example.planarm.data.local.entity.PlaylistEntity
import com.example.planarm.data.local.entity.PlaylistSongEntity
import com.example.planarm.data.local.entity.SavedPlaylistEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {

    // ---- Daftar putar buatan pengguna ----

    @Query("SELECT * FROM playlists ORDER BY updatedAt DESC")
    fun getPlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE id = :id")
    fun getPlaylist(id: Long): Flow<PlaylistEntity?>

    @Insert
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name, updatedAt = :now WHERE id = :id")
    suspend fun renamePlaylist(id: Long, name: String, now: Long)

    @Query("UPDATE playlists SET updatedAt = :now WHERE id = :id")
    suspend fun touchPlaylist(id: Long, now: Long)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylistRow(id: Long)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :id")
    suspend fun deletePlaylistSongs(id: Long)

    @Query("SELECT * FROM playlist_songs ORDER BY addedAt DESC")
    fun getAllPlaylistSongs(): Flow<List<PlaylistSongEntity>>

    @Query("SELECT * FROM playlist_songs WHERE playlistId = :playlistId ORDER BY id ASC")
    fun getPlaylistSongs(playlistId: Long): Flow<List<PlaylistSongEntity>>

    @Query("SELECT COUNT(*) FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun countSongInPlaylist(playlistId: Long, songId: String): Int

    @Insert
    suspend fun insertPlaylistSong(song: PlaylistSongEntity)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun deletePlaylistSong(playlistId: Long, songId: String)

    // ---- Dipakai sinkronisasi cloud ----

    @Query("SELECT * FROM playlists")
    suspend fun getPlaylistsOnce(): List<PlaylistEntity>

    @Query("SELECT * FROM playlist_songs ORDER BY id ASC")
    suspend fun getAllPlaylistSongsOnce(): List<PlaylistSongEntity>

    @Query("SELECT * FROM playlist_songs ORDER BY id ASC")
    fun getAllPlaylistSongsAscending(): Flow<List<PlaylistSongEntity>>

    @Query("SELECT * FROM playlists WHERE createdAt = :createdAt LIMIT 1")
    suspend fun getPlaylistByCreatedAt(createdAt: Long): PlaylistEntity?

    @Query("DELETE FROM playlists")
    suspend fun clearPlaylists()

    @Query("DELETE FROM playlist_songs")
    suspend fun clearPlaylistSongs()

    // ---- Album / daftar putar YouTube yang disimpan ----

    @Query("SELECT * FROM saved_playlists ORDER BY savedAt DESC")
    fun getSavedPlaylists(): Flow<List<SavedPlaylistEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM saved_playlists WHERE playlistUrl = :playlistUrl)")
    fun isPlaylistSaved(playlistUrl: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedPlaylist(playlist: SavedPlaylistEntity)

    @Query("DELETE FROM saved_playlists WHERE playlistUrl = :playlistUrl")
    suspend fun deleteSavedPlaylist(playlistUrl: String)

    // ---- Unduhan ----

    @Query("SELECT * FROM downloaded_songs ORDER BY downloadedAt DESC")
    fun getDownloadedSongs(): Flow<List<DownloadedSongEntity>>

    @Query("SELECT * FROM downloaded_songs WHERE id = :songId")
    suspend fun getDownloadedSong(songId: String): DownloadedSongEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownloadedSong(song: DownloadedSongEntity)

    @Query("DELETE FROM downloaded_songs WHERE id = :songId")
    suspend fun deleteDownloadedSong(songId: String)

    @Query("DELETE FROM downloaded_songs")
    suspend fun deleteAllDownloadedSongs()
}
