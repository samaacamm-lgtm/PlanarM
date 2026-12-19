package com.example.planarm

import androidx.media3.common.PlaybackException
import com.example.planarm.player.PlaybackErrorPolicy
import com.example.planarm.player.PlaybackFailure
import com.example.planarm.player.UnplayableSongException
import com.example.planarm.player.findCause
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackErrorPolicyTest {

    @Test
    fun masalahJaringan_dicobaLagi_bukanDilewati() {
        listOf(
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_TIMEOUT,
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED
        ).forEach { code ->
            assertEquals("kode $code", PlaybackFailure.TRANSIENT, PlaybackErrorPolicy.classify(code))
        }
    }

    @Test
    fun laguTakTersedia_dilewatiMeskiKodeErrornyaIoUmum() {
        val result = PlaybackErrorPolicy.classify(
            errorCode = PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            isUnplayable = true
        )

        assertEquals(PlaybackFailure.PERMANENT, result)
    }

    @Test
    fun statusHttp_5xxDan429SementaraSisanyaPermanen() {
        val code = PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS
        listOf(500, 502, 503, 408, 429).forEach { status ->
            assertEquals("HTTP $status", PlaybackFailure.TRANSIENT, PlaybackErrorPolicy.classify(code, status))
        }
        listOf(400, 403, 404, 410).forEach { status ->
            assertEquals("HTTP $status", PlaybackFailure.PERMANENT, PlaybackErrorPolicy.classify(code, status))
        }
        assertEquals(PlaybackFailure.PERMANENT, PlaybackErrorPolicy.classify(code, null))
    }

    @Test
    fun fileRusakAtauDecoderGagal_dilewati() {
        listOf(
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            PlaybackException.ERROR_CODE_UNSPECIFIED
        ).forEach { code ->
            assertEquals("kode $code", PlaybackFailure.PERMANENT, PlaybackErrorPolicy.classify(code))
        }
    }

    @Test
    fun jedaCobaLagi_naikLaluDibatasi8Detik() {
        assertEquals(2_000L, PlaybackErrorPolicy.retryDelayMs(1))
        assertEquals(4_000L, PlaybackErrorPolicy.retryDelayMs(2))
        assertEquals(8_000L, PlaybackErrorPolicy.retryDelayMs(3))
        assertEquals(8_000L, PlaybackErrorPolicy.retryDelayMs(4))
        assertEquals(8_000L, PlaybackErrorPolicy.retryDelayMs(50))
        assertEquals(2_000L, PlaybackErrorPolicy.retryDelayMs(0))
    }

    @Test
    fun findCause_menelusuriRantaiPenyebab() {
        val error = RuntimeException("luar", IOException("tengah", UnplayableSongException("dalam")))

        assertNotNull(error.findCause<UnplayableSongException>())
        assertNull(error.findCause<IllegalStateException>())
    }

    @Test
    fun youtubeMenahanAkses_dicobaLagiBukanDilewati() {
        val result = PlaybackErrorPolicy.classify(
            errorCode = PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            isBlocked = true
        )

        assertEquals(PlaybackFailure.TRANSIENT, result)
    }

    @Test
    fun laguTakTersedia_tetapDilewatiMeskiDitandaiDitahan() {
        val result = PlaybackErrorPolicy.classify(
            errorCode = PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            isUnplayable = true,
            isBlocked = true
        )

        assertEquals(PlaybackFailure.PERMANENT, result)
    }

    @Test
    fun jedaSaatDitahanYoutube_lebihPanjangDanDibatasi12Detik() {
        assertEquals(3_000L, PlaybackErrorPolicy.blockedRetryDelayMs(1))
        assertEquals(6_000L, PlaybackErrorPolicy.blockedRetryDelayMs(2))
        assertEquals(12_000L, PlaybackErrorPolicy.blockedRetryDelayMs(3))
        assertEquals(12_000L, PlaybackErrorPolicy.blockedRetryDelayMs(50))
    }
}
