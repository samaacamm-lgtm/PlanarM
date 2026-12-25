package com.example.planarm.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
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

/** Skema URI sebuah lagu di playlist ExoPlayer: planarm://song/<id> (diresolusi saat dimuat). */
const val SONG_URI_SCHEME = "planarm"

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

/**
 * Seluruh antrean dimasukkan sebagai playlist asli ke ExoPlayer. Karena itu notifikasi media
 * Android tahu ada lagu berikutnya (tombol Next aktif), ExoPlayer berpindah lagu sendiri tanpa
 * jeda (juga saat aplikasi di latar), dan judul/sampul notifikasi ikut berganti.
 */
class MusicPlayerManager(
    private val context: Context,
    private val player: ExoPlayer,
    private val resolvedUrls: ResolvedUrlCache = ResolvedUrlCache(),
    private val relatedSongsProvider: RelatedSongsProvider = RelatedSongsProvider { emptyList() },
    private val historyRecorder: suspend (DummySong) -> Unit = {}
) {
    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var progressJob: Job? = null
    private var prefetchJob: Job? = null
    private var autoplayJob: Job? = null

    /** True: lagu berikutnya diambil dari lagu terkait, bukan mengulang antrean. */
    private var autoplayMode = false

    /** Lagu yang baru diputar, supaya autoplay tidak mengulangnya. */
    private val recentlyPlayedIds = ArrayDeque<String>()

    private var consecutiveErrors = 0

    /** Percobaan ulang berturut-turut di lagu yang sama saat sinyal jelek (tanpa melompat). */
    private var transientRetries = 0
    private var retryJob: Job? = null

    /** Lagu yang sudah diberi kesempatan kedua dengan URL baru setelah error yang tampak permanen. */
    private var freshRetrySongId: String? = null

    /** Lagu yang ditambahkan pengguna lewat "Tambahkan ke Antrean" (dipakai untuk menjaga urutannya). */
    private val userQueuedIds = mutableSetOf<String>()

    // Controller hanya menjaga MusicService tetap terhubung (supaya notifikasi media tampil).
    // Semua perintah dikirim langsung ke ExoPlayer yang sama agar urutannya pasti dan state
    // (mis. hasNextMediaItem setelah addMediaItems) langsung benar, tanpa menunggu IPC.
    private var mediaController: MediaController? = null
    private val activePlayer: Player
        get() = player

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
                if (isPlaying) {
                    consecutiveErrors = 0
                    transientRetries = 0
                    freshRetrySongId = null
                    startProgressTracker()
                } else {
                    stopProgressTracker()
                }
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
                        onPlaylistEnded()
                    }
                    Player.STATE_IDLE -> if (retryJob?.isActive != true) {
                        _playbackState.update { it.copy(isLoading = false) }
                    }
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                // Penggantian playlist oleh playSong() dicatat di playSong() sendiri.
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) return
                ensurePrepared()
                val id = mediaItem?.mediaId ?: return
                val song = _playbackState.value.queue.firstOrNull { it.id == id } ?: return
                _playbackState.update {
                    it.copy(
                        currentSong = song,
                        currentPositionMs = 0L,
                        durationMs = player.duration.coerceAtLeast(0L),
                        error = null
                    )
                }
                onSongStarted(song)
            }

            override fun onPlayerError(error: PlaybackException) {
                val songId = player.currentMediaItem?.mediaId
                // URL lama bisa saja sudah tidak berlaku (mis. sinyal berpindah dari Wi-Fi ke data):
                // percobaan berikutnya untuk lagu ini wajib mencari URL baru.
                songId?.let { resolvedUrls.invalidate(it) }
                // HTTP 403 pada URL yang baru dibuat biasanya tanda cache NewPipe (JavaScript player)
                // basi; bersihkan supaya percobaan berikutnya mengambilnya ulang.
                if (PlaybackErrorPolicy.httpStatus(error) == 403) NewPipeCaches.reset()

                if (PlaybackErrorPolicy.classify(error) == PlaybackFailure.TRANSIENT) {
                    handleNetworkError(blocked = PlaybackErrorPolicy.isBlocked(error))
                    return
                }

                // Tampak permanen, tapi sering ternyata cuma URL basi atau gangguan sesaat. Beri
                // satu kesempatan lagi dengan URL baru sebelum menyerah pada lagu ini.
                // Lagu yang sudah dinyatakan tidak tersedia oleh resolver (yang sudah mencoba ulang
                // dengan cache bersih) langsung dilewati, tanpa menunggu percobaan lagi.
                if (songId != null && freshRetrySongId != songId && !PlaybackErrorPolicy.isUnplayable(error)) {
                    freshRetrySongId = songId
                    _playbackState.update { it.copy(isLoading = true, isPlaying = false, error = null) }
                    scheduleRetry(songId, FRESH_RETRY_DELAY_MS)
                    return
                }

                _playbackState.update {
                    it.copy(isLoading = false, isPlaying = false, error = error.localizedMessage)
                }
                val reason = PlaybackErrorPolicy.describe(error)
                // Lagu ini memang tidak bisa diputar -> lompat ke lagu berikutnya (maksimal 3x berturut-turut).
                if (player.hasNextMediaItem() && consecutiveErrors < MAX_CONSECUTIVE_ERRORS) {
                    consecutiveErrors++
                    showMessage("Lagu dilewati ($reason)")
                    player.seekToNextMediaItem()
                    player.prepare()
                    player.play()
                } else {
                    showMessage("Lagu tidak bisa diputar ($reason)")
                }
            }
        })
    }

    /**
     * Sinyal jelek, timeout, atau offline: tetap di lagu ini dan coba lagi dengan jeda yang makin
     * panjang, jangan melompat ke lagu lain. Setelah beberapa kali gagal pemutar berhenti di lagu
     * ini; ketuk putar untuk mencoba lagi.
     */
    private fun handleNetworkError(blocked: Boolean) {
        val maxRetries = if (blocked) {
            PlaybackErrorPolicy.MAX_BLOCKED_RETRIES
        } else {
            PlaybackErrorPolicy.MAX_TRANSIENT_RETRIES
        }
        val retryingMessage = if (blocked) MSG_BLOCKED_RETRYING else MSG_RETRYING
        val gaveUpMessage = if (blocked) MSG_BLOCKED_GAVE_UP else MSG_GAVE_UP

        if (transientRetries >= maxRetries) {
            transientRetries = 0
            retryJob = null
            player.pause()
            _playbackState.update { it.copy(isLoading = false, isPlaying = false, error = gaveUpMessage) }
            showMessage(gaveUpMessage, long = blocked)
            return
        }
        transientRetries++
        if (transientRetries == 1) showMessage(retryingMessage)
        val songId = player.currentMediaItem?.mediaId
        val delayMs = if (blocked) {
            PlaybackErrorPolicy.blockedRetryDelayMs(transientRetries)
        } else {
            PlaybackErrorPolicy.retryDelayMs(transientRetries)
        }
        _playbackState.update { it.copy(isLoading = true, isPlaying = false, error = retryingMessage) }
        scheduleRetry(songId, delayMs)
    }

    /** Memuat ulang lagu [songId] setelah [delayMs], kecuali pengguna sudah pindah lagu atau mengetuk putar. */
    private fun scheduleRetry(songId: String?, delayMs: Long) {
        retryJob?.cancel()
        retryJob = scope.launch {
            delay(delayMs)
            if (player.playbackState == Player.STATE_IDLE && player.currentMediaItem?.mediaId == songId) {
                player.prepare()
                player.play()
            }
        }
    }

    /** Setelah error, ExoPlayer berhenti di STATE_IDLE: play() saja tidak memuat ulang, perlu prepare(). */
    private fun ensurePrepared() {
        if (player.playbackState == Player.STATE_IDLE && player.mediaItemCount > 0) {
            retryJob?.cancel()
            retryJob = null
            transientRetries = 0
            freshRetrySongId = null
            _playbackState.update { it.copy(isLoading = true, error = null) }
            player.prepare()
        }
    }

    private fun showMessage(text: String, long: Boolean = false) {
        val duration = if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
        scope.launch { Toast.makeText(context, text, duration).show() }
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
        prefetchJob?.cancel()
        autoplayJob?.cancel()
        retryJob?.cancel()
        retryJob = null
        transientRetries = 0
        freshRetrySongId = null

        val current = _playbackState.value
        autoplayMode = when {
            autoplay != null -> autoplay
            newQueue.size == 1 -> true
            newQueue.size > 1 -> false
            else -> autoplayMode
        }

        var queue = when {
            newQueue.isNotEmpty() -> newQueue
            current.queue.any { it.id == song.id } -> current.queue
            else -> listOf(song)
        }
        if (queue.none { it.id == song.id }) queue = listOf(song) + queue
        val index = queue.indexOfFirst { it.id == song.id }

        val target = activePlayer
        val sameQueue = current.queue.map { it.id } == queue.map { it.id } &&
            target.mediaItemCount == queue.size

        // Mode ulangi-semua membuat tombol Next/Previous selalu aktif; autoplay berhenti di akhir
        // antrean lalu mengambil lagu terkait.
        target.repeatMode = if (autoplayMode) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ALL

        _playbackState.update {
            it.copy(
                currentSong = song,
                queue = queue,
                isLoading = true,
                error = null,
                currentPositionMs = 0L,
                autoplay = autoplayMode
            )
        }

        if (sameQueue) {
            // Lagu sudah ada di playlist: cukup pindah ke sana (pencatatan ada di onMediaItemTransition).
            target.seekToDefaultPosition(index)
        } else {
            userQueuedIds.clear()
            target.setMediaItems(queue.map { toMediaItem(it) }, index, 0L)
            onSongStarted(song)
        }
        target.prepare()
        target.play()
    }

    /**
     * "Tambahkan ke Antrean": lagu diputar tepat setelah lagu yang sedang berjalan (di depan lagu
     * saran otomatis). Kalau belum ada yang diputar, lagunya langsung diputar.
     */
    fun addToQueue(song: DummySong): QueueAddResult {
        val state = _playbackState.value
        val target = activePlayer
        if (state.currentSong == null || state.queue.isEmpty() || target.mediaItemCount == 0) {
            playSong(song)
            return QueueAddResult.STARTED_PLAYING
        }
        if (state.queue.any { it.id == song.id }) return QueueAddResult.ALREADY_QUEUED

        val insertAt = QueueInsertion.indexForNewSong(
            queueIds = state.queue.map { it.id },
            currentIndex = target.currentMediaItemIndex,
            userQueuedIds = userQueuedIds
        )
        target.addMediaItem(insertAt, toMediaItem(song))
        _playbackState.update { current ->
            current.copy(queue = current.queue.toMutableList().apply { add(insertAt, song) })
        }
        userQueuedIds += song.id
        return QueueAddResult.ADDED
    }

    fun togglePlayPause() {
        val currentSong = _playbackState.value.currentSong
        if (activePlayer.isPlaying) {
            activePlayer.pause()
        } else if (activePlayer.mediaItemCount > 0) {
            if (activePlayer.playbackState == Player.STATE_ENDED) activePlayer.seekTo(0)
            ensurePrepared()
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
        val target = activePlayer
        val state = _playbackState.value
        val currentSong = state.currentSong ?: return
        ensurePrepared()
        when {
            target.hasNextMediaItem() -> {
                target.seekToNextMediaItem()
                target.play()
            }

            // Antrean habis: autoplay mengambil lagu acak yang berhubungan dengan lagu tadi.
            autoplayMode -> playRelatedNext(currentSong)

            else -> {
                target.seekToDefaultPosition(0)
                target.play()
            }
        }
    }

    fun skipPrevious() {
        val target = activePlayer
        if (_playbackState.value.currentSong == null) return
        ensurePrepared()
        // Lebih dari 3 detik berjalan -> ulang dari awal, selain itu lagu sebelumnya
        target.seekToPrevious()
        target.play()
    }

    /** Playlist habis (hanya terjadi di mode autoplay): ambil lagu terkait lalu lanjutkan. */
    private fun onPlaylistEnded() {
        val song = _playbackState.value.currentSong ?: return
        if (autoplayMode) {
            playRelatedNext(song)
        } else if (activePlayer.mediaItemCount > 0) {
            activePlayer.seekToDefaultPosition(0)
            activePlayer.play()
        }
    }

    private fun playRelatedNext(current: DummySong) {
        autoplayJob?.cancel()
        autoplayJob = scope.launch {
            _playbackState.update { it.copy(isLoading = true) }
            val picks = pickRelated(current, _playbackState.value.queue)
            val appended = appendToPlaylist(picks)
            val target = activePlayer
            if (appended && target.hasNextMediaItem()) {
                target.seekToNextMediaItem()
            } else {
                // Tidak ada kandidat (offline / gagal): ulangi antrean dan coba lagi nanti.
                target.seekToDefaultPosition(0)
            }
            target.prepare()
            target.play()
        }
    }

    /** Isi antrean di belakang layar supaya "Antrean" dan tombol Next sudah punya lagu berikutnya. */
    private fun prefetchRelated(song: DummySong) {
        prefetchJob?.cancel()
        prefetchJob = scope.launch {
            val state = _playbackState.value
            val index = state.queue.indexOfFirst { it.id == song.id }
            val upcoming = if (index >= 0) state.queue.size - index - 1 else 0
            if (upcoming >= MIN_UPCOMING_SONGS) return@launch

            val picks = pickRelated(song, state.queue)
            if (_playbackState.value.currentSong?.id != song.id) return@launch
            appendToPlaylist(picks)
        }
    }

    /** Menambahkan lagu ke akhir playlist ExoPlayer sekaligus ke antrean di UI. */
    private fun appendToPlaylist(songs: List<DummySong>): Boolean {
        val known = _playbackState.value.queue.map { it.id }.toSet()
        val fresh = songs.filter { it.id !in known }.distinctBy { it.id }
        if (fresh.isEmpty()) return false
        activePlayer.addMediaItems(fresh.map { toMediaItem(it) })
        _playbackState.update { it.copy(queue = it.queue + fresh) }
        return true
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

    /** Sebuah lagu mulai diputar: catat riwayat dan siapkan lagu-lagu berikutnya. */
    private fun onSongStarted(song: DummySong) {
        rememberPlayed(song.id)
        scope.launch {
            try {
                historyRecorder(song)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Riwayat gagal disimpan: tidak boleh mengganggu pemutaran
            }
        }
        if (autoplayMode) prefetchRelated(song)
    }

    private fun toMediaItem(song: DummySong): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .apply {
                song.thumbUrl?.takeIf { it.isNotBlank() }?.let { setArtworkUri(Uri.parse(it)) }
            }
            .build()

        val uri = song.streamUrl?.takeIf { it.isNotBlank() }
            ?: "$SONG_URI_SCHEME://song/${Uri.encode(song.id)}"

        return MediaItem.Builder()
            .setUri(uri)
            .setMediaId(song.id)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun rememberPlayed(id: String) {
        recentlyPlayedIds.remove(id)
        recentlyPlayedIds.addLast(id)
        while (recentlyPlayedIds.size > RECENT_MEMORY) recentlyPlayedIds.removeFirst()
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

    private companion object {
        const val MIN_UPCOMING_SONGS = 3
        const val AUTOPLAY_BATCH = 10
        const val RECENT_MEMORY = 40
        const val MAX_CONSECUTIVE_ERRORS = 3
        const val MSG_RETRYING = "Sinyal lemah, mencoba lagi…"
        const val MSG_GAVE_UP = "Sinyal lemah. Ketuk putar untuk mencoba lagi."
        const val MSG_BLOCKED_RETRYING = "YouTube menahan akses sementara, mencoba lagi…"
        const val MSG_BLOCKED_GAVE_UP =
            "YouTube sedang memblokir akses dari jaringan ini. Coba ganti jaringan " +
                "(Wi-Fi atau data seluler) atau tunggu beberapa menit, lalu ketuk putar."
        const val FRESH_RETRY_DELAY_MS = 1_000L
    }
}
