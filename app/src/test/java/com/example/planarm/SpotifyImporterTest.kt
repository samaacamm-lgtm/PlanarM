package com.example.planarm

import com.example.planarm.data.repository.AddSongResult
import com.example.planarm.data.spotify.SpotifyImportException
import com.example.planarm.data.spotify.SpotifyImportProgress
import com.example.planarm.data.spotify.SpotifyImporter
import com.example.planarm.data.spotify.SpotifyPlaylist
import com.example.planarm.data.spotify.SpotifyPlaylistSource
import com.example.planarm.data.spotify.SpotifyTrack
import com.example.planarm.ui.data.DummySong
import com.example.planarm.ui.theme.CoverBlue
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotifyImporterTest {

    private val id = "37i9dQZF1DXcBWIGoYBM5M"
    private val url = "https://open.spotify.com/playlist/$id?si=abc"

    private fun song(songId: String) = DummySong(
        id = songId, title = "Judul $songId", artist = "Artis", duration = "3:00", coverColor = CoverBlue
    )

    private fun tracks(count: Int) = (1..count).map { SpotifyTrack("Judul $it", "Artis", 1000L) }

    private class FakeSource(
        private val playlist: SpotifyPlaylist? = null,
        private val failure: SpotifyImportException? = null
    ) : SpotifyPlaylistSource {
        var fetchedId: String? = null

        override suspend fun fetch(playlistId: String): SpotifyPlaylist {
            fetchedId = playlistId
            failure?.let { throw it }
            return playlist!!
        }
    }

    private fun playlist(trackList: List<SpotifyTrack>, name: String = "Santai Sore") =
        SpotifyPlaylist(id = id, name = name, coverUrl = "https://img/c.jpg", tracks = trackList)

    @Test
    fun laguDimasukkanBerurutan_yangTidakDitemukanDicatat() {
        runBlocking {
            val queries = mutableListOf<String>()
            val created = mutableListOf<String>()
            val addedIds = mutableListOf<String>()
            val progress = mutableListOf<SpotifyImportProgress>()
            val importer = SpotifyImporter(
                source = FakeSource(playlist(tracks(5))),
                searchSongs = { query ->
                    queries += query
                    if (query.startsWith("Judul 3 ")) {
                        Result.success(emptyList())
                    } else {
                        Result.success(listOf(song("yt-" + query.substringAfter("Judul ").substringBefore(" "))))
                    }
                },
                createPlaylist = { name ->
                    created += name
                    7L
                },
                addSong = { playlistId, song ->
                    assertEquals(7L, playlistId)
                    addedIds += song.id
                    AddSongResult.ADDED
                },
                batchDelayMs = 0L
            )

            val summary = importer.importPlaylist(url) { progress += it }

            assertEquals(listOf("Santai Sore"), created)
            assertEquals(listOf("yt-1", "yt-2", "yt-4", "yt-5"), addedIds)
            assertEquals(5, summary.total)
            assertEquals(4, summary.added)
            assertEquals(0, summary.duplicates)
            assertEquals(listOf("Judul 3 - Artis"), summary.failedTracks.map { it.label })
            assertEquals(7L, summary.localPlaylistId)
            assertEquals("https://img/c.jpg", summary.coverUrl)
            assertFalse(summary.mayBeTruncated)
            assertTrue(queries.contains("Judul 1 Artis"))

            assertEquals(SpotifyImportProgress.Stage.FETCHING, progress.first().stage)
            assertEquals(5, progress.last().done)
            assertEquals(5, progress.last().total)
            assertEquals("Santai Sore", progress.last().playlistName)
        }
    }

    @Test
    fun hasilTeratasPencarianBawaanYangDipilih() {
        runBlocking {
            val addedIds = mutableListOf<String>()
            val importer = SpotifyImporter(
                source = FakeSource(playlist(tracks(1))),
                searchSongs = { Result.success(listOf(song("teratas"), song("kedua"), song("ketiga"))) },
                createPlaylist = { 1L },
                addSong = { _, song ->
                    addedIds += song.id
                    AddSongResult.ADDED
                },
                batchDelayMs = 0L
            )

            importer.importPlaylist(url)

            assertEquals(listOf("teratas"), addedIds)
        }
    }

    @Test
    fun tidakAdaLaguYangDitemukan_daftarPutarTidakDibuat() {
        runBlocking {
            var createCalls = 0
            val importer = SpotifyImporter(
                source = FakeSource(playlist(tracks(4))),
                searchSongs = { Result.success(emptyList()) },
                createPlaylist = {
                    createCalls++
                    1L
                },
                addSong = { _, _ -> AddSongResult.ADDED },
                batchDelayMs = 0L
            )

            val summary = importer.importPlaylist(url)

            assertEquals(0, createCalls)
            assertNull(summary.localPlaylistId)
            assertEquals(0, summary.added)
            assertEquals(4, summary.failedTracks.size)
        }
    }

    @Test
    fun laguBerbedaDenganHasilSama_tidakDimasukkanDuaKali() {
        runBlocking {
            val seen = mutableSetOf<String>()
            val importer = SpotifyImporter(
                source = FakeSource(playlist(tracks(2))),
                searchSongs = { Result.success(listOf(song("sama"))) },
                createPlaylist = { 1L },
                addSong = { _, song ->
                    if (seen.add(song.id)) AddSongResult.ADDED else AddSongResult.ALREADY_EXISTS
                },
                batchDelayMs = 0L
            )

            val summary = importer.importPlaylist(url)

            assertEquals(1, summary.added)
            assertEquals(1, summary.duplicates)
            assertTrue(summary.failedTracks.isEmpty())
        }
    }

    @Test
    fun errorPencarian_dicobaSekaliLagiLaluBerhasil() {
        runBlocking {
            var attempts = 0
            val importer = SpotifyImporter(
                source = FakeSource(playlist(tracks(1))),
                searchSongs = {
                    attempts++
                    if (attempts == 1) Result.failure(RuntimeException("jaringan putus")) else Result.success(listOf(song("ok")))
                },
                createPlaylist = { 1L },
                addSong = { _, _ -> AddSongResult.ADDED },
                batchDelayMs = 0L
            )

            val summary = importer.importPlaylist(url)

            assertEquals(2, attempts)
            assertEquals(1, summary.added)
        }
    }

    @Test
    fun errorPencarianTerus_masukDaftarGagalSetelahSatuKaliCobaUlang() {
        runBlocking {
            var attempts = 0
            val importer = SpotifyImporter(
                source = FakeSource(playlist(tracks(1))),
                searchSongs = {
                    attempts++
                    Result.failure(RuntimeException("offline"))
                },
                createPlaylist = { 1L },
                addSong = { _, _ -> AddSongResult.ADDED },
                batchDelayMs = 0L
            )

            val summary = importer.importPlaylist(url)

            assertEquals(2, attempts)
            assertEquals(1, summary.failedTracks.size)
        }
    }

    @Test
    fun pencarianBerjalanMaksimalTigaSekaligus() {
        runBlocking {
            var running = 0
            var maxRunning = 0
            val importer = SpotifyImporter(
                source = FakeSource(playlist(tracks(7))),
                searchSongs = { query ->
                    running++
                    maxRunning = maxOf(maxRunning, running)
                    delay(5)
                    running--
                    Result.success(listOf(song(query)))
                },
                createPlaylist = { 1L },
                addSong = { _, _ -> AddSongResult.ADDED },
                batchDelayMs = 0L
            )

            val summary = importer.importPlaylist(url)

            assertEquals(3, maxRunning)
            assertEquals(7, summary.added)
        }
    }

    @Test
    fun playlistSeratusLagu_ditandaiMungkinTerpotong() {
        runBlocking {
            val importer = SpotifyImporter(
                source = FakeSource(playlist(tracks(100))),
                searchSongs = { query -> Result.success(listOf(song(query))) },
                createPlaylist = { 1L },
                addSong = { _, _ -> AddSongResult.ADDED },
                batchDelayMs = 0L
            )

            assertTrue(importer.importPlaylist(url).mayBeTruncated)
        }
    }

    @Test
    fun linkTidakValid_ditolakTanpaMenghubungiSpotify() {
        val source = FakeSource(playlist(tracks(1)))
        val importer = SpotifyImporter(
            source = source,
            searchSongs = { Result.success(emptyList()) },
            createPlaylist = { 1L },
            addSong = { _, _ -> AddSongResult.ADDED },
            batchDelayMs = 0L
        )

        assertThrows(SpotifyImportException.InvalidUrl::class.java) {
            runBlocking { importer.importPlaylist("bukan link") }
        }
        assertNull(source.fetchedId)
    }

    @Test
    fun playlistPrivat_errornyaDilanjutkan_danTidakAdaDaftarPutarDibuat() {
        var createCalls = 0
        val importer = SpotifyImporter(
            source = FakeSource(failure = SpotifyImportException.PlaylistUnavailable("privat")),
            searchSongs = { Result.success(emptyList()) },
            createPlaylist = {
                createCalls++
                1L
            },
            addSong = { _, _ -> AddSongResult.ADDED },
            batchDelayMs = 0L
        )

        assertThrows(SpotifyImportException.PlaylistUnavailable::class.java) {
            runBlocking { importer.importPlaylist(url) }
        }
        assertEquals(0, createCalls)
    }

    @Test
    fun playlistKosong_dilaporkan() {
        val importer = SpotifyImporter(
            source = FakeSource(playlist(emptyList())),
            searchSongs = { Result.success(emptyList()) },
            createPlaylist = { 1L },
            addSong = { _, _ -> AddSongResult.ADDED },
            batchDelayMs = 0L
        )

        assertThrows(SpotifyImportException.EmptyPlaylist::class.java) {
            runBlocking { importer.importPlaylist(url) }
        }
    }
}
