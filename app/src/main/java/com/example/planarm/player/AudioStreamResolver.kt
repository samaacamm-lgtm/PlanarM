package com.example.planarm.player

import com.example.planarm.data.lyrics.SubtitleTrackCache
import com.example.planarm.data.lyrics.YoutubeSubtitles
import com.example.planarm.data.preferences.AudioQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.ExtractionException
import org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException
import org.schabi.newpipe.extractor.stream.StreamInfo

/**
 * Lagu ini sendiri yang tidak bisa diputar (dihapus, privat, dibatasi umur atau wilayah, tanpa
 * audio). Beda dengan sinyal jelek: pemutar melewatinya, bukan mencoba lagi.
 */
class UnplayableSongException(message: String, cause: Throwable? = null) :
    java.io.IOException(message, cause)

/**
 * YouTube menahan akses anonim dari jaringan/IP ini untuk sementara ("Sign in to confirm you're
 * not a bot"). Bukan salah lagunya: lagu berikutnya pun akan gagal, jadi pemutar tidak
 * melewatinya, hanya mencoba lagi dengan jeda lalu memberi tahu pengguna.
 */
class YoutubeBlockedException(message: String, cause: Throwable? = null) :
    java.io.IOException(message, cause)

interface AudioStreamResolver {
    suspend fun getAudioUrl(videoId: String): String
}

/**
 * @param offlineLookup mengembalikan URI file lokal kalau lagu sudah diunduh, atau null.
 * Lagu yang sudah diunduh diputar dari file (bisa offline) dan tidak memanggil YouTube lagi.
 */
class AudioStreamResolverImpl(
    private val offlineLookup: suspend (String) -> String? = { null },
    private val qualityProvider: () -> AudioQuality = { AudioQuality.HIGH },
    /** Diisi dengan daftar subtitle dari data YouTube yang toh sudah dimuat, untuk fitur lirik. */
    private val subtitleCache: SubtitleTrackCache = SubtitleTrackCache()
) : AudioStreamResolver {
    override suspend fun getAudioUrl(videoId: String): String {
        return withContext(Dispatchers.IO) {
            val offline = try {
                offlineLookup(videoId)
            } catch (e: Exception) {
                null
            }
            if (offline != null) return@withContext offline

            if (videoId.length < 5) {
                // ID contoh dari data dummy
                FALLBACK_STREAM_URL
            } else {
                val url = if (videoId.startsWith("http")) {
                    videoId
                } else {
                    "https://www.youtube.com/watch?v=$videoId"
                }
                resolveWithRecovery(url, videoId)
            }
        }
    }

    /**
     * Kalau gagal dilempar sebagai exception, bukan memutar lagu contoh yang tidak ada
     * hubungannya. Lagu yang tidak tersedia ditandai [UnplayableSongException] (dilewati);
     * gangguan jaringan dibiarkan sebagai IOException biasa (dicoba lagi).
     *
     * Kegagalan membaca data lagu atau "tidak ada stream audio" sering bukan salah lagunya,
     * melainkan cache NewPipe yang basi (lihat [NewPipeCaches]): cache dibersihkan lalu dicoba
     * sekali lagi sebelum lagu dinyatakan tidak bisa diputar.
     */
    private fun resolveWithRecovery(url: String, videoId: String): String {
        var failure: ExtractionException? = null
        val first = try {
            resolveUrl(url, videoId)
        } catch (e: ContentNotAvailableException) {
            throw e
        } catch (e: ExtractionException) {
            failure = e
            null
        }
        if (first != null) return first

        if (NewPipeCaches.reset()) {
            val second = try {
                resolveUrl(url, videoId)
            } catch (e: ContentNotAvailableException) {
                throw e
            } catch (e: ExtractionException) {
                failure = e
                null
            }
            if (second != null) return second
        }

        throw UnplayableSongException(
            failure?.let { "Gagal membaca data lagu: ${it.message}" }
                ?: "Stream audio tidak ditemukan untuk $videoId",
            failure
        )
    }

    /** null berarti YouTube tidak memberi satu pun stream audio yang bisa dipakai. */
    private fun resolveUrl(url: String, videoId: String): String? {
        val streamInfo = try {
            StreamInfo.getInfo(ServiceList.YouTube, url)
        } catch (e: SignInConfirmNotBotException) {
            // Turunan ParsingException (bukan ContentNotAvailableException). Membersihkan cache
            // NewPipe tidak menolong, karena yang menahan adalah YouTube, bukan data yang basi.
            throw YoutubeBlockedException("YouTube menahan akses dari jaringan ini untuk sementara", e)
        } catch (e: ContentNotAvailableException) {
            throw UnplayableSongException("Lagu tidak tersedia: ${e.message}", e)
        }
        if (!videoId.startsWith("http")) {
            // Gagal menyimpan subtitle tidak boleh menggagalkan pemutaran.
            runCatching { subtitleCache.put(videoId, YoutubeSubtitles.toTracks(streamInfo.subtitles)) }
        }
        return AudioQualitySelector.select(
            streamInfo.audioStreams.filter { !it.content.isNullOrBlank() },
            qualityProvider()
        ) { it.averageBitrate }?.content
    }

    companion object {
        private const val FALLBACK_STREAM_URL =
            "https://storage.googleapis.com/exoplayer-test-media-0/play.mp3"
    }
}
