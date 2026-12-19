package com.example.planarm.data.spotify

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** Sumber metadata playlist Spotify. Dipisah dari importer supaya mudah diganti saat tes. */
interface SpotifyPlaylistSource {
    /** Mengambil nama, sampul, dan daftar lagu; melempar [SpotifyImportException] bila gagal. */
    suspend fun fetch(playlistId: String): SpotifyPlaylist
}

/**
 * Mengambil halaman embed publik Spotify tanpa login atau API key, lalu membacanya dengan
 * [SpotifyPlaylistParser]. Halaman embed hanya memuat sekitar 100 lagu pertama sebuah playlist.
 */
class SpotifyEmbedSource(private val client: OkHttpClient) : SpotifyPlaylistSource {

    override suspend fun fetch(playlistId: String): SpotifyPlaylist = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://open.spotify.com/embed/playlist/$playlistId")
            .header("User-Agent", BROWSER_USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9")
            .build()

        val html = try {
            client.newCall(request).execute().use { response ->
                when {
                    response.code == 404 || response.code == 403 ->
                        throw SpotifyImportException.PlaylistUnavailable(
                            "Playlist tidak ditemukan atau bersifat privat. " +
                                "Hanya playlist publik yang bisa diimpor."
                        )

                    !response.isSuccessful ->
                        throw SpotifyImportException.Network(
                            "Spotify membalas dengan kode ${response.code}. Coba lagi sebentar lagi."
                        )

                    else -> response.body?.string().orEmpty()
                }
            }
        } catch (e: SpotifyImportException) {
            throw e
        } catch (e: IOException) {
            throw SpotifyImportException.Network(
                "Tidak bisa menghubungi Spotify. Periksa koneksi internetmu.",
                e
            )
        }

        SpotifyPlaylistParser.parse(html, playlistId)
    }

    private companion object {
        const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
    }
}
