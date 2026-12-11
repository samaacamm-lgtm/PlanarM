package com.example.planarm.recommendation

import kotlin.random.Random

/**
 * Memilih lagu berikutnya untuk autoplay: acak, tetapi tetap berhubungan dengan lagu yang
 * baru diputar (kandidat dari mix YouTube sudah berurutan paling mirip), tidak mengulang lagu
 * yang sama, dan mengikuti bahasa lagu sebelumnya.
 */
object AutoplayPicker {

    private const val POOL_SIZE = 20
    private const val MIN_SAME_SCRIPT = 3

    fun <T : TrackLike> pick(
        current: TrackLike,
        candidates: List<T>,
        exclude: Set<String>,
        count: Int = 10,
        random: Random = Random.Default
    ): List<T> {
        val fresh = candidates
            .filter { it.id != current.id && it.id !in exclude && it.title.isNotBlank() }
            .distinctBy { it.id }
        if (fresh.isEmpty()) return emptyList()

        // Lagu Jepang -> lanjut ke lagu berjudul Jepang, lagu Indonesia/Inggris -> bukan CJK, dst.
        val currentScript = ScriptDetector.of(current)
        val sameLanguage = fresh.filter {
            ScriptDetector.affinity(currentScript, ScriptDetector.of(it)) > 0.0
        }
        val pool = if (sameLanguage.size >= MIN_SAME_SCRIPT) sameLanguage else fresh

        // Ambil yang paling relevan (urutan awal), lalu acak supaya tidak monoton.
        return pool.take(POOL_SIZE).shuffled(random).take(count)
    }
}
