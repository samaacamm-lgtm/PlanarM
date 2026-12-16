package com.example.planarm.data.cloud

import com.example.planarm.data.local.dao.LibraryDao
import com.example.planarm.data.local.dao.MusicDao
import com.example.planarm.data.local.entity.LikedSongEntity
import com.example.planarm.data.local.entity.PlayHistoryEntity
import com.example.planarm.data.local.entity.PlaylistEntity
import com.example.planarm.data.preferences.AppPreferences
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Menyinkronkan lagu yang disukai, riwayat putar, dan daftar putar ke Cloud Firestore milik
 * akun yang sedang masuk (users/{uid}/...), dua arah dan juga saat offline.
 *
 * Berjalan sejak aplikasi dibuka: begitu Firebase Auth punya pengguna, sinkronisasi dimulai;
 * begitu keluar, berhenti. Kalau yang masuk akun berbeda dari akun terakhir di perangkat ini,
 * data lokal dikosongkan dulu supaya data dua akun tidak tercampur.
 */
class CloudSyncManager(
    private val musicDao: MusicDao,
    private val libraryDao: LibraryDao,
    private val preferences: AppPreferences
) {
    data class Status(val active: Boolean = false, val error: String? = null)

    // Pengaman terakhir: exception apa pun di coroutine sinkron hanya dilaporkan, tidak menutup aplikasi.
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, error -> reportError(error) }
    )
    private val lock = Any()
    private val running = mutableListOf<KeyedCloudSync<*>>()
    private var generation = 0
    private var activeUid: String? = null
    private var started = false

    private val _status = MutableStateFlow(Status())
    val status: StateFlow<Status> = _status.asStateFlow()

    fun start() {
        if (started) return
        started = true
        try {
            FirebaseAuth.getInstance().addAuthStateListener { auth ->
                try {
                    onUserChanged(auth.currentUser?.uid)
                } catch (e: Exception) {
                    reportError(e)
                }
            }
        } catch (e: Exception) {
            reportError(e)
        }
    }

    private fun onUserChanged(uid: String?) {
        if (uid == activeUid) return
        activeUid = uid
        val myGeneration = synchronized(lock) {
            generation++
            running.forEach { it.stop() }
            running.clear()
            generation
        }

        if (uid == null) {
            _status.value = Status(active = false)
            return
        }

        _status.value = Status(active = true)
        scope.launch {
            val previous = preferences.lastSyncedUid
            if (previous != null && previous != uid) clearLocalUserData()
            preferences.lastSyncedUid = uid

            synchronized(lock) {
                if (myGeneration != generation) return@launch
                try {
                    startSyncers(uid)
                } catch (e: Exception) {
                    reportError(e)
                }
            }
        }
    }

    private fun startSyncers(uid: String) {
        val user = FirebaseFirestore.getInstance().collection("users").document(uid)

        buildSyncers(user).forEach { sync ->
            running += sync
            sync.start(
                scope = scope,
                onSynced = { _status.update { it.copy(active = true, error = null) } },
                onError = ::reportError
            )
        }
    }

    /** Tiga penyinkron (lagu disukai, riwayat, daftar putar) untuk satu dokumen pengguna. */
    internal fun buildSyncers(user: DocumentReference): List<KeyedCloudSync<*>> {
        val likes = KeyedCloudSync<LikedSongEntity>(
            remote = FirestoreRemoteStore(user.collection("likedSongs")),
            trigger = musicDao.getLikedSongs(),
            readLocal = { musicDao.getLikedSongsOnce().filter { DocKeys.encode(it.id) != null } },
            keyOf = { DocKeys.encode(it.id).orEmpty() },
            fingerprint = CloudMappers::likedFingerprint,
            toData = CloudMappers::likedToData,
            fromData = CloudMappers::likedFromData,
            remoteWins = { _, _ -> false },
            applyRemote = { musicDao.insertLikedSong(it) },
            removeLocal = { key -> musicDao.deleteLikedSong(DocKeys.decode(key)) }
        )

        // Riwayat: hanya 50 terbaru. Penghapusan di cloud diabaikan karena itu hanya jendela yang bergeser.
        val history = KeyedCloudSync<PlayHistoryEntity>(
            remote = FirestoreRemoteStore(
                collection = user.collection("history"),
                query = user.collection("history")
                    .orderBy("playedAt", Query.Direction.DESCENDING)
                    .limit(HISTORY_LIMIT)
            ),
            trigger = musicDao.getRecentHistoryFlow(),
            readLocal = { musicDao.getRecentHistoryOnce().filter { DocKeys.encode(it.id) != null } },
            keyOf = { DocKeys.encode(it.id).orEmpty() },
            fingerprint = CloudMappers::historyFingerprint,
            toData = CloudMappers::historyToData,
            fromData = CloudMappers::historyFromData,
            remoteWins = { remote, local -> remote.playedAt > local.playedAt },
            applyRemote = { musicDao.insertPlayHistory(it) },
            removeLocal = null
        )

        val playlists = KeyedCloudSync<PlaylistSnapshot>(
            remote = FirestoreRemoteStore(user.collection("playlists")),
            trigger = combine(
                libraryDao.getPlaylists(),
                libraryDao.getAllPlaylistSongsAscending()
            ) { _, _ -> Unit },
            readLocal = { readPlaylistSnapshots() },
            keyOf = { it.key },
            fingerprint = CloudMappers::playlistFingerprint,
            toData = CloudMappers::playlistToData,
            fromData = CloudMappers::playlistFromData,
            remoteWins = CloudMappers::playlistRemoteWins,
            applyRemote = { applyRemotePlaylist(it) },
            removeLocal = { key -> removeLocalPlaylist(key) }
        )

        return listOf(likes, history, playlists)
    }

    private suspend fun readPlaylistSnapshots(): List<PlaylistSnapshot> {
        val songsByPlaylist = libraryDao.getAllPlaylistSongsOnce().groupBy { it.playlistId }
        return libraryDao.getPlaylistsOnce().map { playlist ->
            PlaylistSnapshot(
                createdAt = playlist.createdAt,
                name = playlist.name,
                updatedAt = playlist.updatedAt,
                songs = songsByPlaylist[playlist.id].orEmpty()
            )
        }
    }

    private suspend fun applyRemotePlaylist(remote: PlaylistSnapshot) {
        val existing = libraryDao.getPlaylistByCreatedAt(remote.createdAt)
        val id = if (existing == null) {
            libraryDao.insertPlaylist(
                PlaylistEntity(
                    name = remote.name,
                    createdAt = remote.createdAt,
                    updatedAt = remote.updatedAt
                )
            )
        } else {
            libraryDao.renamePlaylist(existing.id, remote.name, remote.updatedAt)
            existing.id
        }
        libraryDao.deletePlaylistSongs(id)
        remote.songs.forEach { song ->
            libraryDao.insertPlaylistSong(song.copy(id = 0L, playlistId = id))
        }
    }

    private suspend fun removeLocalPlaylist(key: String) {
        val createdAt = key.toLongOrNull() ?: return
        val playlist = libraryDao.getPlaylistByCreatedAt(createdAt) ?: return
        libraryDao.deletePlaylistSongs(playlist.id)
        libraryDao.deletePlaylistRow(playlist.id)
    }

    private suspend fun clearLocalUserData() {
        musicDao.clearLikedSongs()
        musicDao.clearPlayHistory()
        libraryDao.clearPlaylistSongs()
        libraryDao.clearPlaylists()
    }

    private fun reportError(error: Throwable) {
        val code = (error as? FirebaseFirestoreException)?.code
        val message = when (code) {
            // Offline: Firestore menyimpan perubahan dan mengirimnya nanti, jadi bukan kesalahan
            FirebaseFirestoreException.Code.UNAVAILABLE -> null
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Izin Firestore ditolak. Atur aturan keamanan di Firebase Console → Firestore → Rules."
            else -> "Sinkron cloud gagal: ${error.message ?: "kesalahan tidak diketahui"}"
        }
        if (message != null) _status.update { it.copy(error = message) }
    }

    private companion object {
        const val HISTORY_LIMIT = 50L
    }
}
