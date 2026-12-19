package com.example.planarm.data.spotify

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Membaca halaman embed playlist Spotify (`open.spotify.com/embed/playlist/{id}`). Datanya ada di
 * `<script id="__NEXT_DATA__">` pada `props.pageProps.state.data.entity`, dengan daftar lagu di
 * `trackList` (`title`, `subtitle` = artis, `duration` dalam milidetik).
 *
 * Penelusurannya sengaja longgar: kalau jalurnya bergeser, `trackList` dicari di seluruh JSON.
 */
object SpotifyPlaylistParser {

    private val nextData = Regex(
        """<script[^>]*\bid\s*=\s*["']__NEXT_DATA__["'][^>]*>(.*?)</script>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )

    fun parse(html: String, playlistId: String): SpotifyPlaylist {
        val raw = nextData.find(html)?.groupValues?.get(1)?.trim()
        if (raw.isNullOrEmpty()) {
            throw SpotifyImportException.ParseFailed(
                "Data playlist tidak ditemukan di halaman Spotify. Format halamannya mungkin berubah."
            )
        }
        val root = try {
            Json.parseToJsonElement(raw)
        } catch (e: Exception) {
            throw SpotifyImportException.ParseFailed("Data playlist dari Spotify tidak bisa dibaca.", e)
        }

        val entity = (root.at("props", "pageProps", "state", "data", "entity") as? JsonObject)
            ?: root.findObjectWithKey("trackList", depth = 0)
            ?: throw SpotifyImportException.PlaylistUnavailable(
                "Playlist tidak ditemukan atau bersifat privat. Hanya playlist publik yang bisa diimpor."
            )

        val trackList = entity["trackList"] as? JsonArray
            ?: throw SpotifyImportException.ParseFailed("Daftar lagu playlist tidak ditemukan di halaman Spotify.")

        val tracks = trackList.mapNotNull { (it as? JsonObject)?.toTrack() }
        val name = clean(entity.string("name") ?: entity.string("title")).ifEmpty { "Playlist Spotify" }

        return SpotifyPlaylist(
            id = playlistId,
            name = name,
            coverUrl = entity.coverUrl(),
            tracks = tracks
        )
    }

    private fun JsonObject.toTrack(): SpotifyTrack? {
        // Episode podcast kadang ikut ada di playlist; bukan lagu, jadi dilewati.
        if (string("uri")?.contains(":episode:") == true) return null
        val title = clean(string("title") ?: string("name"))
        if (title.isEmpty()) return null
        val artist = clean(string("subtitle") ?: artistsFromArray())
        val duration = long("duration") ?: long("durationMs") ?: long("duration_ms") ?: 0L
        return SpotifyTrack(title = title, artist = artist, durationMs = duration)
    }

    private fun JsonObject.artistsFromArray(): String? {
        val artists = this["artists"] as? JsonArray ?: return null
        return artists.mapNotNull { (it as? JsonObject)?.string("name") }
            .takeIf { it.isNotEmpty() }
            ?.joinToString(", ")
    }

    private fun JsonObject.coverUrl(): String? {
        val sources = (this["coverArt"] as? JsonObject)?.get("sources") as? JsonArray
            ?: ((this["visualIdentity"] as? JsonObject)?.get("image") as? JsonArray)
        val best = sources
            ?.mapNotNull { it as? JsonObject }
            ?.maxByOrNull { it.long("width") ?: it.long("maxWidth") ?: 0L }
        return best?.string("url")?.takeIf { it.isNotBlank() }
    }

    /** Spotify memakai spasi tak-putus (U+00A0) di antara nama artis; rapikan jadi spasi biasa. */
    private fun clean(text: String?): String =
        text.orEmpty().replace('\u00a0', ' ').replace(Regex("""\s+"""), " ").trim()

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.long(key: String): Long? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        return primitive.longOrNull ?: primitive.doubleOrNull?.toLong()
    }

    private fun JsonElement.at(vararg keys: String): JsonElement? {
        var current: JsonElement? = this
        for (key in keys) current = (current as? JsonObject)?.get(key)
        return current
    }

    private fun JsonElement.findObjectWithKey(key: String, depth: Int): JsonObject? {
        if (depth > MAX_SEARCH_DEPTH) return null
        val element = this
        if (element is JsonObject) {
            if (element.containsKey(key)) return element
            for (child in element.values) {
                child.findObjectWithKey(key, depth + 1)?.let { return it }
            }
        } else if (element is JsonArray) {
            for (child in element) {
                child.findObjectWithKey(key, depth + 1)?.let { return it }
            }
        }
        return null
    }

    private const val MAX_SEARCH_DEPTH = 8
}
