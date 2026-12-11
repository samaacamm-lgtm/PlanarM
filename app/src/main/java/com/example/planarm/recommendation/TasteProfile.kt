package com.example.planarm.recommendation

import kotlin.math.min

/**
 * Selera pengguna yang dibaca dari lagu yang disukai, riwayat putar, dan artis yang dilanggan:
 * aksara/bahasa judul yang dominan dan artis favorit.
 */
class TasteProfile private constructor(
    /** Bobot tiap aksara, total 1.0. */
    val scriptWeights: Map<TitleScript, Double>,
    private val artists: Map<String, ArtistEntry>,
    /** Judul kanji-saja dianggap Jepang (pengguna jelas mendengarkan lagu Jepang). */
    private val hanIsJapanese: Boolean = false
) {
    private class ArtistEntry(val displayName: String, var weight: Double)

    val isEmpty: Boolean
        get() = scriptWeights.isEmpty() && artists.isEmpty()

    /** Aksara yang jelas dominan (>= 50%), atau null kalau seleranya campur / Latin. */
    val dominantScript: TitleScript?
        get() = scriptWeights.maxByOrNull { it.value }
            ?.takeIf { it.value >= 0.5 && it.key != TitleScript.LATIN }
            ?.key

    /** Kata kunci bahasa untuk ditambahkan ke pencarian, mis. "Japanese". */
    val languageHint: String?
        get() = when (dominantScript) {
            TitleScript.JAPANESE -> "Japanese"
            TitleScript.KOREAN -> "Korean"
            TitleScript.CHINESE -> "Chinese"
            TitleScript.CYRILLIC -> "Russian"
            TitleScript.ARABIC -> "Arabic"
            TitleScript.THAI -> "Thai"
            else -> null
        }

    /** Artis yang paling sering muncul, paling favorit dulu. */
    fun topArtists(count: Int): List<String> =
        artists.values.sortedByDescending { it.weight }.take(count).map { it.displayName }

    /** Kecocokan aksara lagu dengan selera, 0..1. */
    fun scriptScore(track: TrackLike): Double {
        if (scriptWeights.isEmpty()) return 0.5
        var trackScript = ScriptDetector.of(track)
        if (hanIsJapanese && trackScript == TitleScript.CHINESE) trackScript = TitleScript.JAPANESE
        return scriptWeights.entries.sumOf { (script, weight) ->
            weight * ScriptDetector.affinity(script, trackScript)
        }
    }

    /** 0..1, tinggi kalau artisnya termasuk favorit. */
    fun artistScore(track: TrackLike): Double {
        val entry = artists[normalizeArtist(track.artist)] ?: return 0.0
        val strongest = artists.values.maxOf { it.weight }
        return if (strongest <= 0.0) 0.0 else min(1.0, entry.weight / strongest)
    }

    /** Skor akhir; [jitter] kecil dipakai supaya hasil tidak selalu urutan yang sama. */
    fun score(track: TrackLike, jitter: Double = 0.0): Double =
        2.0 * scriptScore(track) + artistScore(track) + jitter

    companion object {
        private const val LIKED_WEIGHT = 3.0
        private const val SUBSCRIBED_WEIGHT = 2.0
        private const val HISTORY_WEIGHT = 1.0
        private const val HAN_GROUP_KANA_RATIO = 0.25

        fun build(
            liked: List<TrackLike>,
            history: List<TrackLike>,
            subscribedArtists: List<String>
        ): TasteProfile {
            val scripts = mutableMapOf<TitleScript, Double>()
            val artists = mutableMapOf<String, ArtistEntry>()

            fun add(track: TrackLike, weight: Double) {
                val script = ScriptDetector.of(track)
                scripts[script] = (scripts[script] ?: 0.0) + weight
                addArtist(artists, track.artist, weight)
            }

            liked.forEach { add(it, LIKED_WEIGHT) }
            history.forEach { add(it, HISTORY_WEIGHT) }
            subscribedArtists.forEach { name ->
                val script = ScriptDetector.detect(name)
                scripts[script] = (scripts[script] ?: 0.0) + SUBSCRIBED_WEIGHT
                addArtist(artists, name, SUBSCRIBED_WEIGHT)
            }

            // Banyak judul Jepang hanya berisi kanji sehingga terbaca "Mandarin". Kalau minimal
            // seperempat lagu beraksara Han punya kana, anggap semuanya lagu Jepang.
            val japanese = scripts[TitleScript.JAPANESE] ?: 0.0
            val han = scripts[TitleScript.CHINESE] ?: 0.0
            var hanIsJapanese = false
            if (japanese > 0.0 && han > 0.0 && japanese >= HAN_GROUP_KANA_RATIO * (japanese + han)) {
                scripts[TitleScript.JAPANESE] = japanese + han
                scripts.remove(TitleScript.CHINESE)
                hanIsJapanese = true
            }

            val total = scripts.values.sum()
            val normalized = if (total > 0.0) scripts.mapValues { it.value / total } else emptyMap()
            return TasteProfile(normalized, artists, hanIsJapanese)
        }

        private fun addArtist(
            artists: MutableMap<String, ArtistEntry>,
            name: String,
            weight: Double
        ) {
            val key = normalizeArtist(name)
            if (key.isEmpty()) return
            val entry = artists.getOrPut(key) { ArtistEntry(cleanArtistName(name), 0.0) }
            entry.weight += weight
        }

        /** "Kroi - Topic" dan "KROI Official" dianggap artis yang sama. */
        internal fun normalizeArtist(name: String): String =
            cleanArtistName(name).lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")

        internal fun cleanArtistName(name: String): String =
            name.replace(Regex("(?i)\\s*-\\s*topic$"), "")
                .replace(Regex("(?i)\\s*(vevo|official)$"), "")
                .trim()
    }
}
