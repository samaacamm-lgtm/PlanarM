package com.example.planarm.di

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.planarm.data.preferences.AppPreferences
import com.example.planarm.data.repository.MusicRepository
import com.example.planarm.data.repository.RelatedSongsRepository
import com.example.planarm.player.AudioStreamResolver
import com.example.planarm.player.MusicPlayerManager
import com.example.planarm.player.SONG_URI_SCHEME
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object MediaModule {

    private const val RESOLVED_URL_TTL_MS = 15 * 60 * 1000L

    @Provides
    @Singleton
    fun provideAudioAttributes(): AudioAttributes {
        return AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()
    }

    /**
     * Setiap lagu didaftarkan di playlist ExoPlayer dengan URI "planarm://song/<id>". URL stream
     * YouTube yang sebenarnya baru dicari saat ExoPlayer hendak memuat lagu itu. Dengan begitu
     * ExoPlayer memegang seluruh antrean: pindah lagu (termasuk saat aplikasi di latar), tombol
     * Next/Previous di notifikasi, dan metadata notifikasi semuanya ditangani secara native.
     */
    @SuppressLint("UnsafeOptInUsageError")
    @Provides
    @Singleton
    fun provideExoPlayer(
        @ApplicationContext context: Context,
        audioAttributes: AudioAttributes,
        audioStreamResolver: AudioStreamResolver,
        appPreferences: AppPreferences
    ): ExoPlayer {
        // URL hasil resolusi disimpan sebentar: seek memicu pembukaan ulang data source, dan
        // memanggil NewPipe lagi tiap seek akan terasa lambat.
        val resolvedUrls = ConcurrentHashMap<String, Pair<String, Long>>()

        val resolver = ResolvingDataSource.Resolver { dataSpec ->
            val uri = dataSpec.uri
            if (uri.scheme == SONG_URI_SCHEME) {
                val songId = uri.lastPathSegment.orEmpty()
                val now = System.currentTimeMillis()
                // Kualitas ikut jadi kunci cache: ganti kualitas langsung berlaku di lagu berikutnya
                val cacheKey = "$songId|${appPreferences.settings.value.audioQuality}"
                val cached = resolvedUrls[cacheKey]?.takeIf { now - it.second < RESOLVED_URL_TTL_MS }
                val url = cached?.first ?: try {
                    runBlocking { audioStreamResolver.getAudioUrl(songId) }
                        .also { resolvedUrls[cacheKey] = it to now }
                } catch (e: IOException) {
                    throw e
                } catch (e: Exception) {
                    throw IOException("Gagal mengambil audio: ${e.message}", e)
                }
                dataSpec.withUri(Uri.parse(url))
            } else {
                dataSpec
            }
        }
        val dataSourceFactory = ResolvingDataSource.Factory(DefaultDataSource.Factory(context), resolver)

        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    @Provides
    @Singleton
    fun provideMusicPlayerManager(
        @ApplicationContext context: Context,
        player: ExoPlayer,
        relatedSongsRepository: RelatedSongsRepository,
        musicRepository: MusicRepository
    ): MusicPlayerManager {
        return MusicPlayerManager(
            context = context,
            player = player,
            relatedSongsProvider = relatedSongsRepository,
            historyRecorder = { song -> musicRepository.addPlayHistory(song) }
        )
    }
}
