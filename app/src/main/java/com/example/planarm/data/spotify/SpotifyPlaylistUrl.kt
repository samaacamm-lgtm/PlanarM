package com.example.planarm.data.spotify

sealed interface SpotifyUrlResult {
    data class Valid(val playlistId: String) : SpotifyUrlResult
    data class Invalid(val message: String) : SpotifyUrlResult
}

/**
 * Memvalidasi dan mengambil ID playlist (22 karakter) dari berbagai bentuk tautan Spotify:
 * `https://open.spotify.com/playlist/{id}?si=...`, `/intl-id/playlist/{id}`, `/embed/playlist/{id}`,
 * `/user/{nama}/playlist/{id}`, `spotify:playlist:{id}`, `spotify:user:{nama}:playlist:{id}`,
 * atau ID-nya saja.
 */
object SpotifyPlaylistUrl {

    private val bareId = Regex("""^[A-Za-z0-9]{22}$""")

    private val uri = Regex(
        """^spotify:(?:user:[^:\s]+:)?playlist:([A-Za-z0-9]{22})$""",
        RegexOption.IGNORE_CASE
    )

    private val url = Regex(
        """^https?://(?:open|play|embed)\.spotify\.com/(?:intl-[a-z]{2,3}(?:-[a-z]{2,4})?/)?""" +
            """(?:embed/)?(?:user/[^/\s]+/)?playlist/([A-Za-z0-9]{22})(?:[/?#]\S*)?$""",
        RegexOption.IGNORE_CASE
    )

    private val otherTypeUrl = Regex(
        """^https?://(?:open|play|embed)\.spotify\.com/(?:intl-[a-z-]+/)?(?:embed/)?""" +
            """(album|track|artist|show|episode)/""",
        RegexOption.IGNORE_CASE
    )

    private val otherTypeUri = Regex("""^spotify:(album|track|artist|show|episode):""", RegexOption.IGNORE_CASE)

    fun parse(input: String): SpotifyUrlResult {
        val text = input.trim()
        if (text.isEmpty()) return SpotifyUrlResult.Invalid("Tempel dulu link playlist Spotify-nya.")

        // Pengguna kadang menempel teks bagikan lengkap; ambil bagian yang berupa tautan saja.
        val candidate = text.split(Regex("""\s+""")).firstOrNull {
            it.startsWith("http", ignoreCase = true) || it.startsWith("spotify:", ignoreCase = true)
        } ?: text

        uri.matchEntire(candidate)?.let { return SpotifyUrlResult.Valid(it.groupValues[1]) }
        url.matchEntire(candidate)?.let { return SpotifyUrlResult.Valid(it.groupValues[1]) }
        if (bareId.matches(candidate)) return SpotifyUrlResult.Valid(candidate)

        val lower = candidate.lowercase()
        if ("spotify.link" in lower || "spotify.app.link" in lower) {
            return SpotifyUrlResult.Invalid(
                "Link pendek spotify.link belum didukung. Buka linknya di browser, lalu salin " +
                    "alamat lengkapnya (open.spotify.com/playlist/...)."
            )
        }
        val otherType = otherTypeUrl.find(candidate)?.groupValues?.get(1)
            ?: otherTypeUri.find(candidate)?.groupValues?.get(1)
        if (otherType != null) {
            return SpotifyUrlResult.Invalid("Link ini ${describeType(otherType)}, bukan playlist.")
        }
        if ("spotify" !in lower) {
            return SpotifyUrlResult.Invalid(
                "Ini bukan link Spotify. Contoh yang benar: https://open.spotify.com/playlist/..."
            )
        }
        return SpotifyUrlResult.Invalid(
            "Format link playlist Spotify tidak dikenali. Contoh yang benar: " +
                "https://open.spotify.com/playlist/..."
        )
    }

    private fun describeType(type: String): String = when (type.lowercase()) {
        "album" -> "milik sebuah album"
        "track" -> "milik sebuah lagu"
        "artist" -> "milik seorang artis"
        "show" -> "milik sebuah podcast"
        else -> "milik sebuah episode podcast"
    }
}
