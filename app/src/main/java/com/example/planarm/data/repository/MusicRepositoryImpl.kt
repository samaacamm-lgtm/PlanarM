package com.example.planarm.data.repository

import com.example.planarm.data.local.dao.MusicDao
import com.example.planarm.data.local.entity.LikedSongEntity
import com.example.planarm.data.local.entity.PlayHistoryEntity
import com.example.planarm.data.local.entity.RecentSearchEntity
import com.example.planarm.data.local.entity.SubscribedArtistEntity
import com.example.planarm.data.model.ArtistChannelData
import com.example.planarm.data.model.SearchResultItem
import com.example.planarm.ui.data.DummySong
import com.example.planarm.ui.theme.CoverBlue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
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
                            thumbUrl = thumb,
                            uploaderUrl = item.uploaderUrl,
                            serviceId = item.serviceId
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

    override suspend fun searchContent(query: String): Result<List<SearchResultItem>> {
        return withContext(Dispatchers.IO) {
            try {
                val extractor = ServiceList.YouTube.getSearchExtractor(query)
                extractor.fetchPage()
                val items = extractor.initialPage.items.mapNotNull { item ->
                    when (item) {
                        is StreamInfoItem -> {
                            val videoId = extractVideoId(item.url)
                            val thumb = item.thumbnails.lastOrNull()?.url
                                ?: item.thumbnails.firstOrNull()?.url
                            SearchResultItem.Song(
                                DummySong(
                                    id = videoId,
                                    title = item.name.orEmpty(),
                                    artist = item.uploaderName ?: "YouTube",
                                    duration = formatDuration(item.duration),
                                    coverColor = CoverBlue,
                                    thumbUrl = thumb,
                                    uploaderUrl = item.uploaderUrl,
                                    serviceId = item.serviceId
                                )
                            )
                        }
                        is ChannelInfoItem -> {
                            val avatar = item.thumbnails.lastOrNull()?.url
                                ?: item.thumbnails.firstOrNull()?.url
                            val subCount = if (item.subscriberCount >= 0) {
                                "${formatSubscriberCount(item.subscriberCount)} subscriber"
                            } else null
                            SearchResultItem.Artist(
                                id = item.url,
                                name = item.name.orEmpty(),
                                subscriberCountText = subCount,
                                avatarUrl = avatar,
                                channelUrl = item.url
                            )
                        }
                        is PlaylistInfoItem -> {
                            val thumb = item.thumbnails.lastOrNull()?.url
                                ?: item.thumbnails.firstOrNull()?.url
                            val countText = if (item.streamCount >= 0) "${item.streamCount} lagu" else null
                            SearchResultItem.Playlist(
                                id = item.url,
                                title = item.name.orEmpty(),
                                songCountText = countText,
                                uploaderName = item.uploaderName,
                                thumbnailUrl = thumb,
                                playlistUrl = item.url
                            )
                        }
                        else -> null
                    }
                }
                Result.success(items)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun getCategoryRecommendations(category: String): Result<List<DummySong>> {
        val searchQuery = when (category) {
            "Santai" -> "Lagu Santai Lo-Fi Lounge"
            "Fokus" -> "Lagu Fokus Belajar Instrument Beats"
            "Olahraga" -> "Lagu Olahraga Workout Energetic Hits"
            else -> "Hits Musik Indonesia"
        }
        return searchMusic(searchQuery)
    }

    override suspend fun getArtistSongs(artistName: String): Result<List<DummySong>> {
        return searchMusic("$artistName lagu populer")
    }

    override suspend fun getArtistChannelData(artistName: String): Result<ArtistChannelData> {
        return withContext(Dispatchers.IO) {
            try {
                val extractor = ServiceList.YouTube.getSearchExtractor(artistName)
                extractor.fetchPage()

                val channelItem = extractor.initialPage.items
                    .filterIsInstance<ChannelInfoItem>()
                    .firstOrNull { 
                        it.name.orEmpty().contains(artistName, ignoreCase = true) || 
                        artistName.contains(it.name.orEmpty(), ignoreCase = true) 
                    }
                    ?: extractor.initialPage.items.filterIsInstance<ChannelInfoItem>().firstOrNull()

                val avatarUrl = channelItem?.thumbnails?.lastOrNull()?.url
                    ?: channelItem?.thumbnails?.firstOrNull()?.url

                val subCount = if (channelItem != null && channelItem.subscriberCount >= 0) {
                    "${formatSubscriberCount(channelItem.subscriberCount)} subscriber"
                } else null

                val allStreams = extractor.initialPage.items.filterIsInstance<StreamInfoItem>()
                val matchedStreams = allStreams.filter { item ->
                    val uploader = item.uploaderName.orEmpty()
                    uploader.contains(artistName, ignoreCase = true) || 
                    artistName.contains(uploader, ignoreCase = true)
                }

                val targetStreams = if (matchedStreams.isNotEmpty()) matchedStreams else allStreams

                val songs = targetStreams.map { item ->
                    val videoId = extractVideoId(item.url)
                    val thumb = item.thumbnails.lastOrNull()?.url
                        ?: item.thumbnails.firstOrNull()?.url
                    DummySong(
                        id = videoId,
                        title = item.name.orEmpty(),
                        artist = item.uploaderName ?: artistName,
                        duration = formatDuration(item.duration),
                        coverColor = CoverBlue,
                        thumbUrl = thumb
                    )
                }

                Result.success(
                    ArtistChannelData(
                        name = channelItem?.name ?: artistName,
                        avatarUrl = avatarUrl,
                        subscriberCountText = subCount,
                        songs = songs,
                        channelUrl = channelItem?.url
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun getArtistChannelByUrl(
        serviceId: Int,
        channelUrl: String
    ): Result<ArtistChannelData> {
        return withContext(Dispatchers.IO) {
            try {
                val service = runCatching { NewPipe.getService(serviceId) }
                    .getOrDefault(ServiceList.YouTube)
                val channelInfo = ChannelInfo.getInfo(service, channelUrl)

                val avatarUrl = channelInfo.avatars.lastOrNull()?.url
                    ?: channelInfo.avatars.firstOrNull()?.url
                val bannerUrl = channelInfo.banners.lastOrNull()?.url
                    ?: channelInfo.banners.firstOrNull()?.url
                val subCount = if (channelInfo.subscriberCount >= 0) {
                    "${formatSubscriberCount(channelInfo.subscriberCount)} pelanggan"
                } else {
                    null
                }

                val tabs = channelInfo.tabs
                val videosTab = tabs.firstOrNull { tab ->
                    tab.contentFilters.any { it.equals(ChannelTabs.VIDEOS, ignoreCase = true) }
                } ?: tabs.firstOrNull()

                val songs = if (videosTab != null) {
                    val tabInfo = ChannelTabInfo.getInfo(service, videosTab)
                    tabInfo.relatedItems
                        .filterIsInstance<StreamInfoItem>()
                        .map { item ->
                            val videoId = extractVideoId(item.url)
                            val thumb = item.thumbnails.lastOrNull()?.url
                                ?: item.thumbnails.firstOrNull()?.url
                            DummySong(
                                id = videoId,
                                title = item.name.orEmpty(),
                                artist = item.uploaderName ?: channelInfo.name.orEmpty(),
                                duration = formatDuration(item.duration),
                                coverColor = CoverBlue,
                                thumbUrl = thumb,
                                uploaderUrl = item.uploaderUrl ?: channelInfo.url,
                                serviceId = service.serviceId
                            )
                        }
                } else {
                    emptyList()
                }

                val playlistsTab = tabs.firstOrNull { tab ->
                    tab.contentFilters.any {
                        it.equals(ChannelTabs.PLAYLISTS, ignoreCase = true) ||
                            it.equals(ChannelTabs.ALBUMS, ignoreCase = true)
                    }
                }

                val albums = if (playlistsTab != null) {
                    runCatching {
                        val tabInfo = ChannelTabInfo.getInfo(service, playlistsTab)
                        tabInfo.relatedItems
                            .filterIsInstance<PlaylistInfoItem>()
                            .map { item ->
                                val thumb = item.thumbnails.lastOrNull()?.url
                                    ?: item.thumbnails.firstOrNull()?.url
                                val countText = if (item.streamCount >= 0) "${item.streamCount} lagu" else null
                                SearchResultItem.Playlist(
                                    id = item.url,
                                    title = item.name.orEmpty(),
                                    songCountText = countText,
                                    uploaderName = item.uploaderName ?: channelInfo.name,
                                    thumbnailUrl = thumb,
                                    playlistUrl = item.url
                                )
                            }
                    }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }

                Result.success(
                    ArtistChannelData(
                        name = channelInfo.name,
                        avatarUrl = avatarUrl,
                        bannerUrl = bannerUrl,
                        subscriberCountText = subCount,
                        description = channelInfo.description,
                        songs = songs,
                        albums = albums,
                        channelUrl = channelInfo.url
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override fun getSubscribedArtists(): Flow<List<SubscribedArtistEntity>> {
        return musicDao.getSubscribedArtists()
    }

    override fun isArtistSubscribed(channelUrl: String): Flow<Boolean> {
        return musicDao.isArtistSubscribed(channelUrl)
    }

    override suspend fun toggleSubscribeArtist(
        channelUrl: String,
        serviceId: Int,
        name: String,
        avatarUrl: String?,
        subscriberCountText: String?
    ) {
        if (channelUrl.isBlank()) return
        val isSubscribed = musicDao.isArtistSubscribed(channelUrl).first()
        if (isSubscribed) {
            musicDao.deleteSubscribedArtist(channelUrl)
        } else {
            musicDao.insertSubscribedArtist(
                SubscribedArtistEntity(
                    channelUrl = channelUrl,
                    serviceId = serviceId,
                    name = name,
                    avatarUrl = avatarUrl,
                    subscriberCountText = subscriberCountText,
                    subscribedAt = System.currentTimeMillis()
                )
            )
        }
    }

    private fun formatSubscriberCount(count: Long): String {
        return when {
            count >= 1_000_000 -> String.format(java.util.Locale.US, "%.1fM", count / 1_000_000.0)
            count >= 1_000 -> String.format(java.util.Locale.US, "%.1fK", count / 1_000.0)
            else -> count.toString()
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
                coverColorHex = null,
                uploaderUrl = song.uploaderUrl,
                serviceId = song.serviceId,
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
                    coverColorHex = null,
                    uploaderUrl = song.uploaderUrl,
                    serviceId = song.serviceId,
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
