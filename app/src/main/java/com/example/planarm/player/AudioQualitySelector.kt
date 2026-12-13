package com.example.planarm.player

import com.example.planarm.data.preferences.AudioQuality
import kotlin.math.abs

/** Memilih salah satu stream audio sesuai pilihan kualitas pengguna. */
object AudioQualitySelector {

    private const val MEDIUM_TARGET_KBPS = 128

    /**
     * @param bitrateOf bitrate rata-rata dalam kbps; nilai <= 0 berarti tidak diketahui.
     * Tinggi = bitrate terbesar, Rendah = terkecil, Sedang = yang paling dekat dengan 128 kbps
     * (kalau seri, yang lebih tinggi). Kalau semua bitrate tidak diketahui, stream pertama.
     */
    fun <T> select(streams: List<T>, quality: AudioQuality, bitrateOf: (T) -> Int): T? {
        if (streams.isEmpty()) return null
        val known = streams.filter { bitrateOf(it) > 0 }
        if (known.isEmpty()) return streams.first()
        return when (quality) {
            AudioQuality.HIGH -> known.maxByOrNull(bitrateOf)
            AudioQuality.LOW -> known.minByOrNull(bitrateOf)
            AudioQuality.MEDIUM -> known.minWithOrNull(
                compareBy<T>({ abs(bitrateOf(it) - MEDIUM_TARGET_KBPS) }, { -bitrateOf(it) })
            )
        }
    }
}
