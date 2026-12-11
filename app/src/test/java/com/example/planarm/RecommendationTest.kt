package com.example.planarm

import com.example.planarm.recommendation.AutoplayPicker
import com.example.planarm.recommendation.ScriptDetector
import com.example.planarm.recommendation.TasteProfile
import com.example.planarm.recommendation.TitleScript
import com.example.planarm.recommendation.TrackLike
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RecommendationTest {

    private data class Track(
        override val id: String,
        override val title: String,
        override val artist: String
    ) : TrackLike

    // ---- Deteksi aksara ----

    @Test
    fun detect_japaneseNeedsKana_kanjiOnlyIsChinese() {
        assertEquals(TitleScript.JAPANESE, ScriptDetector.detect("夜に駆ける"))
        assertEquals(TitleScript.JAPANESE, ScriptDetector.detect("YOASOBI「夜に駆ける」 Official Music Video"))
        assertEquals(TitleScript.CHINESE, ScriptDetector.detect("叶有灯"))
        assertEquals(TitleScript.KOREAN, ScriptDetector.detect("봄날"))
        assertEquals(TitleScript.LATIN, ScriptDetector.detect("Ngga Ada Lawan Lagi"))
    }

    @Test
    fun detect_singleForeignCharInLongLatinTitleStaysLatin() {
        assertEquals(TitleScript.LATIN, ScriptDetector.detect("Official Music Video 愛"))
    }

    @Test
    fun trackScript_fallsBackToArtistWhenTitleIsLatin() {
        assertEquals(TitleScript.JAPANESE, ScriptDetector.of(Track("1", "Gurenge", "LiSA 紅蓮華 ほか")))
    }

    // ---- Profil selera ----

    private val japaneseLikes = listOf(
        Track("a", "夜に駆ける", "YOASOBI"),
        Track("b", "紅蓮華", "LiSA"),
        Track("c", "残響散歌", "Aimer - Topic"),
        Track("d", "春泥棒", "ヨルシカ"),
        Track("e", "Some English Song", "Band X")
    )

    @Test
    fun profile_japaneseLikesRecommendJapaneseTitles() {
        val profile = TasteProfile.build(japaneseLikes, emptyList(), listOf("YOASOBI"))

        assertEquals(TitleScript.JAPANESE, profile.dominantScript)
        assertEquals("Japanese", profile.languageHint)
        assertTrue(profile.score(Track("x", "アイドル", "YOASOBI")) > profile.score(Track("y", "Shape of You", "Ed Sheeran")))
    }

    @Test
    fun profile_kanjiOnlyTitlesCountAsJapaneseWhenProfileIsJapanese() {
        val profile = TasteProfile.build(japaneseLikes, emptyList(), emptyList())

        assertTrue(profile.scriptScore(Track("k", "残響散歌", "Aimer")) > 0.6)
    }

    @Test
    fun profile_pureMandarinListenerIsNotMistakenForJapanese() {
        val profile = TasteProfile.build(
            listOf(
                Track("m1", "叶有灯", "MyGO!!!!!"),
                Track("m2", "晴天", "周杰伦"),
                Track("m3", "后来", "刘若英"),
                Track("m4", "夜曲", "周杰伦")
            ),
            emptyList(),
            emptyList()
        )

        assertEquals(TitleScript.CHINESE, profile.dominantScript)
    }

    @Test
    fun profile_artistVariantsAreTheSameArtist() {
        val profile = TasteProfile.build(japaneseLikes, emptyList(), emptyList())

        assertTrue(profile.artistScore(Track("z", "Different", "Aimer")) > 0.0)
        assertEquals(0.0, profile.artistScore(Track("q", "Lagu", "Nobody")), 0.0)
    }

    @Test
    fun profile_latinTasteHasNoDominantLanguage() {
        val profile = TasteProfile.build(
            listOf(Track("1", "Judul Satu", "Artis A"), Track("2", "Judul Dua", "Artis B")),
            emptyList(),
            emptyList()
        )

        assertNull(profile.dominantScript)
        assertNull(profile.languageHint)
        assertTrue(TasteProfile.build(emptyList(), emptyList(), emptyList()).isEmpty)
    }

    // ---- Autoplay: lagu berikutnya ----

    private val current = Track("cur", "夜に駆ける", "YOASOBI")
    private val candidates = listOf(
        Track("cur", "夜に駆ける", "YOASOBI"),
        Track("j1", "アイドル", "YOASOBI"),
        Track("j2", "怪物", "YOASOBI"),
        Track("j3", "群青", "YOASOBI"),
        Track("j4", "紅蓮華", "LiSA"),
        Track("e1", "Perfect", "Ed Sheeran"),
        Track("j2", "怪物", "YOASOBI")
    )

    @Test
    fun autoplay_neverRepeatsCurrentSongOrExcludedOrDuplicates() {
        val picked = AutoplayPicker.pick(current, candidates, exclude = setOf("j1"), random = Random(1))

        assertFalse(picked.any { it.id == "cur" })
        assertFalse(picked.any { it.id == "j1" })
        assertEquals(picked.map { it.id }.toSet().size, picked.size)
    }

    @Test
    fun autoplay_japaneseSongContinuesWithJapaneseTitles() {
        val picked = AutoplayPicker.pick(current, candidates, emptySet(), random = Random(7))

        assertTrue(picked.isNotEmpty())
        assertFalse(picked.any { it.id == "e1" })
    }

    @Test
    fun autoplay_fallsBackToAnyRelatedWhenFewSameLanguage() {
        val picked = AutoplayPicker.pick(
            current,
            listOf(Track("e1", "Perfect", "Ed Sheeran"), Track("e2", "Photograph", "Ed Sheeran")),
            emptySet(),
            random = Random(2)
        )

        assertEquals(2, picked.size)
    }

    @Test
    fun autoplay_isRandomButRelated() {
        val first = AutoplayPicker.pick(current, candidates, emptySet(), random = Random(1)).map { it.id }
        val second = AutoplayPicker.pick(current, candidates, emptySet(), random = Random(99)).map { it.id }

        assertEquals(first.toSet(), second.toSet())
        assertTrue(first != second)
    }

    @Test
    fun autoplay_returnsEmptyWhenEverythingIsExcluded() {
        val all = candidates.map { it.id }.toSet()

        assertTrue(AutoplayPicker.pick(current, candidates, all).isEmpty())
    }
}
