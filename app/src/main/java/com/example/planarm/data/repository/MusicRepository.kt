package com.example.planarm.data.repository

import com.example.planarm.data.local.entity.LikedSongEntity
import com.example.planarm.data.local.entity.PlayHistoryEntity
import com.example.planarm.data.local.entity.RecentSearchEntity
import com.example.planarm.data.local.entity.SubscribedArtistEntity
import com.example.planarm.data.model.ArtistChannelData
import com.example.planarm.data.model.PlaylistDetail
import com.example.planarm.data.model.PlaylistSongsPage
import com.example.planarm.data.model.SearchResultItem
import com.example.planarm.ui.data.DummySong
import kotlinx.coroutines.flow.Flow
import org.schabi.newpipe.extractor.Page

interface MusicRepository {
    suspend fun searchMusic(query: String): Result<List<DummySong>>
    suspend fun searchContent(query: String): Result<List<SearchResultItem>>
    suspend fun getCategoryRecommendations(
        category: String,
        languageHint: String? = null
    ): Result<List<DummySong>>
    suspend fun getArtistSongs(artistName: String): Result<List<DummySong>>
    suspend fun getArtistChannelData(artistName: String): Result<ArtistChannelData>
    suspend fun getArtistChannelByUrl(serviceId: Int, channelUrl: String): Result<ArtistChannelData>

    /** Halaman pertama sebuah album / daftar putar beserta metadatanya. */
    suspend fun getPlaylistDetail(serviceId: Int, playlistUrl: String): Result<PlaylistDetail>

    /** Halaman lanjutan (continuation) dari daftar putar yang sama. */
    suspend fun getMorePlaylistSongs(
        serviceId: Int,
        playlistUrl: String,
        page: Page,
        fallbackArtist: String? = null
    ): Result<PlaylistSongsPage>

    fun getSubscribedArtists(): Flow<List<SubscribedArtistEntity>>
    fun isArtistSubscribed(channelUrl: String): Flow<Boolean>
    suspend fun toggleSubscribeArtist(
        channelUrl: String,
        serviceId: Int,
        name: String,
        avatarUrl: String?,
        subscriberCountText: String?
    )

    fun getPlayHistory(): Flow<List<PlayHistoryEntity>>
    suspend fun addPlayHistory(song: DummySong)

    fun getLikedSongs(): Flow<List<LikedSongEntity>>
    fun isSongLiked(songId: String): Flow<Boolean>
    suspend fun toggleLike(song: DummySong)

    fun getRecentSearches(): Flow<List<RecentSearchEntity>>
    suspend fun addRecentSearch(query: String)
    suspend fun removeRecentSearch(query: String)
}
