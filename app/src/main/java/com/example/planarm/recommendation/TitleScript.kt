package com.example.planarm.recommendation

/** Aksara yang dipakai pada judul / nama artis sebuah lagu. */
enum class TitleScript(val label: String?) {
    JAPANESE("Jepang"),
    KOREAN("Korea"),
    CHINESE("Mandarin"),
    CYRILLIC("Rusia"),
    ARABIC("Arab"),
    THAI("Thailand"),

    /** Aksara Latin: Indonesia, Inggris, romaji, dan lainnya. */
    LATIN(null)
}

object ScriptDetector {

    /**
     * Mendeteksi aksara teks. Kana (hiragana/katakana) pasti Jepang; aksara lain baru dianggap
     * dominan kalau cukup banyak dibanding huruf Latin, supaya judul seperti
     * "Official Music Video 愛" tidak salah dikira lagu Mandarin.
     */
    fun detect(text: String): TitleScript {
        var kana = 0
        var han = 0
        var hangul = 0
        var cyrillic = 0
        var arabic = 0
        var thai = 0
        var latin = 0

        for (ch in text) {
            when {
                ch in '\u3040'..'\u30FF' || ch in '\u31F0'..'\u31FF' || ch in '\uFF66'..'\uFF9F' -> kana++
                ch in '\u4E00'..'\u9FFF' || ch in '\u3400'..'\u4DBF' -> han++
                ch in '\uAC00'..'\uD7AF' || ch in '\u1100'..'\u11FF' || ch in '\u3130'..'\u318F' -> hangul++
                ch in '\u0400'..'\u04FF' -> cyrillic++
                ch in '\u0600'..'\u06FF' -> arabic++
                ch in '\u0E00'..'\u0E7F' -> thai++
                ch.isLetter() && ch.code < 0x250 -> latin++
            }
        }

        if (kana > 0) return TitleScript.JAPANESE

        val (script, count) = listOf(
            TitleScript.CHINESE to han,
            TitleScript.KOREAN to hangul,
            TitleScript.CYRILLIC to cyrillic,
            TitleScript.ARABIC to arabic,
            TitleScript.THAI to thai
        ).maxByOrNull { it.second }!!

        return if (count >= 3 || (count >= 1 && count * 2 >= latin)) script else TitleScript.LATIN
    }

    /** Aksara sebuah lagu: dari judul, dan kalau judulnya Latin, dari nama artis. */
    fun of(track: TrackLike): TitleScript {
        val fromTitle = detect(track.title)
        return if (fromTitle != TitleScript.LATIN) fromTitle else detect(track.artist)
    }

    /**
     * Seberapa cocok dua aksara, 0..1. Judul Jepang yang hanya berisi kanji sering terbaca
     * sebagai Mandarin, jadi keduanya dianggap setengah cocok.
     */
    fun affinity(a: TitleScript, b: TitleScript): Double = when {
        a == b -> 1.0
        (a == TitleScript.JAPANESE && b == TitleScript.CHINESE) ||
            (a == TitleScript.CHINESE && b == TitleScript.JAPANESE) -> 0.5
        else -> 0.0
    }
}
