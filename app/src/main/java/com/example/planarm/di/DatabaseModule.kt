package com.example.planarm.di

import android.content.Context
import androidx.room.Room
import com.example.planarm.data.local.PlanarMDatabase
import com.example.planarm.data.local.dao.MusicDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun providePlanarMDatabase(
        @ApplicationContext context: Context
    ): PlanarMDatabase {
        return Room.databaseBuilder(
            context,
            PlanarMDatabase::class.java,
            "planarm_database.db"
        )
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    @Singleton
    fun provideMusicDao(database: PlanarMDatabase): MusicDao {
        return database.musicDao()
    }
}
