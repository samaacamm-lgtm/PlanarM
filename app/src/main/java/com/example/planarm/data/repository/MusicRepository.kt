package com.example.planarm.data.repository

import com.example.planarm.data.local.entity.LikedSongEntity
import com.example.planarm.data.local.entity.PlayHistoryEntity
import com.example.planarm.data.local.entity.RecentSearchEntity
import com.example.planarm.ui.data.DummySong
import kotlinx.coroutines.flow.Flow

interface MusicRepository {
    suspend fun searchMusic(query: String): Result<List<DummySong>>

    fun getPlayHistory(): Flow<List<PlayHistoryEntity>>
    suspend fun addPlayHistory(song: DummySong)

    fun getLikedSongs(): Flow<List<LikedSongEntity>>
    fun isSongLiked(songId: String): Flow<Boolean>
    suspend fun toggleLike(song: DummySong)

    fun getRecentSearches(): Flow<List<RecentSearchEntity>>
    suspend fun addRecentSearch(query: String)
    suspend fun removeRecentSearch(query: String)
}
