package com.example.planarm.player

import androidx.media3.common.PlaybackException
import androidx.media3.datasource.HttpDataSource

/** Lagu memang tidak bisa diputar (dilewati) atau hanya terhambat jaringan (coba lagi di lagu yang sama). */
enum class PlaybackFailure { TRANSIENT, PERMANENT }

/**
 * Memutuskan apa yang dilakukan pemutar saat sebuah lagu gagal dimuat.
 *
 * Sinyal jelek, timeout, atau offline itu sementara: pemutar mencoba lagi di lagu yang sama dan
 * tidak melompat. Hanya lagu yang benar-benar tidak bisa diputar (dihapus, privat, dibatasi umur
 * atau wilayah, tanpa audio, rusak) yang dilewati.
 */
object PlaybackErrorPolicy {
    /** Berapa kali mencoba ulang lagu yang sama sebelum berhenti (tanpa melompat). */
    const val MAX_TRANSIENT_RETRIES = 5

    /** YouTube menahan akses: lebih sedikit percobaan dan lebih berjarak, agar tidak memperburuk. */
    const val MAX_BLOCKED_RETRIES = 3

    private const val BASE_DELAY_MS = 2_000L
    private const val MAX_DELAY_MS = 8_000L
    private const val BLOCKED_BASE_DELAY_MS = 3_000L
    private const val BLOCKED_MAX_DELAY_MS = 12_000L

    fun classify(error: PlaybackException): PlaybackFailure = classify(
        errorCode = error.errorCode,
        httpStatus = httpStatus(error),
        isUnplayable = isUnplayable(error),
        isBlocked = isBlocked(error)
    )

    /** true bila YouTube sedang menahan akses dari jaringan ini ("bukan bot"). */
    fun isBlocked(error: PlaybackException): Boolean =
        error.findCause<YoutubeBlockedException>() != null

    /** Kode status HTTP penyebab error ini, atau null kalau bukan error HTTP. */
    fun httpStatus(error: PlaybackException): Int? =
        error.findCause<HttpDataSource.InvalidResponseCodeException>()?.responseCode

    /** true bila resolver sudah menyatakan lagu ini tidak bisa diputar (sudah dicoba ulang di sana). */
    fun isUnplayable(error: PlaybackException): Boolean =
        error.findCause<UnplayableSongException>() != null

    fun classify(
        errorCode: Int,
        httpStatus: Int? = null,
        isUnplayable: Boolean = false,
        isBlocked: Boolean = false
    ): PlaybackFailure {
        // Ditandai oleh resolver: lagunya sendiri yang bermasalah, bukan sinyalnya.
        if (isUnplayable) return PlaybackFailure.PERMANENT
        // Sementara: lagu berikutnya akan gagal sama saja, jadi jangan dilewati.
        if (isBlocked) return PlaybackFailure.TRANSIENT
        return when (errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_TIMEOUT,
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> PlaybackFailure.TRANSIENT

            // 5xx, 408, dan 429 biasanya sementara; 403/404/410 berarti stream itu memang tak bisa dibuka.
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                if (httpStatus != null && (httpStatus >= 500 || httpStatus == 408 || httpStatus == 429)) {
                    PlaybackFailure.TRANSIENT
                } else {
                    PlaybackFailure.PERMANENT
                }

            else -> PlaybackFailure.PERMANENT
        }
    }

    /** Alasan singkat untuk ditampilkan ke pengguna, mis. "HTTP 403", supaya mudah dilaporkan. */
    fun describe(error: PlaybackException): String {
        val unplayable = error.findCause<UnplayableSongException>()
        val status = httpStatus(error)
        return when {
            unplayable != null -> unplayable.cause?.javaClass?.simpleName ?: "tanpa stream audio"
            status != null -> "HTTP $status"
            else -> error.errorCodeName
        }
    }

    /** Jeda percobaan ke-[attempt] saat YouTube menahan akses: 3 dtk, 6 dtk, lalu maksimal 12 dtk. */
    fun blockedRetryDelayMs(attempt: Int): Long {
        val shift = (attempt - 1).coerceIn(0, 10)
        return (BLOCKED_BASE_DELAY_MS shl shift).coerceAtMost(BLOCKED_MAX_DELAY_MS)
    }

    /** Jeda sebelum percobaan ke-[attempt] (mulai dari 1): 2 dtk, 4 dtk, lalu maksimal 8 dtk. */
    fun retryDelayMs(attempt: Int): Long {
        val shift = (attempt - 1).coerceIn(0, 10)
        return (BASE_DELAY_MS shl shift).coerceAtMost(MAX_DELAY_MS)
    }
}

/** Mencari penyebab bertipe [T] di sepanjang rantai cause sebuah error. */
internal inline fun <reified T : Throwable> Throwable.findCause(): T? {
    var current: Throwable? = this
    var depth = 0
    while (current != null && depth < 10) {
        if (current is T) return current
        current = current.cause
        depth++
    }
    return null
}
