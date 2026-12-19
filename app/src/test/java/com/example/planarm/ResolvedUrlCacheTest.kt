package com.example.planarm

import com.example.planarm.data.preferences.AudioQuality
import com.example.planarm.player.ResolvedUrlCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ResolvedUrlCacheTest {

    private var now = 0L
    private val cache = ResolvedUrlCache(ttlMs = 1_000L, clock = { now })

    @Test
    fun urlTersimpan_lalubisaDiambilSebelumKedaluwarsa() {
        cache.put("abc12345678", AudioQuality.HIGH, "https://stream/abc")

        now = 999L

        assertEquals("https://stream/abc", cache.get("abc12345678", AudioQuality.HIGH))
    }

    @Test
    fun urlKedaluwarsa_tidakDikembalikan() {
        cache.put("abc12345678", AudioQuality.HIGH, "https://stream/abc")

        now = 1_000L

        assertNull(cache.get("abc12345678", AudioQuality.HIGH))
    }

    @Test
    fun kualitasBerbeda_urlBerbeda() {
        cache.put("abc12345678", AudioQuality.HIGH, "https://stream/high")

        assertNull(cache.get("abc12345678", AudioQuality.LOW))
    }

    @Test
    fun invalidate_membuangSemuaKualitasLaguItuSajaTanpaMenyentuhLaguLain() {
        cache.put("abc12345678", AudioQuality.HIGH, "https://stream/abc-high")
        cache.put("abc12345678", AudioQuality.LOW, "https://stream/abc-low")
        cache.put("xyz98765432", AudioQuality.HIGH, "https://stream/xyz")

        cache.invalidate("abc12345678")

        assertNull(cache.get("abc12345678", AudioQuality.HIGH))
        assertNull(cache.get("abc12345678", AudioQuality.LOW))
        assertEquals("https://stream/xyz", cache.get("xyz98765432", AudioQuality.HIGH))
    }

    @Test
    fun invalidate_idYangAwalannyaSamaTidakIkutTerbuang() {
        cache.put("abc", AudioQuality.HIGH, "https://stream/pendek")
        cache.put("abcdef", AudioQuality.HIGH, "https://stream/panjang")

        cache.invalidate("abc")

        assertNull(cache.get("abc", AudioQuality.HIGH))
        assertEquals("https://stream/panjang", cache.get("abcdef", AudioQuality.HIGH))
    }
}
