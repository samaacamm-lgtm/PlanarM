package com.example.planarm.data.lyrics

import java.util.concurrent.ConcurrentHashMap

/**
 * Menyimpan daftar trek subtitle per video. Resolver audio mengisinya dari data YouTube yang
 * toh sudah dimuat saat lagu diputar, jadi membuka lirik tidak perlu bertanya ke YouTube lagi.
 * Daftar kosong berarti "sudah dicek, YouTube tidak punya subtitle", beda dengan belum dicek.
 */
class SubtitleTrackCache(
    private val ttlMs: Long = DEFAULT_TTL_MS,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val entries = ConcurrentHashMap<String, Pair<List<SubtitleTrack>, Long>>()

    fun get(videoId: String): List<SubtitleTrack>? {
        val entry = entries[videoId] ?: return null
        return entry.first.takeIf { clock() - entry.second < ttlMs }
    }

    fun put(videoId: String, tracks: List<SubtitleTrack>) {
        entries[videoId] = tracks to clock()
    }

    fun invalidate(videoId: String) {
        entries.remove(videoId)
    }

    private companion object {
        const val DEFAULT_TTL_MS = 30 * 60 * 1000L
    }
}
