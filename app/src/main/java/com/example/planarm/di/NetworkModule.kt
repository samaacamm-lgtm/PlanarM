package com.example.planarm.di

import com.example.planarm.data.local.dao.MusicDao
import com.example.planarm.data.remote.DownloaderImpl
import com.example.planarm.data.repository.MusicRepository
import com.example.planarm.data.repository.MusicRepositoryImpl
import com.example.planarm.player.AudioStreamResolver
import com.example.planarm.player.AudioStreamResolverImpl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.downloader.Downloader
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
    fun provideAudioStreamResolver(): AudioStreamResolver {
        return AudioStreamResolverImpl()
    }
}
