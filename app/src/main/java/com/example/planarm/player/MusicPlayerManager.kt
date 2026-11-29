package com.example.planarm.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.planarm.service.MusicService
import com.example.planarm.ui.data.DummySong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlaybackState(
    val currentSong: DummySong? = null,
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val queue: List<DummySong> = emptyList(),
    val error: String? = null
)

class MusicPlayerManager(
    private val context: Context,
    private val player: ExoPlayer,
    private val audioStreamResolver: AudioStreamResolver
) {
    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var progressJob: Job? = null
    private var playJob: Job? = null

    private var mediaController: MediaController? = null
    private val activePlayer: Player
        get() = mediaController ?: player

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    init {
        val sessionToken = SessionToken(context, ComponentName(context, MusicService::class.java))
        val controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture.addListener(
            {
                try {
                    mediaController = controllerFuture.get()
                } catch (_: Exception) {
                    // Fallback to direct ExoPlayer instance if session connection fails
                }
            },
            ContextCompat.getMainExecutor(context)
        )

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _playbackState.update { it.copy(isPlaying = isPlaying) }
                if (isPlaying) startProgressTracker() else stopProgressTracker()
            }

            override fun onPlaybackStateChanged(state: Int) {
                when (state) {
                    Player.STATE_BUFFERING -> _playbackState.update { it.copy(isLoading = true) }
                    Player.STATE_READY -> _playbackState.update { 
                        it.copy(isLoading = false, durationMs = player.duration.coerceAtLeast(0L)) 
                    }
                    Player.STATE_ENDED -> {
                        _playbackState.update { it.copy(isPlaying = false, isLoading = false, currentPositionMs = 0L) }
                        stopProgressTracker()
                        skipNext()
                    }
                    Player.STATE_IDLE -> _playbackState.update { it.copy(isLoading = false) }
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                _playbackState.update { 
                    it.copy(isLoading = false, isPlaying = false, error = error.localizedMessage) 
                }
            }
        })
    }

    fun playSong(song: DummySong, newQueue: List<DummySong> = emptyList()) {
        playJob?.cancel()
        playJob = scope.launch {
            val queueToUse = if (newQueue.isNotEmpty()) newQueue else _playbackState.value.queue.ifEmpty { listOf(song) }
            _playbackState.update { 
                it.copy(
                    currentSong = song,
                    queue = queueToUse,
                    isLoading = true,
                    error = null
                ) 
            }

            try {
                val streamUrl = song.streamUrl?.takeIf { it.isNotBlank() }
                    ?: audioStreamResolver.getAudioUrl(song.id)
                val metadataBuilder = MediaMetadata.Builder()
                    .setTitle(song.title)
                    .setArtist(song.artist)
                song.thumbUrl?.takeIf { it.isNotBlank() }?.let { thumb ->
                    metadataBuilder.setArtworkUri(Uri.parse(thumb))
                }

                val mediaItem = MediaItem.Builder()
                    .setUri(streamUrl)
                    .setMediaId(song.id)
                    .setMediaMetadata(metadataBuilder.build())
                    .build()

                activePlayer.setMediaItem(mediaItem)
                activePlayer.prepare()
                activePlayer.play()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _playbackState.update { it.copy(isLoading = false, error = "Gagal memutar audio: ${e.localizedMessage}") }
            }
        }
    }

    fun togglePlayPause() {
        val currentSong = _playbackState.value.currentSong
        if (activePlayer.isPlaying) {
            activePlayer.pause()
        } else if (activePlayer.mediaItemCount > 0) {
            if (activePlayer.playbackState == Player.STATE_ENDED) activePlayer.seekTo(0)
            activePlayer.play()
        } else if (currentSong != null) {
            playSong(currentSong)
        }
    }

    fun seekTo(positionMs: Long) {
        activePlayer.seekTo(positionMs)
        _playbackState.update { it.copy(currentPositionMs = positionMs) }
    }

    fun skipNext() {
        val currentQueue = _playbackState.value.queue
        val currentSong = _playbackState.value.currentSong
        if (currentQueue.isNotEmpty() && currentSong != null) {
            val currentIndex = currentQueue.indexOfFirst { it.id == currentSong.id }
            if (currentIndex in 0 until currentQueue.lastIndex) {
                playSong(currentQueue[currentIndex + 1], currentQueue)
            } else if (currentQueue.isNotEmpty()) {
                playSong(currentQueue.first(), currentQueue)
            }
        }
    }

    fun skipPrevious() {
        val currentQueue = _playbackState.value.queue
        val currentSong = _playbackState.value.currentSong
        if (currentQueue.isNotEmpty() && currentSong != null) {
            val currentIndex = currentQueue.indexOfFirst { it.id == currentSong.id }
            if (currentIndex > 0) {
                playSong(currentQueue[currentIndex - 1], currentQueue)
            } else if (currentQueue.isNotEmpty()) {
                playSong(currentQueue.last(), currentQueue)
            }
        }
    }

    private fun startProgressTracker() {
        stopProgressTracker()
        progressJob = scope.launch {
            while (true) {
                _playbackState.update { 
                    it.copy(
                        currentPositionMs = player.currentPosition.coerceAtLeast(0L),
                        durationMs = player.duration.coerceAtLeast(0L)
                    ) 
                }
                delay(500)
            }
        }
    }

    private fun stopProgressTracker() {
        progressJob?.cancel()
        progressJob = null
    }
}
