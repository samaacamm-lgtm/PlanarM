package com.example.planarm.data.lyrics

import com.example.planarm.player.YoutubeBlockedException
import java.io.IOException
import kotlinx.coroutines.CancellationException

/**
 * Mengambil lirik dari subtitle yang disediakan YouTube. Kalau YouTube tidak punya subtitle untuk
 * lagu itu, hasilnya [LyricsResult.NotAvailable]; lirik tidak dicari dari sumber lain.
 *
 * Sumber datanya diteruskan lewat konstruktor ([fetchTracks] = NewPipe, [download] = HTTP) agar
 * alurnya bisa dites tanpa jaringan.
 */
class LyricsRepository(
    private val trackCache: SubtitleTrackCache,
    private val fetchTracks: suspend (String) -> List<SubtitleTrack>,
    private val download: suspend (String) -> String
) {

    /**
     * @param preferredKey [SubtitleTrack.key] trek yang dipilih pengguna; null = pilih otomatis.
     */
    suspend fun load(videoId: String, preferredKey: String? = null): LyricsResult {
        if (!VIDEO_ID.matches(videoId)) return LyricsResult.NotAvailable
        return try {
            attempt(videoId, preferredKey, allowRefetch = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: YoutubeBlockedException) {
            LyricsResult.Failed(BLOCKED_MESSAGE)
        } catch (e: Exception) {
            LyricsResult.Failed("Gagal memuat lirik: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private suspend fun attempt(videoId: String, preferredKey: String?, allowRefetch: Boolean): LyricsResult {
        val cached = trackCache.get(videoId)
        val tracks = cached ?: fetchTracks(videoId).also { trackCache.put(videoId, it) }
        if (tracks.isEmpty()) return LyricsResult.NotAvailable

        val selected = tracks.firstOrNull { it.key == preferredKey }
            ?: LyricsTrackPicker.pick(tracks)
            ?: return LyricsResult.NotAvailable

        // URL trek yang tersimpan bisa sudah kedaluwarsa: ambil daftar trek yang baru, sekali saja.
        val canRetryFresh = cached != null && allowRefetch
        val body = try {
            download(LyricsParser.withJson3Format(selected.url))
        } catch (e: IOException) {
            if (canRetryFresh) {
                trackCache.invalidate(videoId)
                return attempt(videoId, preferredKey, allowRefetch = false)
            }
            throw e
        }
        if (body.isBlank()) {
            if (canRetryFresh) {
                trackCache.invalidate(videoId)
                return attempt(videoId, preferredKey, allowRefetch = false)
            }
            return LyricsResult.Failed(EMPTY_MESSAGE)
        }

        val lines = LyricsParser.parseJson3(body)
        if (lines.isEmpty()) return LyricsResult.NotAvailable
        return LyricsResult.Available(tracks = tracks, selected = selected, lines = lines)
    }

    companion object {
        private val VIDEO_ID = Regex("""^[A-Za-z0-9_-]{11}$""")

        const val BLOCKED_MESSAGE =
            "YouTube sedang memblokir akses dari jaringan ini, jadi lirik belum bisa dimuat. " +
                "Coba ganti jaringan atau tunggu beberapa menit."
        const val EMPTY_MESSAGE =
            "YouTube tidak memberikan isi subtitle saat ini. Coba lagi nanti."
    }
}
