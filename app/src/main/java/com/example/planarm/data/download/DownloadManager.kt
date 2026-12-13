package com.example.planarm.data.download

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import com.example.planarm.data.local.dao.LibraryDao
import com.example.planarm.data.local.entity.DownloadedSongEntity
import com.example.planarm.data.preferences.AudioQuality
import com.example.planarm.player.AudioQualitySelector
import com.example.planarm.ui.data.DummySong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/** Status unduhan yang sedang berjalan (unduhan selesai tercatat di database). */
sealed interface DownloadState {
    object Queued : DownloadState

    /** [progress] 0..1, atau negatif kalau ukuran file belum diketahui. */
    data class Downloading(val progress: Float) : DownloadState

    data class Failed(val message: String) : DownloadState
}

/**
 * Mengunduh audio lagu ke penyimpanan aplikasi (tanpa izin tambahan) supaya bisa diputar
 * offline. Memakai data source ExoPlayer yang sama dengan pemutaran, sehingga URL stream
 * YouTube diperlakukan persis seperti saat streaming.
 *
 * Unduhan berjalan di scope aplikasi: lanjut selama proses aplikasi hidup (mis. saat musik
 * diputar di latar), tetapi berhenti kalau Android mematikan prosesnya.
 */
@SuppressLint("UnsafeOptInUsageError")
class DownloadManager(
    private val context: Context,
    private val dao: LibraryDao,
    private val qualityProvider: () -> AudioQuality = { AudioQuality.HIGH }
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val semaphore = Semaphore(MAX_PARALLEL_DOWNLOADS)
    private val jobs = ConcurrentHashMap<String, Job>()

    private val _states = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
    val states: StateFlow<Map<String, DownloadState>> = _states.asStateFlow()

    /** Lagu yang sedang antre / diunduh / gagal, supaya daftar unduhan bisa menampilkan judulnya. */
    private val _pending = MutableStateFlow<Map<String, DummySong>>(emptyMap())
    val pending: StateFlow<Map<String, DummySong>> = _pending.asStateFlow()

    private val downloadDir: File
        get() = (context.getExternalFilesDir("downloads") ?: File(context.filesDir, "downloads"))
            .also { it.mkdirs() }

    init {
        // Sisa unduhan yang terputus (proses dimatikan di tengah jalan) tidak berguna.
        scope.launch {
            downloadDir.listFiles()
                ?.filter { it.name.endsWith(PART_SUFFIX) }
                ?.forEach { it.delete() }
        }
    }

    /** Mulai mengunduh [song]. Tidak melakukan apa-apa kalau sudah diunduh / sedang diunduh. */
    fun enqueue(song: DummySong) {
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                semaphore.withPermit { download(song) }
                clearState(song.id)
            } catch (e: CancellationException) {
                // cancel()/delete() sudah membersihkan status; jangan ikut menghapus status
                // unduhan baru untuk lagu yang sama yang mungkin sudah diantrekan lagi.
                throw e
            } catch (e: Exception) {
                setState(song.id, DownloadState.Failed(e.message ?: "Gagal mengunduh"))
            } finally {
                currentCoroutineContext()[Job]?.let { self -> jobs.remove(song.id, self) }
            }
        }
        if (jobs.putIfAbsent(song.id, job) != null) {
            job.cancel()
            return
        }
        _pending.update { it + (song.id to song) }
        setState(song.id, DownloadState.Queued)
        job.start()
    }

    fun cancel(songId: String) {
        jobs.remove(songId)?.cancel()
        clearState(songId)
    }

    /** Hapus file unduhan satu lagu (dan batalkan kalau masih berjalan). */
    fun delete(songId: String) {
        jobs.remove(songId)?.cancel()
        clearState(songId)
        scope.launch {
            dao.getDownloadedSong(songId)?.let { File(it.filePath).delete() }
            dao.deleteDownloadedSong(songId)
        }
    }

    /** Hapus semua unduhan dan batalkan yang sedang berjalan. */
    fun deleteAll() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        _states.value = emptyMap()
        _pending.value = emptyMap()
        scope.launch {
            downloadDir.listFiles()?.forEach { it.delete() }
            dao.deleteAllDownloadedSongs()
        }
    }

    private suspend fun download(song: DummySong) {
        val existing = dao.getDownloadedSong(song.id)
        if (existing != null && File(existing.filePath).exists()) return

        setState(song.id, DownloadState.Downloading(-1f))
        val target = resolveTarget(song.id) ?: throw IOException("Stream audio tidak ditemukan")

        val dir = downloadDir
        val file = File(dir, "${safeFileName(song.id)}.${target.extension}")
        val part = File(dir, file.name + PART_SUFFIX)

        val dataSource = DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(30_000)
            .setAllowCrossProtocolRedirects(true)
            .createDataSource()
        try {
            val totalBytes = dataSource.open(DataSpec(Uri.parse(target.url)))
            part.outputStream().buffered().use { out ->
                val buffer = ByteArray(BUFFER_SIZE)
                var written = 0L
                var lastReportAt = 0L
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = dataSource.read(buffer, 0, buffer.size)
                    if (read == C.RESULT_END_OF_INPUT) break
                    out.write(buffer, 0, read)
                    written += read
                    val now = System.currentTimeMillis()
                    if (totalBytes > 0 && now - lastReportAt >= PROGRESS_INTERVAL_MS) {
                        lastReportAt = now
                        val progress = (written.toFloat() / totalBytes).coerceIn(0f, 1f)
                        setState(song.id, DownloadState.Downloading(progress))
                    }
                }
            }
        } catch (e: Exception) {
            part.delete()
            throw e
        } finally {
            dataSource.close()
        }

        if (part.length() <= 0L) {
            part.delete()
            throw IOException("File unduhan kosong")
        }
        file.delete()
        if (!part.renameTo(file)) {
            part.delete()
            throw IOException("Gagal menyimpan file unduhan")
        }

        dao.insertDownloadedSong(
            DownloadedSongEntity(
                id = song.id,
                title = song.title,
                artist = song.artist,
                duration = song.duration,
                thumbUrl = song.thumbUrl.orEmpty(),
                uploaderUrl = song.uploaderUrl,
                serviceId = song.serviceId,
                filePath = file.absolutePath,
                fileSize = file.length()
            )
        )
    }

    private data class Target(val url: String, val extension: String)

    private suspend fun resolveTarget(songId: String): Target? = withContext(Dispatchers.IO) {
        val url = if (songId.startsWith("http")) songId else "https://www.youtube.com/watch?v=$songId"
        val info = StreamInfo.getInfo(ServiceList.YouTube, url)
        val best = AudioQualitySelector.select(
            info.audioStreams.filter {
                it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && !it.content.isNullOrBlank()
            },
            qualityProvider()
        ) { it.averageBitrate }
        best?.let { Target(url = it.content, extension = it.format?.suffix ?: "m4a") }
    }

    private fun safeFileName(id: String): String = id.replace(Regex("[^A-Za-z0-9_-]"), "_")

    private fun setState(songId: String, state: DownloadState) {
        _states.update { it + (songId to state) }
    }

    private fun clearState(songId: String) {
        _states.update { it - songId }
        _pending.update { it - songId }
    }

    private companion object {
        const val MAX_PARALLEL_DOWNLOADS = 2
        const val BUFFER_SIZE = 32 * 1024
        const val PROGRESS_INTERVAL_MS = 250L
        const val PART_SUFFIX = ".part"
    }
}
