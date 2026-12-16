package com.example.planarm.data.cloud

import com.example.planarm.data.local.entity.LikedSongEntity
import com.example.planarm.data.local.entity.PlayHistoryEntity
import com.example.planarm.data.local.entity.PlaylistSongEntity

/** Daftar putar beserta lagunya sebagai satu dokumen cloud (kunci = waktu dibuat). */
data class PlaylistSnapshot(
    val createdAt: Long,
    val name: String,
    val updatedAt: Long,
    val songs: List<PlaylistSongEntity>
) {
    val key: String
        get() = createdAt.toString()
}

/** Konversi antara data lokal (Room) dan dokumen Firestore. */
object CloudMappers {

    // ---- Lagu disukai: users/{uid}/likedSongs/{songId} ----

    fun likedFingerprint(song: LikedSongEntity): String = song.id

    fun likedToData(song: LikedSongEntity): Map<String, Any?> = mapOf(
        "title" to song.title,
        "artist" to song.artist,
        "duration" to song.duration,
        "thumbUrl" to song.thumbUrl,
        "uploaderUrl" to song.uploaderUrl,
        "coverColorHex" to song.coverColorHex,
        "serviceId" to song.serviceId,
        "likedAt" to song.likedAt
    )

    fun likedFromData(key: String, data: Map<String, Any?>): LikedSongEntity? {
        val title = data.text("title") ?: return null
        return LikedSongEntity(
            id = DocKeys.decode(key),
            title = title,
            artist = data.text("artist").orEmpty(),
            duration = data.text("duration").orEmpty(),
            thumbUrl = data.text("thumbUrl").orEmpty(),
            coverColorHex = data.text("coverColorHex"),
            uploaderUrl = data.text("uploaderUrl"),
            serviceId = data.number("serviceId")?.toInt() ?: 0,
            likedAt = data.number("likedAt") ?: System.currentTimeMillis()
        )
    }

    // ---- Riwayat: users/{uid}/history/{songId} ----

    fun historyFingerprint(song: PlayHistoryEntity): String = "${song.id}|${song.playedAt}"

    fun historyToData(song: PlayHistoryEntity): Map<String, Any?> = mapOf(
        "title" to song.title,
        "artist" to song.artist,
        "duration" to song.duration,
        "thumbUrl" to song.thumbUrl,
        "uploaderUrl" to song.uploaderUrl,
        "coverColorHex" to song.coverColorHex,
        "serviceId" to song.serviceId,
        "playedAt" to song.playedAt
    )

    fun historyFromData(key: String, data: Map<String, Any?>): PlayHistoryEntity? {
        val title = data.text("title") ?: return null
        return PlayHistoryEntity(
            id = DocKeys.decode(key),
            title = title,
            artist = data.text("artist").orEmpty(),
            duration = data.text("duration").orEmpty(),
            thumbUrl = data.text("thumbUrl").orEmpty(),
            coverColorHex = data.text("coverColorHex"),
            uploaderUrl = data.text("uploaderUrl"),
            serviceId = data.number("serviceId")?.toInt() ?: 0,
            playedAt = data.number("playedAt") ?: System.currentTimeMillis()
        )
    }

    // ---- Daftar putar: users/{uid}/playlists/{createdAt} ----

    fun playlistFingerprint(playlist: PlaylistSnapshot): String =
        "${playlist.name}|${playlist.updatedAt}|${playlist.songs.joinToString(",") { it.songId }}"

    /**
     * Urutan total yang sama di semua perangkat: yang diubah lebih akhir menang; kalau sama,
     * sidik jari yang lebih besar menang. Tanpa pemecah seri, dua perangkat bisa saling menimpa.
     */
    fun playlistRemoteWins(remote: PlaylistSnapshot, local: PlaylistSnapshot): Boolean =
        remote.updatedAt > local.updatedAt ||
            (remote.updatedAt == local.updatedAt &&
                playlistFingerprint(remote) > playlistFingerprint(local))

    fun playlistToData(playlist: PlaylistSnapshot): Map<String, Any?> = mapOf(
        "name" to playlist.name,
        "createdAt" to playlist.createdAt,
        "updatedAt" to playlist.updatedAt,
        "songs" to playlist.songs.map { song ->
            mapOf(
                "id" to song.songId,
                "title" to song.title,
                "artist" to song.artist,
                "duration" to song.duration,
                "thumbUrl" to song.thumbUrl,
                "uploaderUrl" to song.uploaderUrl,
                "serviceId" to song.serviceId,
                "addedAt" to song.addedAt
            )
        }
    )

    fun playlistFromData(key: String, data: Map<String, Any?>): PlaylistSnapshot? {
        val createdAt = key.toLongOrNull() ?: return null
        val name = data.text("name") ?: return null
        val songs = (data["songs"] as? List<*>).orEmpty().mapNotNull { raw ->
            val map = (raw as? Map<*, *>)
                ?.entries
                ?.associate { it.key.toString() to it.value }
                ?: return@mapNotNull null
            val songId = map.text("id") ?: return@mapNotNull null
            PlaylistSongEntity(
                playlistId = 0L,
                songId = songId,
                title = map.text("title").orEmpty(),
                artist = map.text("artist").orEmpty(),
                duration = map.text("duration").orEmpty(),
                thumbUrl = map.text("thumbUrl").orEmpty(),
                uploaderUrl = map.text("uploaderUrl"),
                serviceId = map.number("serviceId")?.toInt() ?: 0,
                addedAt = map.number("addedAt") ?: System.currentTimeMillis()
            )
        }
        return PlaylistSnapshot(
            createdAt = createdAt,
            name = name,
            updatedAt = data.number("updatedAt") ?: createdAt,
            songs = songs
        )
    }

    private fun Map<String, Any?>.text(key: String): String? = this[key] as? String

    private fun Map<String, Any?>.number(key: String): Long? = (this[key] as? Number)?.toLong()
}
