package com.example.planarm.data.repository

import com.example.planarm.data.local.dao.MusicDao
import com.example.planarm.data.local.entity.LikedSongEntity
import com.example.planarm.data.local.entity.PlayHistoryEntity
import com.example.planarm.data.local.entity.RecentSearchEntity
import com.example.planarm.ui.data.DummySong
import com.example.planarm.ui.theme.CoverBlue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfoItem

class MusicRepositoryImpl(
    private val musicDao: MusicDao
) : MusicRepository {

    override suspend fun searchMusic(query: String): Result<List<DummySong>> {
        return withContext(Dispatchers.IO) {
            try {
                val extractor = ServiceList.YouTube.getSearchExtractor(query)
                extractor.fetchPage()
                val songs = extractor.initialPage.items
                    .filterIsInstance<StreamInfoItem>()
                    .map { item ->
                        val videoId = extractVideoId(item.url)
                        val thumb = item.thumbnails.lastOrNull()?.url
                            ?: item.thumbnails.firstOrNull()?.url
                        DummySong(
                            id = videoId,
                            title = item.name.orEmpty(),
                            artist = item.uploaderName ?: "YouTube",
                            duration = formatDuration(item.duration),
                            coverColor = CoverBlue,
                            thumbUrl = thumb
                        )
                    }
                Result.success(songs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override fun getPlayHistory(): Flow<List<PlayHistoryEntity>> {
        return musicDao.getPlayHistory()
    }

    override suspend fun addPlayHistory(song: DummySong) {
        musicDao.insertPlayHistory(
            PlayHistoryEntity(
                id = song.id,
                title = song.title,
                artist = song.artist,
                duration = song.duration,
                thumbUrl = song.thumbUrl.orEmpty(),
                playedAt = System.currentTimeMillis()
            )
        )
    }

    override fun getLikedSongs(): Flow<List<LikedSongEntity>> {
        return musicDao.getLikedSongs()
    }

    override fun isSongLiked(songId: String): Flow<Boolean> {
        return musicDao.isSongLiked(songId)
    }

    override suspend fun toggleLike(song: DummySong) {
        val isLiked = musicDao.isSongLiked(song.id).first()
        if (isLiked) {
            musicDao.deleteLikedSong(song.id)
        } else {
            musicDao.insertLikedSong(
                LikedSongEntity(
                    id = song.id,
                    title = song.title,
                    artist = song.artist,
                    duration = song.duration,
                    thumbUrl = song.thumbUrl.orEmpty(),
                    likedAt = System.currentTimeMillis()
                )
            )
        }
    }

    override fun getRecentSearches(): Flow<List<RecentSearchEntity>> {
        return musicDao.getRecentSearches()
    }

    override suspend fun addRecentSearch(query: String) {
        if (query.isNotBlank()) {
            musicDao.insertRecentSearch(
                RecentSearchEntity(
                    query = query,
                    searchedAt = System.currentTimeMillis()
                )
            )
        }
    }

    override suspend fun removeRecentSearch(query: String) {
        musicDao.deleteRecentSearch(query)
    }

    private fun extractVideoId(url: String): String {
        val match = Regex("[?&]v=([^&]+)").find(url)
        return match?.groupValues?.getOrNull(1) ?: url
    }

    private fun formatDuration(durationSeconds: Long): String {
        if (durationSeconds <= 0L) return "Live"
        val hours = durationSeconds / 3600
        val minutes = (durationSeconds % 3600) / 60
        val seconds = durationSeconds % 60
        return if (hours > 0) {
            "$hours:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
        } else {
            "$minutes:${seconds.toString().padStart(2, '0')}"
        }
    }
}
