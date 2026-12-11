package com.example.planarm.recommendation

import com.example.planarm.data.repository.MusicRepository
import com.example.planarm.data.repository.RelatedSongsRepository
import com.example.planarm.ui.data.DummySong
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.random.Random

/** Hasil rekomendasi beserta selera yang dipakai untuk menyusunnya. */
data class Recommendations(
    val songs: List<DummySong>,
    val profile: TasteProfile
)

/**
 * Rekomendasi lagu yang menyesuaikan lagu yang disukai: kalau yang disukai lagu berjudul
 * Jepang, yang direkomendasikan juga lagu berjudul Jepang.
 *
 * Kandidat diambil dari mix YouTube beberapa lagu favorit (acak tapi selalu menyertakan yang
 * terbaru) dan lagu populer artis favorit, lalu diurutkan berdasarkan [TasteProfile].
 */
class RecommendationEngine(
    private val related: RelatedSongsRepository,
    private val repository: MusicRepository,
    private val random: Random = Random.Default
) {

    suspend fun recommend(
        liked: List<DummySong>,
        history: List<DummySong>,
        subscribedArtists: List<String>
    ): Recommendations? {
        val profile = TasteProfile.build(liked, history, subscribedArtists)
        if (profile.isEmpty) return null

        val seeds = pickSeeds(liked, history)
        val artists = profile.topArtists(ARTIST_SOURCES)

        val pool = coroutineScope {
            val fromSeeds = seeds.map { seed -> async { related.relatedTo(seed) } }
            val fromArtists = artists.map { name ->
                async { repository.getArtistSongs(name).getOrDefault(emptyList()) }
            }
            (fromSeeds + fromArtists).awaitAll().flatten()
        }

        val alreadyKnown = liked.map { it.id }.toSet() + history.take(HISTORY_EXCLUDED).map { it.id }
        val candidates = pool
            .filter { it.id !in alreadyKnown && it.title.isNotBlank() }
            .distinctBy { it.id }

        // Selera jelas satu bahasa -> buang yang aksaranya tidak cocok (kalau sisanya masih cukup).
        val scoped = if (profile.dominantScript != null) {
            candidates.filter { profile.scriptScore(it) >= MIN_SCRIPT_SCORE }
                .takeIf { it.size >= MIN_SCOPED_RESULTS }
                ?: candidates
        } else {
            candidates
        }

        val ranked = scoped.sortedByDescending { profile.score(it, jitter = random.nextDouble() * JITTER) }

        // Jangan didominasi satu artis.
        val perArtist = mutableMapOf<String, Int>()
        val songs = ranked.filter { song ->
            val key = song.artist.lowercase()
            val used = perArtist[key] ?: 0
            if (used >= MAX_PER_ARTIST) {
                false
            } else {
                perArtist[key] = used + 1
                true
            }
        }.take(RESULT_SIZE)

        return Recommendations(songs, profile)
    }

    /** Lagu terbaru yang disukai selalu jadi seed, ditambah beberapa acak dari yang lain. */
    private fun pickSeeds(liked: List<DummySong>, history: List<DummySong>): List<DummySong> {
        if (liked.isEmpty()) return history.take(SEED_COUNT)
        val newest = liked.take(1)
        val others = liked.drop(1).take(SEED_POOL).shuffled(random).take(SEED_COUNT - 1)
        return (newest + others).distinctBy { it.id }
    }

    private companion object {
        const val SEED_COUNT = 3
        const val SEED_POOL = 9
        const val ARTIST_SOURCES = 2
        const val HISTORY_EXCLUDED = 30
        const val MIN_SCRIPT_SCORE = 0.2
        const val MIN_SCOPED_RESULTS = 8
        const val MAX_PER_ARTIST = 4
        const val RESULT_SIZE = 30
        const val JITTER = 0.4
    }
}
