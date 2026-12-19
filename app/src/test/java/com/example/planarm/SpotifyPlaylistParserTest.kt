package com.example.planarm

import com.example.planarm.data.spotify.SpotifyImportException
import com.example.planarm.data.spotify.SpotifyPlaylistParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class SpotifyPlaylistParserTest {

    private val id = "37i9dQZF1DXcBWIGoYBM5M"

    private fun page(json: String) =
        """<!DOCTYPE html><html><head></head><body><script id="__NEXT_DATA__" type="application/json">$json</script></body></html>"""

    // Bentuknya meniru halaman embed Spotify: lagu di entity.trackList, artis di "subtitle" dengan
    // spasi tak-putus (\u00a0), durasi dalam milidetik.
    private val sample = page(
        """{"props":{"pageProps":{"state":{"data":{"entity":{
            "type":"playlist","name":"Santai Sore","title":"Santai Sore","subtitle":"Fardan",
            "coverArt":{"sources":[{"url":"https://img/kecil.jpg","width":64},{"url":"https://img/besar.jpg","width":640}]},
            "trackList":[
              {"uri":"spotify:track:aaa","title":"Hati-Hati di Jalan","subtitle":"Tulus","duration":246000,"isPlayable":true},
              {"uri":"spotify:track:bbb","title":"Duet","subtitle":"Artis Satu,\u00a0Artis Dua","duration":200500.0},
              {"uri":"spotify:episode:ccc","title":"Episode Podcast","subtitle":"Host","duration":1000},
              {"uri":"spotify:track:ddd","title":"   ","subtitle":"Tanpa Judul","duration":1}
            ]}}}}}}"""
    )

    @Test
    fun namaSampulDanLagu_terbaca() {
        val playlist = SpotifyPlaylistParser.parse(sample, id)

        assertEquals(id, playlist.id)
        assertEquals("Santai Sore", playlist.name)
        assertEquals("https://img/besar.jpg", playlist.coverUrl)
        assertEquals(2, playlist.tracks.size)
        assertEquals("Hati-Hati di Jalan", playlist.tracks[0].title)
        assertEquals("Tulus", playlist.tracks[0].artist)
        assertEquals(246000L, playlist.tracks[0].durationMs)
    }

    @Test
    fun spasiTakPutusDiantaraArtis_dirapikan_danDurasiDesimalDibulatkan() {
        val track = SpotifyPlaylistParser.parse(sample, id).tracks[1]

        assertEquals("Artis Satu, Artis Dua", track.artist)
        assertEquals(200500L, track.durationMs)
        assertEquals("Duet - Artis Satu, Artis Dua", track.label)
    }

    @Test
    fun episodePodcastDanJudulKosong_dilewati() {
        val titles = SpotifyPlaylistParser.parse(sample, id).tracks.map { it.title }

        assertEquals(listOf("Hati-Hati di Jalan", "Duet"), titles)
    }

    @Test
    fun jalurBergeser_trackListTetapDitemukan() {
        val html = page(
            """{"props":{"pageProps":{"lain":{"bersarang":[{"name":"Playlist Pindah","trackList":[
                {"title":"A","subtitle":"B","duration":1}]}]}}}}"""
        )

        val playlist = SpotifyPlaylistParser.parse(html, id)

        assertEquals("Playlist Pindah", playlist.name)
        assertEquals(1, playlist.tracks.size)
        assertNull(playlist.coverUrl)
    }

    @Test
    fun artisDariDaftarArtists_dipakaiBilaSubtitleTidakAda() {
        val html = page(
            """{"props":{"pageProps":{"state":{"data":{"entity":{"name":"X","trackList":[
                {"title":"Lagu","artists":[{"name":"Satu"},{"name":"Dua"}],"duration":5}]}}}}}}"""
        )

        assertEquals("Satu, Dua", SpotifyPlaylistParser.parse(html, id).tracks.single().artist)
    }

    @Test
    fun playlistPrivatAtauTidakAda_dilaporkanTidakTersedia() {
        val html = page("""{"props":{"pageProps":{"status":404}}}""")

        assertThrows(SpotifyImportException.PlaylistUnavailable::class.java) {
            SpotifyPlaylistParser.parse(html, id)
        }
    }

    @Test
    fun halamanTanpaDataNextJs_dilaporkanGagalDibaca() {
        assertThrows(SpotifyImportException.ParseFailed::class.java) {
            SpotifyPlaylistParser.parse("<html><body>Tidak ada apa-apa</body></html>", id)
        }
    }

    @Test
    fun jsonRusak_dilaporkanGagalDibaca() {
        assertThrows(SpotifyImportException.ParseFailed::class.java) {
            SpotifyPlaylistParser.parse(page("{rusak"), id)
        }
    }

    @Test
    fun trackListBukanDaftar_dilaporkanGagalDibaca() {
        val html = page("""{"props":{"pageProps":{"state":{"data":{"entity":{"name":"X","trackList":"salah"}}}}}}""")

        assertThrows(SpotifyImportException.ParseFailed::class.java) {
            SpotifyPlaylistParser.parse(html, id)
        }
    }
}
