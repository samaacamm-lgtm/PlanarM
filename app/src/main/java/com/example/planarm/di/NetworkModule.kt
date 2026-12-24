package com.example.planarm.di

import android.content.Context
import android.net.Uri
import com.example.planarm.data.auth.GoogleAuthManager
import com.example.planarm.data.cloud.CloudSyncManager
import com.example.planarm.data.download.DownloadManager
import com.example.planarm.data.preferences.AppPreferences
import com.example.planarm.data.local.dao.LibraryDao
import com.example.planarm.data.lyrics.LyricsRepository
import com.example.planarm.data.lyrics.SubtitleTrackCache
import com.example.planarm.data.lyrics.createLyricsRepository
import com.example.planarm.data.local.dao.MusicDao
import com.example.planarm.data.remote.DownloaderImpl
import com.example.planarm.data.repository.LibraryRepository
import com.example.planarm.data.repository.MusicRepository
import com.example.planarm.data.repository.RelatedSongsRepository
import com.example.planarm.data.repository.MusicRepositoryImpl
import com.example.planarm.data.spotify.SpotifyEmbedSource
import com.example.planarm.data.spotify.SpotifyPlaylistSource
import com.example.planarm.player.AudioStreamResolver
import com.example.planarm.player.AudioStreamResolverImpl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.downloader.Downloader
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideSpotifyPlaylistSource(okHttpClient: OkHttpClient): SpotifyPlaylistSource {
        return SpotifyEmbedSource(okHttpClient)
    }

    @Provides
    @Singleton
    fun provideDownloader(okHttpClient: OkHttpClient): Downloader {
        return DownloaderImpl(okHttpClient)
    }

    @Provides
    @Singleton
    fun provideMusicRepository(
        musicDao: MusicDao
    ): MusicRepository {
        return MusicRepositoryImpl(musicDao)
    }

    @Provides
    @Singleton
    fun provideRelatedSongsRepository(): RelatedSongsRepository {
        return RelatedSongsRepository()
    }

    @Provides
    @Singleton
    fun provideLibraryRepository(libraryDao: LibraryDao): LibraryRepository {
        return LibraryRepository(libraryDao)
    }

    @Provides
    @Singleton
    fun provideAppPreferences(@ApplicationContext context: Context): AppPreferences {
        return AppPreferences(context)
    }

    @Provides
    @Singleton
    fun provideCloudSyncManager(
        musicDao: MusicDao,
        libraryDao: LibraryDao,
        appPreferences: AppPreferences
    ): CloudSyncManager {
        return CloudSyncManager(musicDao, libraryDao, appPreferences)
    }

    @Provides
    @Singleton
    fun provideGoogleAuthManager(@ApplicationContext context: Context): GoogleAuthManager {
        return GoogleAuthManager(context)
    }

    @Provides
    @Singleton
    fun provideDownloadManager(
        @ApplicationContext context: Context,
        libraryDao: LibraryDao,
        appPreferences: AppPreferences
    ): DownloadManager {
        return DownloadManager(context, libraryDao) { appPreferences.settings.value.audioQuality }
    }

    /** Dipakai bersama oleh resolver audio (mengisi) dan fitur lirik (membaca). */
    @Provides
    @Singleton
    fun provideSubtitleTrackCache(): SubtitleTrackCache = SubtitleTrackCache()

    @Provides
    @Singleton
    fun provideLyricsRepository(
        okHttpClient: OkHttpClient,
        subtitleCache: SubtitleTrackCache
    ): LyricsRepository = createLyricsRepository(okHttpClient, subtitleCache)

    @Provides
    @Singleton
    fun provideAudioStreamResolver(
        libraryDao: LibraryDao,
        appPreferences: AppPreferences,
        subtitleCache: SubtitleTrackCache
    ): AudioStreamResolver {
        // Lagu yang sudah diunduh diputar dari file lokal (bisa offline); selain itu stream
        // dipilih sesuai pengaturan kualitas audio.
        return AudioStreamResolverImpl(
            offlineLookup = { songId ->
                libraryDao.getDownloadedSong(songId)
                    ?.let { File(it.filePath) }
                    ?.takeIf { it.exists() }
                    ?.let { Uri.fromFile(it).toString() }
            },
            qualityProvider = { appPreferences.settings.value.audioQuality },
            subtitleCache = subtitleCache
        )
    }
}
