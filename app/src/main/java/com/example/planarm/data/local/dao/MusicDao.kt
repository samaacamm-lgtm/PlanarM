package com.example.planarm.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.planarm.data.local.entity.LikedSongEntity
import com.example.planarm.data.local.entity.PlayHistoryEntity
import com.example.planarm.data.local.entity.RecentSearchEntity
import com.example.planarm.data.local.entity.SubscribedArtistEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicDao {
    @Query("SELECT * FROM liked_songs ORDER BY likedAt DESC")
    fun getLikedSongs(): Flow<List<LikedSongEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM liked_songs WHERE id = :songId)")
    fun isSongLiked(songId: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLikedSong(song: LikedSongEntity)

    // ---- Dipakai sinkronisasi cloud ----
    @Query("SELECT * FROM liked_songs")
    suspend fun getLikedSongsOnce(): List<LikedSongEntity>

    @Query("SELECT * FROM play_history ORDER BY playedAt DESC LIMIT 50")
    fun getRecentHistoryFlow(): Flow<List<PlayHistoryEntity>>

    @Query("SELECT * FROM play_history ORDER BY playedAt DESC LIMIT 50")
    suspend fun getRecentHistoryOnce(): List<PlayHistoryEntity>

    @Query("DELETE FROM liked_songs")
    suspend fun clearLikedSongs()

    @Query("DELETE FROM play_history")
    suspend fun clearPlayHistory()

    @Query("DELETE FROM liked_songs WHERE id = :songId")
    suspend fun deleteLikedSong(songId: String)

    @Query("SELECT * FROM play_history ORDER BY playedAt DESC LIMIT 10")
    fun getPlayHistory(): Flow<List<PlayHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlayHistory(song: PlayHistoryEntity)

    @Query("SELECT * FROM recent_searches ORDER BY searchedAt DESC LIMIT 10")
    fun getRecentSearches(): Flow<List<RecentSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecentSearch(search: RecentSearchEntity)

    @Query("DELETE FROM recent_searches WHERE `query` = :searchQuery")
    suspend fun deleteRecentSearch(searchQuery: String)

    @Query("SELECT * FROM subscribed_artists ORDER BY subscribedAt DESC")
    fun getSubscribedArtists(): Flow<List<SubscribedArtistEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM subscribed_artists WHERE channelUrl = :channelUrl)")
    fun isArtistSubscribed(channelUrl: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubscribedArtist(artist: SubscribedArtistEntity)

    @Query("DELETE FROM subscribed_artists WHERE channelUrl = :channelUrl")
    suspend fun deleteSubscribedArtist(channelUrl: String)
}
