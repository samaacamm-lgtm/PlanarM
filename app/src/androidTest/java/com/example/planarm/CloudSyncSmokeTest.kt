package com.example.planarm

import android.content.Context
import android.util.Log
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.planarm.data.cloud.CloudSyncManager
import com.example.planarm.data.local.PlanarMDatabase
import com.example.planarm.data.local.entity.LikedSongEntity
import com.example.planarm.data.local.entity.PlayHistoryEntity
import com.example.planarm.data.local.entity.PlaylistEntity
import com.example.planarm.data.local.entity.PlaylistSongEntity
import com.example.planarm.data.preferences.AppPreferences
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Uji asap di emulator: memuat Firestore sungguhan (kelas, protobuf, thread) dan menjalankan
 * seluruh jalur sinkronisasi dengan ID lagu yang aneh. Tanpa login, Firestore menolak penulisan
 * (PERMISSION_DENIED) — itu wajar dan hanya dicatat. Yang diuji: tidak ada crash.
 */
@RunWith(AndroidJUnit4::class)
class CloudSyncSmokeTest {

    private lateinit var context: Context
    private lateinit var db: PlanarMDatabase

    private val awkwardIds = listOf(
        "dQw4w9WgXcQ",
        "-abc_DEF123",
        "https://www.youtube.com/watch?v=abc&list=RD1/xyz",
        "a/b/c",
        "夜に駆ける",
        "judul spasi + plus",
        ".",
        "__x__",
        "",
        " "
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, PlanarMDatabase::class.java).build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun applicationAndFirebaseStartCleanly() {
        val app = context as PlanarMApplication
        assertNotNull(app.cloudSync)
        assertNotNull(FirebaseApp.getInstance())
        assertNotNull(FirebaseFirestore.getInstance())
    }

    @Test
    fun syncPipelineSurvivesAwkwardData() {
        val musicDao = db.musicDao()
        val libraryDao = db.libraryDao()

        runBlocking {
            awkwardIds.forEachIndexed { index, id ->
                musicDao.insertLikedSong(
                    LikedSongEntity(
                        id = id, title = "Lagu $index", artist = "Artis", duration = "3:00",
                        thumbUrl = "", likedAt = 1_000L + index
                    )
                )
                musicDao.insertPlayHistory(
                    PlayHistoryEntity(
                        id = id, title = "Lagu $index", artist = "Artis", duration = "3:00",
                        thumbUrl = "", playedAt = 2_000L + index
                    )
                )
            }
            val playlistId = libraryDao.insertPlaylist(
                PlaylistEntity(name = "Uji", createdAt = 1L, updatedAt = 2L)
            )
            awkwardIds.forEach { id ->
                libraryDao.insertPlaylistSong(
                    PlaylistSongEntity(
                        playlistId = playlistId, songId = id, title = "Lagu $id",
                        artist = "Artis", duration = "3:00", thumbUrl = ""
                    )
                )
            }
        }

        val errors = CopyOnWriteArrayList<Throwable>()
        val scope = CoroutineScope(
            SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, error -> errors += error }
        )
        val userDoc = FirebaseFirestore.getInstance()
            .collection("smoke_test")
            .document(UUID.randomUUID().toString())

        val manager = CloudSyncManager(musicDao, libraryDao, AppPreferences(context))
        val syncers = manager.buildSyncers(userDoc)
        syncers.forEach { sync ->
            sync.start(scope = scope, onSynced = {}, onError = { errors += it })
        }

        Thread.sleep(10_000)

        // Ubah data lokal saat sinkron berjalan: suka baru, hapus, riwayat baru
        runBlocking {
            musicDao.insertLikedSong(
                LikedSongEntity(
                    id = "lagu-baru", title = "Baru", artist = "Artis", duration = "2:00",
                    thumbUrl = "", likedAt = 9_000L
                )
            )
            musicDao.deleteLikedSong(awkwardIds[0])
            musicDao.insertPlayHistory(
                PlayHistoryEntity(
                    id = "https://x/y?v=1", title = "Riwayat baru", artist = "Artis",
                    duration = "2:00", thumbUrl = "", playedAt = 9_500L
                )
            )
        }

        Thread.sleep(5_000)
        syncers.forEach { it.stop() }
        scope.cancel()

        Log.i(TAG, "Kesalahan yang dilaporkan (${errors.size}): " +
            errors.joinToString(" | ") { "${it.javaClass.simpleName}: ${it.message}" })

        // PERMISSION_DENIED / UNAVAILABLE dari server itu wajar; yang tidak boleh ada adalah
        // kesalahan pemrograman (nama dokumen tidak sah, null, tipe salah, dll).
        val unexpected = errors.filter {
            it is IllegalArgumentException ||
                it is IllegalStateException ||
                it is NullPointerException ||
                it is ClassCastException ||
                it is NoSuchMethodError ||
                it is NoClassDefFoundError
        }
        assertTrue("Kesalahan tak terduga: $unexpected", unexpected.isEmpty())
    }

    private companion object {
        const val TAG = "SmokeTest"
    }
}
