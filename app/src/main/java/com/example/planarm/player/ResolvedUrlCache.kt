package com.example.planarm.player

import com.example.planarm.data.preferences.AudioQuality
import java.util.concurrent.ConcurrentHashMap

/**
 * Menyimpan sebentar URL stream hasil resolusi: seek membuka ulang data source, dan memanggil
 * NewPipe lagi tiap seek terasa lambat.
 *
 * URL YouTube terikat ke koneksi tempat ia dibuat, jadi bisa ditolak server (HTTP 403) saat sinyal
 * berpindah, misalnya dari Wi-Fi ke data seluler. Karena itu pemutar membuang entri sebuah lagu
 * setiap kali lagu itu gagal ([invalidate]) supaya percobaan berikutnya memakai URL baru.
 */
class ResolvedUrlCache(
    private val ttlMs: Long = DEFAULT_TTL_MS,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val entries = ConcurrentHashMap<String, Pair<String, Long>>()

    /** Kualitas ikut jadi kunci: ganti kualitas langsung berlaku di lagu berikutnya. */
    fun get(songId: String, quality: AudioQuality): String? {
        val entry = entries[key(songId, quality)] ?: return null
        return entry.first.takeIf { clock() - entry.second < ttlMs }
    }

    fun put(songId: String, quality: AudioQuality, url: String) {
        entries[key(songId, quality)] = url to clock()
    }

    /** Membuang URL lagu ini untuk semua pilihan kualitas. */
    fun invalidate(songId: String) {
        entries.keys.removeAll { it.startsWith("$songId$SEPARATOR") }
    }

    private fun key(songId: String, quality: AudioQuality) = "$songId$SEPARATOR${quality.name}"

    private companion object {
        const val SEPARATOR = "|"
        const val DEFAULT_TTL_MS = 15 * 60 * 1000L
    }
}
