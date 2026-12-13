package com.example.planarm.player

import com.example.planarm.data.preferences.AudioQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfo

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
                // Kalau gagal dilempar sebagai exception: pemutar melaporkan error dan melompat ke
                // lagu berikutnya, bukan memutar lagu contoh yang tidak ada hubungannya.
                val streamInfo = StreamInfo.getInfo(ServiceList.YouTube, url)
                val chosen = AudioQualitySelector.select(
                    streamInfo.audioStreams.filter { !it.content.isNullOrBlank() },
                    qualityProvider()
                ) { it.averageBitrate }
                chosen?.content
                    ?: throw java.io.IOException("Stream audio tidak ditemukan untuk $videoId")
            }
        }
    }

    companion object {
        private const val FALLBACK_STREAM_URL =
            "https://storage.googleapis.com/exoplayer-test-media-0/play.mp3"
    }
}
