package com.example.planarm.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.planarm.data.local.PlanarMDatabase
import com.example.planarm.data.local.dao.LibraryDao
import com.example.planarm.data.local.dao.MusicDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private const val DATABASE_NAME = "planarm_database.db"

/**
 * 3 -> 4: menambah tabel perpustakaan (daftar putar, album tersimpan, unduhan) tanpa
 * menghapus lagu disukai / artis yang sudah dilanggan.
 */
private val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `playlists` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `playlist_songs` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`playlistId` INTEGER NOT NULL, " +
                "`songId` TEXT NOT NULL, " +
                "`title` TEXT NOT NULL, " +
                "`artist` TEXT NOT NULL, " +
                "`duration` TEXT NOT NULL, " +
                "`thumbUrl` TEXT NOT NULL, " +
                "`uploaderUrl` TEXT, " +
                "`serviceId` INTEGER NOT NULL, " +
                "`addedAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `saved_playlists` (" +
                "`playlistUrl` TEXT NOT NULL, " +
                "`serviceId` INTEGER NOT NULL, " +
                "`title` TEXT NOT NULL, " +
                "`uploaderName` TEXT, " +
                "`thumbnailUrl` TEXT, " +
                "`isAlbum` INTEGER NOT NULL, " +
                "`savedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`playlistUrl`))"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `downloaded_songs` (" +
                "`id` TEXT NOT NULL, " +
                "`title` TEXT NOT NULL, " +
                "`artist` TEXT NOT NULL, " +
                "`duration` TEXT NOT NULL, " +
                "`thumbUrl` TEXT NOT NULL, " +
                "`uploaderUrl` TEXT, " +
                "`serviceId` INTEGER NOT NULL, " +
                "`filePath` TEXT NOT NULL, " +
                "`fileSize` INTEGER NOT NULL, " +
                "`downloadedAt` INTEGER NOT NULL, " +
                "PRIMARY KEY(`id`))"
        )
    }
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun providePlanarMDatabase(
        @ApplicationContext context: Context
    ): PlanarMDatabase {
        fun build(): PlanarMDatabase = Room.databaseBuilder(
            context,
            PlanarMDatabase::class.java,
            DATABASE_NAME
        )
            .addMigrations(MIGRATION_3_4)
            .fallbackToDestructiveMigration()
            .build()

        val database = build()
        return try {
            // Buka sekarang supaya validasi skema terjadi di sini. Kalau skema hasil migrasi
            // ternyata tidak cocok, database di-reset daripada aplikasi crash tiap dibuka.
            database.openHelper.writableDatabase
            database
        } catch (e: IllegalStateException) {
            database.close()
            context.deleteDatabase(DATABASE_NAME)
            build()
        }
    }

    @Provides
    @Singleton
    fun provideMusicDao(database: PlanarMDatabase): MusicDao {
        return database.musicDao()
    }

    @Provides
    @Singleton
    fun provideLibraryDao(database: PlanarMDatabase): LibraryDao {
        return database.libraryDao()
    }
}
