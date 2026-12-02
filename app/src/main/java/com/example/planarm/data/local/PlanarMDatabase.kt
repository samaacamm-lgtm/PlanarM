package com.example.planarm.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.planarm.data.local.dao.MusicDao
import com.example.planarm.data.local.entity.LikedSongEntity
import com.example.planarm.data.local.entity.PlayHistoryEntity
import com.example.planarm.data.local.entity.RecentSearchEntity
import com.example.planarm.data.local.entity.SubscribedArtistEntity

@Database(
    entities = [
        LikedSongEntity::class,
        PlayHistoryEntity::class,
        RecentSearchEntity::class,
        SubscribedArtistEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class PlanarMDatabase : RoomDatabase() {
    abstract fun musicDao(): MusicDao
}
