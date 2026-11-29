package com.example.planarm.player

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfo

interface AudioStreamResolver {
    suspend fun getAudioUrl(videoId: String): String
}

class AudioStreamResolverImpl : AudioStreamResolver {
    override suspend fun getAudioUrl(videoId: String): String {
        return withContext(Dispatchers.IO) {
            try {
                if (videoId.length < 5) {
                    FALLBACK_STREAM_URL
                } else {
                    val url = if (videoId.startsWith("http")) {
                        videoId
                    } else {
                        "https://www.youtube.com/watch?v=$videoId"
                    }
                    val streamInfo = StreamInfo.getInfo(ServiceList.YouTube, url)
                    val bestAudio = streamInfo.audioStreams
                        .filter { !it.content.isNullOrBlank() }
                        .maxByOrNull { it.averageBitrate }
                    bestAudio?.content ?: FALLBACK_STREAM_URL
                }
            } catch (e: Exception) {
                FALLBACK_STREAM_URL
            }
        }
    }

    companion object {
        private const val FALLBACK_STREAM_URL =
            "https://storage.googleapis.com/exoplayer-test-media-0/play.mp3"
    }
}
