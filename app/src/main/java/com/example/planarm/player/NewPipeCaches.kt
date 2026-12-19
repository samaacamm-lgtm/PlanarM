package com.example.planarm.player

import java.util.concurrent.atomic.AtomicLong
import org.schabi.newpipe.extractor.services.youtube.YoutubeJavaScriptPlayerManager

/** Membatasi seberapa sering sebuah aksi mahal boleh dijalankan. */
class CooldownGate(
    private val minIntervalMs: Long,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val lastRun = AtomicLong(NEVER)

    /** true bila aksi boleh dijalankan sekarang (dan langsung dicatat sebagai dijalankan). */
    fun tryEnter(): Boolean {
        while (true) {
            val now = clock()
            val last = lastRun.get()
            if (last != NEVER && now - last < minIntervalMs) return false
            if (lastRun.compareAndSet(last, now)) return true
        }
    }

    private companion object {
        const val NEVER = Long.MIN_VALUE
    }
}

/**
 * NewPipeExtractor menyimpan kode JavaScript player YouTube (dipakai untuk membuka sandi URL
 * audio) dan, yang lebih licin, **error pertama** saat membacanya, lalu melemparnya lagi untuk
 * setiap lagu berikutnya sampai aplikasi dibuka ulang. Akibatnya semua lagu tiba-tiba "tidak
 * punya stream audio", padahal membuka ulang aplikasi langsung memperbaikinya.
 *
 * [reset] membuang cache itu supaya lagu berikutnya mengambil ulang JavaScript player. Mengambil
 * ulang itu berat (satu berkas JavaScript besar), jadi dibatasi sekali per menit.
 */
object NewPipeCaches {
    private val gate = CooldownGate(MIN_INTERVAL_MS)

    /** @return true bila cache baru saja dibersihkan; false bila baru dibersihkan (mengulang percuma). */
    fun reset(): Boolean {
        if (!gate.tryEnter()) return false
        YoutubeJavaScriptPlayerManager.clearAllCaches()
        return true
    }

    private const val MIN_INTERVAL_MS = 60_000L
}
