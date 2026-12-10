package com.example.planarm.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.planarm.data.local.dao.LibraryDao
import com.example.planarm.data.local.dao.MusicDao
import com.example.planarm.data.local.entity.DownloadedSongEntity
import com.example.planarm.data.local.entity.LikedSongEntity
import com.example.planarm.data.local.entity.PlayHistoryEntity
import com.example.planarm.data.local.entity.PlaylistEntity
import com.example.planarm.data.local.entity.PlaylistSongEntity
import com.example.planarm.data.local.entity.RecentSearchEntity
import com.example.planarm.data.local.entity.SavedPlaylistEntity
import com.example.planarm.data.local.entity.SubscribedArtistEntity

@Database(
    entities = [
        LikedSongEntity::class,
        PlayHistoryEntity::class,
        RecentSearchEntity::class,
        SubscribedArtistEntity::class,
        PlaylistEntity::class,
        PlaylistSongEntity::class,
        SavedPlaylistEntity::class,
        DownloadedSongEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class PlanarMDatabase : RoomDatabase() {
    abstract fun musicDao(): MusicDao
    abstract fun libraryDao(): LibraryDao
}
