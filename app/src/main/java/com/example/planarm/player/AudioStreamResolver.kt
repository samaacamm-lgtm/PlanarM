package com.example.planarm.player

import com.example.planarm.data.preferences.AudioQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.stream.StreamInfo

/**
 * Lagu ini sendiri yang tidak bisa diputar (dihapus, privat, dibatasi umur atau wilayah, tanpa
 * audio). Beda dengan sinyal jelek: pemutar melewatinya, bukan mencoba lagi.
 */
class UnplayableSongException(message: String, cause: Throwable? = null) :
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
    private val qualityProvider: () -> AudioQuality = { AudioQuality.HIGH }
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
                // Kalau gagal dilempar sebagai exception, bukan memutar lagu contoh yang tidak ada
                // hubungannya. Lagu yang tidak tersedia ditandai UnplayableSongException (dilewati);
                // gangguan jaringan dibiarkan sebagai IOException biasa (dicoba lagi).
                val streamInfo = try {
                    StreamInfo.getInfo(ServiceList.YouTube, url)
                } catch (e: ContentNotAvailableException) {
                    // "Sign in to confirm you're not a bot" muncul karena permintaan terlalu rapat,
                    // bukan karena lagunya bermasalah: biarkan lolos sebagai gangguan sementara.
                    if (e.looksLikeBotCheck()) throw e
                    throw UnplayableSongException("Lagu tidak tersedia: ${e.message}", e)
                }
                val chosen = AudioQualitySelector.select(
                    streamInfo.audioStreams.filter { !it.content.isNullOrBlank() },
                    qualityProvider()
                ) { it.averageBitrate }
                chosen?.content
                    ?: throw UnplayableSongException("Stream audio tidak ditemukan untuk $videoId")
            }
        }
    }

    private fun Throwable.looksLikeBotCheck(): Boolean {
        val text = message.orEmpty()
        return javaClass.simpleName.contains("NotBot", ignoreCase = true) ||
            text.contains("not a bot", ignoreCase = true) ||
            text.contains("not a robot", ignoreCase = true)
    }

    companion object {
        private const val FALLBACK_STREAM_URL =
            "https://storage.googleapis.com/exoplayer-test-media-0/play.mp3"
    }
}
