package com.example.planarm

import com.example.planarm.data.spotify.SpotifyPlaylistUrl
import com.example.planarm.data.spotify.SpotifyUrlResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotifyPlaylistUrlTest {

    private val id = "37i9dQZF1DXcBWIGoYBM5M"

    private fun assertValid(input: String, expectedId: String = id) {
        assertEquals("input: $input", SpotifyUrlResult.Valid(expectedId), SpotifyPlaylistUrl.parse(input))
    }

    private fun invalidMessage(input: String): String {
        val result = SpotifyPlaylistUrl.parse(input)
        assertTrue("seharusnya tidak valid: $input", result is SpotifyUrlResult.Invalid)
        return (result as SpotifyUrlResult.Invalid).message
    }

    @Test
    fun berbagaiBentukLinkPlaylist_diambilIdnya() {
        assertValid("https://open.spotify.com/playlist/$id")
        assertValid("https://open.spotify.com/playlist/$id?si=abc123def456")
        assertValid("https://open.spotify.com/intl-id/playlist/$id?si=x")
        assertValid("https://open.spotify.com/embed/playlist/$id")
        assertValid("https://open.spotify.com/user/fardan/playlist/$id?si=x")
        assertValid("spotify:playlist:$id")
        assertValid("spotify:user:fardan:playlist:$id")
        assertValid(id)
    }

    @Test
    fun spasiDanTeksBagikanDiSekitarLink_diabaikan() {
        assertValid("  https://open.spotify.com/playlist/$id  \n")
        assertValid("Dengar playlist ini https://open.spotify.com/playlist/$id?si=1 ya")
    }

    @Test
    fun besarKecilHurufIdTetapUtuh() {
        val mixed = "AbCdEfGhIjKlMnOpQrStUv"
        assertValid("HTTPS://OPEN.SPOTIFY.COM/playlist/$mixed", mixed)
    }

    @Test
    fun inputKosong_memintaPenggunaMenempelLink() {
        assertTrue(invalidMessage("   ").contains("Tempel"))
    }

    @Test
    fun linkAlbumLaguDanArtis_ditolakDenganPesanJelas() {
        assertTrue(invalidMessage("https://open.spotify.com/album/$id").contains("album"))
        assertTrue(invalidMessage("https://open.spotify.com/track/$id").contains("lagu"))
        assertTrue(invalidMessage("spotify:artist:$id").contains("artis"))
    }

    @Test
    fun linkPendek_dijelaskanBelumDidukung() {
        assertTrue(invalidMessage("https://spotify.link/abc123").contains("spotify.link"))
    }

    @Test
    fun bukanLinkSpotify_ditolak() {
        assertTrue(invalidMessage("https://youtube.com/watch?v=abc").contains("bukan link Spotify"))
    }

    @Test
    fun idPlaylistTerlaluPendek_tidakDikenali() {
        assertTrue(invalidMessage("https://open.spotify.com/playlist/pendek").contains("tidak dikenali"))
    }
}
