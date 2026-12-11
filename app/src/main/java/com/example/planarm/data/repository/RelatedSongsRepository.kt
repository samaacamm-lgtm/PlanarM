package com.example.planarm.data.repository

import com.example.planarm.player.RelatedSongsProvider
import com.example.planarm.ui.data.DummySong
import com.example.planarm.ui.theme.CoverBlue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

/**
 * Lagu yang berhubungan dengan sebuah lagu, diambil dari YouTube lewat NewPipeExtractor:
 *  1. "Mix" YouTube untuk lagu itu (playlist `RD<id>`), yaitu radio YouTube: lagu mirip,
 *     artis sama, dan bahasa yang sama;
 *  2. kalau kurang, daftar video terkait ("Berikutnya") milik video itu.
 */
class RelatedSongsRepository : RelatedSongsProvider {

    override suspend fun relatedTo(song: DummySong): List<DummySong> = withContext(Dispatchers.IO) {
        val videoId = song.id
        if (videoId.length < MIN_VIDEO_ID_LENGTH || videoId.startsWith("http")) {
            return@withContext emptyList()
        }

        val mix = safely { fetchMix(videoId) }
        if (mix.size >= MIN_USEFUL_RESULTS) return@withContext mix

        val related = safely { fetchRelatedStreams(videoId) }
        (mix + related).distinctBy { it.id }
    }

    private fun fetchMix(videoId: String): List<DummySong> {
        val url = "https://www.youtube.com/watch?v=$videoId&list=RD$videoId"
        val info = PlaylistInfo.getInfo(ServiceList.YouTube, url)
        return info.relatedItems.orEmpty().mapNotNull { it.toSong() }
    }

    private fun fetchRelatedStreams(videoId: String): List<DummySong> {
        val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId")
        return info.relatedItems.orEmpty()
            .filterIsInstance<StreamInfoItem>()
            .mapNotNull { it.toSong() }
    }

    /** Hanya lagu: durasi 1-10 menit (membuang live, kompilasi 1 jam, dan potongan pendek). */
    private fun StreamInfoItem.toSong(): DummySong? {
        val songTitle = name?.takeIf { it.isNotBlank() } ?: return null
        if (duration !in MIN_DURATION_SECONDS..MAX_DURATION_SECONDS) return null
        val id = VIDEO_ID_REGEX.find(url)?.groupValues?.getOrNull(1) ?: return null
        val thumb = thumbnails.lastOrNull()?.url ?: thumbnails.firstOrNull()?.url
        val artistName = (uploaderName?.takeIf { it.isNotBlank() } ?: "YouTube").removeSuffix(" - Topic")
        return DummySong(
            id = id,
            title = songTitle,
            artist = artistName,
            duration = formatDuration(duration),
            coverColor = CoverBlue,
            thumbUrl = thumb,
            uploaderUrl = uploaderUrl?.takeIf { it.isNotBlank() },
            serviceId = serviceId
        )
    }

    private fun formatDuration(seconds: Long): String {
        val minutes = seconds / 60
        val rest = seconds % 60
        return "$minutes:${rest.toString().padStart(2, '0')}"
    }

    private inline fun safely(block: () -> List<DummySong>): List<DummySong> {
        return try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
    }

    private companion object {
        const val MIN_VIDEO_ID_LENGTH = 5
        const val MIN_USEFUL_RESULTS = 5
        const val MIN_DURATION_SECONDS = 60L
        const val MAX_DURATION_SECONDS = 600L
        val VIDEO_ID_REGEX = Regex("[?&]v=([A-Za-z0-9_-]{11})")
    }
}
