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
import com.example.planarm.recommendation.AutoplayPicker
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
    val error: String? = null,
    /** Antrean otomatis: setelah lagu terakhir, lanjut ke lagu acak yang berhubungan. */
    val autoplay: Boolean = false
)

class MusicPlayerManager(
    private val context: Context,
    private val player: ExoPlayer,
    private val audioStreamResolver: AudioStreamResolver,
    private val relatedSongsProvider: RelatedSongsProvider = RelatedSongsProvider { emptyList() }
) {
    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var progressJob: Job? = null
    private var playJob: Job? = null
    private var prefetchJob: Job? = null
    private var autoplayJob: Job? = null

    /** True: lagu berikutnya diambil dari lagu terkait, bukan mengulang antrean. */
    private var autoplayMode = false

    /** Lagu yang baru diputar, supaya autoplay tidak mengulangnya. */
    private val recentlyPlayedIds = ArrayDeque<String>()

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

    /**
     * @param autoplay true = setelah antrean habis lanjut ke lagu terkait. null = otomatis:
     * antrean berisi satu lagu (mis. dari hasil pencarian) berarti autoplay, antrean berisi
     * beberapa lagu berarti ulangi antrean, antrean kosong berarti pertahankan mode sekarang.
     */
    fun playSong(
        song: DummySong,
        newQueue: List<DummySong> = emptyList(),
        autoplay: Boolean? = null
    ) {
        playJob?.cancel()
        prefetchJob?.cancel()
        autoplayJob?.cancel()
        playJob = scope.launch {
            val queueToUse = if (newQueue.isNotEmpty()) newQueue else _playbackState.value.queue.ifEmpty { listOf(song) }
            autoplayMode = when {
                autoplay != null -> autoplay
                newQueue.size == 1 -> true
                newQueue.size > 1 -> false
                else -> autoplayMode
            }
            rememberPlayed(song.id)
            _playbackState.update { 
                it.copy(
                    currentSong = song,
                    queue = queueToUse,
                    isLoading = true,
                    error = null,
                    autoplay = autoplayMode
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
                if (autoplayMode) prefetchRelated(song)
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
            when {
                currentIndex in 0 until currentQueue.lastIndex ->
                    playSong(currentQueue[currentIndex + 1], currentQueue, autoplay = autoplayMode)

                // Antrean habis: autoplay mengambil lagu acak yang berhubungan dengan lagu tadi.
                autoplayMode -> playRelatedNext(currentSong, currentQueue)

                else -> playSong(currentQueue.first(), currentQueue, autoplay = false)
            }
        }
    }

    fun skipPrevious() {
        val currentQueue = _playbackState.value.queue
        val currentSong = _playbackState.value.currentSong
        if (currentQueue.isNotEmpty() && currentSong != null) {
            val currentIndex = currentQueue.indexOfFirst { it.id == currentSong.id }
            if (currentIndex > 0) {
                playSong(currentQueue[currentIndex - 1], currentQueue, autoplay = autoplayMode)
            } else if (currentQueue.isNotEmpty()) {
                playSong(currentQueue.last(), currentQueue, autoplay = autoplayMode)
            }
        }
    }

    /** Antrean habis dalam mode autoplay: ambil lagu terkait, tambahkan, lalu putar. */
    private fun playRelatedNext(current: DummySong, queue: List<DummySong>) {
        autoplayJob?.cancel()
        autoplayJob = scope.launch {
            _playbackState.update { it.copy(isLoading = true) }
            val picks = pickRelated(current, queue)
            if (picks.isEmpty()) {
                // Tidak ada kandidat (offline / gagal): ulangi antrean dan coba lagi nanti.
                playSong(queue.first(), queue, autoplay = true)
            } else {
                playSong(picks.first(), queue + picks, autoplay = true)
            }
        }
    }

    /** Isi antrean di belakang layar supaya "Antrean" sudah berisi lagu berikutnya. */
    private fun prefetchRelated(song: DummySong) {
        prefetchJob?.cancel()
        prefetchJob = scope.launch {
            val state = _playbackState.value
            val index = state.queue.indexOfFirst { it.id == song.id }
            val upcoming = if (index >= 0) state.queue.size - index - 1 else 0
            if (upcoming >= MIN_UPCOMING_SONGS) return@launch

            val picks = pickRelated(song, state.queue)
            if (picks.isEmpty()) return@launch
            _playbackState.update { st ->
                if (st.currentSong?.id != song.id) {
                    st
                } else {
                    val known = st.queue.map { it.id }.toSet()
                    st.copy(queue = st.queue + picks.filter { it.id !in known })
                }
            }
        }
    }

    private suspend fun pickRelated(current: DummySong, queue: List<DummySong>): List<DummySong> {
        val candidates = try {
            relatedSongsProvider.relatedTo(current)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
        val exclude = queue.map { it.id }.toSet() + recentlyPlayedIds
        return AutoplayPicker.pick(current, candidates, exclude, count = AUTOPLAY_BATCH)
    }

    private fun rememberPlayed(id: String) {
        recentlyPlayedIds.remove(id)
        recentlyPlayedIds.addLast(id)
        while (recentlyPlayedIds.size > RECENT_MEMORY) recentlyPlayedIds.removeFirst()
    }

    private companion object {
        const val MIN_UPCOMING_SONGS = 3
        const val AUTOPLAY_BATCH = 10
        const val RECENT_MEMORY = 40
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
